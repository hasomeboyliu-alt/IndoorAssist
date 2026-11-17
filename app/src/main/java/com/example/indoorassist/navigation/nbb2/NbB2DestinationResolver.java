package com.example.indoorassist.navigation.nbb2;

import java.util.Locale;

/** Resolves voice text to a confirmed NB B2 destination without inferring coordinates. */
public final class NbB2DestinationResolver {
    public Resolution resolve(NbB2DestinationData data, String spokenText) {
        if (data == null || spokenText == null) return null;
        String spoken = normalize(spokenText);
        if (spoken.isEmpty()) return null;

        // The agreed voice shortcut deliberately selects the stair-side conference entrance.
        if (spoken.contains("國際會議廳")) {
            NbB2Destination destination = data.byId("國際會議廳入口（樓梯）");
            return destination == null ? null : Resolution.direct(destination, "國際會議廳");
        }

        for (NbB2ExternalPlace external : data.externalPlaces) {
            if (matches(spoken, external.building) || matches(spoken, external.name)) {
                return Resolution.external(external, spokenText.trim());
            }
            for (String place : external.places) if (matches(spoken, place)) {
                return Resolution.external(external, place);
            }
        }

        if (spoken.contains("最近")) {
            for (NbB2Destination destination : data.destinations) {
                if (!destination.group.isEmpty() && spoken.contains(normalize(destination.group))) {
                    return Resolution.group(destination.group, "最近的" + destination.group);
                }
            }
        }
        for (NbB2Destination destination : data.destinations) {
            String conciseName = destination.name.replaceFirst("[（(].*$", "").trim();
            if (matches(spoken, destination.id) || matches(spoken, destination.name) || matches(spoken, conciseName)) {
                return Resolution.direct(destination, destination.name);
            }
        }
        return null;
    }

    private static boolean matches(String spoken, String value) {
        String target = normalize(value);
        return !target.isEmpty() && (spoken.equals(target) || spoken.contains(target));
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[\\s（）()、，,.。]", "");
    }

    public static final class Resolution {
        public enum Type { DIRECT, GROUP, EXTERNAL }
        public final Type type;
        public final NbB2Destination destination;
        public final NbB2ExternalPlace external;
        public final String group;
        public final String requestedName;

        private Resolution(Type type, NbB2Destination destination, NbB2ExternalPlace external,
                           String group, String requestedName) {
            this.type = type;
            this.destination = destination;
            this.external = external;
            this.group = group;
            this.requestedName = requestedName;
        }

        public static Resolution direct(NbB2Destination destination, String requestedName) {
            return new Resolution(Type.DIRECT, destination, null, null, requestedName);
        }
        public static Resolution group(String group, String requestedName) {
            return new Resolution(Type.GROUP, null, null, group, requestedName);
        }
        public static Resolution external(NbB2ExternalPlace external, String requestedName) {
            return new Resolution(Type.EXTERNAL, null, external, null, requestedName);
        }
    }
}
