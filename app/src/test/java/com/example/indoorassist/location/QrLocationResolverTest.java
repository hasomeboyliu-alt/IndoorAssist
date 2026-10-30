package com.example.indoorassist.location;

import com.example.indoorassist.map.MapCoordinateSystem;
import com.example.indoorassist.map.MapData;
import com.example.indoorassist.map.MapManifest;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.map.MapSize;
import com.example.indoorassist.map.QrPoint;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class QrLocationResolverTest {
    @Test
    public void resolveReturnsMappedNodeForKnownQrCode() {
        QrLocation location = new QrLocationResolver().resolve(createResourcePackage(), " QR001 ");

        assertEquals("QR001", location.getQrId());
        assertEquals("A", location.getNode().getId());
        assertEquals("入口", location.getNode().getName());
    }

    @Test
    public void resolveReturnsNullForUnknownQrCode() {
        assertNull(new QrLocationResolver().resolve(createResourcePackage(), "UNKNOWN"));
    }

    @Test
    public void resolveReturnsNullWhenMappedNodeDoesNotExist() {
        MapResourcePackage existing = createResourcePackage();
        MapResourcePackage invalid = new MapResourcePackage(existing.getManifest(), existing.getMapData(),
                Collections.singletonList(new QrPoint("QR_MISSING", "MISSING")));
        assertNull(new QrLocationResolver().resolve(invalid, "QR_MISSING"));
    }

    private MapResourcePackage createResourcePackage() {
        MapData mapData = new MapData(
                "home_test",
                new MapSize(6.0, 8.0, "meter"),
                new MapCoordinateSystem("bottom_left"),
                Collections.singletonList(new MapNode("A", "入口", 1.0, 1.0, 1, "entrance")),
                Collections.emptyList()
        );
        return new MapResourcePackage(
                new MapManifest("home_test", "Home Test Map", 1, "1.0", "map.json", "map.png"),
                mapData,
                Arrays.asList(new QrPoint("QR001", "A"))
        );
    }
}
