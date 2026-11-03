package com.example.indoorassist.vision;

import org.json.JSONException;
import org.json.JSONObject;

/** One offline teaching image and its ORB feature descriptor file. */
public final class LandmarkImageSample {
    private final String sampleId;
    private final String imagePath;
    private final String descriptorPath;
    private final long capturedAt;
    private final int imageWidth;
    private final int imageHeight;
    private final int displayRotationDegrees;
    private final int featureCount;
    private final String imageQuality;
    private final String trackingState;
    private final float brightness;
    private final float blurScore;
    private final String failureReason;
    private final boolean validForRecognition;
    private final boolean validForLocalization;

    public LandmarkImageSample(String sampleId, String imagePath, String descriptorPath, long capturedAt,
            int imageWidth, int imageHeight, int displayRotationDegrees, int featureCount,
            String imageQuality) {
        this(sampleId, imagePath, descriptorPath, capturedAt, imageWidth, imageHeight,
                displayRotationDegrees, featureCount, imageQuality, "UNKNOWN", Float.NaN,
                Float.NaN, "NONE", featureCount >= 8 && !descriptorPath.isEmpty(), false);
    }

    public LandmarkImageSample(String sampleId, String imagePath, String descriptorPath, long capturedAt,
            int imageWidth, int imageHeight, int displayRotationDegrees, int featureCount,
            String imageQuality, String trackingState, float brightness, float blurScore,
            String failureReason, boolean validForRecognition, boolean validForLocalization) {
        this.sampleId = sampleId;
        this.imagePath = imagePath;
        this.descriptorPath = descriptorPath;
        this.capturedAt = capturedAt;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.displayRotationDegrees = displayRotationDegrees;
        this.featureCount = featureCount;
        this.imageQuality = imageQuality;
        this.trackingState = trackingState;
        this.brightness = brightness;
        this.blurScore = blurScore;
        this.failureReason = failureReason;
        this.validForRecognition = validForRecognition;
        this.validForLocalization = validForLocalization;
    }

    public String getSampleId() { return sampleId; }
    public String getImagePath() { return imagePath; }
    public String getDescriptorPath() { return descriptorPath; }
    public int getFeatureCount() { return featureCount; }
    public boolean isValidForRecognition() { return validForRecognition; }
    public boolean isValidForLocalization() { return validForLocalization; }
    public String getFailureReason() { return failureReason; }

    public JSONObject toJson() throws JSONException {
        return new JSONObject().put("sample_id", sampleId).put("image_path", imagePath)
                .put("feature_descriptor_path", descriptorPath).put("captured_at", capturedAt)
                .put("image_width", imageWidth).put("image_height", imageHeight)
                .put("display_rotation_degrees", displayRotationDegrees)
                .put("feature_count", featureCount).put("image_quality", imageQuality)
                .put("tracking_state", trackingState).put("brightness", finiteOrNull(brightness))
                .put("blur_score", finiteOrNull(blurScore)).put("failure_reason", failureReason)
                .put("valid_for_recognition", validForRecognition)
                .put("valid_for_localization", validForLocalization);
    }

    public static LandmarkImageSample fromJson(JSONObject json) throws JSONException {
        return new LandmarkImageSample(json.getString("sample_id"), json.getString("image_path"),
                json.getString("feature_descriptor_path"), json.getLong("captured_at"),
                json.getInt("image_width"), json.getInt("image_height"),
                json.optInt("display_rotation_degrees", 0), json.optInt("feature_count", 0),
                json.optString("image_quality", "UNKNOWN"), json.optString("tracking_state", "UNKNOWN"),
                (float) json.optDouble("brightness", Double.NaN),
                (float) json.optDouble("blur_score", Double.NaN),
                json.optString("failure_reason", "NONE"), json.has("valid_for_recognition")
                        ? json.optBoolean("valid_for_recognition", false)
                        : !json.optString("feature_descriptor_path", "").isEmpty(),
                json.optBoolean("valid_for_localization", false));
    }

    private static Object finiteOrNull(float value) { return Float.isFinite(value) ? value : JSONObject.NULL; }
}
