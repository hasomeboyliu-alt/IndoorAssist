package com.example.indoorassist.navigation.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NavScreenModelTest {
    @Test public void eachStateUsesTheExpectedFixedActionsAndHapticPattern() {
        NavScreenModel located = NavScreenModel.forState(NavUiState.LOCATED).build();
        NavScreenModel navigating = NavScreenModel.forState(NavUiState.NAVIGATING).build();
        NavScreenModel turn = NavScreenModel.forState(NavUiState.TURN_AHEAD).build();
        NavScreenModel lost = NavScreenModel.forState(NavUiState.TRACKING_LOST).build();
        NavScreenModel arrived = NavScreenModel.forState(NavUiState.ARRIVED).build();

        assertEquals(NavScreenModel.Action.START_NAVIGATION, located.primaryAction);
        assertEquals(NavScreenModel.Action.REPEAT, navigating.primaryAction);
        assertEquals(NavScreenModel.Haptic.SHORT_2, turn.haptic);
        assertEquals(NavScreenModel.Action.CALL_ASSISTANCE, lost.secondaryAction);
        assertEquals(NavScreenModel.Haptic.SHORT_3, arrived.haptic);
    }

    @Test public void missingRouteValuesAreHiddenInsteadOfInvented() {
        NavScreenModel model = NavScreenModel.forState(NavUiState.LOCATED)
                .instruction("", null)
                .ttsText("prompt")
                .build();
        assertFalse(model.showsProgress());
        assertFalse(model.hasDistanceHint());
    }

    @Test public void suppliedRouteProgressIsExposedWithoutChangingItsValue() {
        NavScreenModel model = NavScreenModel.forState(NavUiState.NAVIGATING)
                .progress("segment", "remaining", 37)
                .build();
        assertTrue(model.showsProgress());
        assertEquals(Integer.valueOf(37), model.progressPercent);
    }
}
