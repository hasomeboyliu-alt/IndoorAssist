package com.example.indoorassist.vision;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VisualMapRepositoryTest {
    @Test
    public void metadataKeepsMapAndArcoreCoordinatesSeparate() throws Exception {
        VisualMapSample sample = createSample(true, VisualMapSample.QUALITY_PASS);
        JSONObject json = sample.toJson();

        assertEquals(1.0, json.getDouble("map_x"), 0.001);
        assertEquals(2.0, json.getDouble("map_y"), 0.001);
        assertEquals(3.0, json.getJSONObject("arcore_position").getDouble("x"), 0.001);
        assertTrue(json.getBoolean("coordinate_verified"));
        assertTrue(json.getBoolean("valid_for_localization"));
    }

    @Test
    public void unverifiedOrPoorQualitySampleIsNotValidForLocalization() {
        assertFalse(createSample(false, VisualMapSample.QUALITY_PASS).isValidForLocalization());
        assertFalse(createSample(true, "TOO_DARK").isValidForLocalization());
    }

    @Test
    public void repositorySavesLoadsDeletesAndExportsSession() throws Exception {
        File root = Files.createTempDirectory("visual-map-test").toFile();
        VisualMapRepository repository = new VisualMapRepository(root);
        VisualMapSample sample = createSample(true, VisualMapSample.QUALITY_PASS);
        repository.saveSample(sample, new byte[]{1, 2, 3});

        List<VisualMapSample> loaded = repository.loadSamples(sample.getSessionId());
        assertEquals(1, loaded.size());
        assertTrue(repository.isLikelyDuplicate(sample, loaded));
        assertTrue(repository.exportSession(sample.getSessionId()).exists());
        assertTrue(repository.deleteSample(sample.getSessionId(), sample.getSampleId()));
        assertEquals(0, repository.loadSamples(sample.getSessionId()).size());
    }

    private VisualMapSample createSample(boolean verified, String quality) {
        return new VisualMapSample("sample-1", "images/sample-1.jpg", 1000L, "NB2F", "elevator_w",
                1.0, 2.0, 90.0, 3f, 4f, 5f, 0f, 0f, 0f, 1f, 45f,
                VisualMapSample.TRACKING, verified, "session-1", 640, 480, 100f, quality);
    }
}
