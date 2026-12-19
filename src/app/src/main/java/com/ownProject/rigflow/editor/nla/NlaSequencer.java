package com.ownProject.rigflow.editor.nla;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Multi-track Non-Linear Animation (NLA) sequencer supporting solo/mute tracks,
 * smooth crossfade envelopes, additive layering, scalar evaluation, and JSON round-trip.
 */
public final class NlaSequencer {
    public record EvaluatedClipSample(
            String trackId,
            NlaClip clip,
            float localTimeSec,
            float effectiveWeight) {}

    private final List<NlaTrack> tracks = new ArrayList<>();

    public void addTrack(NlaTrack track) {
        if (track != null) {
            this.tracks.removeIf(t -> t.id.equals(track.id));
            this.tracks.add(track);
        }
    }

    public boolean removeTrack(String trackId) {
        return trackId != null && this.tracks.removeIf(t -> t.id.equals(trackId));
    }

    public List<NlaTrack> tracks() {
        return new ArrayList<>(this.tracks);
    }

    public void clear() {
        this.tracks.clear();
    }

    public float totalDurationSec() {
        float max = 0.0f;
        for (NlaTrack t : this.tracks) {
            max = Math.max(max, t.endTimeSec());
        }
        return max;
    }

    public List<EvaluatedClipSample> evaluateAt(float timeSec, Map<String, Float> sourceDurations) {
        boolean anySolo = this.tracks.stream().anyMatch(t -> t.solo);
        List<EvaluatedClipSample> samples = new ArrayList<>();
        for (NlaTrack track : this.tracks) {
            if (track.muted || (anySolo && !track.solo)) {
                continue;
            }
            float tw = Math.max(0.0f, Math.min(1.0f, track.trackWeight));
            if (tw <= 1.0E-5f) {
                continue;
            }
            for (NlaClip clip : track.clips) {
                float cw = clip.effectiveWeight(timeSec) * tw;
                if (cw <= 1.0E-5f) {
                    continue;
                }
                float srcDur = sourceDurations != null
                        ? sourceDurations.getOrDefault(clip.animationName(), clip.clipDurationSec())
                        : clip.clipDurationSec();
                float local = clip.sampleLocalTime(timeSec, srcDur);
                samples.add(new EvaluatedClipSample(track.id, clip, local, cw));
            }
        }
        return samples;
    }

    /** Evaluates a layered scalar channel across active NLA clips (override + additive). */
    public float evaluateScalar(
            float timeSec,
            float baseValue,
            Map<String, Float> sourceDurations,
            BiFunction<String, Float, Float> channelSampler) {
        float value = baseValue;
        for (EvaluatedClipSample s : evaluateAt(timeSec, sourceDurations)) {
            float sample = channelSampler.apply(s.clip().animationName(), s.localTimeSec());
            if (s.clip().mixMode() == NlaClip.MixMode.ADDITIVE) {
                value += sample * s.effectiveWeight();
            } else {
                value = value + (sample - value) * s.effectiveWeight();
            }
        }
        return value;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"tracks\":[");
        for (int ti = 0; ti < this.tracks.size(); ti++) {
            if (ti > 0) sb.append(',');
            NlaTrack t = this.tracks.get(ti);
            sb.append("{\"id\":\"").append(escape(t.id)).append('"')
                    .append(",\"name\":\"").append(escape(t.name)).append('"')
                    .append(",\"muted\":").append(t.muted)
                    .append(",\"solo\":").append(t.solo)
                    .append(",\"weight\":").append(t.trackWeight)
                    .append(",\"clips\":[");
            for (int ci = 0; ci < t.clips.size(); ci++) {
                if (ci > 0) sb.append(',');
                NlaClip c = t.clips.get(ci);
                sb.append("{\"id\":\"").append(escape(c.id())).append('"')
                        .append(",\"animation\":\"").append(escape(c.animationName())).append('"')
                        .append(",\"start\":").append(c.startTimeSec())
                        .append(",\"duration\":").append(c.clipDurationSec())
                        .append(",\"scale\":").append(c.timeScale())
                        .append(",\"blendIn\":").append(c.blendInSec())
                        .append(",\"blendOut\":").append(c.blendOutSec())
                        .append(",\"weight\":").append(c.weight())
                        .append(",\"loop\":").append(c.loop())
                        .append(",\"mix\":\"").append(c.mixMode().name()).append("\"}");
            }
            sb.append("]}");
        }
        sb.append("]}");
        return sb.toString();
    }

    public static NlaSequencer fromJson(String json) {
        NlaSequencer seq = new NlaSequencer();
        JsonValue root = new JsonReader().parse(json);
        JsonValue tracks = root.get("tracks");
        if (tracks != null && tracks.isArray()) {
            for (JsonValue tn = tracks.child; tn != null; tn = tn.next) {
                NlaTrack t = new NlaTrack(tn.getString("id", ""), tn.getString("name", "Track"));
                t.muted = tn.getBoolean("muted", false);
                t.solo = tn.getBoolean("solo", false);
                t.trackWeight = tn.getFloat("weight", 1.0f);
                JsonValue clips = tn.get("clips");
                if (clips != null && clips.isArray()) {
                    for (JsonValue cn = clips.child; cn != null; cn = cn.next) {
                        t.addClip(new NlaClip(
                                cn.getString("id", ""),
                                cn.getString("animation", "anim"),
                                cn.getFloat("start", 0.0f),
                                cn.getFloat("duration", 1.0f),
                                cn.getFloat("scale", 1.0f),
                                cn.getFloat("blendIn", 0.0f),
                                cn.getFloat("blendOut", 0.0f),
                                cn.getFloat("weight", 1.0f),
                                cn.getBoolean("loop", false),
                                NlaClip.MixMode.valueOf(cn.getString("mix", "OVERRIDE"))));
                    }
                }
                seq.addTrack(t);
            }
        }
        return seq;
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
