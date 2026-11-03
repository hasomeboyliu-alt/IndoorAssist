package com.example.indoorassist.vision;

/** Matching evidence, deliberately separate from a recognition decision. */
public final class RecognitionResult {
    private final String objectId, objectName, status;
    private final int rawGoodMatches, ransacInliers;
    private final boolean geometricVerified, accepted;

    public RecognitionResult(String objectId, String objectName, int rawGoodMatches, int ransacInliers,
            boolean geometricVerified, boolean accepted, String status) {
        this.objectId=objectId; this.objectName=objectName; this.rawGoodMatches=rawGoodMatches;
        this.ransacInliers=ransacInliers; this.geometricVerified=geometricVerified;
        this.accepted=accepted; this.status=status;
    }
    public String getObjectId() { return objectId; }
    public String getObjectName() { return objectName; }
    public int getRawGoodMatches() { return rawGoodMatches; }
    public int getRansacInliers() { return ransacInliers; }
    public boolean isGeometricVerified() { return geometricVerified; }
    public boolean isAccepted() { return accepted; }
    public String getStatus() { return status; }
    public static RecognitionResult unknown(String status) { return new RecognitionResult("", "", 0, 0, false, false, status); }
}
