package com.example.indoorassist.map;

import java.util.Collections;
import java.util.List;

public class MapResourcePackage {
    private final MapManifest manifest;
    private final MapData mapData;
    private final List<QrPoint> qrPoints;

    public MapResourcePackage(MapManifest manifest, MapData mapData, List<QrPoint> qrPoints) {
        this.manifest = manifest;
        this.mapData = mapData;
        this.qrPoints = Collections.unmodifiableList(qrPoints);
    }

    public MapManifest getManifest() {
        return manifest;
    }

    public MapData getMapData() {
        return mapData;
    }

    public List<QrPoint> getQrPoints() {
        return qrPoints;
    }
}
