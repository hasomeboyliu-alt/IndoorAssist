package com.example.indoorassist.navigation.nbb2;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NbB2QrScanPolicyTest {
    @Test public void acceptsOnlyTheNbB2QrPrefix() {
        assertTrue(NbB2QrScanPolicy.hasNbB2Prefix("IA1|NB-B2|Q01|4.64|0.50|0"));
        assertFalse(NbB2QrScanPolicy.hasNbB2Prefix("IA1|NB-2F|Q01"));
        assertFalse(NbB2QrScanPolicy.hasNbB2Prefix("https://example.com"));
    }

    @Test public void feedbackThresholdsAreTenAndThirtySeconds() {
        assertFalse(NbB2QrScanPolicy.shouldPromptProgress(9_999L));
        assertTrue(NbB2QrScanPolicy.shouldPromptProgress(10_000L));
        assertFalse(NbB2QrScanPolicy.shouldPromptProgress(30_000L));
        assertFalse(NbB2QrScanPolicy.shouldShowManualHelp(29_999L));
        assertTrue(NbB2QrScanPolicy.shouldShowManualHelp(30_000L));
    }
}
