package org.schabi.newpipe.extractor.services.youtube.sabr;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;

import org.schabi.newpipe.extractor.services.youtube.protos.sabr.BufferedRange;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.ClientAbrState;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.FormatId;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.FormatInitializationMetadata;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.MediaHeader;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.NextRequestPolicy;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.SabrContextSendingPolicy;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.SabrContextUpdate;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.SabrError;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.SabrRedirect;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.StreamProtectionStatus;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.StreamerContext;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.UMPPartId;
import org.schabi.newpipe.extractor.services.youtube.protos.sabr.VideoPlaybackAbrRequest;
import org.schabi.newpipe.extractor.stream.SabrConfig;

import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Helper for serializing SABR {@link VideoPlaybackAbrRequest} payloads and
 * parsing UMP responses without exposing protobuf types outside {@code NewPipeExtractor}.
 */
public final class SabrProtocolHelper {

    private SabrProtocolHelper() {
    }

    /**
     * Format identifier tuple used in SABR requests.
     */
    public static final class FormatSpec {
        public final int itag;
        public final long lastModified;
        @Nullable
        public final String xtags;

        public FormatSpec(final int itag,
                          final long lastModified,
                          @Nullable final String xtags) {
            this.itag = itag;
            this.lastModified = lastModified;
            this.xtags = xtags;
        }
    }

    /**
     * Buffered segment range reported to the SABR server.
     */
    public static final class BufferedRangeSpec {
        @Nonnull
        public final FormatSpec format;
        public final long startTimeMs;
        public final long durationMs;
        public final int startSegmentIndex;
        public final int endSegmentIndex;

        public BufferedRangeSpec(@Nonnull final FormatSpec format,
                                 final long startTimeMs,
                                 final long durationMs,
                                 final int startSegmentIndex,
                                 final int endSegmentIndex) {
            this.format = format;
            this.startTimeMs = startTimeMs;
            this.durationMs = durationMs;
            this.startSegmentIndex = startSegmentIndex;
            this.endSegmentIndex = endSegmentIndex;
        }
    }

    /**
     * Callback for decoded UMP parts from a SABR response.
     */
    public interface ResponseCallback {
        void onMediaHeader(int headerId, int itag, boolean isInitSegment,
                           int segmentNum, long startMs, long durationMs,
                           long startByteOffset, long contentLength);

        void onMediaData(int headerId, @Nonnull byte[] data);

        void onMediaEnd(int headerId);

        void onNextRequestPolicy(int backoffTimeMs, @Nullable byte[] playbackCookie);

        void onSabrRedirect(@Nonnull String url);

        void onSabrError(@Nonnull String type, int code);

        void onStreamProtectionStatus(int status, int maxRetries);

        void onFormatInitializationMetadata(int itag, long endTimeMs,
                                            long endSegmentNum,
                                            int initStart, int initEnd,
                                            int indexStart, int indexEnd);

        void onSabrContextUpdate(int type, @Nonnull byte[] value);

        void onSabrContextDiscard(int type);
    }

    /**
     * Build a serialized {@link VideoPlaybackAbrRequest} protobuf payload.
     */
    @Nonnull
    public static byte[] buildAbrRequest(
            @Nonnull final SabrConfig config,
            final long playerTimeMs,
            final int enabledTrackTypesBitfield,
            @Nonnull final List<FormatSpec> selectedAudioFormats,
            @Nonnull final List<FormatSpec> selectedVideoFormats,
            @Nonnull final List<FormatSpec> initializationFormats,
            @Nonnull final List<BufferedRangeSpec> bufferedRanges,
            @Nullable final byte[] playbackCookie,
            @Nonnull final Map<Integer, byte[]> sabrContexts,
            @Nonnull final List<Integer> unsentSabrContexts) {
        final ClientAbrState.Builder abrState = ClientAbrState.newBuilder()
                .setPlayerTimeMs(playerTimeMs)
                .setPlaybackRate(1.0f)
                .setBandwidthEstimateBytesPerSec(5_000_000L)
                .setVisibility(1)
                .setPlayerState(1)
                .setEnabledTrackTypesBitfield(enabledTrackTypesBitfield);

        final StreamerContext.ClientInfo.Builder clientInfo =
                StreamerContext.ClientInfo.newBuilder()
                        .setClientName(config.getClientName())
                        .setClientVersion(config.getClientVersion());

        final StreamerContext.Builder streamerContext = StreamerContext.newBuilder()
                .setClientInfo(clientInfo);

        final String poToken = config.getPoToken();
        if (poToken != null && !poToken.isEmpty()) {
            final byte[] decodedPot = decodeBase64UrlOrStandard(poToken);
            if (decodedPot != null) {
                streamerContext.setPoToken(ByteString.copyFrom(decodedPot));
            }
        }

        if (playbackCookie != null && playbackCookie.length > 0) {
            streamerContext.setPlaybackCookie(ByteString.copyFrom(playbackCookie));
        }

        for (final Map.Entry<Integer, byte[]> entry : sabrContexts.entrySet()) {
            streamerContext.addSabrContexts(StreamerContext.SabrContext.newBuilder()
                    .setType(entry.getKey())
                    .setValue(ByteString.copyFrom(entry.getValue())));
        }
        for (final Integer unsentType : unsentSabrContexts) {
            streamerContext.addUnsentSabrContexts(unsentType);
        }

        final VideoPlaybackAbrRequest.Builder request = VideoPlaybackAbrRequest.newBuilder()
                .setClientAbrState(abrState)
                .setStreamerContext(streamerContext);

        final byte[] ustreamerBytes = decodeBase64UrlOrStandard(
                config.getVideoPlaybackUstreamerConfig());
        if (ustreamerBytes != null) {
            request.setVideoPlaybackUstreamerConfig(ByteString.copyFrom(ustreamerBytes));
        }

        for (final FormatSpec fmt : selectedAudioFormats) {
            request.addSelectedAudioFormatIds(toFormatId(fmt));
        }
        for (final FormatSpec fmt : selectedVideoFormats) {
            request.addSelectedVideoFormatIds(toFormatId(fmt));
        }
        for (final FormatSpec fmt : initializationFormats) {
            request.addInitializationFormatIds(toFormatId(fmt));
        }
        for (final BufferedRangeSpec br : bufferedRanges) {
            request.addBufferedRanges(BufferedRange.newBuilder()
                    .setFormatId(toFormatId(br.format))
                    .setStartTimeMs(br.startTimeMs)
                    .setDurationMs(br.durationMs)
                    .setStartSegmentIndex(br.startSegmentIndex)
                    .setEndSegmentIndex(br.endSegmentIndex));
        }

        return request.build().toByteArray();
    }

    /**
     * Parse a UMP response payload and dispatch decoded SABR parts to {@code callback}.
     */
    public static void parseUmpResponse(@Nonnull final byte[] responseBytes,
                                        @Nonnull final ResponseCallback callback) {
        UmpReader.parse(responseBytes, (partType, data) -> {
            try {
                handlePart(partType, data, callback);
            } catch (final InvalidProtocolBufferException ignored) {
                // Ignore malformed optional parts
            }
        });
    }

    private static void handlePart(final int partType,
                                   @Nonnull final byte[] data,
                                   @Nonnull final ResponseCallback callback)
            throws InvalidProtocolBufferException {
        if (partType == UMPPartId.UMP_PART_MEDIA_HEADER_VALUE) {
            final MediaHeader header = MediaHeader.parseFrom(data);
            final int itag = header.hasItag()
                    ? header.getItag()
                    : (header.hasFormatId() ? header.getFormatId().getItag() : 0);
            callback.onMediaHeader(
                    header.getHeaderId(),
                    itag,
                    header.getIsInitializationSegment(),
                    header.getSegmentNum(),
                    header.getStartMs(),
                    header.getDurationMs(),
                    header.getSegmentByteRangeStart(),
                    header.getSegmentLengthBytes());
        } else if (partType == UMPPartId.UMP_PART_MEDIA_VALUE) {
            final long packed = UmpReader.readVarInt(data, 0);
            if (packed >= 0) {
                final int headerId = UmpReader.unpackValue(packed);
                final int offset = UmpReader.unpackOffset(packed);
                if (offset <= data.length) {
                    callback.onMediaData(headerId,
                            Arrays.copyOfRange(data, offset, data.length));
                }
            }
        } else if (partType == UMPPartId.UMP_PART_MEDIA_END_VALUE) {
            final long packed = UmpReader.readVarInt(data, 0);
            if (packed >= 0) {
                callback.onMediaEnd(UmpReader.unpackValue(packed));
            }
        } else if (partType == UMPPartId.UMP_PART_NEXT_REQUEST_POLICY_VALUE) {
            final NextRequestPolicy policy = NextRequestPolicy.parseFrom(data);
            final byte[] cookie = policy.hasPlaybackCookie()
                    ? policy.getPlaybackCookie().toByteArray() : null;
            callback.onNextRequestPolicy(policy.getBackoffTimeMs(), cookie);
        } else if (partType == UMPPartId.UMP_PART_SABR_REDIRECT_VALUE) {
            final SabrRedirect redirect = SabrRedirect.parseFrom(data);
            if (redirect.hasUrl()) {
                callback.onSabrRedirect(redirect.getUrl());
            }
        } else if (partType == UMPPartId.UMP_PART_SABR_ERROR_VALUE) {
            final SabrError err = SabrError.parseFrom(data);
            callback.onSabrError(err.getType(), err.getCode());
        } else if (partType == UMPPartId.UMP_PART_STREAM_PROTECTION_STATUS_VALUE) {
            final StreamProtectionStatus status = StreamProtectionStatus.parseFrom(data);
            callback.onStreamProtectionStatus(status.getStatus(), status.getMaxRetries());
        } else if (partType == UMPPartId.UMP_PART_FORMAT_INITIALIZATION_METADATA_VALUE) {
            final FormatInitializationMetadata meta =
                    FormatInitializationMetadata.parseFrom(data);
            final int itag = meta.hasFormatId() ? meta.getFormatId().getItag() : 0;
            final int initStart = meta.hasInitSegmentRange()
                    ? meta.getInitSegmentRange().getStart() : -1;
            final int initEnd = meta.hasInitSegmentRange()
                    ? meta.getInitSegmentRange().getEnd() : -1;
            final int idxStart = meta.hasIndexRange()
                    ? meta.getIndexRange().getStart() : -1;
            final int idxEnd = meta.hasIndexRange()
                    ? meta.getIndexRange().getEnd() : -1;
            callback.onFormatInitializationMetadata(
                    itag, meta.getEndTimeMs(), meta.getEndSegmentNum(),
                    initStart, initEnd, idxStart, idxEnd);
        } else if (partType == UMPPartId.UMP_PART_SABR_CONTEXT_UPDATE_VALUE) {
            final SabrContextUpdate update = SabrContextUpdate.parseFrom(data);
            if (update.hasType() && update.hasValue()) {
                callback.onSabrContextUpdate(update.getType(), update.getValue().toByteArray());
            }
        } else if (partType == UMPPartId.UMP_PART_SABR_CONTEXT_SENDING_POLICY_VALUE) {
            final SabrContextSendingPolicy policy =
                    SabrContextSendingPolicy.parseFrom(data);
            for (final Integer discardType : policy.getDiscardPolicyList()) {
                callback.onSabrContextDiscard(discardType);
            }
        }
    }

    @Nonnull
    private static FormatId.Builder toFormatId(@Nonnull final FormatSpec spec) {
        final FormatId.Builder builder = FormatId.newBuilder()
                .setItag(spec.itag);
        if (spec.lastModified > 0) {
            builder.setLastModified(spec.lastModified);
        }
        if (spec.xtags != null && !spec.xtags.isEmpty()) {
            builder.setXtags(spec.xtags);
        }
        return builder;
    }

    @Nullable
    private static byte[] decodeBase64UrlOrStandard(@Nonnull final String input) {
        try {
            return Base64.getUrlDecoder().decode(input);
        } catch (final IllegalArgumentException e) {
            try {
                return Base64.getDecoder().decode(input);
            } catch (final IllegalArgumentException e2) {
                return null;
            }
        }
    }
}
