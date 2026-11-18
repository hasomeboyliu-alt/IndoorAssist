package com.example.indoorassist.speech;

/**
 * Small, Android-free gate between TTS and speech recognition.
 *
 * <p>It prevents a recognizer result produced while TTS is speaking, or immediately after the
 * recognizer begins, from changing a navigation state.  Keeping this policy outside the Activity
 * makes the timing rule directly JVM-testable.</p>
 */
public final class VoiceRecognitionGate {
    public static final long RESULT_GUARD_MS = 300L;

    private volatile boolean ttsSpeaking;
    private volatile long listeningStartedAtMs = -1L;

    public void onTtsStarted() {
        ttsSpeaking = true;
        listeningStartedAtMs = -1L;
    }

    public void onTtsFinished() { ttsSpeaking = false; }

    public boolean mayStartListening() { return !ttsSpeaking; }

    public void onListeningStarted(long nowMs) { listeningStartedAtMs = nowMs; }

    public boolean acceptsResult(long nowMs) {
        return !ttsSpeaking && listeningStartedAtMs >= 0L
                && nowMs - listeningStartedAtMs >= RESULT_GUARD_MS;
    }

    public long remainingGuardMs(long nowMs) {
        if (listeningStartedAtMs < 0L) return RESULT_GUARD_MS;
        return Math.max(0L, RESULT_GUARD_MS - (nowMs - listeningStartedAtMs));
    }
}
