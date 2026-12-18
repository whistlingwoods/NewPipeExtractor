package org.schabi.newpipe.extractor.services.youtube.sabr;

import java.util.Arrays;

import javax.annotation.Nonnull;

/**
 * Parser for YouTube's UMP (Universal Media Protocol) binary framing format
 * ({@code application/vnd.yt-ump}) used by SABR responses.
 */
public final class UmpReader {

    private UmpReader() {
    }

    /**
     * Callback invoked for each complete UMP part in a response payload.
     */
    public interface PartHandler {
        /**
         * Handle a decoded UMP part.
         *
         * @param partType the {@code UMPPartId} integer value
         * @param data     the raw part payload bytes
         */
        void onPart(int partType, @Nonnull byte[] data);
    }

    /**
     * Parse all UMP parts from {@code buffer} and invoke {@code handler} for each part.
     *
     * @param buffer  the full UMP response bytes
     * @param handler callback receiving each part
     */
    public static void parse(@Nonnull final byte[] buffer, @Nonnull final PartHandler handler) {
        int offset = 0;
        while (offset < buffer.length) {
            final long typePacked = readVarInt(buffer, offset);
            if (typePacked < 0) {
                break;
            }
            final int partType = unpackValue(typePacked);
            offset = unpackOffset(typePacked);

            final long sizePacked = readVarInt(buffer, offset);
            if (sizePacked < 0) {
                break;
            }
            final int partSize = unpackValue(sizePacked);
            offset = unpackOffset(sizePacked);

            if (partSize < 0 || offset + partSize > buffer.length) {
                break;
            }

            final byte[] payload = Arrays.copyOfRange(buffer, offset, offset + partSize);
            offset += partSize;
            handler.onPart(partType, payload);
        }
    }

    /**
     * Read a UMP varint starting at {@code offset}.
     *
     * @param buffer the byte array
     * @param offset the starting offset
     * @return packed {@code ((long) newOffset << 32) | (value & 0xFFFFFFFFL)},
     *         or {@code -1L} if incomplete
     */
    public static long readVarInt(@Nonnull final byte[] buffer, final int offset) {
        if (offset < 0 || offset >= buffer.length) {
            return -1L;
        }

        final int firstByte = buffer[offset] & 0xFF;
        final int byteLength;
        if (firstByte < 128) {
            byteLength = 1;
        } else if (firstByte < 192) {
            byteLength = 2;
        } else if (firstByte < 224) {
            byteLength = 3;
        } else if (firstByte < 240) {
            byteLength = 4;
        } else {
            byteLength = 5;
        }

        if (offset + byteLength > buffer.length) {
            return -1L;
        }

        final int value;
        switch (byteLength) {
            case 1:
                value = firstByte;
                break;
            case 2:
                value = (firstByte & 0x3F)
                        | ((buffer[offset + 1] & 0xFF) << 6);
                break;
            case 3:
                value = (firstByte & 0x1F)
                        | ((buffer[offset + 1] & 0xFF) << 5)
                        | ((buffer[offset + 2] & 0xFF) << 13);
                break;
            case 4:
                value = (firstByte & 0x0F)
                        | ((buffer[offset + 1] & 0xFF) << 4)
                        | ((buffer[offset + 2] & 0xFF) << 12)
                        | ((buffer[offset + 3] & 0xFF) << 20);
                break;
            default:
                value = (buffer[offset + 1] & 0xFF)
                        | ((buffer[offset + 2] & 0xFF) << 8)
                        | ((buffer[offset + 3] & 0xFF) << 16)
                        | ((buffer[offset + 4] & 0xFF) << 24);
                break;
        }

        final int newOffset = offset + byteLength;
        return (((long) newOffset) << 32) | (value & 0xFFFFFFFFL);
    }

    /**
     * Extract the decoded integer value from a packed {@link #readVarInt(byte[], int)} result.
     *
     * @param packed the packed return value
     * @return the decoded integer value
     */
    public static int unpackValue(final long packed) {
        return (int) (packed & 0xFFFFFFFFL);
    }

    /**
     * Extract the updated buffer offset from a packed {@link #readVarInt(byte[], int)} result.
     *
     * @param packed the packed return value
     * @return the updated offset
     */
    public static int unpackOffset(final long packed) {
        return (int) (packed >>> 32);
    }
}
