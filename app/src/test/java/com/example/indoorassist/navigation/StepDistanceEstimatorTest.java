package com.example.indoorassist.navigation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StepDistanceEstimatorTest {
    @Test public void stepsReduceTheRemainingDistance() {
        StepDistanceEstimator estimator = new StepDistanceEstimator(.65d);
        estimator.resetSegment(3d);
        estimator.onStep(0L); estimator.onStep(1L);
        assertEquals(1.7d, estimator.remainingM(), .001d);
        assertEquals(43, estimator.progressPercent());
    }

    @Test public void nearReminderOnlyFiresOnce() {
        StepDistanceEstimator estimator = new StepDistanceEstimator(.65d);
        estimator.resetSegment(2.4d);
        assertTrue(estimator.onStep(0L).announceNear);
        assertFalse(estimator.onStep(1L).announceNear);
    }

    @Test public void zeroReminderIsRateLimitedAndFinite() {
        StepDistanceEstimator estimator = new StepDistanceEstimator(1d);
        estimator.resetSegment(.5d);
        assertTrue(estimator.onStep(0L).announceZero);
        assertFalse(estimator.onTime(100L).announceZero);
        assertTrue(estimator.onTime(10_000L).announceZero);
        assertTrue(estimator.onTime(20_000L).announceZero);
        assertFalse(estimator.canRemindAtZero());
    }
}
