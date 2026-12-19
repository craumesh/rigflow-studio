package com.ownProject.rigflow.editor.lipsync;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure-Java importer/serializer for Rhubarb Lip Sync JSON and TSV cue sheets.
 */
public final class RhubarbLipSyncImporter {
    private static final float DEFAULT_TAIL_DURATION_SEC = 0.15f;

    private RhubarbLipSyncImporter() {}

    public static List<MouthCue> parseAuto(String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }
        String trimmed = content.trim();
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return parseJson(trimmed);
        }
        return parseTsv(trimmed);
    }

    public static List<MouthCue> parseJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        JsonValue root = new JsonReader().parse(json);
        JsonValue arr = root.isArray() ? root : root.get("mouthCues");
        if (arr == null || !arr.isArray()) {
            return List.of();
        }
        List<MouthCue> cues = new ArrayList<>();
        for (JsonValue item = arr.child; item != null; item = item.next) {
            float start = item.getFloat("start", 0.0f);
            float end = item.getFloat("end", start);
            String value = item.getString("value", "X");
            cues.add(new MouthCue(start, end, value));
        }
        cues.sort(Comparator.comparingDouble(MouthCue::startSec));
        return cues;
    }

    public static List<MouthCue> parseTsv(String tsv) {
        if (tsv == null || tsv.isBlank()) {
            return List.of();
        }
        List<String[]> rows = new ArrayList<>();
        String[] lines = tsv.split("\\R");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String[] cols = trimmed.split("[\\t ]+");
            if (cols.length >= 2) {
                rows.add(cols);
            }
        }
        List<MouthCue> cues = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            String[] cols = rows.get(i);
            float start = parseFloatSafe(cols[0], 0.0f);
            if (cols.length >= 3 && looksNumeric(cols[1])) {
                float end = parseFloatSafe(cols[1], start);
                cues.add(new MouthCue(start, end, cols[2]));
            } else {
                float nextStart = (i + 1 < rows.size())
                        ? parseFloatSafe(rows.get(i + 1)[0], start + DEFAULT_TAIL_DURATION_SEC)
                        : start + DEFAULT_TAIL_DURATION_SEC;
                cues.add(new MouthCue(start, Math.max(start, nextStart), cols[1]));
            }
        }
        cues.sort(Comparator.comparingDouble(MouthCue::startSec));
        return cues;
    }

    public static String toJson(List<MouthCue> cues) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"mouthCues\":[");
        if (cues != null) {
            for (int i = 0; i < cues.size(); i++) {
                if (i > 0) sb.append(',');
                MouthCue cue = cues.get(i);
                sb.append("{\"start\":").append(cue.startSec())
                        .append(",\"end\":").append(cue.endSec())
                        .append(",\"value\":\"").append(cue.viseme()).append("\"}");
            }
        }
        sb.append("]}");
        return sb.toString();
    }

    public static MouthCue sampleAt(List<MouthCue> cues, float timeSec) {
        if (cues == null || cues.isEmpty()) {
            return new MouthCue(0.0f, 0.0f, "X");
        }
        for (MouthCue cue : cues) {
            if (cue.containsTime(timeSec)) {
                return cue;
            }
        }
        MouthCue last = cues.get(cues.size() - 1);
        if (timeSec >= last.endSec()) {
            return new MouthCue(last.endSec(), timeSec, "X");
        }
        return new MouthCue(0.0f, timeSec, "X");
    }

    private static float parseFloatSafe(String token, float fallback) {
        try {
            return Float.parseFloat(token);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static boolean looksNumeric(String token) {
        try {
            Float.parseFloat(token);
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }
}
