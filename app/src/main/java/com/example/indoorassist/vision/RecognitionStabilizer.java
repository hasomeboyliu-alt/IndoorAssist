package com.example.indoorassist.vision;

/** Requires repeated, independently accepted frames before a name is announced. */
public final class RecognitionStabilizer {
    private final int requiredConsecutiveFrames;
    private String candidateId;
    private int consecutiveFrames;
    private String announcedId;
    public RecognitionStabilizer(int requiredConsecutiveFrames) { this.requiredConsecutiveFrames=requiredConsecutiveFrames; }
    public boolean accept(RecognitionResult result) {
        if (!result.isAccepted()) { candidateId=null; consecutiveFrames=0; return false; }
        if (result.getObjectId().equals(candidateId)) consecutiveFrames++; else { candidateId=result.getObjectId(); consecutiveFrames=1; }
        return consecutiveFrames >= requiredConsecutiveFrames;
    }
    public boolean shouldAnnounce(RecognitionResult result) {
        if (!result.isAccepted() || !result.getObjectId().equals(candidateId)
                || consecutiveFrames < requiredConsecutiveFrames || result.getObjectId().equals(announcedId)) return false;
        announcedId=result.getObjectId(); return true;
    }
}
