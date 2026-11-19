package com.example.indoorassist.vision;

import java.util.List;

/** Conservative acceptance gate for the unvalidated classifier model. */
public final class LandmarkClassificationPolicy {
    /** Day-2 sequence validation: five samples at 3 FPS, confidence at least .95. */
    public static final float CONF_MIN = 0.95f;
    public static final float MARGIN_MIN = 0.30f;
    public static final int CONSECUTIVE = 5;
    public static final long MIN_SAMPLE_INTERVAL_MS = 333L;
    /** Enabled by flow-v2; a user preference remains available as an immediate field fallback. */
    public static final boolean VISUAL_LANDMARK_ENABLED_IN_NAV = true;

    private LandmarkClassificationPolicy() { }

    public static boolean frameAccepted(String label, float confidence, float margin, boolean existsInIndex) {
        return label != null && !"other".equalsIgnoreCase(label) && existsInIndex
                && confidence >= CONF_MIN && margin >= MARGIN_MIN;
    }

    /** Only sampled frames participate in the consecutive-frame decision. */
    public static boolean shouldSample(long lastSampleAtMs, long nowMs) {
        return lastSampleAtMs <= 0L || nowMs - lastSampleAtMs >= MIN_SAMPLE_INTERVAL_MS;
    }

    public static final class ConsecutiveTracker {
        private String label;
        private int count;
        public int accept(String candidate, boolean accepted) {
            if (!accepted) { label = null; count = 0; return count; }
            if (!candidate.equals(label)) { label = candidate; count = 1; }
            else count++;
            return count;
        }
        public boolean confirmed() { return count >= CONSECUTIVE; }
        public String label() { return label; }
        public void reset() { label = null; count = 0; }
    }

    public static boolean labelsPreserveOrder(List<String> labels, String first, String last) {
        return !labels.isEmpty() && first.equals(labels.get(0)) && last.equals(labels.get(labels.size() - 1));
    }
}
