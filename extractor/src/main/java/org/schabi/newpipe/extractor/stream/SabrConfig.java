package org.schabi.newpipe.extractor.stream;

import java.io.Serializable;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Configuration required by a player to stream media using YouTube's SABR
 * (Server-Driven Adaptive Bitrate) protocol.
 */
public final class SabrConfig implements Serializable {
    private static final long serialVersionUID = 1L;

    @Nonnull
    private final String videoId;
    @Nonnull
    private final String serverAbrStreamingUrl;
    @Nonnull
    private final String videoPlaybackUstreamerConfig;
    @Nullable
    private final String poToken;
    @Nullable
    private final String visitorData;
    @Nullable
    private final String cpn;
    private final int clientName;
    @Nonnull
    private final String clientVersion;

    public SabrConfig(@Nonnull final String videoId,
                      @Nonnull final String serverAbrStreamingUrl,
                      @Nonnull final String videoPlaybackUstreamerConfig,
                      @Nullable final String poToken,
                      @Nullable final String visitorData,
                      @Nullable final String cpn,
                      final int clientName,
                      @Nonnull final String clientVersion) {
        this.videoId = videoId;
        this.serverAbrStreamingUrl = serverAbrStreamingUrl;
        this.videoPlaybackUstreamerConfig = videoPlaybackUstreamerConfig;
        this.poToken = poToken;
        this.visitorData = visitorData;
        this.cpn = cpn;
        this.clientName = clientName;
        this.clientVersion = clientVersion;
    }

    @Nonnull
    public String getVideoId() {
        return videoId;
    }

    @Nonnull
    public String getServerAbrStreamingUrl() {
        return serverAbrStreamingUrl;
    }

    @Nonnull
    public String getVideoPlaybackUstreamerConfig() {
        return videoPlaybackUstreamerConfig;
    }

    @Nullable
    public String getPoToken() {
        return poToken;
    }

    @Nullable
    public String getVisitorData() {
        return visitorData;
    }

    @Nullable
    public String getCpn() {
        return cpn;
    }

    public int getClientName() {
        return clientName;
    }

    @Nonnull
    public String getClientVersion() {
        return clientVersion;
    }
}
