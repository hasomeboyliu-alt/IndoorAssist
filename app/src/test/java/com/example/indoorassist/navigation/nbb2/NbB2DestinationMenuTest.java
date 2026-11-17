package com.example.indoorassist.navigation.nbb2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

public class NbB2DestinationMenuTest {
    private static NbB2DestinationData data;
    private static List<NbB2DestinationMenu.Section> menu;

    @BeforeClass public static void loadConfirmedData() throws Exception {
        File input = new File("src/main/assets/data/maps/nb-b2/destinations-confirmed.json");
        data = new NbB2DestinationParser().parse(new String(Files.readAllBytes(input.toPath()), StandardCharsets.UTF_8));
        menu = new NbB2DestinationMenu().create(data, "NB201-W");
    }

    @Test public void menuIsGeneratedFromConfirmedDataAndExcludesHazardsAndCurrentStart() {
        assertSection(NbB2DestinationMenu.SectionType.NEAREST);
        assertSection(NbB2DestinationMenu.SectionType.CLASSROOMS);
        assertSection(NbB2DestinationMenu.SectionType.ELEVATORS);
        assertSection(NbB2DestinationMenu.SectionType.RESTROOMS);
        assertSection(NbB2DestinationMenu.SectionType.ENTRANCES);
        assertSection(NbB2DestinationMenu.SectionType.EXTERNAL);
        for (NbB2DestinationMenu.Section section : menu) for (NbB2DestinationMenu.Entry entry : section.entries) {
            assertFalse("current start must not be selectable", "NB201-W".equals(entry.id));
            assertFalse("stair starts must not be selectable", "西側樓梯入口".equals(entry.id));
            assertFalse("stair starts must not be selectable", "東側樓梯入口".equals(entry.id));
        }
    }

    @Test public void menuAndVoiceResolveTheSameConfirmedDestinationId() {
        NbB2DestinationMenu.Entry entry = find("NB203-E");
        NbB2DestinationResolver.Resolution spoken = new NbB2DestinationResolver().resolve(data, "NB203 前門");
        assertNotNull(entry);
        assertNotNull(spoken);
        assertEquals(spoken.destination.id, entry.resolution.destination.id);
    }

    @Test public void menuIncludesExistingNearestGroupsAndAllExternalPlaces() {
        int externalCount = 0; boolean elevator = false, exit = false, conference = false;
        for (NbB2DestinationMenu.Section section : menu) for (NbB2DestinationMenu.Entry entry : section.entries) {
            if (section.type == NbB2DestinationMenu.SectionType.EXTERNAL) externalCount++;
            if ("電梯".equals(entry.resolution.group)) elevator = true;
            if ("出口".equals(entry.resolution.group)) exit = true;
            if ("國際會議廳".equals(entry.resolution.group)) conference = true;
        }
        assertEquals(8, externalCount);
        assertTrue(elevator && exit && conference);
    }

    private static void assertSection(NbB2DestinationMenu.SectionType type) {
        for (NbB2DestinationMenu.Section section : menu) if (section.type == type) return;
        throw new AssertionError("missing section " + type);
    }
    private static NbB2DestinationMenu.Entry find(String id) {
        for (NbB2DestinationMenu.Section section : menu) for (NbB2DestinationMenu.Entry entry : section.entries)
            if (id.equals(entry.id)) return entry;
        return null;
    }
}
