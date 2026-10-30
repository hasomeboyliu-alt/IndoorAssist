package com.example.indoorassist.map;

public class MapManifest {
    private final String packageId;
    private final String name;
    private final int floor;
    private final String version;
    private final String mapFile;
    private final String mapImage;

    public MapManifest(String packageId, String name, int floor, String version, String mapFile, String mapImage) {
        this.packageId = packageId;
        this.name = name;
        this.floor = floor;
        this.version = version;
        this.mapFile = mapFile;
        this.mapImage = mapImage;
    }

    public String getPackageId() {
        return packageId;
    }

    public String getName() {
        return name;
    }

    public int getFloor() {
        return floor;
    }

    public String getVersion() {
        return version;
    }

    public String getMapFile() {
        return mapFile;
    }

    public String getMapImage() {
        return mapImage;
    }
}
