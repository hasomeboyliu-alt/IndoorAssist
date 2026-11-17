package com.example.indoorassist.navigation.nbb2;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Android asset repository; QR starts intentionally share the NB B2 navigation data package. */
public final class NbB2QrCodeRepository {
    public static final String ASSET_PATH = "data/maps/nb-b2/qr-codes.json";

    public NbB2QrCodeData load(Context context) throws Exception {
        try (InputStream input = context.getAssets().open(ASSET_PATH); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new NbB2QrCodeParser().parse(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
    }
}
