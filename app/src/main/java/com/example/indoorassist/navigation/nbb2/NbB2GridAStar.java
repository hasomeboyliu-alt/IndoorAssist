package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** A* implementation matching the supplied grid rules. It does not use the floorplan JSON as an obstacle source. */
public final class NbB2GridAStar {
    public static final double AVOID_COST = 5d;
    private static final int[][] MOVES = {{-1,0},{1,0},{0,-1},{0,1},{-1,-1},{-1,1},{1,-1},{1,1}};
    private final NbB2GridMap grid;
    private final NbB2DestinationData destinations;

    public NbB2GridAStar(NbB2GridMap grid, NbB2DestinationData destinations) { this.grid = grid; this.destinations = destinations; }

    public NbB2Route route(String destinationId, double startX, double startY) {
        NbB2Destination destination = destinations.byId(destinationId);
        if (destination == null) return null;
        return route(destination, startX, startY, Collections.<NbB2GridMap.Cell, Double>emptyMap());
    }

    public NbB2Route routeToPlace(String place, double startX, double startY) {
        NbB2ExternalPlace external = destinations.resolveExternal(place);
        if (external == null) return null;
        return route(external.via, startX, startY);
    }

    public NbB2Route nearestInGroup(String group, double startX, double startY) {
        NbB2Route best = null;
        for (NbB2Destination destination : destinations.destinations) {
            if (!group.equals(destination.group)) continue;
            NbB2Route candidate = route(destination, startX, startY, Collections.<NbB2GridMap.Cell, Double>emptyMap());
            if (candidate != null && (best == null || candidate.cost < best.cost)) best = candidate;
        }
        return best;
    }

    public List<NbB2Route> alternatives(String destinationId, double startX, double startY, int requested) {
        NbB2Destination destination = destinations.byId(destinationId);
        if (destination == null || requested < 1) return Collections.emptyList();
        List<NbB2Route> found = new ArrayList<>();
        Map<NbB2GridMap.Cell, Double> penalties = new HashMap<>();
        for (int attempt = 0; attempt < 10 && found.size() < requested; attempt++) {
            NbB2Route candidate = route(destination, startX, startY, penalties);
            if (candidate == null) break;
            if (found.isEmpty() || (candidate.cost <= found.get(0).cost * 1.5d && sufficientlyDifferent(candidate, found))) found.add(candidate);
            for (NbB2GridMap.Point point : candidate.points) {
                NbB2GridMap.Cell center = grid.toCell(point.x, point.y);
                for (int dr = -15; dr <= 15; dr++) for (int dc = -15; dc <= 15; dc++) {
                    if (dr * dr + dc * dc <= 225) {
                        NbB2GridMap.Cell cell = new NbB2GridMap.Cell(center.row + dr, center.column + dc);
                        if (grid.isWalkable(cell)) penalties.put(cell, penalties.containsKey(cell) ? penalties.get(cell) + 4d : 4d);
                    }
                }
            }
        }
        Collections.sort(found, Comparator.comparingDouble(value -> value.cost));
        return found;
    }

    private boolean sufficientlyDifferent(NbB2Route candidate, List<NbB2Route> existing) {
        Set<NbB2GridMap.Cell> used = new HashSet<>();
        for (NbB2Route route : existing) for (NbB2GridMap.Point point : route.points) used.add(grid.toCell(point.x, point.y));
        int newCount = 0;
        for (NbB2GridMap.Point point : candidate.points) if (!used.contains(grid.toCell(point.x, point.y))) newCount++;
        return candidate.points.isEmpty() || (double) newCount / candidate.points.size() >= .35d;
    }

    private NbB2Route route(NbB2Destination destination, double startX, double startY, Map<NbB2GridMap.Cell, Double> penalties) {
        NbB2GridMap.Cell start = grid.nearestWalkable(grid.toCell(startX, startY));
        NbB2GridMap.Cell goal = grid.nearestWalkable(grid.toCell(destination.x, destination.y));
        if (start == null || goal == null) return null;
        List<NbB2GridMap.Cell> cells = aStar(start, goal, penalties);
        if (cells == null) return null;
        List<NbB2GridMap.Cell> smoothed = smooth(cells);
        List<NbB2GridMap.Point> points = new ArrayList<>();
        for (NbB2GridMap.Cell cell : smoothed) points.add(grid.toPoint(cell));
        double length = length(points), avoidLength = avoidLength(points);
        return new NbB2Route(destination, points, length, avoidLength, length + avoidLength * AVOID_COST, instructions(points, destination));
    }

    private List<NbB2GridMap.Cell> aStar(NbB2GridMap.Cell start, NbB2GridMap.Cell goal, Map<NbB2GridMap.Cell, Double> penalties) {
        Map<NbB2GridMap.Cell, Double> g = new HashMap<>(); Map<NbB2GridMap.Cell, NbB2GridMap.Cell> came = new HashMap<>();
        PriorityQueue<State> open = new PriorityQueue<>(Comparator.comparingDouble(value -> value.f)); Set<NbB2GridMap.Cell> closed = new HashSet<>();
        g.put(start, 0d); open.add(new State(start, heuristic(start, goal)));
        while (!open.isEmpty()) {
            NbB2GridMap.Cell current = open.remove().cell;
            if (current.equals(goal)) return rebuild(came, current);
            if (!closed.add(current)) continue;
            for (int[] move : MOVES) {
                NbB2GridMap.Cell next = new NbB2GridMap.Cell(current.row + move[0], current.column + move[1]);
                if (!grid.isWalkable(next)) continue;
                if (move[0] != 0 && move[1] != 0 && (!grid.isWalkable(new NbB2GridMap.Cell(current.row + move[0], current.column)) || !grid.isWalkable(new NbB2GridMap.Cell(current.row, current.column + move[1])))) continue;
                double step = (move[0] == 0 || move[1] == 0 ? 1d : Math.sqrt(2d)) * NbB2GridMap.RESOLUTION_M;
                if (grid.isAvoid(next)) step *= 1d + AVOID_COST;
                step *= 1d + (penalties.containsKey(next) ? penalties.get(next) : 0d);
                double candidate = g.get(current) + step;
                if (candidate < (g.containsKey(next) ? g.get(next) : Double.POSITIVE_INFINITY)) {
                    g.put(next, candidate); came.put(next, current); open.add(new State(next, candidate + heuristic(next, goal)));
                }
            }
        }
        return null;
    }

    private double heuristic(NbB2GridMap.Cell a, NbB2GridMap.Cell b) { return Math.hypot(a.row - b.row, a.column - b.column) * NbB2GridMap.RESOLUTION_M; }
    private List<NbB2GridMap.Cell> rebuild(Map<NbB2GridMap.Cell, NbB2GridMap.Cell> came, NbB2GridMap.Cell goal) { List<NbB2GridMap.Cell> path = new ArrayList<>(); for (NbB2GridMap.Cell current = goal; current != null; current = came.get(current)) path.add(current); Collections.reverse(path); return path; }

    private List<NbB2GridMap.Cell> smooth(List<NbB2GridMap.Cell> cells) {
        if (cells.size() < 3) return cells;
        List<NbB2GridMap.Cell> result = new ArrayList<>(); int i = 0; result.add(cells.get(0));
        while (i < cells.size() - 1) { int j = cells.size() - 1; while (j > i + 1 && !lineClear(cells.get(i), cells.get(j))) j--; result.add(cells.get(j)); i = j; }
        return result;
    }
    private boolean lineClear(NbB2GridMap.Cell a, NbB2GridMap.Cell b) {
        int count = Math.max(Math.abs(a.row - b.row), Math.abs(a.column - b.column)) * 2 + 1;
        for (int i = 0; i <= count; i++) { double t = (double) i / count; int row = (int) Math.round(a.row + (b.row - a.row) * t), column = (int) Math.round(a.column + (b.column - a.column) * t); NbB2GridMap.Cell cell = new NbB2GridMap.Cell(row, column); if (!grid.isWalkable(cell) || grid.isAvoid(cell)) return false; }
        return true;
    }
    private double length(List<NbB2GridMap.Point> points) { double total = 0; for (int i = 1; i < points.size(); i++) total += Math.hypot(points.get(i).x - points.get(i-1).x, points.get(i).y - points.get(i-1).y); return total; }
    private double avoidLength(List<NbB2GridMap.Point> points) { double total = 0; for (int i = 1; i < points.size(); i++) { NbB2GridMap.Point a = points.get(i-1), b = points.get(i); int n = Math.max(1, (int) (Math.hypot(b.x-a.x,b.y-a.y) / .05d)); for (int p=0;p<=n;p++) if(grid.isAvoid(grid.toCell(a.x+(b.x-a.x)*p/n,a.y+(b.y-a.y)*p/n))) total += Math.hypot(b.x-a.x,b.y-a.y)/(n+1); } return total; }
    /**
     * Mirrors {@code nb2f_astar.py:steps}: y grows south, so a positive turn is right.
     * Tiny segments and shallow turns are merged before producing speech text.
     */
    private List<String> instructions(List<NbB2GridMap.Point> points, NbB2Destination destination) {
        List<Segment> raw = new ArrayList<>();
        for (int i = 1; i < points.size(); i++) {
            NbB2GridMap.Point a = points.get(i - 1), b = points.get(i);
            double distance = Math.hypot(b.x - a.x, b.y - a.y);
            if (distance > 1e-6d) raw.add(new Segment(distance, Math.atan2(b.y - a.y, b.x - a.x)));
        }
        List<Segment> merged = new ArrayList<>();
        for (Segment next : raw) {
            if (!merged.isEmpty()) {
                Segment previous = merged.get(merged.size() - 1);
                if (Math.abs(turnDegrees(previous.heading, next.heading)) < 20d || next.distanceM < .8d) {
                    previous.merge(next);
                    continue;
                }
            }
            merged.add(next);
        }
        List<String> output = new ArrayList<>();
        for (int i = 0; i < merged.size(); i++) {
            Segment segment = merged.get(i);
            if (i == 0) {
                output.add(String.format(java.util.Locale.TAIWAN, "出發，前進 %.1f 公尺", segment.distanceM));
                continue;
            }
            double turn = turnDegrees(merged.get(i - 1).heading, segment.heading);
            String wording = Math.abs(turn) < 60d ? (turn > 0d ? "稍微向右" : "稍微向左")
                    : Math.abs(turn) < 135d ? (turn > 0d ? "右轉" : "左轉") : "迴轉";
            output.add(String.format(java.util.Locale.TAIWAN, "%s，前進 %.1f 公尺", wording, segment.distanceM));
        }
        for (NbB2Destination hazard : destinations.destinations) {
            if (!hazard.hazard || hazard.name.equals(destination.name)) continue;
            double minimumDistance = distanceToPath(hazard.x, hazard.y, points);
            if (minimumDistance < 2d) {
                output.add(String.format(java.util.Locale.TAIWAN, "注意：經過%s附近（%.1f m）", hazard.name, minimumDistance));
            }
        }
        output.add("抵達 " + destination.name);
        return output;
    }

    private static double turnDegrees(double before, double after) {
        double degrees = Math.toDegrees(after - before);
        while (degrees > 180d) degrees -= 360d;
        while (degrees < -180d) degrees += 360d;
        return degrees;
    }

    private double distanceToPath(double x, double y, List<NbB2GridMap.Point> points) {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 1; i < points.size(); i++) {
            NbB2GridMap.Point a = points.get(i - 1), b = points.get(i);
            double dx = b.x - a.x, dy = b.y - a.y, lengthSquared = dx * dx + dy * dy;
            double t = lengthSquared == 0d ? 0d : Math.max(0d, Math.min(1d, ((x - a.x) * dx + (y - a.y) * dy) / lengthSquared));
            best = Math.min(best, Math.hypot(x - (a.x + t * dx), y - (a.y + t * dy)));
        }
        return best;
    }

    private static final class Segment {
        double distanceM;
        double heading;
        Segment(double distanceM, double heading) { this.distanceM = distanceM; this.heading = heading; }
        void merge(Segment other) {
            heading = Math.atan2(distanceM * Math.sin(heading) + other.distanceM * Math.sin(other.heading),
                    distanceM * Math.cos(heading) + other.distanceM * Math.cos(other.heading));
            distanceM += other.distanceM;
        }
    }
    private static final class State { final NbB2GridMap.Cell cell; final double f; State(NbB2GridMap.Cell cell,double f){this.cell=cell;this.f=f;} }
}
