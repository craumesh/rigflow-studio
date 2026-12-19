package com.ownProject.rigflow.editor.nla;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Layered NLA track holding ordered {@link NlaClip}s with mute, solo, and track weight controls.
 */
public final class NlaTrack {
    public final String id;
    public String name;
    public boolean muted;
    public boolean solo;
    public float trackWeight = 1.0f;
    public final List<NlaClip> clips = new ArrayList<>();

    public NlaTrack(String id, String name) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = (name == null || name.isBlank()) ? "Track" : name.trim();
    }

    public void addClip(NlaClip clip) {
        if (clip == null) {
            return;
        }
        this.clips.removeIf(c -> c.id().equals(clip.id()));
        this.clips.add(clip);
        this.clips.sort(Comparator.comparingDouble(NlaClip::startTimeSec));
    }

    public boolean removeClip(String clipId) {
        return clipId != null && this.clips.removeIf(c -> c.id().equals(clipId));
    }

    public float endTimeSec() {
        float max = 0.0f;
        for (NlaClip c : this.clips) {
            max = Math.max(max, c.endTimeSec());
        }
        return max;
    }
}
