package com.example.indoorassist.speech;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VoiceRecognitionGateTest {
    @Test public void startNavigationHeardDuringTtsIsRejected() {
        VoiceRecognitionGate gate = new VoiceRecognitionGate();
        gate.onTtsStarted();
        gate.onListeningStarted(1_000L);
        assertFalse("TTS 播放中不可接受開始導航", gate.acceptsResult(2_000L));
    }

    @Test public void resultIsRejectedForFirstThreeHundredMillisecondsAfterListeningStarts() {
        VoiceRecognitionGate gate = new VoiceRecognitionGate();
        gate.onTtsFinished();
        gate.onListeningStarted(1_000L);
        assertFalse(gate.acceptsResult(1_299L));
        assertTrue(gate.acceptsResult(1_300L));
    }
}
