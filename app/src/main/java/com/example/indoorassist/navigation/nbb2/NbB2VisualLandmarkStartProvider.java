package com.example.indoorassist.navigation.nbb2;

/** Bridges an accepted visual landmark ID to a permitted NB B2 A* start coordinate. */
public final class NbB2VisualLandmarkStartProvider {
    private final NbB2VisualLandmarkIndex index;
    public NbB2VisualLandmarkStartProvider(NbB2VisualLandmarkIndex index) { this.index = index; }

    public Start resolve(String landmarkId, double matchedPhotoYawDeg) {
        NbB2VisualLandmarkIndex.Entry entry = index.byLandmarkId(landmarkId);
        if (entry == null) return Start.unavailable(landmarkId, "地標不在 NB B2 index 中");
        if (!entry.isNavigationStartAllowed()) return Start.unavailable(landmarkId, "此地標座標待修正：" + entry.status);
        // Do not correct coordinates here. NbB2GridAStar.nearestWalkable handles inflated obstacles.
        return Start.available(entry.landmarkId, entry.x, entry.y, matchedPhotoYawDeg);
    }

    public static final class Start {
        public final String landmarkId, reason;
        public final double x, y, yawDeg;
        public final boolean available;
        private Start(String landmarkId, double x, double y, double yawDeg, boolean available, String reason) {
            this.landmarkId = landmarkId; this.x = x; this.y = y; this.yawDeg = yawDeg; this.available = available; this.reason = reason;
        }
        static Start available(String id, double x, double y, double yaw) { return new Start(id, x, y, yaw, true, null); }
        static Start unavailable(String id, String reason) { return new Start(id, Double.NaN, Double.NaN, Double.NaN, false, reason); }
        public boolean hasYaw() { return Double.isFinite(yawDeg); }
    }
}
