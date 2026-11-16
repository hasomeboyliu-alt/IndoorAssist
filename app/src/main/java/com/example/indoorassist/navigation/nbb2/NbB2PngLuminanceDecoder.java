package com.example.indoorassist.navigation.nbb2;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.Inflater;

/** Minimal decoder for the supplied 8-bit, non-interlaced grayscale grid PNG. */
public final class NbB2PngLuminanceDecoder {
    private NbB2PngLuminanceDecoder() { }

    public static Image decode(byte[] bytes) throws Exception {
        if (bytes.length < 33 || bytes[0] != (byte) 137 || bytes[1] != 80 || bytes[2] != 78 || bytes[3] != 71) throw new IllegalArgumentException("不是 PNG。");
        int offset = 8, width = 0, height = 0, bitDepth = -1, colorType = -1, interlace = -1;
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        while (offset + 12 <= bytes.length) {
            int length = readInt(bytes, offset); String type = new String(bytes, offset + 4, 4, java.nio.charset.StandardCharsets.US_ASCII);
            int dataOffset = offset + 8; if (length < 0 || dataOffset + length + 4 > bytes.length) throw new IllegalArgumentException("PNG chunk 損毀。");
            if ("IHDR".equals(type)) { width = readInt(bytes, dataOffset); height = readInt(bytes, dataOffset + 4); bitDepth = bytes[dataOffset + 8] & 255; colorType = bytes[dataOffset + 9] & 255; interlace = bytes[dataOffset + 12] & 255; }
            else if ("IDAT".equals(type)) compressed.write(bytes, dataOffset, length);
            else if ("IEND".equals(type)) break;
            offset = dataOffset + length + 4;
        }
        if (width <= 0 || height <= 0 || bitDepth != 8 || colorType != 0 || interlace != 0) throw new IllegalArgumentException("只支援 8-bit grayscale、非交錯 PNG。");
        int stride = width, expected = height * (stride + 1); byte[] raw = inflate(compressed.toByteArray(), expected);
        int[] luminance = new int[width * height]; byte[] previous = new byte[stride], current = new byte[stride]; int source = 0;
        for (int row = 0; row < height; row++) {
            int filter = raw[source++] & 255; System.arraycopy(raw, source, current, 0, stride); source += stride;
            for (int column = 0; column < stride; column++) {
                int left = column == 0 ? 0 : current[column - 1] & 255, up = previous[column] & 255, upperLeft = column == 0 ? 0 : previous[column - 1] & 255;
                int value = current[column] & 255;
                if (filter == 1) value += left; else if (filter == 2) value += up; else if (filter == 3) value += (left + up) / 2; else if (filter == 4) value += paeth(left, up, upperLeft); else if (filter != 0) throw new IllegalArgumentException("不支援 PNG filter。");
                current[column] = (byte) value; luminance[row * width + column] = value & 255;
            }
            byte[] swap = previous; previous = current; current = swap;
        }
        return new Image(width, height, luminance);
    }

    private static int readInt(byte[] values, int offset) { return ByteBuffer.wrap(values, offset, 4).order(ByteOrder.BIG_ENDIAN).getInt(); }
    private static byte[] inflate(byte[] input, int expected) throws Exception { Inflater inflater = new Inflater(); inflater.setInput(input); byte[] output = new byte[expected]; int count = inflater.inflate(output); inflater.end(); if (count != expected) throw new IllegalArgumentException("PNG 解壓縮長度不符。"); return output; }
    private static int paeth(int a, int b, int c) { int p = a + b - c, pa = Math.abs(p-a), pb = Math.abs(p-b), pc = Math.abs(p-c); return pa <= pb && pa <= pc ? a : pb <= pc ? b : c; }
    public static final class Image { public final int width, height; public final int[] luminance; Image(int width, int height, int[] luminance) { this.width=width;this.height=height;this.luminance=luminance; } }
}
