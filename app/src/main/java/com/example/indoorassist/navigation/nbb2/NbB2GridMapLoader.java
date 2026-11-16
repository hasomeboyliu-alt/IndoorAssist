package com.example.indoorassist.navigation.nbb2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.InputStream;

/**
 * Loader for the grid-navigation map. The older {@code assets/maps/nb_b2} package is
 * deliberately only a visual-map page; obstacle/routing decisions come exclusively
 * from this package's authoritative raster through the luminance-source interface.
 */
public final class NbB2GridMapLoader implements NbB2GridLuminanceSource {
    public static final String ASSET_PATH = "data/maps/nb-b2/nb2f-grid-draw.png";

    private final Context context;
    private volatile NbB2GridMap cachedGrid;

    public NbB2GridMapLoader(Context context) { this.context = context.getApplicationContext(); }

    /** Inflated obstacle geometry is immutable and computed once per loader instance. */
    public NbB2GridMap loadGrid() throws Exception {
        NbB2GridMap existing = cachedGrid;
        if (existing != null) return existing;
        synchronized (this) {
            if (cachedGrid == null) {
                NbB2PngLuminanceDecoder.Image image = load();
                cachedGrid = NbB2GridMap.fromLuminance(image.width, image.height, image.luminance);
            }
            return cachedGrid;
        }
    }

    @Override public NbB2PngLuminanceDecoder.Image load() throws Exception {
        try (InputStream input = context.getAssets().open(ASSET_PATH)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
            if (bitmap == null) throw new IllegalArgumentException("無法解碼 NB B2 格網圖片。");
            try {
                int width = bitmap.getWidth(), height = bitmap.getHeight();
                if (width != NbB2GridMap.SOURCE_WIDTH || height != NbB2GridMap.SOURCE_HEIGHT) {
                    throw new IllegalArgumentException("格網圖片尺寸必須是 3696×700，目前是 " + width + "×" + height);
                }
                int[] pixels = new int[width * height]; bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
                int[] brightness = new int[pixels.length];
                for (int i = 0; i < pixels.length; i++) brightness[i] = (android.graphics.Color.red(pixels[i]) + android.graphics.Color.green(pixels[i]) + android.graphics.Color.blue(pixels[i])) / 3;
                return new NbB2PngLuminanceDecoder.Image(width, height, brightness);
            } finally { bitmap.recycle(); }
        }
    }
}
