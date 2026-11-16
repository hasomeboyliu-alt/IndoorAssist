package com.example.indoorassist.navigation.nbb2;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NbB2NavigationProgressTest {
    private NbB2NavigationProgress progress() {
        List<NbB2GridMap.Point> points = Arrays.asList(new NbB2GridMap.Point(0, 0), new NbB2GridMap.Point(5, 0),
                new NbB2GridMap.Point(5, 5), new NbB2GridMap.Point(10, 5));
        NbB2Destination destination = new NbB2Destination("goal", "目標", "出入口", "", 10, 5, false);
        NbB2Route route = new NbB2Route(destination, points, 15, 0, 15,
                Arrays.asList("出發，前進 5.0 公尺", "向右轉，前進 5.0 公尺", "抵達 目標"));
        return new NbB2NavigationProgress(route, route.instructions);
    }

    @Test public void emitsStartTurnPassAndArrivalOnce() {
        NbB2NavigationProgress progress = progress();
        assertEquals(NbB2NavigationProgress.EventType.STARTED, progress.update(position(0, 0, 1_000)).get(0).type);
        assertEquals(NbB2NavigationProgress.EventType.APPROACH_TURN, progress.update(position(4.0, 0, 2_000)).get(0).type);
        List<NbB2NavigationProgress.Event> passed = progress.update(position(5, 1, 3_000));
        assertEquals(NbB2NavigationProgress.EventType.PASSED_TURN, passed.get(0).type);
        progress.update(position(5, 4, 4_000));
        progress.update(position(7, 5, 5_000));
        assertEquals(NbB2NavigationProgress.EventType.ARRIVED, progress.update(position(10, 5, 6_000)).get(0).type);
        assertTrue(progress.update(position(10, 5, 6_500)).isEmpty());
    }

    @Test public void pausesOnUnavailableStaleAndNonAdjacentUpdates() {
        NbB2NavigationProgress unavailable = progress();
        assertEquals(NbB2NavigationProgress.EventType.PAUSED,
                unavailable.update(new NbB2NavigationProgress.MapPosition(0, 0, 1_000, NbB2NavigationProgress.PositionStatus.UNAVAILABLE, Double.NaN)).get(0).type);
        NbB2NavigationProgress stale = progress();
        stale.update(position(0, 0, 1_000));
        assertEquals(NbB2NavigationProgress.EventType.PAUSED, stale.checkFreshness(7_000).get(0).type);
        NbB2NavigationProgress jumped = progress();
        jumped.update(position(0, 0, 1_000));
        assertEquals(NbB2NavigationProgress.EventType.PAUSED, jumped.update(position(10, 5, 2_000)).get(0).type);
    }

    private static NbB2NavigationProgress.MapPosition position(double x, double y, long time) {
        return new NbB2NavigationProgress.MapPosition(x, y, time, NbB2NavigationProgress.PositionStatus.AVAILABLE, Double.NaN);
    }
}
