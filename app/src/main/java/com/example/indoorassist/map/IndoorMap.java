package com.example.indoorassist.map;

import java.util.Collections;
import java.util.List;

public class IndoorMap {
    private final String building;
    private final List<Floor> floors;

    public IndoorMap(String building, List<Floor> floors) {
        this.building = building;
        this.floors = Collections.unmodifiableList(floors);
    }

    public String getBuilding() {
        return building;
    }

    public List<Floor> getFloors() {
        return floors;
    }

    public Floor getFirstFloor() {
        if (floors.isEmpty()) {
            throw new IllegalStateException("Indoor map has no floors.");
        }
        return floors.get(0);
    }
}
