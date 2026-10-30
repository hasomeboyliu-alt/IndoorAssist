package com.example.indoorassist.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public class PathFinder {
    public List<MapNode> findShortestPath(Floor floor, String startId, String destinationId) {
        if (startId.equals(destinationId)) {
            MapNode node = requireNode(floor, startId);
            return Collections.singletonList(node);
        }

        Map<String, MapNode> nodesById = createNodeIndex(floor);
        Map<String, List<Neighbor>> graph = createGraph(floor);
        Map<String, Double> distances = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        Set<String> visited = new HashSet<>();
        PriorityQueue<PathState> queue = new PriorityQueue<>((a, b) ->
                Double.compare(a.distance, b.distance));

        for (String nodeId : nodesById.keySet()) {
            distances.put(nodeId, Double.POSITIVE_INFINITY);
        }
        distances.put(startId, 0.0);
        queue.add(new PathState(startId, 0.0));

        while (!queue.isEmpty()) {
            PathState current = queue.poll();
            if (!visited.add(current.nodeId)) {
                continue;
            }
            if (current.nodeId.equals(destinationId)) {
                break;
            }

            for (Neighbor neighbor : graph.getOrDefault(current.nodeId, Collections.emptyList())) {
                double nextDistance = current.distance + neighbor.distance;
                if (nextDistance < distances.get(neighbor.nodeId)) {
                    distances.put(neighbor.nodeId, nextDistance);
                    previous.put(neighbor.nodeId, current.nodeId);
                    queue.add(new PathState(neighbor.nodeId, nextDistance));
                }
            }
        }

        if (!previous.containsKey(destinationId)) {
            return Collections.emptyList();
        }

        return buildPath(nodesById, previous, startId, destinationId);
    }

    public double calculateDistance(Floor floor, List<MapNode> path) {
        if (path.size() < 2) {
            return 0.0;
        }

        Map<String, Double> edgeDistances = new HashMap<>();
        for (MapEdge edge : floor.getEdges()) {
            edgeDistances.put(edge.getFrom() + "|" + edge.getTo(), edge.getDistance());
            edgeDistances.put(edge.getTo() + "|" + edge.getFrom(), edge.getDistance());
        }

        double total = 0.0;
        for (int i = 0; i < path.size() - 1; i++) {
            String key = path.get(i).getId() + "|" + path.get(i + 1).getId();
            total += edgeDistances.getOrDefault(key, 0.0);
        }
        return total;
    }

    private MapNode requireNode(Floor floor, String nodeId) {
        for (MapNode node : floor.getNodes()) {
            if (node.getId().equals(nodeId)) {
                return node;
            }
        }
        throw new IllegalArgumentException("Unknown node: " + nodeId);
    }

    private Map<String, MapNode> createNodeIndex(Floor floor) {
        Map<String, MapNode> nodesById = new HashMap<>();
        for (MapNode node : floor.getNodes()) {
            nodesById.put(node.getId(), node);
        }
        return nodesById;
    }

    private Map<String, List<Neighbor>> createGraph(Floor floor) {
        Map<String, List<Neighbor>> graph = new HashMap<>();
        for (MapEdge edge : floor.getEdges()) {
            graph.computeIfAbsent(edge.getFrom(), ignored -> new ArrayList<>())
                    .add(new Neighbor(edge.getTo(), edge.getDistance()));
            graph.computeIfAbsent(edge.getTo(), ignored -> new ArrayList<>())
                    .add(new Neighbor(edge.getFrom(), edge.getDistance()));
        }
        return graph;
    }

    private List<MapNode> buildPath(
            Map<String, MapNode> nodesById,
            Map<String, String> previous,
            String startId,
            String destinationId
    ) {
        List<MapNode> path = new ArrayList<>();
        String currentId = destinationId;

        while (currentId != null) {
            path.add(nodesById.get(currentId));
            if (currentId.equals(startId)) {
                break;
            }
            currentId = previous.get(currentId);
        }

        Collections.reverse(path);
        return path;
    }

    private static class Neighbor {
        private final String nodeId;
        private final double distance;

        private Neighbor(String nodeId, double distance) {
            this.nodeId = nodeId;
            this.distance = distance;
        }
    }

    private static class PathState {
        private final String nodeId;
        private final double distance;

        private PathState(String nodeId, double distance) {
            this.nodeId = nodeId;
            this.distance = distance;
        }
    }
}
