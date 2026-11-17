package com.example.indoorassist.navigation.nbb2;

/** Confirmed NB B2 QR start; coordinates come only from qr-codes.json. */
public final class NbB2QrCode {
    public final String code;
    public final String destinationId;
    public final String name;
    public final double x;
    public final double y;
    public final double yawDeg;
    public final String payload;

    public NbB2QrCode(String code, String destinationId, String name, double x, double y,
                       double yawDeg, String payload) {
        this.code = code;
        this.destinationId = destinationId;
        this.name = name;
        this.x = x;
        this.y = y;
        this.yawDeg = yawDeg;
        this.payload = payload;
    }
}
