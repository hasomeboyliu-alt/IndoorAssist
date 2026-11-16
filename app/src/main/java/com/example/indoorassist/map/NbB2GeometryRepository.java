package com.example.indoorassist.map;

import android.content.Context;

import org.json.JSONException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Loads the standalone NB B2 geometry source without changing home_test MapRepository behavior. */
public final class NbB2GeometryRepository {
    public static final String MAP_ID = "nb_b2";
    private static final String GEOMETRY_ASSET = "maps/nb_b2/source-floorplan.json";

    private final NbB2GeometryParser parser;

    public NbB2GeometryRepository() {
        this(new NbB2GeometryParser());
    }

    public NbB2GeometryRepository(NbB2GeometryParser parser) {
        this.parser = parser;
    }

    public NbB2GeometryData loadFromAssets(Context context) throws IOException, JSONException {
        try (InputStream input = context.getAssets().open(GEOMETRY_ASSET);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(input, StandardCharsets.UTF_8))) {
            StringBuilder contents = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                contents.append(line).append('\n');
            }
            return parser.parse(contents.toString());
        }
    }
}
