package com.example.indoorassist.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Graph {
    private final MapData mapData;
    private final Map<String, List<Neighbor>> neighborsByNodeId;

    public Graph(MapData mapData) {
        this.mapData = mapData;
        this.neighborsByNodeId = createNeighborIndex(mapData);
    }

    public MapNode getNode(String nodeId) {
        return mapData.getNodeById(nodeId);
    }

    public List<Neighbor> getNeighbors(String nodeId) {
        return neighborsByNodeId.getOrDefault(nodeId, Collections.emptyList());
    }

    private Map<String, List<Neighbor>> createNeighborIndex(MapData mapData) {
        Map<String, List<Neighbor>> index = new HashMap<>();
        for (MapEdge edge : mapData.getEdges()) {
            if (!edge.isAccessible()) {
                continue;
            }
            addNeighbor(index, edge.getFrom(), edge.getTo(), edge.getDistance());
            if (edge.isBidirectional()) {
                addNeighbor(index, edge.getTo(), edge.getFrom(), edge.getDistance());
            }
        }
        return index;
    }

    private void addNeighbor(Map<String, List<Neighbor>> index, String from, String to, double distance) {
        index.computeIfAbsent(from, ignored -> new ArrayList<>()).add(new Neighbor(to, distance));
    }

    public static class Neighbor {
        private final String nodeId;
        private final double distance;

        public Neighbor(String nodeId, double distance) {
            this.nodeId = nodeId;
            this.distance = distance;
        }

        public String getNodeId() {
            return nodeId;
        }

        public double getDistance() {
            return distance;
        }
    }
}
