package com.ownProject.rigflow.editor.lipsync;

import java.util.Locale;

/**
 * Single timed lip-sync mouth cue using standard Rhubarb-compatible viseme codes (A-H, X).
 * Provides normalized mouth openness and form values suitable for puppet/VTuber parameter drivers.
 */
public record MouthCue(float startSec, float endSec, String viseme) {
    public MouthCue {
        startSec = Math.max(0.0f, Float.isFinite(startSec) ? startSec : 0.0f);
        endSec = Float.isFinite(endSec) ? Math.max(startSec, endSec) : startSec;
        viseme = normalizeViseme(viseme);
    }

    public static String normalizeViseme(String raw) {
        if (raw == null || raw.isBlank()) {
            return "X";
        }
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (code.length() > 1) {
            code = code.substring(0, 1);
        }
        return switch (code) {
            case "A", "B", "C", "D", "E", "F", "G", "H", "X" -> code;
            default -> "X";
        };
    }

    public float durationSec() {
        return Math.max(0.0f, this.endSec - this.startSec);
    }

    public boolean containsTime(float timeSec) {
        return timeSec >= this.startSec && timeSec < this.endSec;
    }

    /** Normalized vertical mouth opening in [0, 1] (maps directly to ParamMouthOpenY). */
    public float mouthOpenAmount() {
        return switch (this.viseme) {
            case "A", "X" -> 0.0f;
            case "G" -> 0.2f;
            case "F" -> 0.35f;
            case "B" -> 0.4f;
            case "H" -> 0.55f;
            case "E" -> 0.65f;
            case "C" -> 0.72f;
            case "D" -> 1.0f;
            default -> 0.0f;
        };
    }

    /** Normalized mouth width/shape in [-1, 1] (-1 = rounded/puckered, +1 = wide/smiling). */
    public float mouthFormAmount() {
        return switch (this.viseme) {
            case "F" -> -0.9f;
            case "E" -> -0.55f;
            case "G" -> -0.15f;
            case "A", "X" -> 0.0f;
            case "H" -> 0.1f;
            case "D" -> 0.25f;
            case "C" -> 0.45f;
            case "B" -> 0.6f;
            default -> 0.0f;
        };
    }
}
