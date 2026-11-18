package com.example.indoorassist.vision;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class LandmarkClassifierPreprocessorTest {
    @Test public void writesRgbInNhwcOrder() {
        int[] pixels = new int[]{0xffff0000};
        float[] values = LandmarkClassifierPreprocessor.prepare(pixels, 1, 1, false);
        assertEquals(1f, values[0], 0f);
        assertEquals(0f, values[1], 0f);
        assertEquals(0f, values[2], 0f);
    }

    @Test public void writesRgbInNchwOrder() {
        int[] pixels = new int[]{0xff00ff00};
        float[] values = LandmarkClassifierPreprocessor.prepare(pixels, 1, 1, true);
        int plane = LandmarkClassifierPreprocessor.SIZE * LandmarkClassifierPreprocessor.SIZE;
        assertEquals(0f, values[0], 0f);
        assertEquals(1f, values[plane], 0f);
        assertEquals(0f, values[plane * 2], 0f);
    }
}
