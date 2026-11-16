package com.example.indoorassist.navigation.nbb2;

import java.util.Collections;
import java.util.List;

public final class NbB2Route {
    public final NbB2Destination destination;
    public final List<NbB2GridMap.Point> points;
    public final double lengthM, avoidM, cost;
    public final List<String> instructions;

    NbB2Route(NbB2Destination destination, List<NbB2GridMap.Point> points, double lengthM, double avoidM, double cost, List<String> instructions) {
        this.destination = destination; this.points = Collections.unmodifiableList(points); this.lengthM = lengthM; this.avoidM = avoidM; this.cost = cost; this.instructions = Collections.unmodifiableList(instructions);
    }
}
