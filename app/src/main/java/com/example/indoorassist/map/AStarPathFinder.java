package com.example.indoorassist.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public class AStarPathFinder {
    public Route findRoute(MapData mapData, String startNodeId, String destinationNodeId) {
        if (mapData == null || startNodeId == null || destinationNodeId == null) {
            return new Route(Collections.emptyList(), 0.0);
        }
        Graph graph = new Graph(mapData);
        MapNode startNode = graph.getNode(startNodeId);
        MapNode destinationNode = graph.getNode(destinationNodeId);
        if (startNode == null || destinationNode == null) {
            return new Route(Collections.emptyList(), 0.0);
        }
        if (startNodeId.equals(destinationNodeId)) {
            return new Route(Collections.singletonList(startNode), 0.0);
        }

        Map<String, Double> costFromStart = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        Map<String, Double> previousDistance = new HashMap<>();
        PriorityQueue<PathState> openSet = new PriorityQueue<>((a, b) ->
                Double.compare(a.estimatedTotalCost, b.estimatedTotalCost));

        costFromStart.put(startNodeId, 0.0);
        openSet.add(new PathState(startNodeId, heuristic(startNode, destinationNode)));

        while (!openSet.isEmpty()) {
            PathState current = openSet.poll();
            if (current.nodeId.equals(destinationNodeId)) {
                return buildRoute(graph, previous, previousDistance, startNodeId, destinationNodeId,
                        costFromStart.get(destinationNodeId));
            }

            double currentCost = costFromStart.getOrDefault(current.nodeId, Double.POSITIVE_INFINITY);
            for (Graph.Neighbor neighbor : graph.getNeighbors(current.nodeId)) {
                MapNode neighborNode = graph.getNode(neighbor.getNodeId());
                if (neighborNode == null || !Double.isFinite(neighbor.getDistance())
                        || neighbor.getDistance() < 0) {
                    continue;
                }
                double nextCost = currentCost + neighbor.getDistance();
                if (nextCost < costFromStart.getOrDefault(neighbor.getNodeId(), Double.POSITIVE_INFINITY)) {
                    costFromStart.put(neighbor.getNodeId(), nextCost);
                    previous.put(neighbor.getNodeId(), current.nodeId);
                    previousDistance.put(neighbor.getNodeId(), neighbor.getDistance());
                    double estimatedTotalCost = nextCost + heuristic(neighborNode, destinationNode);
                    openSet.add(new PathState(neighbor.getNodeId(), estimatedTotalCost));
                }
            }
        }

        return new Route(Collections.emptyList(), 0.0);
    }

    private Route buildRoute(
            Graph graph,
            Map<String, String> previous,
            Map<String, Double> previousDistance,
            String startNodeId,
            String destinationNodeId,
            double totalDistance
    ) {
        List<MapNode> nodes = new ArrayList<>();
        List<Double> segmentDistances = new ArrayList<>();
        String currentNodeId = destinationNodeId;

        while (currentNodeId != null) {
            MapNode node = graph.getNode(currentNodeId);
            if (node == null) {
                return new Route(Collections.emptyList(), 0.0);
            }
            nodes.add(node);
            if (currentNodeId.equals(startNodeId)) {
                break;
            }
            Double segmentDistance = previousDistance.get(currentNodeId);
            if (segmentDistance == null) {
                return new Route(Collections.emptyList(), 0.0);
            }
            segmentDistances.add(segmentDistance);
            currentNodeId = previous.get(currentNodeId);
        }

        Collections.reverse(nodes);
        Collections.reverse(segmentDistances);
        if (nodes.isEmpty() || !nodes.get(0).getId().equals(startNodeId)) {
            return new Route(Collections.emptyList(), 0.0);
        }
        return new Route(nodes, totalDistance, segmentDistances);
    }

    private double heuristic(MapNode from, MapNode to) {
        double dx = from.getX() - to.getX();
        double dy = from.getY() - to.getY();
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static class PathState {
        private final String nodeId;
        private final double estimatedTotalCost;

        private PathState(String nodeId, double estimatedTotalCost) {
            this.nodeId = nodeId;
            this.estimatedTotalCost = estimatedTotalCost;
        }
    }
}
