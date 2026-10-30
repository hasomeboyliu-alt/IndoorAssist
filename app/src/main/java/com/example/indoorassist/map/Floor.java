package com.example.indoorassist.map;

import java.util.Collections;
import java.util.List;

public class Floor {
    private final String id;
    private final String name;
    private final List<MapNode> nodes;
    private final List<MapEdge> edges;

    public Floor(String id, String name, List<MapNode> nodes, List<MapEdge> edges) {
        this.id = id;
        this.name = name;
        this.nodes = Collections.unmodifiableList(nodes);
        this.edges = Collections.unmodifiableList(edges);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<MapNode> getNodes() {
        return nodes;
    }

    public List<MapEdge> getEdges() {
        return edges;
    }
}
