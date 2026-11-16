package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Confirmed landmark-to-map start data; coordinates are intentionally sourced from the index only. */
public final class NbB2VisualLandmarkIndex {
    public final List<Entry> entries;
    private final Map<String, Entry> byLandmarkId;

    NbB2VisualLandmarkIndex(List<Entry> entries) {
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        Map<String, Entry> index = new HashMap<>();
        for (Entry entry : entries) {
            if (index.put(entry.landmarkId, entry) != null) {
                throw new IllegalArgumentException("重複視覺地標 ID：" + entry.landmarkId);
            }
        }
        byLandmarkId = Collections.unmodifiableMap(index);
    }

    public Entry byLandmarkId(String landmarkId) { return byLandmarkId.get(landmarkId); }

    public static final class Entry {
        public final String landmarkId, status, issue;
        public final double x, y;
        Entry(String landmarkId, double x, double y, String status, String issue) {
            this.landmarkId = landmarkId; this.x = x; this.y = y; this.status = status; this.issue = issue;
        }
        public boolean isNavigationStartAllowed() { return "ok".equals(status); }
    }
}
