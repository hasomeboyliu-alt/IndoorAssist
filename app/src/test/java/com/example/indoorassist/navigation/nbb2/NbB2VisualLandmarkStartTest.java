package com.example.indoorassist.navigation.nbb2;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class NbB2VisualLandmarkStartTest {
    private static final File ROOT = new File("src/main/assets");
    private static NbB2VisualLandmarkIndex index;
    private static NbB2VisualLandmarkStartProvider starts;
    private static NbB2RoutePlanner planner;

    @BeforeClass public static void loadMapData() throws Exception {
        File mapRoot = new File(ROOT, "data/maps/nb-b2");
        index = new NbB2VisualLandmarkIndexParser().parse(read(new File(mapRoot, "visual-landmarks-index.json")));
        starts = new NbB2VisualLandmarkStartProvider(index);
        NbB2DestinationData destinations = new NbB2DestinationParser().parse(read(new File(mapRoot, "destinations-confirmed.json")));
        NbB2PngLuminanceDecoder.Image image = NbB2PngLuminanceDecoder.decode(Files.readAllBytes(new File(mapRoot, "nb2f-grid-draw.png").toPath()));
        planner = new NbB2RoutePlanner(new NbB2GridAStar(NbB2GridMap.fromLuminance(image.width, image.height, image.luminance), destinations));
    }

    @Test public void metadataReferencesEveryExistingPhotoAndDeclaresTwentyFourEach() throws Exception {
        File landmarksRoot = new File(ROOT, "visual_landmarks");
        File[] folders = landmarksRoot.listFiles(File::isDirectory);
        assertNotNull(folders);
        assertEquals(24, folders.length);
        for (File folder : folders) {
            JSONObject metadata = new JSONObject(read(new File(folder, "metadata.json")));
            JSONArray photos = metadata.getJSONArray("photos");
            assertEquals(folder.getName(), 24, metadata.getInt("photo_count"));
            assertEquals(folder.getName(), 24, photos.length());
            Set<String> unique = new HashSet<>();
            for (int i = 0; i < photos.length(); i++) {
                String file = photos.getJSONObject(i).getString("file");
                assertTrue(folder.getName() + "/" + file, unique.add(file));
                assertTrue(folder.getName() + "/" + file, new File(folder, "images/" + file).isFile());
            }
        }
    }

    @Test public void legacyIndexHasExactlyTwoBlockedStartsAndClassifierPointsArePresent() {
        assertEquals(34, index.entries.size());
        Set<String> needsFix = new HashSet<>();
        Set<String> classifierPoints = new HashSet<>();
        for (NbB2VisualLandmarkIndex.Entry entry : index.entries) {
            if (entry.landmarkId.compareTo("P031") >= 0) classifierPoints.add(entry.landmarkId);
            else if (!entry.isNavigationStartAllowed()) needsFix.add(entry.landmarkId);
        }
        assertEquals(new HashSet<>(java.util.Arrays.asList("P002", "P020")), needsFix);
        assertEquals(new HashSet<>(java.util.Arrays.asList("P031", "P032", "P033", "P034", "P035", "P036", "P037", "P038", "P039", "P040")), classifierPoints);
        assertFalse(starts.resolve("P002", 0d).available);
        assertFalse(starts.resolve("P020", 0d).available);
    }

    @Test public void everyLegacyAllowedLandmarkCanRouteToNearestElevator() throws Exception {
        int allowed = 0;
        for (NbB2VisualLandmarkIndex.Entry entry : index.entries) {
            if (entry.landmarkId.compareTo("P031") >= 0) continue; // v2 classifier points are not navigation-enabled yet.
            NbB2VisualLandmarkStartProvider.Start start = starts.resolve(entry.landmarkId, 0d);
            if (!start.available) continue;
            allowed++;
            NbB2Route route = planner.nearestInGroupFromVisualLandmark(start, "電梯").get(15, TimeUnit.SECONDS);
            assertNotNull(entry.landmarkId, route);
        }
        assertEquals(22, allowed);
    }

    @Test public void p017SouthFacingConferenceRouteStartsWithTurnPrompt() {
        NbB2VisualLandmarkStartProvider.Start start = starts.resolve("P017", 180d);
        assertTrue(start.available);
        try {
            NbB2Route route = planner.route("國際會議廳入口（樓梯）", start.x, start.y).get(15, TimeUnit.SECONDS);
            assertNotNull(route);
            List<String> instructions = NbB2LandmarkGuidance.withInitialHeading(route, start.yawDeg);
            assertFalse(instructions.isEmpty());
            assertTrue("first=" + instructions.get(0), instructions.get(0).contains("向"));
            System.out.println("P017 yaw=180 -> 國際會議廳入口（樓梯） | length=" + String.format(java.util.Locale.US, "%.2f", route.lengthM)
                    + "m | steps=" + String.join(" / ", instructions));
        } catch (Exception error) {
            throw new AssertionError(error);
        }
    }

    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }
}
