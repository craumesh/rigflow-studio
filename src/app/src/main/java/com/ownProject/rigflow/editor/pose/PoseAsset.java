package com.ownProject.rigflow.editor.pose;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Serializable reusable pose asset containing per-bone local transform snapshots.
 */
public record PoseAsset(
        String id,
        String name,
        String category,
        long createdAtMs,
        List<BonePoseEntry> entries) {

    public PoseAsset {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        category = (category == null || category.isBlank()) ? "General" : category.trim();
        entries = entries == null ? List.of() : List.copyOf(entries);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        appendJsonObject(sb, this);
        return sb.toString();
    }

    public static PoseAsset fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Pose JSON must not be blank");
        }
        JsonValue root = new JsonReader().parse(json);
        return parseObject(root);
    }

    public static String toJsonArray(List<PoseAsset> assets) {
        StringBuilder sb = new StringBuilder(Math.max(64, assets.size() * 160));
        sb.append("[\n");
        for (int i = 0; i < assets.size(); i++) {
            if (i > 0) {
                sb.append(",\n");
            }
            appendJsonObject(sb, assets.get(i));
        }
        sb.append("\n]");
        return sb.toString();
    }

    public static List<PoseAsset> fromJsonArray(String json) {
        List<PoseAsset> out = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return out;
        }
        JsonValue arr = new JsonReader().parse(json);
        if (arr == null) {
            return out;
        }
        if (arr.isObject()) {
            out.add(parseObject(arr));
            return out;
        }
        for (JsonValue item = arr.child; item != null; item = item.next) {
            out.add(parseObject(item));
        }
        return out;
    }

    private static void appendJsonObject(StringBuilder sb, PoseAsset asset) {
        sb.append("{\"id\":\"").append(escape(asset.id)).append('"')
                .append(",\"name\":\"").append(escape(asset.name)).append('"')
                .append(",\"category\":\"").append(escape(asset.category)).append('"')
                .append(",\"createdAtMs\":").append(asset.createdAtMs)
                .append(",\"entries\":[");
        for (int i = 0; i < asset.entries.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            BonePoseEntry e = asset.entries.get(i);
            sb.append("{\"bone\":\"").append(escape(e.boneName())).append('"')
                    .append(",\"x\":").append(e.x())
                    .append(",\"y\":").append(e.y())
                    .append(",\"rot\":").append(e.rotation())
                    .append(",\"sx\":").append(e.scaleX())
                    .append(",\"sy\":").append(e.scaleY())
                    .append(",\"shx\":").append(e.shearX())
                    .append(",\"shy\":").append(e.shearY())
                    .append('}');
        }
        sb.append("]}");
    }

    private static PoseAsset parseObject(JsonValue obj) {
        String id = obj.getString("id", "");
        String name = obj.getString("name", "Pose");
        String category = obj.getString("category", "General");
        long createdAtMs = obj.getLong("createdAtMs", 0L);
        List<BonePoseEntry> entries = new ArrayList<>();
        JsonValue arr = obj.get("entries");
        if (arr != null) {
            for (JsonValue e = arr.child; e != null; e = e.next) {
                entries.add(new BonePoseEntry(
                        e.getString("bone", ""),
                        e.getFloat("x", 0.0f),
                        e.getFloat("y", 0.0f),
                        e.getFloat("rot", 0.0f),
                        e.getFloat("sx", 1.0f),
                        e.getFloat("sy", 1.0f),
                        e.getFloat("shx", 0.0f),
                        e.getFloat("shy", 0.0f)));
            }
        }
        return new PoseAsset(id, name, category, createdAtMs, entries);
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
