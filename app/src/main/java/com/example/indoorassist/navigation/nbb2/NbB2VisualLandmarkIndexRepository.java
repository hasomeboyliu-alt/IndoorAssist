package com.example.indoorassist.navigation.nbb2;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Android asset repository for the NB B2 visual-landmark navigation-start index. */
public final class NbB2VisualLandmarkIndexRepository {
    public static final String ASSET_PATH = "data/maps/nb-b2/visual-landmarks-index.json";

    public NbB2VisualLandmarkIndex load(Context context) throws Exception {
        try (InputStream input = context.getAssets().open(ASSET_PATH); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new NbB2VisualLandmarkIndexParser().parse(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
    }
}
