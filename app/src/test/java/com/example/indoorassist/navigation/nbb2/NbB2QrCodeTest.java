package com.example.indoorassist.navigation.nbb2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

public class NbB2QrCodeTest {
    private static NbB2QrCodeData qrCodes;
    private static NbB2GridAStar planner;

    @BeforeClass public static void loadAssets() throws Exception {
        File root = new File("src/main/assets/data/maps/nb-b2");
        qrCodes = new NbB2QrCodeParser().parse(new String(Files.readAllBytes(
                new File(root, "qr-codes.json").toPath()), StandardCharsets.UTF_8));
        NbB2DestinationData destinations = new NbB2DestinationParser().parse(new String(Files.readAllBytes(
                new File(root, "destinations-confirmed.json").toPath()), StandardCharsets.UTF_8));
        NbB2PngLuminanceDecoder.Image image = NbB2PngLuminanceDecoder.decode(Files.readAllBytes(
                new File(root, "nb2f-grid-draw.png").toPath()));
        planner = new NbB2GridAStar(NbB2GridMap.fromLuminance(image.width, image.height, image.luminance), destinations);
    }

    @Test public void allTwentyFourConfirmedPayloadsResolveAndForeignValuesDoNot() {
        assertEquals(24, qrCodes.codes.size());
        for (NbB2QrCode code : qrCodes.codes) assertEquals(code.code, qrCodes.resolvePayload(code.payload).code);
        assertNull(qrCodes.resolvePayload("IA1|NB-2F|Q01|4.64|0.50|0"));
        assertNull(qrCodes.resolvePayload("IA1|NB-B2|Q99|4.64|0.50|0"));
        assertNull(qrCodes.resolvePayload("Q01"));
    }

    @Test public void q01UsesItsConfirmedStartAndMatchesConferenceReferenceLength() {
        NbB2QrCode q01 = qrCodes.resolvePayload("IA1|NB-B2|Q01|4.64|0.50|0");
        NbB2Route route = planner.route("國際會議廳入口（樓梯）", q01.x, q01.y);
        assertNotNull(route);
        assertTrue("length=" + route.lengthM, Math.abs(route.lengthM - 38d) <= 1.5d);
    }

    @Test public void q14FacingWestPrependsTurningGuidance() {
        NbB2QrCode q14 = qrCodes.resolvePayload("IA1|NB-B2|Q14|0.50|1.70|270");
        NbB2Route route = planner.route("國際會議廳入口（樓梯）", q14.x, q14.y);
        List<String> guidance = NbB2LandmarkGuidance.withInitialHeading(route, q14.yawDeg);
        assertNotNull(route);
        assertTrue(guidance.get(0), guidance.get(0).startsWith("稍微向")
                || guidance.get(0).startsWith("向左轉")
                || guidance.get(0).startsWith("向右轉")
                || guidance.get(0).startsWith("向後轉"));
    }
}
