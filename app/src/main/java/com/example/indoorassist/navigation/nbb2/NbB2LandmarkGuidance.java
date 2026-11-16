package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Prepends the manual first-turn cue derived from the matched reference photo's yaw. */
public final class NbB2LandmarkGuidance {
    private NbB2LandmarkGuidance() { }

    public static List<String> withInitialHeading(NbB2Route route, double photoYawDeg) {
        if (route == null || route.instructions.isEmpty() || route.points.size() < 2 || !Double.isFinite(photoYawDeg)) {
            return route == null ? Collections.emptyList() : route.instructions;
        }
        NbB2GridMap.Point a = route.points.get(0), b = route.points.get(1);
        double routeHeading = Math.toDegrees(Math.atan2(b.y - a.y, b.x - a.x));
        double mapHeading = photoYawDeg - 90d; // yaw 0=north(-y); map angle 0=east(+x).
        double turn = normalize(routeHeading - mapHeading);
        if (Math.abs(turn) < 20d) return route.instructions;
        String first = route.instructions.get(0);
        String forward = first.startsWith("出發，") ? first.substring("出發，".length()) : first;
        String prefix = Math.abs(turn) < 60d ? (turn > 0d ? "稍微向右" : "稍微向左")
                : Math.abs(turn) < 135d ? (turn > 0d ? "向右轉" : "向左轉") : "向後轉";
        List<String> result = new ArrayList<>(route.instructions);
        result.set(0, String.format(Locale.TAIWAN, "%s，%s", prefix, forward));
        return Collections.unmodifiableList(result);
    }

    private static double normalize(double degrees) {
        while (degrees > 180d) degrees -= 360d;
        while (degrees < -180d) degrees += 360d;
        return degrees;
    }
}
