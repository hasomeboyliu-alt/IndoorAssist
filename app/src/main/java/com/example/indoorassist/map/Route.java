package com.example.indoorassist.map;

import java.util.Collections;
import java.util.ArrayList;
import java.util.List;

public class Route {
    private final List<MapNode> nodes;
    private final double totalDistance;
    private final List<Double> segmentDistances;

    public Route(List<MapNode> nodes, double totalDistance) {
        this(nodes, totalDistance, Collections.emptyList());
    }

    public Route(List<MapNode> nodes, double totalDistance, List<Double> segmentDistances) {
        this.nodes = Collections.unmodifiableList(new ArrayList<>(nodes));
        this.totalDistance = totalDistance;
        this.segmentDistances = Collections.unmodifiableList(new ArrayList<>(segmentDistances));
    }

    public List<MapNode> getNodes() {
        return nodes;
    }

    public double getTotalDistance() {
        return totalDistance;
    }

    public boolean isEmpty() {
        return nodes.isEmpty();
    }

    public List<Double> getSegmentDistances() {
        return segmentDistances;
    }
}
