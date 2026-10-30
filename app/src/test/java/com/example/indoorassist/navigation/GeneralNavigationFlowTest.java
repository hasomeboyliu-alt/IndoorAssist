package com.example.indoorassist.navigation;

import com.example.indoorassist.location.QrLocation;
import com.example.indoorassist.location.QrLocationResolver;
import com.example.indoorassist.map.AStarPathFinder;
import com.example.indoorassist.map.MapData;
import com.example.indoorassist.map.MapManifest;
import com.example.indoorassist.map.MapParser;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.map.Route;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class GeneralNavigationFlowTest {
    @Test
    public void actualHomeTestAssetsProduceQrToRoutePreview() throws Exception {
        Path assetDirectory = Paths.get("src/main/assets/maps/home_test");
        MapParser parser = new MapParser();
        MapManifest manifest = parser.parseManifest(read(assetDirectory.resolve("manifest.json")));
        MapData map = parser.parseMap(read(assetDirectory.resolve(manifest.getMapFile())), manifest.getFloor());
        MapResourcePackage pack = new MapResourcePackage(manifest, map,
                parser.parseQrPoints(read(assetDirectory.resolve("qr_points.json"))));

        QrLocation location = new QrLocationResolver().resolve(pack, "QR001");
        assertNotNull(location);
        assertEquals("A", location.getNode().getId());
        assertEquals("入口", location.getNode().getName());
        assertEquals("C", new QrLocationResolver().resolve(pack, "QR002").getNode().getId());
        assertNull(new QrLocationResolver().resolve(pack, "UNKNOWN"));

        Route route = new AStarPathFinder().findRoute(map, location.getNode().getId(), "D");
        assertEquals(4, route.getNodes().size());
        assertEquals("B", route.getNodes().get(1).getId());
        assertEquals("C", route.getNodes().get(2).getId());
        assertEquals("D", route.getNodes().get(3).getId());
        assertEquals(8.0, route.getTotalDistance(), 0.001);
        List<NavigationInstruction> instructions = new NavigationEngine().createInstructions(route);
        assertEquals(5, instructions.size());
        assertEquals(NavigationInstruction.Type.TURN_RIGHT, instructions.get(2).getType());
        assertEquals(NavigationInstruction.Type.TURN_LEFT, instructions.get(3).getType());
        assertEquals("路線右轉：走道至客廳中央，約2.0公尺。", instructions.get(2).getMessage());
    }

    private String read(Path file) throws Exception {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
