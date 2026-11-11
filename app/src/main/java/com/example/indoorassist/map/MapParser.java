package com.example.indoorassist.map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MapParser {
    public MapManifest parseManifest(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        return new MapManifest(
                root.getString("packageId"),
                root.getString("name"),
                root.getInt("floor"),
                root.getString("version"),
                root.getString("mapFile"),
                root.getString("mapImage")
        );
    }

    public MapData parseMap(String json, int floor) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONObject mapSizeObject = root.getJSONObject("mapSize");
        JSONObject coordinateSystemObject = root.getJSONObject("coordinateSystem");

        return new MapData(
                root.getString("mapId"),
                new MapSize(
                        mapSizeObject.getDouble("width"),
                        mapSizeObject.getDouble("height"),
                        mapSizeObject.getString("unit")
                ),
                new MapCoordinateSystem(coordinateSystemObject.getString("origin")),
                parseNodes(root.getJSONArray("nodes"), floor),
                parseEdges(root.getJSONArray("edges"))
        );
    }

    public List<QrPoint> parseQrPoints(String json) throws JSONException {
        JSONArray qrPointArray = new JSONObject(json).getJSONArray("qrPoints");
        List<QrPoint> qrPoints = new ArrayList<>();
        for (int i = 0; i < qrPointArray.length(); i++) {
            JSONObject qrPointObject = qrPointArray.getJSONObject(i);
            qrPoints.add(new QrPoint(
                    qrPointObject.getString("qrId"),
                    qrPointObject.getString("nodeId")
            ));
        }
        return qrPoints;
    }

    private List<MapNode> parseNodes(JSONArray nodeArray, int floor) throws JSONException {
        List<MapNode> nodes = new ArrayList<>();
        for (int i = 0; i < nodeArray.length(); i++) {
            JSONObject nodeObject = nodeArray.getJSONObject(i);
            nodes.add(new MapNode(
                    nodeObject.getString("id"),
                    nodeObject.getString("name"),
                    nodeObject.getDouble("x"),
                    nodeObject.getDouble("y"),
                    floor,
                    nodeObject.getString("type")
            ));
        }
        return nodes;
    }

    private List<MapEdge> parseEdges(JSONArray edgeArray) throws JSONException {
        List<MapEdge> edges = new ArrayList<>();
        for (int i = 0; i < edgeArray.length(); i++) {
            JSONObject edgeObject = edgeArray.getJSONObject(i);
            edges.add(new MapEdge(
                    edgeObject.getString("from"),
                    edgeObject.getString("to"),
                    edgeObject.getDouble("distance"),
                    edgeObject.optString("type", "path"),
                    edgeObject.optBoolean("accessible", true),
                    edgeObject.getBoolean("bidirectional")
            ));
        }
        return edges;
    }
}
