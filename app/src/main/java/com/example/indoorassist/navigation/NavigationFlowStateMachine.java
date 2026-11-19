package com.example.indoorassist.navigation;

/** JVM-testable presentation flow; route and recognition engines remain outside this class. */
public final class NavigationFlowStateMachine {
    public enum State { DESTINATION, CONFIRM_DESTINATION, CHOOSING_LOCATION_METHOD, SCANNING, NAVIGATING }
    private State state = State.DESTINATION;
    public State state() { return state; }
    public void destinationResolved() { state = State.CONFIRM_DESTINATION; }
    public void destinationChanged() { state = State.CONFIRM_DESTINATION; }
    public void destinationTapped() { state = State.CHOOSING_LOCATION_METHOD; }
    /** Spoken destination confirmation goes straight to the accessible in-camera scan. */
    public void startConfirmed() { state = State.SCANNING; }
    public void chooseQr() { state = State.SCANNING; }
    public void chooseCamera() { state = State.SCANNING; }
    public boolean chooseCameraIfEnabled(boolean enabled) {
        if (!enabled) return false;
        chooseCamera(); return true;
    }
    public void locationCancelled() { state = State.DESTINATION; }
    /** A planning error must always release the user back to an actionable destination state. */
    public void planningFailed() { state = State.DESTINATION; }
    public void locationConfirmed() { state = State.NAVIGATING; }
    public void timeout() { state = State.DESTINATION; }
}
