package com.example.indoorassist.navigation.nbb2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable QR source data and exact-payload lookup. */
public final class NbB2QrCodeData {
    public final List<NbB2QrCode> codes;

    public NbB2QrCodeData(List<NbB2QrCode> codes) {
        this.codes = Collections.unmodifiableList(new ArrayList<>(codes));
    }

    /** Payloads are a whitelist: malformed or other-building QR values never become a start. */
    public NbB2QrCode resolvePayload(String scannedPayload) {
        if (scannedPayload == null) return null;
        String value = scannedPayload.trim();
        for (NbB2QrCode code : codes) if (code.payload.equals(value)) return code;
        return null;
    }
}
