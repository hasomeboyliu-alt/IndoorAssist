package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds selectable destination sections exclusively from destinations-confirmed.json data. */
public final class NbB2DestinationMenu {
    public enum SectionType { NEAREST, CLASSROOMS, ELEVATORS, RESTROOMS, ENTRANCES, EXTERNAL }

    public static final class Entry {
        public final String id;
        public final String label;
        public final String subgroupLabel;
        public final SectionType section;
        public final NbB2DestinationResolver.Resolution resolution;

        private Entry(String id, String label, String subgroupLabel, SectionType section, NbB2DestinationResolver.Resolution resolution) {
            this.id = id; this.label = label; this.subgroupLabel = subgroupLabel; this.section = section; this.resolution = resolution;
        }
    }

    public static final class Section {
        public final SectionType type;
        public final List<Entry> entries;
        private Section(SectionType type, List<Entry> entries) {
            this.type = type;
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        }
    }

    public List<Section> create(NbB2DestinationData data, String currentStartId) {
        if (data == null) return Collections.emptyList();
        Map<SectionType, List<Entry>> sections = new LinkedHashMap<>();
        for (SectionType type : SectionType.values()) sections.put(type, new ArrayList<>());
        Map<String, Boolean> seenGroups = new LinkedHashMap<>();
        for (NbB2Destination destination : data.destinations) {
            if (destination.hazard || destination.id.equals(currentStartId)) continue;
            if (!destination.group.isEmpty() && !seenGroups.containsKey(destination.group)) {
                seenGroups.put(destination.group, true);
                sections.get(SectionType.NEAREST).add(new Entry("nearest:" + destination.group, destination.group, null,
                        SectionType.NEAREST, NbB2DestinationResolver.Resolution.group(destination.group, destination.group)));
            }
            SectionType type = typeFor(destination);
            if (type != null) sections.get(type).add(new Entry(destination.id, destination.name, null, type,
                    NbB2DestinationResolver.Resolution.direct(destination, destination.name)));
        }
        for (NbB2ExternalPlace external : data.externalPlaces) {
            for (String place : external.places) {
                sections.get(SectionType.EXTERNAL).add(new Entry("external:" + external.id + ":" + place, place,
                        external.building + "・" + external.name,
                        SectionType.EXTERNAL, NbB2DestinationResolver.Resolution.external(external, place)));
            }
        }
        List<Section> result = new ArrayList<>();
        for (Map.Entry<SectionType, List<Entry>> section : sections.entrySet()) {
            if (!section.getValue().isEmpty()) result.add(new Section(section.getKey(), section.getValue()));
        }
        return Collections.unmodifiableList(result);
    }

    private SectionType typeFor(NbB2Destination destination) {
        if ("教室門".equals(destination.type)) return SectionType.CLASSROOMS;
        if ("電梯".equals(destination.type)) return SectionType.ELEVATORS;
        if ("廁所".equals(destination.type)) return SectionType.RESTROOMS;
        if ("出入口".equals(destination.type)) return SectionType.ENTRANCES;
        return null; // Stairs are deliberately excluded even if future data changes their hazard flag.
    }
}
