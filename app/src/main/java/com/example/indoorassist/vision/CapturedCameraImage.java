package com.example.indoorassist.vision;

import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.media.Image;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

/** Converts one ARCore YUV_420_888 CPU image to a JPEG and records basic luminance quality. */
public class CapturedCameraImage {
    public static final String QUALITY_PASS = "PASS";
    public static final String QUALITY_TOO_DARK = "TOO_DARK";
    public static final String QUALITY_TOO_BRIGHT = "TOO_BRIGHT";

    private final byte[] jpegBytes;
    private final int width;
    private final int height;
    private final float averageLuma;
    private final String quality;

    private CapturedCameraImage(byte[] jpegBytes, int width, int height, float averageLuma, String quality) {
        this.jpegBytes = jpegBytes;
        this.width = width;
        this.height = height;
        this.averageLuma = averageLuma;
        this.quality = quality;
    }

    public static CapturedCameraImage from(Image image) {
        if (image.getFormat() != ImageFormat.YUV_420_888) {
            throw new IllegalArgumentException("Expected YUV_420_888 image.");
        }
        int width = image.getWidth();
        int height = image.getHeight();
        byte[] nv21 = toNv21(image, width, height);
        float luma = averageLuma(nv21, width * height);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        boolean compressed = new YuvImage(nv21, ImageFormat.NV21, width, height, null)
                .compressToJpeg(new Rect(0, 0, width, height), 90, output);
        if (!compressed) {
            throw new IllegalStateException("Unable to encode JPEG.");
        }
        String quality = luma < 35f ? QUALITY_TOO_DARK : luma > 220f ? QUALITY_TOO_BRIGHT : QUALITY_PASS;
        return new CapturedCameraImage(output.toByteArray(), width, height, luma, quality);
    }

    public byte[] getJpegBytes() { return jpegBytes; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public float getAverageLuma() { return averageLuma; }
    public String getQuality() { return quality; }

    private static byte[] toNv21(Image image, int width, int height) {
        byte[] result = new byte[width * height * 3 / 2];
        Image.Plane[] planes = image.getPlanes();
        copyPlane(planes[0], width, height, result, 0, 1);
        int output = width * height;
        ByteBuffer uBuffer = planes[1].getBuffer();
        ByteBuffer vBuffer = planes[2].getBuffer();
        int uStart = uBuffer.position();
        int vStart = vBuffer.position();
        for (int row = 0; row < height / 2; row++) {
            for (int column = 0; column < width / 2; column++) {
                result[output++] = vBuffer.get(vStart + row * planes[2].getRowStride()
                        + column * planes[2].getPixelStride());
                result[output++] = uBuffer.get(uStart + row * planes[1].getRowStride()
                        + column * planes[1].getPixelStride());
            }
        }
        return result;
    }

    private static void copyPlane(Image.Plane plane, int width, int height, byte[] output,
            int outputOffset, int outputStride) {
        ByteBuffer buffer = plane.getBuffer();
        int start = buffer.position();
        int index = outputOffset;
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                output[index] = buffer.get(start + row * plane.getRowStride() + column * plane.getPixelStride());
                index += outputStride;
            }
        }
    }

    private static float averageLuma(byte[] values, int count) {
        long total = 0;
        for (int index = 0; index < count; index++) {
            total += values[index] & 0xff;
        }
        return (float) total / count;
    }
}
