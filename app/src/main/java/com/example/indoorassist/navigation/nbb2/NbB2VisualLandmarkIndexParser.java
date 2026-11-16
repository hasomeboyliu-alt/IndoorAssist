package com.example.indoorassist.navigation.nbb2;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Parser for the separate landmark index; it never falls back to metadata.json positions. */
public final class NbB2VisualLandmarkIndexParser {
    public NbB2VisualLandmarkIndex parse(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray landmarks = root.getJSONArray("landmarks");
        List<NbB2VisualLandmarkIndex.Entry> entries = new ArrayList<>();
        for (int i = 0; i < landmarks.length(); i++) {
            JSONObject item = landmarks.getJSONObject(i);
            entries.add(new NbB2VisualLandmarkIndex.Entry(item.getString("landmark_id"),
                    item.getDouble("x"), item.getDouble("y"), item.getString("status"),
                    item.isNull("issue") ? null : item.getString("issue")));
        }
        if (root.getInt("count") != entries.size()) throw new IllegalArgumentException("視覺地標 index count 不一致。");
        return new NbB2VisualLandmarkIndex(entries);
    }
}
