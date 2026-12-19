package com.ownProject.rigflow.editor.runtime.animation;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Pool.Poolable;

public final class TrackEntry implements Poolable {
    public Animation animation;
    public TrackEntry next;
    public TrackEntry mixingFrom;
    public TrackEntry mixingTo;
    public int trackIndex;
    public boolean loop;
    public boolean holdPrevious;
    float eventThreshold;
    float attachmentThreshold;
    float drawOrderThreshold;
    public float animationStart;
    public float animationEnd;
    float animationLast;
    float nextAnimationLast;
    float delay;
    public float trackTime;
    float trackLast;
    float nextTrackLast;
    float trackEnd;
    float timeScale;
    public float alpha;
    float mixTime;
    public float mixDuration;
    float interruptAlpha;
    float totalAlpha;
    public MixBlend mixBlend = MixBlend.replace;
    public final IntArray timelineMode = new IntArray();
    final Array<TrackEntry> timelineHoldMix = new Array<>();
    public final FloatArray timelinesRotation = new FloatArray();

    @Override
    public void reset() {
        this.next = null;
        this.mixingFrom = null;
        this.mixingTo = null;
        this.animation = null;
        this.timelineMode.size = 0;
        this.timelineHoldMix.clear();
        this.timelinesRotation.size = 0;
    }

    public float getAnimationTime() {
        if (this.loop) {
            float duration = this.animationEnd - this.animationStart;
            if (duration == 0.0f) {
                return this.animationStart;
            }
            return this.trackTime % duration + this.animationStart;
        }
        return Math.min(this.trackTime + this.animationStart, this.animationEnd);
    }

    public String toString() {
        return this.animation == null ? "<none>" : this.animation.name;
    }
}

