package com.example.indoorassist.vision;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Collections;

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
        assertEquals("ARCORE_CPU_IMAGE_UNROTATED", json.getString("image_coordinate_system"));
        assertEquals(VisualMapSample.STATION_VERIFIED, json.getString("station_measurement_status"));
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

    @Test
    public void stationCoverageRequiresMeasuredSamplesAndEightDistinctRelativeDirections() {
        VisualMapRepository repository = new VisualMapRepository(new File("unused"));
        VisualMapRepository.StationCoverage coverage = repository.getStationCoverage("elevator_w",
                Collections.singletonList(createSample(true, VisualMapSample.QUALITY_PASS)));

        assertEquals(1, coverage.getUsableSampleCount());
        assertEquals(1, coverage.getCoveredDirectionCount());
        assertFalse(coverage.isComplete());
    }

    @Test
    public void explicitStationVerificationUpgradesOnlyAfterTheUserConfirmsMeasurement() throws Exception {
        File root = Files.createTempDirectory("visual-map-verify-test").toFile();
        VisualMapRepository repository = new VisualMapRepository(root);
        VisualMapSample unverified = createSample(false, VisualMapSample.QUALITY_PASS);
        repository.saveSample(unverified, new byte[]{4, 5, 6});

        assertFalse(repository.loadSamples(unverified.getSessionId()).get(0).isValidForLocalization());
        assertEquals(1, repository.verifyStationSamples(unverified.getSessionId(), "elevator_w",
                "elevator_w", 10.0, 20.0, 30.0));

        VisualMapSample verified = repository.loadSamples(unverified.getSessionId()).get(0);
        assertTrue(verified.isCoordinateVerified());
        assertTrue(verified.isValidForLocalization());
        assertEquals(10.0, verified.getMapX(), 0.001);
        assertEquals(20.0, verified.getMapY(), 0.001);
        assertEquals(30.0, verified.getMapHeading(), 0.001);
    }

    private VisualMapSample createSample(boolean verified, String quality) {
        return new VisualMapSample("sample-1", "images/sample-1.jpg", 1000L, "NB2F", "elevator_w",
                1.0, 2.0, 90.0, 3f, 4f, 5f, 0f, 0f, 0f, 1f, 45f,
                VisualMapSample.TRACKING, verified, "session-1", 640, 480, 100f, quality);
    }
}
