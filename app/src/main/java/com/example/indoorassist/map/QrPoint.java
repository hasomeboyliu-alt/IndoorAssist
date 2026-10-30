package com.example.indoorassist.map;

public class QrPoint {
    private final String qrId;
    private final String nodeId;

    public QrPoint(String qrId, String nodeId) {
        this.qrId = qrId;
        this.nodeId = nodeId;
    }

    public String getQrId() {
        return qrId;
    }

    public String getNodeId() {
        return nodeId;
    }
}
