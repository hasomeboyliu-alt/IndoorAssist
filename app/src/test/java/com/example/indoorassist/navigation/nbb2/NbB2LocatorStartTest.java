package com.example.indoorassist.navigation.nbb2;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** QR and landmark starts deliberately expose the same coordinate/yaw contract to navigation. */
public class NbB2LocatorStartTest {
    @Test public void qrAndLandmarkStartsUseTheSameCoordinateContract() {
        NbB2LocatorStart qr = new NbB2LocatorStart(NbB2LocatorStart.Type.QR, "NB201-W", 4.64, .50, 0d);
        NbB2LocatorStart landmark = new NbB2LocatorStart(NbB2LocatorStart.Type.LANDMARK, "P031", 65.8, 3.4, 0d);
        assertEquals(NbB2LocatorStart.Type.QR, qr.type);
        assertEquals(NbB2LocatorStart.Type.LANDMARK, landmark.type);
        assertEquals(4.64, qr.x, 0d);
        assertEquals(3.4, landmark.y, 0d);
    }

    @Test public void missingLandmarkYawFallsBackToNorthFacingZero() {
        assertEquals(0d, NbB2LocatorStart.safeYaw(null), 0d);
        assertEquals(0d, NbB2LocatorStart.safeYaw(Double.NaN), 0d);
        assertEquals(123d, NbB2LocatorStart.safeYaw(123d), 0d);
    }
}
