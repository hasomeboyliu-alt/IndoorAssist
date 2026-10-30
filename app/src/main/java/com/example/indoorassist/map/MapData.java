package com.example.indoorassist.map;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MapData {
    private final String mapId;
    private final MapSize mapSize;
    private final MapCoordinateSystem coordinateSystem;
    private final List<MapNode> nodes;
    private final List<MapEdge> edges;
    private final Map<String, MapNode> nodesById;

    public MapData(
            String mapId,
            MapSize mapSize,
            MapCoordinateSystem coordinateSystem,
            List<MapNode> nodes,
            List<MapEdge> edges
    ) {
        this.mapId = mapId;
        this.mapSize = mapSize;
        this.coordinateSystem = coordinateSystem;
        this.nodes = Collections.unmodifiableList(nodes);
        this.edges = Collections.unmodifiableList(edges);
        this.nodesById = createNodeIndex(nodes);
    }

    public String getMapId() {
        return mapId;
    }

    public MapSize getMapSize() {
        return mapSize;
    }

    public MapCoordinateSystem getCoordinateSystem() {
        return coordinateSystem;
    }

    public List<MapNode> getNodes() {
        return nodes;
    }

    public List<MapEdge> getEdges() {
        return edges;
    }

    public MapNode getNodeById(String nodeId) {
        return nodesById.get(nodeId);
    }

    private Map<String, MapNode> createNodeIndex(List<MapNode> nodes) {
        Map<String, MapNode> index = new HashMap<>();
        for (MapNode node : nodes) {
            index.put(node.getId(), node);
        }
        return Collections.unmodifiableMap(index);
    }
}
