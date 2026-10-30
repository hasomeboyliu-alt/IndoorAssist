package com.example.indoorassist.map;

import android.content.Context;
import android.util.Log;

import org.json.JSONException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class MapRepository {
    private static final String TAG = "MapRepository";
    private static final String MAPS_ROOT = "maps";

    private final MapParser parser;

    public MapRepository() {
        this(new MapParser());
    }

    public MapRepository(MapParser parser) {
        this.parser = parser;
    }

    public MapResourcePackage loadFromAssets(Context context, String packageId) throws IOException, JSONException {
        String packageRoot = MAPS_ROOT + "/" + packageId;
        MapManifest manifest = parser.parseManifest(readAsset(context, packageRoot + "/manifest.json"));
        MapData mapData = parser.parseMap(
                readAsset(context, packageRoot + "/" + manifest.getMapFile()),
                manifest.getFloor()
        );
        return new MapResourcePackage(
                manifest,
                mapData,
                parser.parseQrPoints(readAsset(context, packageRoot + "/qr_points.json"))
        );
    }

    public void logSummary(MapData mapData) {
        MapSize mapSize = mapData.getMapSize();
        Log.d(TAG, "Map ID: " + mapData.getMapId());
        Log.d(TAG, "Map Size: " + formatNumber(mapSize.getWidth()) + "m x "
                + formatNumber(mapSize.getHeight()) + "m");
        Log.d(TAG, "Nodes: " + mapData.getNodes().size());
        Log.d(TAG, "Edges: " + mapData.getEdges().size());
    }

    private String readAsset(Context context, String assetPath) throws IOException {
        try (InputStream inputStream = context.getAssets().open(assetPath)) {
            StringBuilder builder = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    builder.append(line);
                }
            }
            return builder.toString();
        }
    }

    private String formatNumber(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((int) value);
        }
        return String.valueOf(value);
    }
}
