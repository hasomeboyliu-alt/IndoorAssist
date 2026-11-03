package com.example.indoorassist.vision;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RecognitionStabilizerTest {
    @Test public void onlyAnnouncesAfterThreeRepeatedGeometricMatches() {
        RecognitionStabilizer stabilizer = new RecognitionStabilizer(3);
        RecognitionResult result = new RecognitionResult("car", "遙控車", 20, 15, true, true, "ok");
        assertFalse(stabilizer.accept(result)); assertFalse(stabilizer.shouldAnnounce(result));
        assertFalse(stabilizer.accept(result)); assertFalse(stabilizer.shouldAnnounce(result));
        assertTrue(stabilizer.accept(result)); assertTrue(stabilizer.shouldAnnounce(result));
        assertFalse(stabilizer.shouldAnnounce(result));
    }

    @Test public void rejectedFrameResetsTheCandidate() {
        RecognitionStabilizer stabilizer = new RecognitionStabilizer(2);
        RecognitionResult accepted = new RecognitionResult("car", "遙控車", 20, 15, true, true, "ok");
        assertFalse(stabilizer.accept(accepted));
        assertFalse(stabilizer.accept(RecognitionResult.unknown("unknown")));
        assertFalse(stabilizer.accept(accepted));
    }
}
