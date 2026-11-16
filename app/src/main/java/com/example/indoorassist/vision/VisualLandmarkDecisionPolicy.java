package com.example.indoorassist.vision;

import java.util.ArrayList;
import java.util.List;

/** Adjustable, deliberately conservative acceptance thresholds for field calibration. */
public final class VisualLandmarkDecisionPolicy {
    public static final int MIN_GOOD_MATCHES = 18;
    public static final int MIN_RANSAC_INLIERS = 10;
    public static final double MIN_INLIER_RATIO = 0.45d;
    public static final int MIN_INLIER_MARGIN_TO_SECOND_POINT = 4;
    public static final int REQUIRED_CONSECUTIVE_FRAMES = 3;
    public static final long FRAME_INTERVAL_MS = 350L;
    public static final long RESULT_TTL_MS = 10_000L;

    private VisualLandmarkDecisionPolicy() { }

    /** First and second are already distinct landmark IDs because the matcher groups by point. */
    public static Decision evaluate(VisualLandmarkMatcher.Candidate first, VisualLandmarkMatcher.Candidate second) {
        List<String> failures = new ArrayList<>();
        if (first == null) failures.add("沒有候選點");
        else {
            if (first.rawScore < MIN_GOOD_MATCHES) failures.add("原始比對強度不足");
            if (first.inliers < MIN_RANSAC_INLIERS) failures.add("RANSAC 內點數不足");
            if (first.inlierRatio < MIN_INLIER_RATIO) failures.add("RANSAC 內點比例不足");
            if (second != null && first.inliers - second.inliers < MIN_INLIER_MARGIN_TO_SECOND_POINT) {
                failures.add("第一、第二不同點的內點差距不足");
            }
        }
        return new Decision(failures.isEmpty(), failures.isEmpty() ? "" : String.join("；", failures));
    }

    public static boolean hasStableConsensus(List<String> candidateIds) {
        if (candidateIds.size() != REQUIRED_CONSECUTIVE_FRAMES || candidateIds.get(0) == null) return false;
        String first = candidateIds.get(0);
        for (String candidateId : candidateIds) if (!first.equals(candidateId)) return false;
        return true;
    }

    public static final class Decision {
        public final boolean accepted; public final String rejectionReason;
        Decision(boolean accepted, String rejectionReason) { this.accepted = accepted; this.rejectionReason = rejectionReason; }
    }
}
