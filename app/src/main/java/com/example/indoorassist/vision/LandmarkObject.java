package com.example.indoorassist.vision;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Offline user-taught object. Fixed-landmark metadata is never treated as a user location. */
public final class LandmarkObject {
    public static final String MOVABLE_OBJECT = "MOVABLE_OBJECT";
    public static final String FIXED_LANDMARK = "FIXED_LANDMARK";

    private final String objectId;
    private String objectName;
    private final String objectType;
    private final long createdAt;
    private long updatedAt;
    private final List<LandmarkImageSample> samples;
    private final FixedLandmarkMetadata fixedMetadata;
    private final RecognitionSettings recognitionSettings;

    public LandmarkObject(String objectId, String objectName, String objectType, long createdAt,
            long updatedAt, List<LandmarkImageSample> samples, FixedLandmarkMetadata fixedMetadata,
            RecognitionSettings recognitionSettings) {
        this.objectId = objectId;
        this.objectName = objectName;
        this.objectType = objectType;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.samples = new ArrayList<>(samples);
        this.fixedMetadata = fixedMetadata;
        this.recognitionSettings = recognitionSettings == null ? new RecognitionSettings() : recognitionSettings;
    }

    public String getObjectId() { return objectId; }
    public String getObjectName() { return objectName; }
    public String getObjectType() { return objectType; }
    public long getCreatedAt() { return createdAt; }
    public long getUpdatedAt() { return updatedAt; }
    public List<LandmarkImageSample> getSamples() { return Collections.unmodifiableList(samples); }
    public RecognitionSettings getRecognitionSettings() { return recognitionSettings; }

    public boolean isFixedLandmark() { return FIXED_LANDMARK.equals(objectType); }

    /** This indicates data eligibility only; it never proves the user's global position. */
    public boolean isEligibleForMapCandidate() {
        return isFixedLandmark() && fixedMetadata != null && fixedMetadata.isMeasured();
    }

    public void rename(String name) {
        objectName = name;
        updatedAt = System.currentTimeMillis();
    }

    public void addSample(LandmarkImageSample sample) {
        samples.add(sample);
        updatedAt = System.currentTimeMillis();
    }

    public JSONObject toJson() throws JSONException {
        JSONArray array = new JSONArray();
        for (LandmarkImageSample sample : samples) array.put(sample.toJson());
        JSONObject result = new JSONObject().put("object_id", objectId).put("object_name", objectName)
                .put("object_type", objectType).put("created_at", createdAt).put("updated_at", updatedAt)
                .put("image_samples", array).put("recognition_settings", recognitionSettings.toJson());
        if (fixedMetadata != null) result.put("fixed_landmark", fixedMetadata.toJson());
        return result;
    }

    public static LandmarkObject fromJson(JSONObject json) throws JSONException {
        List<LandmarkImageSample> samples = new ArrayList<>();
        JSONArray array = json.optJSONArray("image_samples");
        if (array != null) for (int index = 0; index < array.length(); index++)
            samples.add(LandmarkImageSample.fromJson(array.getJSONObject(index)));
        return new LandmarkObject(json.getString("object_id"), json.getString("object_name"),
                json.getString("object_type"), json.getLong("created_at"), json.getLong("updated_at"),
                samples, FixedLandmarkMetadata.fromJson(json.optJSONObject("fixed_landmark")),
                RecognitionSettings.fromJson(json.optJSONObject("recognition_settings")));
    }

    public static final class FixedLandmarkMetadata {
        private final String mapId, floorId, landmarkId, associatedNodeId, measurementStatus, calibrationStatus;
        private final double mapX, mapY, mapHeading;

        public FixedLandmarkMetadata(String mapId, String floorId, String landmarkId, double mapX,
                double mapY, double mapHeading, String measurementStatus, String associatedNodeId,
                String calibrationStatus) {
            this.mapId = mapId; this.floorId = floorId; this.landmarkId = landmarkId;
            this.mapX = mapX; this.mapY = mapY; this.mapHeading = mapHeading;
            this.measurementStatus = measurementStatus; this.associatedNodeId = associatedNodeId;
            this.calibrationStatus = calibrationStatus;
        }

        public boolean isMeasured() {
            return "VERIFIED".equals(measurementStatus) && Double.isFinite(mapX)
                    && Double.isFinite(mapY) && Double.isFinite(mapHeading);
        }

        JSONObject toJson() throws JSONException {
            return new JSONObject().put("map_id", mapId).put("floor_id", floorId)
                    .put("landmark_id", landmarkId).put("map_x", jsonNumberOrNull(mapX))
                    .put("map_y", jsonNumberOrNull(mapY))
                    .put("map_heading", jsonNumberOrNull(mapHeading))
                    .put("measurement_status", measurementStatus)
                    .put("associated_node_id", associatedNodeId).put("calibration_status", calibrationStatus);
        }

        /** JSON has no NaN value. Unknown, unmeasured coordinates stay explicitly null. */
        private static Object jsonNumberOrNull(double value) {
            return Double.isFinite(value) ? value : JSONObject.NULL;
        }

        static FixedLandmarkMetadata fromJson(JSONObject json) {
            if (json == null) return null;
            return new FixedLandmarkMetadata(json.optString("map_id", ""), json.optString("floor_id", ""),
                    json.optString("landmark_id", ""), json.optDouble("map_x", Double.NaN),
                    json.optDouble("map_y", Double.NaN), json.optDouble("map_heading", Double.NaN),
                    json.optString("measurement_status", "UNVERIFIED"), json.optString("associated_node_id", ""),
                    json.optString("calibration_status", "NOT_CALIBRATED"));
        }
    }
}
