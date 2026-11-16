package com.example.indoorassist.navigation.nbb2;

import java.util.Collections;
import java.util.List;

/** An off-B2 place is resolved to its explicitly supplied B2 transfer destination. */
public final class NbB2ExternalPlace {
    public final String id, building, name, direction, via;
    public final List<String> places;

    public NbB2ExternalPlace(String id, String building, String name, String direction, String via, List<String> places) {
        this.id = id; this.building = building; this.name = name; this.direction = direction; this.via = via;
        this.places = Collections.unmodifiableList(places);
    }

    public boolean matches(String place) {
        return building.equals(place) || name.equals(place) || places.contains(place);
    }
}
