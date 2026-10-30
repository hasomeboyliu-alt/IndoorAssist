package com.example.indoorassist.ar;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ArTrackingDisplayFormatterTest {
    @Test
    public void localForwardDirectionProducesNormalizedRelativeHeading() {
        assertEquals(0f, ArTrackingDisplayFormatter.relativeHeadingDegrees(0f, 1f), 0.001f);
        assertEquals(270f, ArTrackingDisplayFormatter.relativeHeadingDegrees(1f, 0f), 0.001f);
        assertEquals(180f, ArTrackingDisplayFormatter.relativeHeadingDegrees(0f, -1f), 0.001f);
    }

    @Test
    public void positionLabelsValuesAsRelativeMeters() {
        String formatted = ArTrackingDisplayFormatter.formatPosition(1.25f, -0.5f, 2.0f);
        assertTrue(formatted.contains("相對位置"));
        assertTrue(formatted.contains("1.250"));
    }
}
