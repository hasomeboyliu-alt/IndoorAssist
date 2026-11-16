package com.example.indoorassist.vision;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VisualLandmarkDecisionPolicyTest {
    @Test public void requiresAllThreeFramesToSupportTheSamePoint() {
        assertTrue(VisualLandmarkDecisionPolicy.hasStableConsensus(Arrays.asList("P001", "P001", "P001")));
        assertFalse(VisualLandmarkDecisionPolicy.hasStableConsensus(Arrays.asList("P001", "P002", "P001")));
        assertFalse(VisualLandmarkDecisionPolicy.hasStableConsensus(Arrays.asList("P001", "P001")));
    }
}
