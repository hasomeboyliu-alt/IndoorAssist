package com.example.indoorassist.navigation.nbb2;

/** Image decoding boundary. Grid/A* code receives only luminance values, never Android Bitmap APIs. */
public interface NbB2GridLuminanceSource {
    NbB2PngLuminanceDecoder.Image load() throws Exception;
}
