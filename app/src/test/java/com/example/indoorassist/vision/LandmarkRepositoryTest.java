package com.example.indoorassist.vision;

import org.junit.Test;
import org.json.JSONObject;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LandmarkRepositoryTest {
    @Test public void savesOfflineObjectAndFeatureData() throws Exception {
        LandmarkRepository repository = new LandmarkRepository(Files.createTempDirectory("landmarks").toFile());
        LandmarkObject object = new LandmarkObject("car", "遙控車", LandmarkObject.MOVABLE_OBJECT, 1, 1, new ArrayList<>(), null, null);
        LandmarkImageSample sample = new LandmarkImageSample("image", "images/image.jpg", "features/image.orb", 2, 10, 10, 0, 8, "PASS");
        repository.saveTeachingSample(object, sample, new byte[]{1}, new byte[]{2,3});
        assertEquals(1, repository.loadObjects().size());
        assertEquals(2, repository.readDescriptor(object, sample).length);
        assertTrue(repository.deleteObject("car")); assertTrue(repository.loadObjects().isEmpty());
    }
    @Test public void onlyMeasuredFixedLandmarkIsMapCandidate() {
        LandmarkObject.FixedLandmarkMetadata unverified = new LandmarkObject.FixedLandmarkMetadata("nb2f","NB2F","x",1,2,3,"UNVERIFIED","","NOT_CALIBRATED");
        LandmarkObject object = new LandmarkObject("x","柱子",LandmarkObject.FIXED_LANDMARK,1,1,new ArrayList<>(),unverified,null);
        assertFalse(object.isEligibleForMapCandidate());
    }

    @Test public void unmeasuredFixedLandmarkWritesNullCoordinatesAndStaysUnverified() throws Exception {
        LandmarkObject.FixedLandmarkMetadata metadata = new LandmarkObject.FixedLandmarkMetadata(
                "nb2f", "NB2F", "stairs", Double.NaN, Double.NaN, Double.NaN,
                "UNVERIFIED", "", "NOT_CALIBRATED");
        LandmarkObject object = new LandmarkObject("stairs", "樓梯入口", LandmarkObject.FIXED_LANDMARK,
                1, 1, new ArrayList<>(), metadata, null);
        JSONObject fixed = object.toJson().getJSONObject("fixed_landmark");
        assertTrue(fixed.isNull("map_x"));
        assertFalse(LandmarkObject.fromJson(object.toJson()).isEligibleForMapCandidate());
    }

    @Test public void diagnosticImageCanBeSavedWithoutEnteringRecognitionDatabase() throws Exception {
        LandmarkRepository repository = new LandmarkRepository(Files.createTempDirectory("landmark-diagnostic").toFile());
        LandmarkObject object = new LandmarkObject("dark-car", "暗處遙控車", LandmarkObject.MOVABLE_OBJECT,
                1, 1, new ArrayList<>(), null, null);
        LandmarkImageSample sample = new LandmarkImageSample("dark", "images/dark.jpg", "", 2,
                10, 10, 0, 3, CapturedCameraImage.QUALITY_TOO_DARK, "PAUSED", 10f, 2f,
                CapturedCameraImage.FAILURE_LOW_LIGHT, false, false);
        repository.saveTeachingSample(object, sample, new byte[]{1}, null);
        LandmarkImageSample loaded = repository.loadObjects().get(0).getSamples().get(0);
        assertFalse(loaded.isValidForRecognition());
        assertEquals(CapturedCameraImage.FAILURE_LOW_LIGHT, loaded.getFailureReason());
    }
}
