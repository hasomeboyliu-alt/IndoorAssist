package com.example.indoorassist.navigation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NavigationNextActionTest {
    @Test public void nextOnArrivedStateReturnsHome() {
        assertEquals(NavigationNextAction.Result.RETURN_HOME,
                NavigationNextAction.resolve(true, 2, 3));
    }

    @Test public void lastRouteSegmentShowsArrivedBeforeReturningHome() {
        assertEquals(NavigationNextAction.Result.SHOW_ARRIVED,
                NavigationNextAction.resolve(false, 2, 3));
    }
}
