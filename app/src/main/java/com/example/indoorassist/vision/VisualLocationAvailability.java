package com.example.indoorassist.vision;

/** One preference gate shared by the method chooser and the voice-first flow. */
public final class VisualLocationAvailability {
    private VisualLocationAvailability() { }
    public static boolean isEnabled(boolean preferenceEnabled) {
        return LandmarkClassificationPolicy.VISUAL_LANDMARK_ENABLED_IN_NAV && preferenceEnabled;
    }
}
