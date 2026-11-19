package com.example.indoorassist.vision;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LandmarkClassificationPolicyTest {
    @Test public void labelsKeepProvidedOrder() throws Exception {
        List<String> labels = Files.readAllLines(new File("src/main/assets/landmark_labels.txt").toPath(), StandardCharsets.UTF_8);
        assertEquals(Arrays.asList("P031", "P032", "P033", "P034", "P035", "P036", "P037", "P038", "P039", "P040", "other"), labels);
        assertTrue(LandmarkClassificationPolicy.labelsPreserveOrder(labels, "P031", "other"));
        LandmarkClassifier.validateOutputClassCount(11, labels.size());
    }

    @Test(expected = IllegalArgumentException.class)
    public void outputClassCountMustFollowTheProvidedLabelFile() {
        LandmarkClassifier.validateOutputClassCount(10, 11);
    }

    @Test public void policyRequiresConfidenceMarginAndIndexCoordinate() {
        assertTrue(LandmarkClassificationPolicy.frameAccepted("P031", .95f, .30f, true));
        assertFalse(LandmarkClassificationPolicy.frameAccepted("P031", .949f, .50f, true));
        assertFalse(LandmarkClassificationPolicy.frameAccepted("P031", .99f, .29f, true));
        assertFalse(LandmarkClassificationPolicy.frameAccepted("P031", .99f, .50f, false));
    }

    @Test public void rejectsOtherAndRequiresFiveConsecutiveSampledFrames() {
        assertFalse(LandmarkClassificationPolicy.frameAccepted("other", .99f, .99f, true));
        LandmarkClassificationPolicy.ConsecutiveTracker tracker = new LandmarkClassificationPolicy.ConsecutiveTracker();
        assertEquals(1, tracker.accept("P031", true));
        assertEquals(2, tracker.accept("P031", true));
        assertEquals(3, tracker.accept("P031", true));
        assertEquals(4, tracker.accept("P031", true));
        assertFalse(tracker.confirmed());
        assertEquals(0, tracker.accept("P031", false));
        assertEquals(1, tracker.accept("P031", true));
        assertEquals(2, tracker.accept("P031", true));
        assertEquals(3, tracker.accept("P031", true));
        assertEquals(4, tracker.accept("P031", true));
        assertFalse(tracker.confirmed());
        assertEquals(5, tracker.accept("P031", true));
        assertTrue(tracker.confirmed());
    }

    @Test public void sampleIntervalSkipsIntermediateFramesWithoutChangingConsensus() {
        assertTrue(LandmarkClassificationPolicy.shouldSample(0L, 1L));
        assertFalse(LandmarkClassificationPolicy.shouldSample(1_000L, 1_332L));
        assertTrue(LandmarkClassificationPolicy.shouldSample(1_000L, 1_333L));
        LandmarkClassificationPolicy.ConsecutiveTracker tracker = new LandmarkClassificationPolicy.ConsecutiveTracker();
        tracker.accept("P031", true); // sampled frame 1
        // An unsampled frame is intentionally not offered to the tracker.
        assertEquals(2, tracker.accept("P031", true)); // sampled frame 2
        assertEquals(0, tracker.accept("P031", false)); // a sampled rejection resets it.
    }
}
