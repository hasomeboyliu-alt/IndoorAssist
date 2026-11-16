package com.example.indoorassist.navigation.nbb2;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class NbB2DestinationResolverTest {
    private NbB2DestinationData data() throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get("src/main/assets/data/maps/nb-b2/destinations-confirmed.json"));
        return new NbB2DestinationParser().parse(new String(bytes, StandardCharsets.UTF_8));
    }

    @Test public void conferenceHallShortcutUsesConfirmedStairEntrance() throws Exception {
        NbB2DestinationResolver.Resolution result = new NbB2DestinationResolver().resolve(data(), "我要去國際會議廳");
        assertNotNull(result);
        assertEquals(NbB2DestinationResolver.Resolution.Type.DIRECT, result.type);
        assertEquals("國際會議廳入口（樓梯）", result.destination.id);
    }

    @Test public void nearestElevatorAndExternalPlacesRetainTheirRules() throws Exception {
        NbB2DestinationResolver resolver = new NbB2DestinationResolver();
        NbB2DestinationResolver.Resolution elevator = resolver.resolve(data(), "最近的電梯");
        assertEquals(NbB2DestinationResolver.Resolution.Type.GROUP, elevator.type);
        assertEquals("電梯", elevator.group);
        NbB2DestinationResolver.Resolution library = resolver.resolve(data(), "我要去圖書館");
        assertEquals(NbB2DestinationResolver.Resolution.Type.EXTERNAL, library.type);
        assertEquals("電梯", library.external.via);
    }
}
