package com.example.indoorassist.navigation.nbb2;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Strict parser for the signed-in-project NB B2 QR start list. */
public final class NbB2QrCodeParser {
    public NbB2QrCodeData parse(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        if (!"IA1|NB-B2|<code>|<x>|<y>|<yaw>".equals(root.getString("format"))) {
            throw new IllegalArgumentException("不支援的 NB B2 QR 格式。");
        }
        JSONArray input = root.getJSONArray("codes");
        List<NbB2QrCode> codes = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        Set<String> payloads = new HashSet<>();
        for (int i = 0; i < input.length(); i++) {
            JSONObject item = input.getJSONObject(i);
            String code = item.getString("code");
            String payload = item.getString("payload");
            if (!ids.add(code) || !payloads.add(payload) || !isExpectedPayload(code, payload)) {
                throw new IllegalArgumentException("QR 資料重複或格式不符：" + code);
            }
            codes.add(new NbB2QrCode(code, item.getString("destination_id"), item.getString("name"),
                    item.getDouble("x"), item.getDouble("y"), item.getDouble("yaw"), payload));
        }
        if (root.getInt("count") != codes.size()) throw new IllegalArgumentException("QR count 不一致。");
        return new NbB2QrCodeData(codes);
    }

    private boolean isExpectedPayload(String code, String payload) {
        String[] parts = payload.split("\\|", -1);
        return parts.length == 6 && "IA1".equals(parts[0]) && "NB-B2".equals(parts[1]) && code.equals(parts[2]);
    }
}
