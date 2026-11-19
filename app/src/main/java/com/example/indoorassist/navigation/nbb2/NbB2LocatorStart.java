package com.example.indoorassist.navigation.nbb2;

/** Shared, Android-free value returned by either QR or visual-landmark localisation. */
public final class NbB2LocatorStart {
    public enum Type { QR, LANDMARK }
    public final Type type;
    public final String id;
    public final double x, y, yawDeg;

    public NbB2LocatorStart(Type type, String id, double x, double y, double yawDeg) {
        this.type = type; this.id = id; this.x = x; this.y = y; this.yawDeg = yawDeg;
    }

    /** The phone rotation vector is preferred; a safe north-facing fallback is explicit and logged by caller. */
    public static double safeYaw(Double rotationYawDeg) {
        return rotationYawDeg != null && Double.isFinite(rotationYawDeg) ? rotationYawDeg : 0d;
    }
}
