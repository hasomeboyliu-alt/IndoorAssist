package com.example.indoorassist.navigation;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class NavigationFlowStateMachineTest {
    @Test public void voiceFlowConfirmsChangesAndTimesOut() {
        NavigationFlowStateMachine flow = new NavigationFlowStateMachine();
        flow.destinationResolved(); assertEquals(NavigationFlowStateMachine.State.CONFIRM_DESTINATION, flow.state());
        flow.destinationChanged(); assertEquals(NavigationFlowStateMachine.State.CONFIRM_DESTINATION, flow.state());
        flow.timeout(); assertEquals(NavigationFlowStateMachine.State.DESTINATION, flow.state());
        flow.destinationResolved(); flow.startConfirmed(); assertEquals(NavigationFlowStateMachine.State.CHOOSING_LOCATION_METHOD, flow.state());
    }
    @Test public void tapFlowStopsAtLocationMethodAndSelectsSource() {
        NavigationFlowStateMachine flow = new NavigationFlowStateMachine();
        flow.destinationTapped(); assertEquals(NavigationFlowStateMachine.State.CHOOSING_LOCATION_METHOD, flow.state());
        flow.chooseQr(); assertEquals(NavigationFlowStateMachine.State.LOCATING_QR, flow.state());
        flow.locationConfirmed(); assertEquals(NavigationFlowStateMachine.State.NAVIGATING, flow.state());
    }

    @Test public void cameraVoiceCommandIsRejectedWhenVisualLocationIsDisabledAndQrCancelReturnsToChoice() {
        NavigationFlowStateMachine flow = new NavigationFlowStateMachine();
        flow.destinationResolved(); flow.startConfirmed();
        assertEquals(NavigationFlowStateMachine.State.CHOOSING_LOCATION_METHOD, flow.state());
        assertEquals(false, flow.chooseCameraIfEnabled(false));
        assertEquals(NavigationFlowStateMachine.State.CHOOSING_LOCATION_METHOD, flow.state());
        flow.chooseQr(); flow.locationCancelled();
        assertEquals(NavigationFlowStateMachine.State.CHOOSING_LOCATION_METHOD, flow.state());
    }
}
