package com.example.indoorassist.vision;

import org.json.JSONException;
import org.json.JSONObject;

/** One offline visual-map capture. ARCore pose is deliberately separate from map coordinates. */
public class VisualMapSample {
    public static final String TRACKING = "TRACKING";
    public static final String QUALITY_PASS = "PASS";

    private final String sampleId;
    private final String imagePath;
    private final long timestamp;
    private final String floorId;
    private final String referencePointId;
    private final double mapX;
    private final double mapY;
    private final double mapHeading;
    private final float arX;
    private final float arY;
    private final float arZ;
    private final float arQx;
    private final float arQy;
    private final float arQz;
    private final float arQw;
    private final float arHeading;
    private final String trackingState;
    private final boolean coordinateVerified;
    private final String sessionId;
    private final int imageWidth;
    private final int imageHeight;
    private final float averageLuma;
    private final String imageQuality;

    public VisualMapSample(String sampleId, String imagePath, long timestamp, String floorId,
            String referencePointId, double mapX, double mapY, double mapHeading,
            float arX, float arY, float arZ, float arQx, float arQy, float arQz, float arQw,
            float arHeading, String trackingState, boolean coordinateVerified, String sessionId,
            int imageWidth, int imageHeight, float averageLuma, String imageQuality) {
        this.sampleId = sampleId;
        this.imagePath = imagePath;
        this.timestamp = timestamp;
        this.floorId = floorId;
        this.referencePointId = referencePointId;
        this.mapX = mapX;
        this.mapY = mapY;
        this.mapHeading = mapHeading;
        this.arX = arX;
        this.arY = arY;
        this.arZ = arZ;
        this.arQx = arQx;
        this.arQy = arQy;
        this.arQz = arQz;
        this.arQw = arQw;
        this.arHeading = arHeading;
        this.trackingState = trackingState;
        this.coordinateVerified = coordinateVerified;
        this.sessionId = sessionId;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.averageLuma = averageLuma;
        this.imageQuality = imageQuality;
    }

    public String getSampleId() { return sampleId; }
    public String getImagePath() { return imagePath; }
    public String getReferencePointId() { return referencePointId; }
    public String getSessionId() { return sessionId; }
    public float getArX() { return arX; }
    public float getArY() { return arY; }
    public float getArZ() { return arZ; }
    public float getArHeading() { return arHeading; }

    public boolean isValidForLocalization() {
        return TRACKING.equals(trackingState) && coordinateVerified && QUALITY_PASS.equals(imageQuality);
    }

    public boolean isStructurallyValid() {
        return nonEmpty(sampleId) && nonEmpty(imagePath) && timestamp > 0 && nonEmpty(floorId)
                && nonEmpty(referencePointId) && nonEmpty(sessionId) && Double.isFinite(mapX)
                && Double.isFinite(mapY) && Double.isFinite(mapHeading) && Float.isFinite(arX)
                && Float.isFinite(arY) && Float.isFinite(arZ) && imageWidth > 0 && imageHeight > 0
                && nonEmpty(trackingState) && nonEmpty(imageQuality);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject arPosition = new JSONObject();
        arPosition.put("x", arX).put("y", arY).put("z", arZ);
        JSONObject arRotation = new JSONObject();
        arRotation.put("qx", arQx).put("qy", arQy).put("qz", arQz).put("qw", arQw)
                .put("relative_heading_degrees", arHeading);
        return new JSONObject()
                .put("sample_id", sampleId)
                .put("image_path", imagePath)
                .put("timestamp", timestamp)
                .put("floor_id", floorId)
                .put("reference_point_id", referencePointId)
                .put("map_x", mapX)
                .put("map_y", mapY)
                .put("map_heading", mapHeading)
                .put("arcore_position", arPosition)
                .put("arcore_rotation", arRotation)
                .put("tracking_state", trackingState)
                .put("coordinate_verified", coordinateVerified)
                .put("session_id", sessionId)
                .put("image_width", imageWidth)
                .put("image_height", imageHeight)
                .put("average_luma", averageLuma)
                .put("image_quality", imageQuality)
                .put("valid_for_localization", isValidForLocalization());
    }

    public static VisualMapSample fromJson(JSONObject json) throws JSONException {
        JSONObject position = json.getJSONObject("arcore_position");
        JSONObject rotation = json.getJSONObject("arcore_rotation");
        return new VisualMapSample(json.getString("sample_id"), json.getString("image_path"),
                json.getLong("timestamp"), json.getString("floor_id"),
                json.getString("reference_point_id"), json.getDouble("map_x"),
                json.getDouble("map_y"), json.getDouble("map_heading"),
                (float) position.getDouble("x"), (float) position.getDouble("y"),
                (float) position.getDouble("z"), (float) rotation.getDouble("qx"),
                (float) rotation.getDouble("qy"), (float) rotation.getDouble("qz"),
                (float) rotation.getDouble("qw"),
                (float) rotation.getDouble("relative_heading_degrees"),
                json.getString("tracking_state"), json.getBoolean("coordinate_verified"),
                json.getString("session_id"), json.getInt("image_width"), json.getInt("image_height"),
                (float) json.getDouble("average_luma"), json.getString("image_quality"));
    }

    private static boolean nonEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
