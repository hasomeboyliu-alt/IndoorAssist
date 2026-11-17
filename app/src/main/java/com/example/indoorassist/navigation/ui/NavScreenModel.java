package com.example.indoorassist.navigation.ui;

/**
 * Immutable, Android-free data for the navigation screen. Text is supplied by the Activity from
 * string resources so this class stays JVM-testable and never invents navigation data.
 */
public final class NavScreenModel {
    public enum Icon { LOCATE, STRAIGHT, TURN_LEFT, TURN_RIGHT, WARNING, ARRIVED }
    public enum Action { START_NAVIGATION, REPEAT, RELOCATE, END_NAVIGATION, CALL_ASSISTANCE, NEW_DESTINATION, RETURN_HOME }
    public enum Haptic { SHORT_1, SHORT_2, LONG_1, SHORT_3 }

    public final NavUiState state;
    public final Icon icon;
    public final Action primaryAction;
    public final Action secondaryAction;
    public final Haptic haptic;
    public final String title;
    public final String trackingBadge;
    public final String instructionMain;
    public final String instructionSub;
    public final String distanceHint;
    public final String segment;
    public final String remaining;
    public final Integer progressPercent;
    public final String ttsText;

    private NavScreenModel(Builder builder) {
        state = builder.state;
        icon = builder.icon;
        primaryAction = builder.primaryAction;
        secondaryAction = builder.secondaryAction;
        haptic = builder.haptic;
        title = builder.title;
        trackingBadge = builder.trackingBadge;
        instructionMain = builder.instructionMain;
        instructionSub = builder.instructionSub;
        distanceHint = builder.distanceHint;
        segment = builder.segment;
        remaining = builder.remaining;
        progressPercent = builder.progressPercent;
        ttsText = builder.ttsText;
    }

    public boolean showsProgress() {
        return segment != null || remaining != null || progressPercent != null;
    }

    public boolean hasDistanceHint() { return distanceHint != null && !distanceHint.isEmpty(); }

    public static Builder forState(NavUiState state) {
        Builder builder = new Builder(state);
        switch (state) {
            case LOCATED:
                return builder.icon(Icon.LOCATE).actions(Action.START_NAVIGATION, Action.RELOCATE).haptic(Haptic.SHORT_1);
            case NAVIGATING:
                return builder.icon(Icon.STRAIGHT).actions(Action.REPEAT, Action.END_NAVIGATION).haptic(Haptic.SHORT_1);
            case TURN_AHEAD:
                return builder.icon(Icon.TURN_RIGHT).actions(Action.REPEAT, Action.END_NAVIGATION).haptic(Haptic.SHORT_2);
            case TRACKING_LOST:
                return builder.icon(Icon.WARNING).actions(Action.RELOCATE, Action.CALL_ASSISTANCE).haptic(Haptic.LONG_1);
            case ARRIVED:
            default:
                return builder.icon(Icon.ARRIVED).actions(Action.NEW_DESTINATION, Action.RETURN_HOME).haptic(Haptic.SHORT_3);
        }
    }

    public static final class Builder {
        private final NavUiState state;
        private Icon icon;
        private Action primaryAction;
        private Action secondaryAction;
        private Haptic haptic;
        private String title;
        private String trackingBadge;
        private String instructionMain;
        private String instructionSub;
        private String distanceHint;
        private String segment;
        private String remaining;
        private Integer progressPercent;
        private String ttsText;

        private Builder(NavUiState state) { this.state = state; }
        public Builder icon(Icon value) { icon = value; return this; }
        public Builder actions(Action primary, Action secondary) { primaryAction = primary; secondaryAction = secondary; return this; }
        public Builder haptic(Haptic value) { haptic = value; return this; }
        public Builder title(String value) { title = value; return this; }
        public Builder trackingBadge(String value) { trackingBadge = value; return this; }
        public Builder instruction(String main, String sub) { instructionMain = main; instructionSub = sub; return this; }
        public Builder distanceHint(String value) { distanceHint = value; return this; }
        public Builder progress(String segmentValue, String remainingValue, Integer percent) {
            segment = segmentValue; remaining = remainingValue; progressPercent = percent; return this;
        }
        public Builder ttsText(String value) { ttsText = value; return this; }
        public NavScreenModel build() { return new NavScreenModel(this); }
    }
}
