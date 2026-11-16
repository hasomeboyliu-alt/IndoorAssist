package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stateless-from-UI route progress validator. It accepts only fresh, AVAILABLE, adjacent map
 * positions and emits each navigation event once. A caller may use it with real or debug input.
 */
public final class NbB2NavigationProgress {
    public static final long STALE_AFTER_MS = 5_000L;
    public static final double TURN_APPROACH_M = 1.2d;
    public static final double TURN_PASSED_M = .45d;
    public static final double ARRIVAL_RADIUS_M = .8d;
    public static final double MAX_POSITION_JUMP_M = 4d;

    private final NbB2Route route;
    private final List<String> instructions;
    private final double[] cumulativeM;
    private int lastSegment = -1;
    private double lastProgressM = -1d;
    private double lastX = Double.NaN, lastY = Double.NaN;
    private long lastUpdateMs = -1L;
    private boolean started, arrived, paused;
    private final boolean[] approachAnnounced, passedAnnounced;

    public NbB2NavigationProgress(NbB2Route route, List<String> instructions) {
        this.route = route;
        this.instructions = instructions == null ? Collections.emptyList() : instructions;
        cumulativeM = new double[route.points.size()];
        for (int i = 1; i < cumulativeM.length; i++) cumulativeM[i] = cumulativeM[i - 1] + distance(route.points.get(i - 1), route.points.get(i));
        approachAnnounced = new boolean[Math.max(0, route.points.size() - 2)];
        passedAnnounced = new boolean[Math.max(0, route.points.size() - 2)];
    }

    /** The future LocalizationProvider entry point. headingDeg is optional and not used for progress validity. */
    public List<Event> update(MapPosition position) {
        if (position == null || position.status != PositionStatus.AVAILABLE) return pause("位置狀態不可用");
        if (lastUpdateMs >= 0 && position.timestampMs <= lastUpdateMs) return pause("位置更新時間無效");
        if (lastUpdateMs >= 0 && position.timestampMs - lastUpdateMs > STALE_AFTER_MS && !paused) return pause("位置更新已過期");
        Projection projection = nearestProjection(position.x, position.y);
        if (projection == null) return pause("位置不在可用路段附近");
        if (lastSegment >= 0 && Math.abs(projection.segment - lastSegment) > 1) return pause("位置跳到不相鄰路段");
        if (Double.isFinite(lastX) && Math.hypot(position.x - lastX, position.y - lastY) > MAX_POSITION_JUMP_M) return pause("位置跳距過大");

        boolean wasPaused = paused;
        paused = false;
        lastSegment = projection.segment;
        lastProgressM = Math.max(lastProgressM, projection.progressM);
        lastX = position.x;
        lastY = position.y;
        lastUpdateMs = position.timestampMs;
        List<Event> events = new ArrayList<>();
        if (wasPaused) events.add(new Event(EventType.RESUMED, "位置更新恢復，繼續驗證路線進度。"));
        if (!started) {
            started = true;
            if (!instructions.isEmpty()) events.add(new Event(EventType.STARTED, instructions.get(0)));
        }
        for (int pointIndex = 1; pointIndex < route.points.size() - 1; pointIndex++) {
            int turnIndex = pointIndex - 1;
            double turnAt = cumulativeM[pointIndex];
            if (!approachAnnounced[turnIndex] && lastProgressM >= turnAt - TURN_APPROACH_M) {
                approachAnnounced[turnIndex] = true;
                events.add(new Event(EventType.APPROACH_TURN, instructionForTurn(pointIndex)));
            }
            if (!passedAnnounced[turnIndex] && lastProgressM >= turnAt + TURN_PASSED_M) {
                passedAnnounced[turnIndex] = true;
                events.add(new Event(EventType.PASSED_TURN, "已通過轉彎點，繼續前進。"));
            }
        }
        if (!arrived && (lastProgressM >= cumulativeM[cumulativeM.length - 1] - ARRIVAL_RADIUS_M
                || distance(position.x, position.y, route.points.get(route.points.size() - 1)) <= ARRIVAL_RADIUS_M)) {
            arrived = true;
            events.add(new Event(EventType.ARRIVED, instructions.isEmpty() ? "抵達目的地。" : instructions.get(instructions.size() - 1)));
        }
        return events;
    }

    /** Call periodically after at least one update; stale data pauses auto speech only once. */
    public List<Event> checkFreshness(long nowMs) {
        if (lastUpdateMs >= 0 && nowMs - lastUpdateMs > STALE_AFTER_MS) return pause("位置更新已停止");
        return Collections.emptyList();
    }

    private List<Event> pause(String reason) {
        if (paused) return Collections.emptyList();
        paused = true;
        return Collections.singletonList(new Event(EventType.PAUSED, reason + "，已暫停自動播報。"));
    }

    private String instructionForTurn(int pointIndex) {
        int index = Math.min(pointIndex, Math.max(0, instructions.size() - 2));
        return instructions.isEmpty() ? "接近轉彎點，請準備轉向。" : instructions.get(index);
    }

    private Projection nearestProjection(double x, double y) {
        if (route.points.size() < 2) return null;
        Projection best = null;
        for (int i = 0; i < route.points.size() - 1; i++) {
            NbB2GridMap.Point a = route.points.get(i), b = route.points.get(i + 1);
            double dx = b.x - a.x, dy = b.y - a.y, lengthSquared = dx * dx + dy * dy;
            if (lengthSquared == 0d) continue;
            double ratio = Math.max(0d, Math.min(1d, ((x - a.x) * dx + (y - a.y) * dy) / lengthSquared));
            double px = a.x + ratio * dx, py = a.y + ratio * dy;
            Projection candidate = new Projection(i, cumulativeM[i] + ratio * Math.sqrt(lengthSquared), Math.hypot(x - px, y - py));
            if (best == null || candidate.distanceM < best.distanceM) best = candidate;
        }
        return best;
    }

    private static double distance(NbB2GridMap.Point a, NbB2GridMap.Point b) { return Math.hypot(a.x - b.x, a.y - b.y); }
    private static double distance(double x, double y, NbB2GridMap.Point point) { return Math.hypot(x - point.x, y - point.y); }
    private static final class Projection { final int segment; final double progressM, distanceM; Projection(int segment, double progressM, double distanceM) { this.segment = segment; this.progressM = progressM; this.distanceM = distanceM; } }
    public enum PositionStatus { AVAILABLE, STALE, UNAVAILABLE }
    public enum EventType { STARTED, APPROACH_TURN, PASSED_TURN, ARRIVED, PAUSED, RESUMED }
    public static final class MapPosition { public final double x, y, headingDeg; public final long timestampMs; public final PositionStatus status;
        public MapPosition(double x, double y, long timestampMs, PositionStatus status, double headingDeg) { this.x = x; this.y = y; this.timestampMs = timestampMs; this.status = status; this.headingDeg = headingDeg; } }
    public static final class Event { public final EventType type; public final String text; Event(EventType type, String text) { this.type = type; this.text = text; } }
}
