package com.example.indoorassist.location;

import com.example.indoorassist.map.MapNode;

public class QrLocation {
    private final String qrId;
    private final MapNode node;

    public QrLocation(String qrId, MapNode node) {
        this.qrId = qrId;
        this.node = node;
    }

    public String getQrId() {
        return qrId;
    }

    public MapNode getNode() {
        return node;
    }
}
