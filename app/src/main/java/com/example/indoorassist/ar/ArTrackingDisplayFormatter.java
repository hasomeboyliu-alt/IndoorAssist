package com.example.indoorassist.ar;

import java.util.Locale;

/** Formats ARCore local tracking data. Values here must never be treated as map coordinates. */
public final class ArTrackingDisplayFormatter {
    private ArTrackingDisplayFormatter() {
    }

    public static String formatPosition(float x, float y, float z) {
        return String.format(Locale.TAIWAN, "相對位置（公尺）\nX: %.3f\nY: %.3f\nZ: %.3f", x, y, z);
    }

    /**
     * Returns yaw in the ARCore session's local world, not a compass bearing.
     * zAxis is the camera pose's local +Z direction, while the camera looks along -Z.
     */
    public static float relativeHeadingDegrees(float zAxisX, float zAxisZ) {
        float heading = (float) Math.toDegrees(Math.atan2(-zAxisX, zAxisZ));
        return heading < 0f ? heading + 360f : heading;
    }

    public static String formatRelativeHeading(float headingDegrees) {
        return String.format(Locale.TAIWAN,
                "相對方向：%.1f°\nARCore 本機座標，非羅盤方位、非 NB 2F 座標。", headingDegrees);
    }
}
