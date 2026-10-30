package com.example.indoorassist.location;

import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.MapResourcePackage;
import com.example.indoorassist.map.QrPoint;

public class QrLocationResolver {
    public QrLocation resolve(MapResourcePackage resourcePackage, String scannedValue) {
        if (resourcePackage == null || scannedValue == null) {
            return null;
        }

        String qrId = scannedValue.trim();
        if (qrId.isEmpty()) {
            return null;
        }

        for (QrPoint qrPoint : resourcePackage.getQrPoints()) {
            if (!qrId.equals(qrPoint.getQrId())) {
                continue;
            }

            MapNode node = resourcePackage.getMapData().getNodeById(qrPoint.getNodeId());
            if (node != null) {
                return new QrLocation(qrId, node);
            }
        }
        return null;
    }
}
