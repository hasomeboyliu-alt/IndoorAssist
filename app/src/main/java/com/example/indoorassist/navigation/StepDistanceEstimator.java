package com.example.indoorassist.navigation;

/** Android-free per-segment pedometer estimate; it never advances a route on its own. */
public final class StepDistanceEstimator {
    public static final double DEFAULT_STRIDE_M = .65d;
    public static final double MIN_STRIDE_M = .40d;
    public static final double MAX_STRIDE_M = .90d;
    public static final double NEAR_DISTANCE_M = 2d;
    public static final long ZERO_REMINDER_INTERVAL_MS = 10_000L;
    public static final int MAX_ZERO_REMINDERS = 3;

    private final double strideM;
    private double segmentDistanceM;
    private int steps, zeroReminders;
    private boolean nearAnnounced;
    private long lastZeroReminderMs = Long.MIN_VALUE;

    public StepDistanceEstimator(double strideM) { this.strideM = clampStride(strideM); }
    public static double clampStride(double value) { return Math.max(MIN_STRIDE_M, Math.min(MAX_STRIDE_M, value)); }
    public void resetSegment(double distanceM) { segmentDistanceM = Math.max(0d, distanceM); steps = 0; zeroReminders = 0; nearAnnounced = false; lastZeroReminderMs = Long.MIN_VALUE; }
    public Update onStep(long nowMs) { steps++; return update(nowMs); }
    public Update onTime(long nowMs) { return update(nowMs); }
    public double remainingM() { return Math.max(0d, segmentDistanceM - steps * strideM); }
    public int remainingRoundedM() { return Math.max(0, (int) Math.round(remainingM())); }
    public int progressPercent() {
        if (segmentDistanceM <= 0d) return 100;
        return Math.min(100, Math.max(0, (int) Math.round((segmentDistanceM - remainingM()) * 100d / segmentDistanceM)));
    }

    /** Whether a further periodic "you should be there" reminder can still be spoken. */
    public boolean canRemindAtZero() { return zeroReminders < MAX_ZERO_REMINDERS; }

    private Update update(long nowMs) {
        boolean near = false, zero = false;
        double remaining = remainingM();
        if (remaining <= NEAR_DISTANCE_M && !nearAnnounced) { nearAnnounced = true; near = true; }
        if (remaining <= 0d && zeroReminders < MAX_ZERO_REMINDERS
                && (lastZeroReminderMs == Long.MIN_VALUE || nowMs - lastZeroReminderMs >= ZERO_REMINDER_INTERVAL_MS)) {
            zeroReminders++; lastZeroReminderMs = nowMs; zero = true;
        }
        return new Update(remaining, progressPercent(), near, zero);
    }

    public static final class Update {
        public final double remainingM;
        public final int progressPercent;
        public final boolean announceNear, announceZero;
        Update(double remainingM, int progressPercent, boolean announceNear, boolean announceZero) {
            this.remainingM = remainingM; this.progressPercent = progressPercent;
            this.announceNear = announceNear; this.announceZero = announceZero;
        }
    }
}
