package com.example.indoorassist.vision;

import org.json.JSONException;
import org.json.JSONObject;

/** Preliminary, adjustable matching thresholds. They are not calibrated confidence values. */
public final class RecognitionSettings {
    public static final int DEFAULT_MIN_GOOD_MATCHES = 12;
    public static final int DEFAULT_MIN_RANSAC_INLIERS = 8;
    public static final double DEFAULT_MIN_INLIER_RATIO = 0.55;
    public static final double DEFAULT_LOWE_RATIO = 0.75;
    public static final double DEFAULT_RANSAC_REPROJECTION_PX = 3.0;

    private final int minGoodMatches;
    private final int minRansacInliers;
    private final double minInlierRatio;
    private final double loweRatio;
    private final double ransacReprojectionPixels;

    public RecognitionSettings() {
        this(DEFAULT_MIN_GOOD_MATCHES, DEFAULT_MIN_RANSAC_INLIERS, DEFAULT_MIN_INLIER_RATIO,
                DEFAULT_LOWE_RATIO, DEFAULT_RANSAC_REPROJECTION_PX);
    }

    public RecognitionSettings(int minGoodMatches, int minRansacInliers, double minInlierRatio,
            double loweRatio, double ransacReprojectionPixels) {
        this.minGoodMatches = minGoodMatches;
        this.minRansacInliers = minRansacInliers;
        this.minInlierRatio = minInlierRatio;
        this.loweRatio = loweRatio;
        this.ransacReprojectionPixels = ransacReprojectionPixels;
    }

    public int getMinGoodMatches() { return minGoodMatches; }
    public int getMinRansacInliers() { return minRansacInliers; }
    public double getMinInlierRatio() { return minInlierRatio; }
    public double getLoweRatio() { return loweRatio; }
    public double getRansacReprojectionPixels() { return ransacReprojectionPixels; }

    public JSONObject toJson() throws JSONException {
        return new JSONObject().put("min_good_matches", minGoodMatches)
                .put("min_ransac_inliers", minRansacInliers)
                .put("min_inlier_ratio", minInlierRatio).put("lowe_ratio", loweRatio)
                .put("ransac_reprojection_pixels", ransacReprojectionPixels)
                .put("calibration_status", "UNCALIBRATED");
    }

    public static RecognitionSettings fromJson(JSONObject json) {
        if (json == null) return new RecognitionSettings();
        return new RecognitionSettings(json.optInt("min_good_matches", DEFAULT_MIN_GOOD_MATCHES),
                json.optInt("min_ransac_inliers", DEFAULT_MIN_RANSAC_INLIERS),
                json.optDouble("min_inlier_ratio", DEFAULT_MIN_INLIER_RATIO),
                json.optDouble("lowe_ratio", DEFAULT_LOWE_RATIO),
                json.optDouble("ransac_reprojection_pixels", DEFAULT_RANSAC_REPROJECTION_PX));
    }
}
