package com.example.indoorassist.vision;

import org.json.JSONException;
import org.json.JSONObject;

/** One offline visual-map capture. ARCore pose is deliberately separate from map coordinates. */
public class VisualMapSample {
    public static final String TRACKING = "TRACKING";
    public static final String QUALITY_PASS = "PASS";
    public static final String STATION_VERIFIED = "VERIFIED";
    public static final String STATION_UNVERIFIED = "UNVERIFIED";
    public static final String CALIBRATION_NOT_CALIBRATED = "NOT_CALIBRATED";

    private final String sampleId;
    private final String imagePath;
    private final long timestamp;
    private final String floorId;
    private final String referencePointId;
    private final String stationId;
    private final String stationMeasurementStatus;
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
    private final float sharpness;
    private final int imageOrientationDegrees;
    private final float focalLengthX;
    private final float focalLengthY;
    private final float principalPointX;
    private final float principalPointY;
    private final String calibrationStatus;
    private final String calibrationSource;
    private final double calibrationErrorMeters;
    private final String imageHash;

    public VisualMapSample(String sampleId, String imagePath, long timestamp, String floorId,
            String referencePointId, double mapX, double mapY, double mapHeading,
            float arX, float arY, float arZ, float arQx, float arQy, float arQz, float arQw,
            float arHeading, String trackingState, boolean coordinateVerified, String sessionId,
            int imageWidth, int imageHeight, float averageLuma, String imageQuality) {
        this(sampleId, imagePath, timestamp, floorId, referencePointId, referencePointId,
                coordinateVerified ? STATION_VERIFIED : STATION_UNVERIFIED, mapX, mapY, mapHeading,
                arX, arY, arZ, arQx, arQy, arQz, arQw, arHeading, trackingState,
                coordinateVerified, sessionId, imageWidth, imageHeight, averageLuma, imageQuality,
                0f, 0, 0f, 0f, 0f, 0f, CALIBRATION_NOT_CALIBRATED, "NONE", -1d, "");
    }

    public VisualMapSample(String sampleId, String imagePath, long timestamp, String floorId,
            String referencePointId, String stationId, String stationMeasurementStatus,
            double mapX, double mapY, double mapHeading, float arX, float arY, float arZ,
            float arQx, float arQy, float arQz, float arQw, float arHeading,
            String trackingState, boolean coordinateVerified, String sessionId, int imageWidth,
            int imageHeight, float averageLuma, String imageQuality, float sharpness,
            int imageOrientationDegrees, float focalLengthX, float focalLengthY,
            float principalPointX, float principalPointY, String calibrationStatus,
            String calibrationSource, double calibrationErrorMeters, String imageHash) {
        this.sampleId = sampleId;
        this.imagePath = imagePath;
        this.timestamp = timestamp;
        this.floorId = floorId;
        this.referencePointId = referencePointId;
        this.stationId = stationId;
        this.stationMeasurementStatus = stationMeasurementStatus;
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
        this.sharpness = sharpness;
        this.imageOrientationDegrees = imageOrientationDegrees;
        this.focalLengthX = focalLengthX;
        this.focalLengthY = focalLengthY;
        this.principalPointX = principalPointX;
        this.principalPointY = principalPointY;
        this.calibrationStatus = calibrationStatus;
        this.calibrationSource = calibrationSource;
        this.calibrationErrorMeters = calibrationErrorMeters;
        this.imageHash = imageHash;
    }

    public String getSampleId() { return sampleId; }
    public String getImagePath() { return imagePath; }
    public String getReferencePointId() { return referencePointId; }
    public String getStationId() { return stationId; }
    public String getStationMeasurementStatus() { return stationMeasurementStatus; }
    public String getSessionId() { return sessionId; }
    public String getTrackingState() { return trackingState; }
    public boolean isCoordinateVerified() { return coordinateVerified; }
    public String getImageQuality() { return imageQuality; }
    public double getMapX() { return mapX; }
    public double getMapY() { return mapY; }
    public double getMapHeading() { return mapHeading; }
    public float getArX() { return arX; }
    public float getArY() { return arY; }
    public float getArZ() { return arZ; }
    public float getArHeading() { return arHeading; }
    public String getImageHash() { return imageHash; }

    public boolean isValidForLocalization() {
        return TRACKING.equals(trackingState) && coordinateVerified
                && STATION_VERIFIED.equals(stationMeasurementStatus)
                && QUALITY_PASS.equals(imageQuality);
    }

    public boolean isStructurallyValid() {
        return nonEmpty(sampleId) && nonEmpty(imagePath) && timestamp > 0 && nonEmpty(floorId)
                && nonEmpty(referencePointId) && nonEmpty(stationId) && nonEmpty(stationMeasurementStatus)
                && nonEmpty(sessionId) && Double.isFinite(mapX)
                && Double.isFinite(mapY) && Double.isFinite(mapHeading) && Float.isFinite(arX)
                && Float.isFinite(arY) && Float.isFinite(arZ) && imageWidth > 0 && imageHeight > 0
                && nonEmpty(trackingState) && nonEmpty(imageQuality);
    }

    /** Creates updated metadata after an explicit field measurement; image and AR pose stay unchanged. */
    public VisualMapSample withVerifiedReference(String referencePointId, double mapX, double mapY,
            double mapHeading) {
        return new VisualMapSample(sampleId, imagePath, timestamp, floorId, referencePointId, stationId,
                STATION_VERIFIED, mapX, mapY, mapHeading, arX, arY, arZ, arQx, arQy, arQz, arQw,
                arHeading, trackingState, true, sessionId, imageWidth, imageHeight, averageLuma,
                imageQuality, sharpness, imageOrientationDegrees, focalLengthX, focalLengthY,
                principalPointX, principalPointY, calibrationStatus, "FIELD_MEASUREMENT",
                calibrationErrorMeters, imageHash);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject arPosition = new JSONObject();
        arPosition.put("x", arX).put("y", arY).put("z", arZ);
        JSONObject arRotation = new JSONObject();
        arRotation.put("qx", arQx).put("qy", arQy).put("qz", arQz).put("qw", arQw)
                .put("relative_heading_degrees", arHeading);
        JSONObject intrinsics = new JSONObject();
        intrinsics.put("focal_length_x", focalLengthX).put("focal_length_y", focalLengthY)
                .put("principal_point_x", principalPointX).put("principal_point_y", principalPointY);
        return new JSONObject()
                .put("sample_id", sampleId)
                .put("image_path", imagePath)
                .put("timestamp", timestamp)
                .put("floor_id", floorId)
                .put("reference_point_id", referencePointId)
                .put("station_id", stationId)
                .put("station_measurement_status", stationMeasurementStatus)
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
                .put("image_coordinate_system", "ARCORE_CPU_IMAGE_UNROTATED")
                .put("average_luma", averageLuma)
                .put("image_quality", imageQuality)
                .put("sharpness", sharpness)
                .put("image_orientation_degrees", imageOrientationDegrees)
                .put("camera_intrinsics", intrinsics)
                .put("coordinate_calibration", new JSONObject()
                        .put("status", calibrationStatus)
                        .put("source", calibrationSource)
                        .put("error_meters", calibrationErrorMeters))
                .put("image_sha256", imageHash)
                .put("valid_for_localization", isValidForLocalization());
    }

    public static VisualMapSample fromJson(JSONObject json) throws JSONException {
        JSONObject position = json.getJSONObject("arcore_position");
        JSONObject rotation = json.getJSONObject("arcore_rotation");
        JSONObject intrinsics = json.optJSONObject("camera_intrinsics");
        JSONObject calibration = json.optJSONObject("coordinate_calibration");
        boolean verified = json.getBoolean("coordinate_verified");
        return new VisualMapSample(json.getString("sample_id"), json.getString("image_path"),
                json.getLong("timestamp"), json.getString("floor_id"),
                json.getString("reference_point_id"),
                json.optString("station_id", json.getString("reference_point_id")),
                json.optString("station_measurement_status",
                        verified ? STATION_VERIFIED : STATION_UNVERIFIED), json.getDouble("map_x"),
                json.getDouble("map_y"), json.getDouble("map_heading"),
                (float) position.getDouble("x"), (float) position.getDouble("y"),
                (float) position.getDouble("z"), (float) rotation.getDouble("qx"),
                (float) rotation.getDouble("qy"), (float) rotation.getDouble("qz"),
                (float) rotation.getDouble("qw"),
                (float) rotation.getDouble("relative_heading_degrees"),
                json.getString("tracking_state"), verified,
                json.getString("session_id"), json.getInt("image_width"), json.getInt("image_height"),
                (float) json.getDouble("average_luma"), json.getString("image_quality"),
                (float) json.optDouble("sharpness", 0d), json.optInt("image_orientation_degrees", 0),
                intrinsics == null ? 0f : (float) intrinsics.optDouble("focal_length_x", 0d),
                intrinsics == null ? 0f : (float) intrinsics.optDouble("focal_length_y", 0d),
                intrinsics == null ? 0f : (float) intrinsics.optDouble("principal_point_x", 0d),
                intrinsics == null ? 0f : (float) intrinsics.optDouble("principal_point_y", 0d),
                calibration == null ? CALIBRATION_NOT_CALIBRATED
                        : calibration.optString("status", CALIBRATION_NOT_CALIBRATED),
                calibration == null ? "NONE" : calibration.optString("source", "NONE"),
                calibration == null ? -1d : calibration.optDouble("error_meters", -1d),
                json.optString("image_sha256", ""));
    }

    private static boolean nonEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
