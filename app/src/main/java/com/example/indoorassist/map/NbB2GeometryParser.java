package com.example.indoorassist.map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Parses geometry only; it never creates graph nodes, edges, routes, or safety approvals. */
public final class NbB2GeometryParser {
    public NbB2GeometryData parse(String rawJson) throws JSONException {
        JSONObject root = new JSONObject(rawJson);
        JSONObject meta = root.getJSONObject("meta");
        return new NbB2GeometryData(
                new NbB2GeometryData.Metadata(
                        meta.getString("unit"),
                        meta.getString("origin"),
                        meta.getString("x"),
                        meta.getString("y"),
                        meta.getString("test_floor")
                ),
                parsePoints(root.getJSONArray("floor")),
                parseRectangles(root.getJSONArray("pillars")),
                parseRectangles(root.getJSONArray("zones")),
                parseSegments(root.getJSONArray("openings")),
                parseSegments(root.getJSONArray("barriers")),
                rawJson
        );
    }

    private List<NbB2GeometryData.Point> parsePoints(JSONArray source) throws JSONException {
        List<NbB2GeometryData.Point> results = new ArrayList<>();
        for (int index = 0; index < source.length(); index++) {
            JSONArray point = source.getJSONArray(index);
            results.add(new NbB2GeometryData.Point(point.getDouble(0), point.getDouble(1)));
        }
        return results;
    }

    private List<NbB2GeometryData.Rectangle> parseRectangles(JSONArray source) throws JSONException {
        List<NbB2GeometryData.Rectangle> results = new ArrayList<>();
        for (int index = 0; index < source.length(); index++) {
            JSONObject item = source.getJSONObject(index);
            results.add(new NbB2GeometryData.Rectangle(
                    item.optString("id", item.optString("name", "")),
                    item.optString("name", ""), item.optString("kind", "pillar"),
                    item.getDouble("x"), item.getDouble("y"), item.getDouble("w"),
                    item.getDouble("h"), item.optString("note", "")
            ));
        }
        return results;
    }

    private List<NbB2GeometryData.Segment> parseSegments(JSONArray source) throws JSONException {
        List<NbB2GeometryData.Segment> results = new ArrayList<>();
        for (int index = 0; index < source.length(); index++) {
            JSONObject item = source.getJSONObject(index);
            JSONArray a = item.getJSONArray("a");
            JSONArray b = item.getJSONArray("b");
            results.add(new NbB2GeometryData.Segment(
                    item.optString("name", ""), item.optString("kind", ""),
                    a.getDouble(0), a.getDouble(1), b.getDouble(0), b.getDouble(1),
                    item.optBoolean("approx", false), item.optString("note", "")
            ));
        }
        return results;
    }
}
