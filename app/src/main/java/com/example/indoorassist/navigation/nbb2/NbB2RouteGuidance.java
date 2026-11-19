package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Presentation-only route guidance. It consumes A* output and never changes the graph or route. */
public final class NbB2RouteGuidance {
    public static final double REFERENCE_RADIUS_M = 3d;
    public static final double SHORT_SEGMENT_M = 1.5d;

    private NbB2RouteGuidance() { }

    public static Plan create(NbB2Route route, NbB2DestinationData destinations) {
        if (route == null || route.points.size() < 2) return new Plan(Collections.emptyList(), "");
        List<Segment> segments = compact(route.points);
        List<Step> steps = new ArrayList<>();
        String previousReference = null;
        for (int index = 0; index < segments.size(); index++) {
            Segment segment = segments.get(index);
            String action = index == 0 ? "直走" : turnAction(segments.get(index - 1).heading, segment.heading);
            boolean finalStep = index == segments.size() - 1;
            String reference = finalStep ? null : closestReference(segment.end, route.destination, destinations, previousReference);
            if (reference != null) previousReference = reference;
            String nextAction = finalStep ? "到達" : turnAction(segment.heading, segments.get(index + 1).heading);
            steps.add(new Step(segment.distanceM, action, nextAction, reference, finalStep, route.destination.name));
        }
        return new Plan(steps, summary(route.destination.name, route.lengthM, steps));
    }

    private static List<Segment> compact(List<NbB2GridMap.Point> points) {
        List<Segment> raw = new ArrayList<>();
        for (int i = 1; i < points.size(); i++) {
            NbB2GridMap.Point start = points.get(i - 1), end = points.get(i);
            double distance = Math.hypot(end.x - start.x, end.y - start.y);
            if (distance >= 1e-6d) raw.add(new Segment(start, end, distance,
                    Math.atan2(end.y - start.y, end.x - start.x)));
        }
        List<Segment> result = new ArrayList<>();
        for (int index = 0; index < raw.size(); index++) {
            Segment current = raw.get(index);
            if (current.distanceM < SHORT_SEGMENT_M && !result.isEmpty()) {
                Segment previous = result.remove(result.size() - 1);
                if (index + 1 < raw.size()) {
                    Segment next = raw.get(++index);
                    result.add(new Segment(previous.start, next.end,
                            previous.distanceM + current.distanceM + next.distanceM, previous.heading));
                } else {
                    result.add(new Segment(previous.start, current.end,
                            previous.distanceM + current.distanceM, previous.heading));
                }
            } else result.add(current);
        }
        return result;
    }

    private static String closestReference(NbB2GridMap.Point point, NbB2Destination destination,
                                           NbB2DestinationData data, String previousReference) {
        NbB2Destination closest = null;
        double closestDistance = REFERENCE_RADIUS_M;
        for (NbB2Destination candidate : data.destinations) {
            if (candidate.id.equals(destination.id) || candidate.name.equals(previousReference)) continue;
            double distance = Math.hypot(candidate.x - point.x, candidate.y - point.y);
            if (distance <= closestDistance) { closest = candidate; closestDistance = distance; }
        }
        return closest == null ? null : closest.name;
    }

    private static String summary(String destination, double routeLengthM, List<Step> steps) {
        if (steps.isEmpty()) return String.format(Locale.TAIWAN, "前往%s，全程約%.0f公尺。", destination, routeLengthM);
        StringBuilder value = new StringBuilder(String.format(Locale.TAIWAN,
                "前往%s，全程約%.0f公尺，共%d段：", destination, routeLengthM, steps.size()));
        int announced = Math.min(steps.size(), 3);
        for (int i = 0; i < announced; i++) {
            Step step = steps.get(i);
            if (i == 0) value.append(String.format(Locale.TAIWAN, "先%s%.0f公尺", step.action, step.distanceM));
            else value.append(String.format(Locale.TAIWAN, "，%s後直走%.0f公尺", step.action, step.distanceM));
        }
        if (steps.size() > 4) value.append("，之後會一段一段提醒你");
        else value.append("，到達").append(destination);
        return value.append('。').toString();
    }

    private static String turnAction(double before, double after) {
        double degrees = Math.toDegrees(after - before);
        while (degrees > 180d) degrees -= 360d;
        while (degrees < -180d) degrees += 360d;
        if (Math.abs(degrees) < 20d) return "直走";
        if (Math.abs(degrees) < 60d) return degrees > 0 ? "稍微向右" : "稍微向左";
        if (Math.abs(degrees) < 135d) return degrees > 0 ? "右轉" : "左轉";
        return "向後轉";
    }

    public static final class Plan {
        public final List<Step> steps;
        public final String summary;
        Plan(List<Step> steps, String summary) { this.steps = Collections.unmodifiableList(steps); this.summary = summary; }
    }

    public static final class Step {
        public final double distanceM;
        public final String action, nextAction, referenceName, destinationName;
        public final boolean finalStep;
        Step(double distanceM, String action, String nextAction, String referenceName, boolean finalStep, String destinationName) {
            this.distanceM = distanceM; this.action = action; this.nextAction = nextAction;
            this.referenceName = referenceName; this.finalStep = finalStep; this.destinationName = destinationName;
        }
        public String spoken(double remainingM) {
            long rounded = Math.max(0L, Math.round(remainingM));
            if (finalStep) return String.format(Locale.TAIWAN, "%s%d公尺，到達%s。", action, rounded, destinationName);
            if (referenceName != null) return String.format(Locale.TAIWAN, "%s%d公尺，到%s附近%s。到了請按下一步。",
                    action, rounded, referenceName, nextAction);
            return String.format(Locale.TAIWAN, "%s%d公尺後%s。到了請按下一步。", action, rounded, nextAction);
        }
        public String nextActionText() { return finalStep ? "到達目的地" : nextAction; }
    }

    private static final class Segment {
        final NbB2GridMap.Point start, end;
        final double distanceM, heading;
        Segment(NbB2GridMap.Point start, NbB2GridMap.Point end, double distanceM, double heading) {
            this.start = start; this.end = end; this.distanceM = distanceM; this.heading = heading;
        }
    }
}
