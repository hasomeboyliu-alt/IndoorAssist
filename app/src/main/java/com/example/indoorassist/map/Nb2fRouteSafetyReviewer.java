package com.example.indoorassist.map;

import java.util.Arrays;
import java.util.List;

/**
 * Geometry checks against the obstacles measured in NB 2F source-floorplan.json.
 * This is deliberately advisory: the source has no surveyed walkable-area or clearance data.
 */
public class Nb2fRouteSafetyReviewer {
    public static final double PRELIMINARY_CLEARANCE_METERS = 1.0;

    private final List<Obstacle> obstacles = Arrays.asList(
            obstacle("P1", 3.4, 3.0, 0.9, 0.7),
            obstacle("P2", 14.05, 3.0, 0.7, 0.7),
            obstacle("P3", 24.5, 3.0, 0.7, 0.7),
            obstacle("P4", 34.65, 3.0, 0.7, 0.7),
            obstacle("P5", 45.2, 3.0, 0.7, 0.7),
            obstacle("P6", 55.7, 3.0, 0.7, 0.7),
            obstacle("P7", 66.2, 3.0, 0.9, 0.7),
            obstacle("P8", 76.9, 3.0, 1.09, 0.7),
            obstacle("P9", 83.69, 3.0, 1.09, 0.7),
            obstacle("Q3", 24.4, 9.05, 0.9, 0.7),
            obstacle("Q4", 34.55, 9.05, 0.9, 0.7),
            obstacle("Q5", 45.1, 9.05, 0.9, 0.7),
            // The SVG/source JSON explicitly identify openings. Keep closed wall spans only;
            // an opening is not automatically a safety-approved navigation connection.
            obstacle("北側主牆", 0.0, 0.0, 0.5, 0.0),
            obstacle("北側主牆", 2.8, 0.0, 63.85, 0.0),
            obstacle("北側主牆", 68.15, 0.0, 14.99, 0.0),
            obstacle("北側主牆", 84.22, 0.0, 4.08, 0.0),
            obstacle("北側主牆", 90.0, 0.0, 0.5, 0.0),
            // source-floorplan.json block_w/block_e. Do not block the recorded
            // walkable_part of stair_w/stair_e merely because it shares a stair zone.
            obstacle("block_w 不可通行樓梯", 16.83, 4.5, 8.83, 2.5),
            obstacle("block_e 不可通行樓梯", 71.2, 4.3, 8.26, 2.5),
            obstacle("東側牆面", 91.1, 2.0, 0.0, 1.1)
    );

    public RouteSafetyReview review(Route route) {
        if (route == null || route.getNodes().size() < 2) {
            return new RouteSafetyReview(Double.POSITIVE_INFINITY, "無路段");
        }
        double minimum = Double.POSITIVE_INFINITY;
        String nearest = "";
        List<MapNode> nodes = route.getNodes();
        for (int index = 0; index < nodes.size() - 1; index++) {
            MapNode from = nodes.get(index);
            MapNode to = nodes.get(index + 1);
            for (Obstacle obstacle : obstacles) {
                double distance = distanceSegmentToRectangle(from.getX(), from.getY(), to.getX(), to.getY(), obstacle);
                if (distance < minimum) {
                    minimum = distance;
                    nearest = obstacle.name;
                }
            }
        }
        return new RouteSafetyReview(minimum, nearest);
    }

    public RouteSafetyReview reviewDirectCandidate(MapNode start, MapNode destination) {
        if (start == null || destination == null) {
            return new RouteSafetyReview(Double.NaN, "無起終點");
        }
        return review(new Route(Arrays.asList(start, destination),
                Math.hypot(destination.getX() - start.getX(), destination.getY() - start.getY())));
    }

    private static Obstacle obstacle(String name, double x, double y, double width, double height) {
        return new Obstacle(name, x, y, x + width, y + height);
    }

    private static double distanceSegmentToRectangle(
            double x1, double y1, double x2, double y2, Obstacle rectangle
    ) {
        if (segmentIntersectsRectangle(x1, y1, x2, y2, rectangle)) {
            return 0.0;
        }
        double result = Math.min(distancePointToRectangle(x1, y1, rectangle),
                distancePointToRectangle(x2, y2, rectangle));
        result = Math.min(result, distancePointToSegment(rectangle.minX, rectangle.minY, x1, y1, x2, y2));
        result = Math.min(result, distancePointToSegment(rectangle.minX, rectangle.maxY, x1, y1, x2, y2));
        result = Math.min(result, distancePointToSegment(rectangle.maxX, rectangle.minY, x1, y1, x2, y2));
        return Math.min(result, distancePointToSegment(rectangle.maxX, rectangle.maxY, x1, y1, x2, y2));
    }

    private static boolean segmentIntersectsRectangle(double x1, double y1, double x2, double y2, Obstacle rectangle) {
        if (x1 >= rectangle.minX && x1 <= rectangle.maxX && y1 >= rectangle.minY && y1 <= rectangle.maxY) {
            return true;
        }
        if (x2 >= rectangle.minX && x2 <= rectangle.maxX && y2 >= rectangle.minY && y2 <= rectangle.maxY) {
            return true;
        }
        return segmentsIntersect(x1, y1, x2, y2, rectangle.minX, rectangle.minY, rectangle.maxX, rectangle.minY)
                || segmentsIntersect(x1, y1, x2, y2, rectangle.maxX, rectangle.minY, rectangle.maxX, rectangle.maxY)
                || segmentsIntersect(x1, y1, x2, y2, rectangle.maxX, rectangle.maxY, rectangle.minX, rectangle.maxY)
                || segmentsIntersect(x1, y1, x2, y2, rectangle.minX, rectangle.maxY, rectangle.minX, rectangle.minY);
    }

    private static double distancePointToRectangle(double x, double y, Obstacle rectangle) {
        double dx = Math.max(rectangle.minX - x, Math.max(0.0, x - rectangle.maxX));
        double dy = Math.max(rectangle.minY - y, Math.max(0.0, y - rectangle.maxY));
        return Math.hypot(dx, dy);
    }

    private static double distancePointToSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0.0) {
            return Math.hypot(px - x1, py - y1);
        }
        double projection = ((px - x1) * dx + (py - y1) * dy) / lengthSquared;
        projection = Math.max(0.0, Math.min(1.0, projection));
        return Math.hypot(px - (x1 + projection * dx), py - (y1 + projection * dy));
    }

    private static boolean segmentsIntersect(
            double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy
    ) {
        double abC = cross(ax, ay, bx, by, cx, cy);
        double abD = cross(ax, ay, bx, by, dx, dy);
        double cdA = cross(cx, cy, dx, dy, ax, ay);
        double cdB = cross(cx, cy, dx, dy, bx, by);
        return abC * abD <= 0.0 && cdA * cdB <= 0.0;
    }

    private static double cross(double ax, double ay, double bx, double by, double px, double py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    private static class Obstacle {
        private final String name;
        private final double minX;
        private final double minY;
        private final double maxX;
        private final double maxY;

        private Obstacle(String name, double minX, double minY, double maxX, double maxY) {
            this.name = name;
            this.minX = minX;
            this.minY = minY;
            this.maxX = maxX;
            this.maxY = maxY;
        }
    }
}
