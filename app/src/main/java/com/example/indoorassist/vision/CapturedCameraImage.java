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
    public static final String QUALITY_TOO_BLURRY = "TOO_BLURRY";
    public static final String FAILURE_NONE = "NONE";
    public static final String FAILURE_LOW_LIGHT = "LOW_LIGHT";
    public static final String FAILURE_BLURRY = "BLURRY";

    private final byte[] jpegBytes;
    private final int width;
    private final int height;
    private final float averageLuma;
    private final float sharpness;
    private final String quality;

    private CapturedCameraImage(byte[] jpegBytes, int width, int height, float averageLuma,
            float sharpness, String quality) {
        this.jpegBytes = jpegBytes;
        this.width = width;
        this.height = height;
        this.averageLuma = averageLuma;
        this.sharpness = sharpness;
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
        float sharpness = meanLumaGradient(nv21, width, height);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        boolean compressed = new YuvImage(nv21, ImageFormat.NV21, width, height, null)
                .compressToJpeg(new Rect(0, 0, width, height), 90, output);
        if (!compressed) {
            throw new IllegalStateException("Unable to encode JPEG.");
        }
        // This is a conservative, provisional capture-quality signal. Its threshold must be
        // calibrated with NB 2F field samples before it is used as a localization threshold.
        // Below 22 the Pixel CPU frame has too little signal for a dependable reference image.
        // This is a capture diagnostic, never a reason to discard the original JPEG.
        String quality = luma < 22f ? QUALITY_TOO_DARK
                : luma > 220f ? QUALITY_TOO_BRIGHT
                : sharpness < 4f ? QUALITY_TOO_BLURRY : QUALITY_PASS;
        return new CapturedCameraImage(output.toByteArray(), width, height, luma, sharpness, quality);
    }

    public byte[] getJpegBytes() { return jpegBytes; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public float getAverageLuma() { return averageLuma; }
    public float getSharpness() { return sharpness; }
    public String getQuality() { return quality; }
    public String getFailureReason() {
        if (QUALITY_TOO_DARK.equals(quality)) return FAILURE_LOW_LIGHT;
        if (QUALITY_TOO_BLURRY.equals(quality)) return FAILURE_BLURRY;
        return FAILURE_NONE;
    }
    public boolean isRecognitionQualityUsable() { return QUALITY_PASS.equals(quality); }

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

    private static float meanLumaGradient(byte[] values, int width, int height) {
        long total = 0;
        long count = 0;
        for (int row = 0; row < height - 1; row += 2) {
            int rowStart = row * width;
            for (int column = 0; column < width - 1; column += 2) {
                int value = values[rowStart + column] & 0xff;
                total += Math.abs(value - (values[rowStart + column + 1] & 0xff));
                total += Math.abs(value - (values[rowStart + column + width] & 0xff));
                count += 2;
            }
        }
        return count == 0 ? 0f : (float) total / count;
    }
}
