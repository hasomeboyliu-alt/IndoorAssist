package com.example.indoorassist.navigation;

/** JVM-testable presentation flow; route and recognition engines remain outside this class. */
public final class NavigationFlowStateMachine {
    public enum State { DESTINATION, CONFIRM_DESTINATION, LOCATION_METHOD, LOCATING_QR, LOCATING_CAMERA, NAVIGATING }
    private State state = State.DESTINATION;
    public State state() { return state; }
    public void destinationResolved() { state = State.CONFIRM_DESTINATION; }
    public void destinationChanged() { state = State.CONFIRM_DESTINATION; }
    public void destinationTapped() { state = State.LOCATION_METHOD; }
    public void startConfirmed() { state = State.LOCATING_CAMERA; }
    public void chooseQr() { state = State.LOCATING_QR; }
    public void chooseCamera() { state = State.LOCATING_CAMERA; }
    public void locationConfirmed() { state = State.NAVIGATING; }
    public void timeout() { state = State.DESTINATION; }
}
