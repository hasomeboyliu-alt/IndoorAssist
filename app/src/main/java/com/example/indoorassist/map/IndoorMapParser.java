package com.example.indoorassist.map;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class IndoorMapParser {
    public IndoorMap parseAsset(Context context, String assetName) throws IOException, JSONException {
        try (InputStream inputStream = context.getAssets().open(assetName)) {
            return parse(readAll(inputStream));
        }
    }

    public IndoorMap parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray floorArray = root.getJSONArray("floors");
        List<Floor> floors = new ArrayList<>();

        for (int i = 0; i < floorArray.length(); i++) {
            JSONObject floorObject = floorArray.getJSONObject(i);
            // Use index + 1 as the floor level
            floors.add(parseFloor(floorObject, i + 1));
        }

        return new IndoorMap(root.getString("building"), floors);
    }

    private Floor parseFloor(JSONObject floorObject, int floorLevel) throws JSONException {
        JSONArray nodeArray = floorObject.getJSONArray("nodes");
        JSONArray edgeArray = floorObject.getJSONArray("edges");
        List<MapNode> nodes = new ArrayList<>();
        List<MapEdge> edges = new ArrayList<>();

        for (int i = 0; i < nodeArray.length(); i++) {
            JSONObject nodeObject = nodeArray.getJSONObject(i);
            nodes.add(new MapNode(
                    nodeObject.getString("id"),
                    nodeObject.getString("name"),
                    nodeObject.getDouble("x"),
                    nodeObject.getDouble("y"),
                    floorLevel,
                    nodeObject.getString("type")
            ));
        }

        for (int i = 0; i < edgeArray.length(); i++) {
            JSONObject edgeObject = edgeArray.getJSONObject(i);
            edges.add(new MapEdge(
                    edgeObject.getString("from"),
                    edgeObject.getString("to"),
                    edgeObject.getDouble("distance"),
                    edgeObject.optString("type", "hallway"),
                    edgeObject.optBoolean("accessible", true)
            ));
        }

        return new Floor(
                floorObject.getString("id"),
                floorObject.getString("name"),
                nodes,
                edges
        );
    }

    private String readAll(InputStream inputStream) throws IOException {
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
