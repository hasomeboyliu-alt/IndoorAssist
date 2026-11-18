package com.example.indoorassist.vision;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Framework-free RGB crop/normalization helper; kept JVM-testable on purpose. */
public final class LandmarkClassifierPreprocessor {
    public static final int SIZE = 224;
    private LandmarkClassifierPreprocessor() { }

    /**
     * Crops the centre after scaling the short side to 224, then writes RGB/255 float32.
     * Pixels are Android-style ARGB integers; no mirroring or mean/std normalization is used.
     */
    public static float[] prepare(int[] pixels, int width, int height, boolean nchw) {
        if (pixels == null || pixels.length != width * height || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("無效的 RGB 影像資料");
        }
        float scale = SIZE / (float) Math.min(width, height);
        int scaledWidth = Math.max(SIZE, Math.round(width * scale));
        int scaledHeight = Math.max(SIZE, Math.round(height * scale));
        int left = (scaledWidth - SIZE) / 2;
        int top = (scaledHeight - SIZE) / 2;
        float[] result = new float[SIZE * SIZE * 3];
        for (int y = 0; y < SIZE; y++) {
            int sourceY = Math.min(height - 1, (int) Math.floor((top + y) / scale));
            for (int x = 0; x < SIZE; x++) {
                int sourceX = Math.min(width - 1, (int) Math.floor((left + x) / scale));
                int argb = pixels[sourceY * width + sourceX];
                float r = ((argb >> 16) & 0xff) / 255f;
                float g = ((argb >> 8) & 0xff) / 255f;
                float b = (argb & 0xff) / 255f;
                int pixelIndex = y * SIZE + x;
                if (nchw) {
                    result[pixelIndex] = r;
                    result[SIZE * SIZE + pixelIndex] = g;
                    result[2 * SIZE * SIZE + pixelIndex] = b;
                } else {
                    int index = pixelIndex * 3;
                    result[index] = r; result[index + 1] = g; result[index + 2] = b;
                }
            }
        }
        return result;
    }

    public static ByteBuffer toFloatBuffer(float[] values) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(values.length * 4).order(ByteOrder.nativeOrder());
        for (float value : values) buffer.putFloat(value);
        buffer.rewind();
        return buffer;
    }
}
