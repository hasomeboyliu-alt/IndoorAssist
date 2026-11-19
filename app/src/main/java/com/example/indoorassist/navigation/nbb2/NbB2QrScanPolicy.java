package com.example.indoorassist.navigation.nbb2;

/** Android-free acceptance and feedback timing for the in-camera NB B2 QR locator. */
public final class NbB2QrScanPolicy {
    public static final String NB_B2_PREFIX = "IA1|NB-B2|";
    public static final long PROGRESS_INTERVAL_MS = 10_000L;
    public static final long ASSISTANCE_AFTER_MS = 30_000L;
    private NbB2QrScanPolicy() { }
    public static boolean hasNbB2Prefix(String value) { return value != null && value.trim().startsWith(NB_B2_PREFIX); }
    public static boolean shouldPromptProgress(long elapsedMs) { return elapsedMs >= PROGRESS_INTERVAL_MS && elapsedMs < ASSISTANCE_AFTER_MS; }
    public static boolean shouldShowManualHelp(long elapsedMs) { return elapsedMs >= ASSISTANCE_AFTER_MS; }
}
