package com.example.indoorassist.navigation.nbb2;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Parser for destinations-confirmed.json; no values are inferred or rounded. */
public final class NbB2DestinationParser {
    public NbB2DestinationData parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray input = root.getJSONArray("destinations");
        List<NbB2Destination> destinations = new ArrayList<>();
        for (int i = 0; i < input.length(); i++) {
            JSONObject item = input.getJSONObject(i);
            JSONObject point = item.getJSONObject("nav_point");
            destinations.add(new NbB2Destination(item.getString("id"), item.getString("name"),
                    item.getString("type"), item.optString("group", ""), point.getDouble("x"),
                    point.getDouble("y"), item.getBoolean("hazard")));
        }
        JSONArray inputExternal = root.getJSONArray("external");
        List<NbB2ExternalPlace> external = new ArrayList<>();
        for (int i = 0; i < inputExternal.length(); i++) {
            JSONObject item = inputExternal.getJSONObject(i);
            JSONArray rawPlaces = item.getJSONArray("places");
            List<String> places = new ArrayList<>();
            for (int j = 0; j < rawPlaces.length(); j++) places.add(rawPlaces.getString(j));
            external.add(new NbB2ExternalPlace(item.getString("id"), item.getString("building"),
                    item.getString("name"), item.getString("direction"), item.getString("via"), places));
        }
        return new NbB2DestinationData(root.getString("map"), destinations, external);
    }
}
