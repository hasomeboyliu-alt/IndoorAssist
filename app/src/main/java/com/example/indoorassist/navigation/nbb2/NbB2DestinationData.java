package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NbB2DestinationData {
    public final String mapName;
    public final List<NbB2Destination> destinations;
    public final List<NbB2ExternalPlace> externalPlaces;
    private final Map<String, NbB2Destination> byId;

    public NbB2DestinationData(String mapName, List<NbB2Destination> destinations, List<NbB2ExternalPlace> externalPlaces) {
        this.mapName = mapName;
        this.destinations = Collections.unmodifiableList(new ArrayList<>(destinations));
        this.externalPlaces = Collections.unmodifiableList(new ArrayList<>(externalPlaces));
        Map<String, NbB2Destination> index = new HashMap<>();
        for (NbB2Destination destination : destinations) {
            if (index.put(destination.id, destination) != null) throw new IllegalArgumentException("重複目的地 id：" + destination.id);
        }
        byId = Collections.unmodifiableMap(index);
    }

    public NbB2Destination byId(String id) { return byId.get(id); }

    public NbB2ExternalPlace resolveExternal(String place) {
        for (NbB2ExternalPlace external : externalPlaces) if (external.matches(place)) return external;
        return null;
    }
}
