package com.ownProject.rigflow.editor.runtime.animation;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.Pool;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class AnimationState {
    private static final Animation emptyAnimation = new Animation("<empty>", new Array<>(0), 0.0f);
    public AnimationStateData animationStateData;
    public final Array<TrackEntry> tracks = new Array<>();
    private final Array<SkeletonEvent> events = new Array<>();
    private final EventQueue queue = new EventQueue(this);
    private final IntSet propertyIds = new IntSet();
    public boolean animationsChanged;
    private float timeScale = 1.0f;
    final Pool<TrackEntry> pool = new Pool() {
        @Override
        public Object newObject() {
            return new TrackEntry();
        }
    };

    public AnimationState(AnimationStateData data) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        this.animationStateData = data;
    }

    public final void update(float delta) {
        delta *= this.timeScale;
        int trackCount = this.tracks.size;
        for (int j = 0; j < trackCount; ++j) {
            TrackEntry current = this.tracks.get(j);
            if (current == null) continue;
            current.animationLast = current.nextAnimationLast;
            current.trackLast = current.nextTrackLast;
            float currentDelta = delta * current.timeScale;
            if (current.delay > 0.0f) {
                current.delay -= currentDelta;
                if (current.delay > 0.0f) continue;
                currentDelta = -current.delay;
                current.delay = 0.0f;
            }
            TrackEntry next = current.next;
            if (next != null) {
                float nextTime = current.trackLast - next.delay;
                if (nextTime >= 0.0f) {
                    next.delay = 0.0f;
                    next.trackTime = current.timeScale == 0.0f ? 0.0f : (nextTime / current.timeScale + delta) * next.timeScale;
                    current.trackTime += currentDelta;
                    this.setCurrent(j, next, true);
                    while (next.mixingFrom != null) {
                        next.mixTime += delta;
                        next = next.mixingFrom;
                    }
                    continue;
                }
            } else if (current.trackLast >= current.trackEnd && current.mixingFrom == null) {
                this.tracks.set(j, null);
                this.queue.end(current);
                this.disposeNext(current);
                continue;
            }
            if (current.mixingFrom != null && this.updateMixingFrom(current, delta)) {
                TrackEntry from = current.mixingFrom;
                current.mixingFrom = null;
                if (from != null) {
                    from.mixingTo = null;
                }
                while (from != null) {
                    this.queue.end(from);
                    from = from.mixingFrom;
                }
            }
            current.trackTime += currentDelta;
        }
        this.queue.drain();
    }

    private boolean updateMixingFrom(TrackEntry to, float delta) {
        TrackEntry from = to.mixingFrom;
        if (from == null) {
            return true;
        }
        boolean finished = this.updateMixingFrom(from, delta);
        from.animationLast = from.nextAnimationLast;
        from.trackLast = from.nextTrackLast;
        if (to.mixTime > 0.0f && to.mixTime >= to.mixDuration) {
            if (from.totalAlpha == 0.0f || to.mixDuration == 0.0f) {
                to.mixingFrom = from.mixingFrom;
                if (from.mixingFrom != null) {
                    from.mixingFrom.mixingTo = to;
                }
                to.interruptAlpha = from.interruptAlpha;
                this.queue.end(from);
            }
            return finished;
        }
        from.trackTime += delta * from.timeScale;
        to.mixTime += delta;
        return false;
    }

    public final boolean apply(Skeleton skeleton) {
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        if (this.animationsChanged) {
            this.updateTimelineModes();
        }
        Array<SkeletonEvent> eventList = this.events;
        boolean applied = false;
        int trackCount = this.tracks.size;
        for (int j = 0; j < trackCount; ++j) {
            TrackEntry current = this.tracks.get(j);
            if (current == null || current.delay > 0.0f) continue;
            applied = true;
            MixBlend blend = j == 0 ? MixBlend.first : current.mixBlend;
            float mix = current.alpha;
            if (current.mixingFrom != null) {
                mix *= this.applyMixingFrom(current, skeleton, blend);
            } else if (current.trackTime >= current.trackEnd && current.next == null) {
                mix = 0.0f;
            }
            float animationLast = current.animationLast;
            float animationTime = current.getAnimationTime();
            int timelineCount = current.animation.timelines.size;
            Object[] timelines = current.animation.timelines.items;
            if (j == 0 && mix == 1.0f || blend == MixBlend.add) {
                for (int k = 0; k < timelineCount; ++k) {
                    ((Timeline)timelines[k]).apply(skeleton, animationLast, animationTime, eventList, mix, blend, MixDirection.in);
                }
            } else {
                int[] timelineMode = current.timelineMode.items;
                boolean firstFrame = current.timelinesRotation.size != timelineCount << 1;
                if (firstFrame) {
                    current.timelinesRotation.setSize(timelineCount << 1);
                }
                float[] timelinesRotation = current.timelinesRotation.items;
                for (int k = 0; k < timelineCount; ++k) {
                    Timeline timeline = (Timeline)timelines[k];
                    MixBlend timelineBlend = (timelineMode[k] & 3) == 0 ? blend : MixBlend.setup;
                    if (timeline instanceof RotateTimeline) {
                        this.applyRotateTimeline((RotateTimeline)timeline, skeleton, animationTime, mix, timelineBlend, timelinesRotation, k << 1, firstFrame);
                        continue;
                    }
                    timeline.apply(skeleton, animationLast, animationTime, eventList, mix, timelineBlend, MixDirection.in);
                }
            }
            this.queueEvents(current, animationTime);
            eventList.clear();
            current.nextAnimationLast = animationTime;
            current.nextTrackLast = current.trackTime;
        }
        this.queue.drain();
        return applied;
    }

    private float applyMixingFrom(TrackEntry to, Skeleton skeleton, MixBlend blend) {
        TrackEntry from = to.mixingFrom;
        if (from.mixingFrom != null) {
            this.applyMixingFrom(from, skeleton, blend);
        }
        float mix;
        if (to.mixDuration == 0.0f) {
            mix = 1.0f;
            if (blend == MixBlend.first) {
                blend = MixBlend.setup;
            }
        } else {
            mix = to.mixTime / to.mixDuration;
            if (mix > 1.0f) {
                mix = 1.0f;
            }
            if (blend != MixBlend.first) {
                blend = from.mixBlend;
            }
        }
        Array<SkeletonEvent> eventList = mix < from.eventThreshold ? this.events : null;
        boolean attachments = mix < from.attachmentThreshold;
        boolean drawOrder = mix < from.drawOrderThreshold;
        float animationLast = from.animationLast;
        float animationTime = from.getAnimationTime();
        int timelineCount = from.animation.timelines.size;
        Object[] timelines = from.animation.timelines.items;
        float alphaHold = from.alpha * to.interruptAlpha;
        float alphaMix = alphaHold * (1.0f - mix);
        if (blend == MixBlend.add) {
            for (int j = 0; j < timelineCount; ++j) {
                ((Timeline)timelines[j]).apply(skeleton, animationLast, animationTime, eventList, alphaMix, blend, MixDirection.out);
            }
        } else {
            int[] timelineMode = from.timelineMode.items;
            Object[] timelineHoldMix = from.timelineHoldMix.items;
            boolean firstFrame = from.timelinesRotation.size != timelineCount << 1;
            if (firstFrame) {
                from.timelinesRotation.setSize(timelineCount << 1);
            }
            float[] timelinesRotation = from.timelinesRotation.items;
            from.totalAlpha = 0.0f;
            for (int j = 0; j < timelineCount; ++j) {
                Timeline timeline = (Timeline)timelines[j];
                MixDirection direction = MixDirection.out;
                MixBlend timelineBlend;
                float alpha;
                switch (timelineMode[j] & 3) {
                    case 0:
                        timelineBlend = blend;
                        if (!attachments && timeline instanceof AttachmentTimeline) {
                            if ((timelineMode[j] & 4) == 4) continue;
                            timelineBlend = MixBlend.setup;
                        }
                        if (!drawOrder && timeline instanceof DrawOrderTimeline) continue;
                        alpha = alphaMix;
                        break;
                    case 1:
                        timelineBlend = MixBlend.setup;
                        alpha = alphaMix;
                        break;
                    case 2:
                        timelineBlend = MixBlend.setup;
                        alpha = alphaHold;
                        break;
                    default:
                        timelineBlend = MixBlend.setup;
                        TrackEntry holdMix = (TrackEntry)timelineHoldMix[j];
                        alpha = alphaHold * Math.max(0.0f, 1.0f - holdMix.mixTime / holdMix.mixDuration);
                }
                from.totalAlpha += alpha;
                if (timeline instanceof RotateTimeline) {
                    this.applyRotateTimeline((RotateTimeline)timeline, skeleton, animationTime, alpha, timelineBlend, timelinesRotation, j << 1, firstFrame);
                    continue;
                }
                if (timelineBlend == MixBlend.setup) {
                    if (timeline instanceof AttachmentTimeline) {
                        if (attachments || (timelineMode[j] & 4) == 4) {
                            direction = MixDirection.in;
                        }
                    } else if (timeline instanceof DrawOrderTimeline && drawOrder) {
                        direction = MixDirection.in;
                    }
                }
                timeline.apply(skeleton, animationLast, animationTime, eventList, alpha, timelineBlend, direction);
            }
        }
        if (to.mixDuration > 0.0f) {
            this.queueEvents(from, animationTime);
        }
        this.events.clear();
        from.nextAnimationLast = animationTime;
        from.nextTrackLast = from.trackTime;
        return mix;
    }

    private void applyRotateTimeline(RotateTimeline timeline, Skeleton skeleton, float time, float alpha, MixBlend blend, float[] timelinesRotation, int rotationIndex, boolean firstFrame) {
        if (firstFrame) {
            timelinesRotation[rotationIndex] = 0.0f;
        }
        if (alpha == 1.0f) {
            timeline.apply(skeleton, 0.0f, time, null, 1.0f, blend, MixDirection.in);
            return;
        }
        Bone bone = skeleton.bones.get(timeline.boneIndex);
        if (!bone.active) {
            return;
        }
        float[] frames = timeline.frames;
        float diff;
        float r2;
        float r1;
        float lastTotal;
        if (time < frames[0]) {
            switch (blend) {
                case setup:
                    bone.rotation = bone.boneData.rotation;
                default:
                    return;
                case first: 
            }
            r1 = bone.rotation;
            r2 = bone.boneData.rotation;
        } else {
            r1 = blend == MixBlend.setup ? bone.boneData.rotation : bone.rotation;
            if (time >= frames[frames.length - 2]) {
                r2 = bone.boneData.rotation + frames[frames.length - 1];
            } else {
                int frame = Animation.binarySearch(frames, time, 2);
                diff = frames[frame - 1];
                lastTotal = frames[frame];
                time = timeline.getCurvePercent((frame >> 1) - 1, 1.0f - (time - lastTotal) / (frames[frame - 2] - lastTotal));
                r2 = frames[frame + 1] - diff;
                r2 -= (float)((16384 - (int)(16384.499999999996 - (double)(r2 / 360.0f))) * 360);
                r2 = diff + r2 * time + bone.boneData.rotation;
                r2 -= (float)((16384 - (int)(16384.499999999996 - (double)(r2 / 360.0f))) * 360);
            }
        }
        diff = r2 - r1;
        diff -= (float)((16384 - (int)(16384.499999999996 - (double)(diff / 360.0f))) * 360);
        float total;
        if (diff == 0.0f) {
            total = timelinesRotation[rotationIndex];
        } else {
            if (firstFrame) {
                lastTotal = 0.0f;
                time = diff;
            } else {
                lastTotal = timelinesRotation[rotationIndex];
                time = timelinesRotation[rotationIndex + 1];
            }
            boolean current = diff > 0.0f;
            firstFrame = lastTotal >= 0.0f;
            if (Math.signum(time) != Math.signum(diff) && Math.abs(time) <= 90.0f) {
                if (Math.abs(lastTotal) > 180.0f) {
                    lastTotal += 360.0f * Math.signum(lastTotal);
                }
                firstFrame = current;
            }
            total = diff + lastTotal - lastTotal % 360.0f;
            if (firstFrame != current) {
                total += 360.0f * Math.signum(lastTotal);
            }
            timelinesRotation[rotationIndex] = total;
        }
        timelinesRotation[rotationIndex + 1] = diff;
        bone.rotation = (r1 += total * alpha) - (float)((16384 - (int)(16384.499999999996 - (double)(r1 / 360.0f))) * 360);
    }

    private void queueEvents(TrackEntry entry, float animationTime) {
        float animationStart = entry.animationStart;
        float animationEnd = entry.animationEnd;
        float duration = animationEnd - animationStart;
        float trackLastWrapped = entry.trackLast % duration;
        Array<SkeletonEvent> eventList = this.events;
        int eventCount = eventList.size;
        int eventIndex;
        for (eventIndex = 0; eventIndex < eventCount; ++eventIndex) {
            SkeletonEvent event = eventList.get(eventIndex);
            if (event.time < trackLastWrapped) break;
            if (event.time > animationEnd) continue;
            this.queue.event(entry, event);
        }
        boolean complete;
        if (entry.loop) {
            complete = duration == 0.0f || trackLastWrapped > entry.trackTime % duration;
        } else {
            complete = animationTime >= animationEnd && entry.animationLast < animationEnd;
        }
        if (complete) {
            this.queue.complete(entry);
        }
        while (eventIndex < eventCount) {
            SkeletonEvent remainingEvent = eventList.get(eventIndex);
            if (!(remainingEvent.time < animationStart)) {
                this.queue.event(entry, eventList.get(eventIndex));
            }
            ++eventIndex;
        }
    }

    public final void clearTracks() {
        boolean oldDrainDisabled = this.queue.drainDisabled;
        this.queue.drainDisabled = true;
        int trackCount = this.tracks.size;
        for (int j = 0; j < trackCount; ++j) {
            this.clearTrack(j);
        }
        this.tracks.clear();
        this.queue.drainDisabled = oldDrainDisabled;
        this.queue.drain();
    }

    public final void clearTrack(int trackIndex) {
        if (trackIndex < 0) {
            throw new IllegalArgumentException("trackIndex must be >= 0.");
        }
        if (trackIndex >= this.tracks.size) {
            return;
        }
        TrackEntry current = this.tracks.get(trackIndex);
        if (current == null) {
            return;
        }
        this.queue.end(current);
        this.disposeNext(current);
        TrackEntry entry = current;
        TrackEntry from;
        while ((from = entry.mixingFrom) != null) {
            this.queue.end(from);
            entry.mixingFrom = null;
            entry.mixingTo = null;
            entry = from;
        }
        this.tracks.set(current.trackIndex, null);
        this.queue.drain();
    }

    private void setCurrent(int trackIndex, TrackEntry current, boolean interrupt) {
        TrackEntry from = this.expandToIndex(trackIndex);
        this.tracks.set(trackIndex, current);
        if (from != null) {
            if (interrupt) {
                this.queue.interrupt(from);
            }
            current.mixingFrom = from;
            from.mixingTo = current;
            current.mixTime = 0.0f;
            if (from.mixingFrom != null && from.mixDuration > 0.0f) {
                current.interruptAlpha *= Math.min(1.0f, from.mixTime / from.mixDuration);
            }
            FloatArray timelinesRotation = from.timelinesRotation;
            from.timelinesRotation.size = 0;
        }
        this.queue.start(current);
    }

    public final TrackEntry setAnimation(int trackIndex, String animationName, boolean loop) {
        Animation animation = this.animationStateData.skeletonData.findAnimation(animationName);
        if (animation == null) {
            throw new IllegalArgumentException("Animation not found: " + animationName);
        }
        return this.setAnimation(trackIndex, animation, loop);
    }

    public final TrackEntry setAnimation(int index, Animation animation, boolean loop) {
        if (index < 0) {
            throw new IllegalArgumentException("trackIndex must be >= 0.");
        }
        if (animation == null) {
            throw new IllegalArgumentException("animation cannot be null.");
        }
        boolean interrupt = true;
        TrackEntry current = this.expandToIndex(index);
        if (current != null) {
            if (current.nextTrackLast == -1.0f) {
                this.tracks.set(index, current.mixingFrom);
                this.queue.interrupt(current);
                this.queue.end(current);
                this.disposeNext(current);
                current = current.mixingFrom;
                interrupt = false;
            } else {
                this.disposeNext(current);
            }
        }
        TrackEntry trackEntry = this.newTrackEntry(index, animation, loop, current);
        this.setCurrent(index, trackEntry, interrupt);
        this.queue.drain();
        return trackEntry;
    }

    public final TrackEntry addAnimation(int index, Animation animation, boolean loop, float delay) {
        if (index < 0) {
            throw new IllegalArgumentException("trackIndex must be >= 0.");
        }
        if (animation == null) {
            throw new IllegalArgumentException("animation cannot be null.");
        }
        TrackEntry last = this.expandToIndex(index);
        if (last != null) {
            while (last.next != null) {
                last = last.next;
            }
        }
        TrackEntry entry = this.newTrackEntry(index, animation, loop, last);
        if (last == null) {
            this.setCurrent(index, entry, true);
            this.queue.drain();
        } else {
            last.next = entry;
            if (delay <= 0.0f) {
                float duration = last.animationEnd - last.animationStart;
                if (duration != 0.0f) {
                    delay = last.loop ? (delay += duration * (float)(1 + (int)(last.trackTime / duration))) : (delay += Math.max(duration, last.trackTime));
                    delay -= this.animationStateData.getMix(last.animation, animation);
                } else {
                    delay = last.trackTime;
                }
            }
        }
        entry.delay = delay;
        return entry;
    }

    public final TrackEntry setEmptyAnimation(int trackIndex, float mixDuration) {
        TrackEntry entry = this.setAnimation(trackIndex, emptyAnimation, false);
        entry.mixDuration = mixDuration;
        entry.trackEnd = mixDuration;
        return entry;
    }

    private TrackEntry expandToIndex(int index) {
        if (index < this.tracks.size) {
            return this.tracks.get(index);
        }
        Array<TrackEntry> trackArray = this.tracks;
        trackArray.ensureCapacity(index - trackArray.size + 1);
        this.tracks.size = index + 1;
        return null;
    }

    private TrackEntry newTrackEntry(int trackIndex, Animation animation, boolean loop, TrackEntry last) {
        TrackEntry entry = this.pool.obtain();
        entry.trackIndex = trackIndex;
        entry.animation = animation;
        entry.loop = loop;
        entry.holdPrevious = false;
        entry.eventThreshold = 0.0f;
        entry.attachmentThreshold = 0.0f;
        entry.drawOrderThreshold = 0.0f;
        entry.animationStart = 0.0f;
        entry.animationEnd = animation.duration;
        entry.animationLast = -1.0f;
        entry.nextAnimationLast = -1.0f;
        entry.delay = 0.0f;
        entry.trackTime = 0.0f;
        entry.trackLast = -1.0f;
        entry.nextTrackLast = -1.0f;
        entry.trackEnd = Float.MAX_VALUE;
        entry.timeScale = 1.0f;
        entry.alpha = 1.0f;
        entry.interruptAlpha = 1.0f;
        entry.mixTime = 0.0f;
        entry.mixDuration = last == null ? 0.0f : this.animationStateData.getMix(last.animation, animation);
        return entry;
    }

    private void disposeNext(TrackEntry entry) {
        TrackEntry next = entry.next;
        while (next != null) {
            this.queue.dispose(next);
            next = next.next;
        }
        entry.next = null;
    }

    public void updateTimelineModes() {
        this.animationsChanged = false;
        this.propertyIds.clear(2048);
        int trackCount = this.tracks.size;
        int trackIndex;
        for (trackIndex = 0; trackIndex < trackCount; ++trackIndex) {
            TrackEntry entry = this.tracks.get(trackIndex);
            if (entry == null) continue;
            while (entry.mixingFrom != null) {
                entry = entry.mixingFrom;
            }
            do {
                if (entry.mixingTo != null && entry.mixBlend == MixBlend.add) continue;
                TrackEntry to = entry.mixingTo;
                Object[] timelines = entry.animation.timelines.items;
                int timelinesCount = entry.animation.timelines.size;
                int[] timelineMode = entry.timelineMode.setSize(timelinesCount);
                entry.timelineHoldMix.clear();
                Object[] holdMix = entry.timelineHoldMix.setSize(timelinesCount);
                IntSet propertyIdSet = this.propertyIds;
                int timelineIndex;
                if (to != null && to.holdPrevious) {
                    for (timelineIndex = 0; timelineIndex < timelinesCount; ++timelineIndex) {
                        propertyIdSet.add(((Timeline)timelines[timelineIndex]).getPropertyId());
                        timelineMode[timelineIndex] = 2;
                    }
                } else {
                    timelineModes: for (timelineIndex = 0; timelineIndex < timelinesCount; ++timelineIndex) {
                        Timeline timeline = (Timeline)timelines[timelineIndex];
                        int propertyId = timeline.getPropertyId();
                        if (!propertyIdSet.add(propertyId)) {
                            timelineMode[timelineIndex] = 0;
                            continue;
                        }
                        if (to == null || timeline instanceof AttachmentTimeline || timeline instanceof DrawOrderTimeline || timeline instanceof EventTimeline || !this.hasTimeline(to, propertyId)) {
                            timelineMode[timelineIndex] = 1;
                            continue;
                        }
                        TrackEntry trackEntry = to.mixingTo;
                        while (trackEntry != null) {
                            if (!this.hasTimeline(trackEntry, propertyId)) {
                                if (!(trackEntry.mixDuration > 0.0f)) break;
                                timelineMode[timelineIndex] = 3;
                                holdMix[timelineIndex] = trackEntry;
                                continue timelineModes;
                            }
                            trackEntry = trackEntry.mixingTo;
                        }
                        timelineMode[timelineIndex] = 2;
                    }
                }
            } while ((entry = entry.mixingTo) != null);
        }
        this.propertyIds.clear(2048);
        for (trackIndex = this.tracks.size - 1; trackIndex >= 0; --trackIndex) {
            TrackEntry trackEntry = this.tracks.get(trackIndex);
            while (trackEntry != null) {
                Object[] timelines = trackEntry.animation.timelines.items;
                int timelineCount = trackEntry.animation.timelines.size;
                int[] modes = trackEntry.timelineMode.items;
                IntSet propertyIds = this.propertyIds;
                for (int j = 0; j < timelineCount; ++j) {
                    if (!(timelines[j] instanceof AttachmentTimeline)) continue;
                    AttachmentTimeline attachmentTimeline = (AttachmentTimeline)timelines[j];
                    if (propertyIds.add(attachmentTimeline.slotIndex)) continue;
                    modes[j] |= 4;
                }
                trackEntry = trackEntry.mixingFrom;
            }
        }
    }

    private boolean hasTimeline(TrackEntry entry, int propertyId) {
        Object[] timelines = entry.animation.timelines.items;
        int timelineCount = entry.animation.timelines.size;
        for (int j = 0; j < timelineCount; ++j) {
            if (((Timeline)timelines[j]).getPropertyId() != propertyId) continue;
            return true;
        }
        return false;
    }

    public final TrackEntry getCurrent(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("trackIndex must be >= 0.");
        }
        if (index >= this.tracks.size) {
            return null;
        }
        return this.tracks.get(index);
    }

    public final AnimationStateData getData() {
        return this.animationStateData;
    }

    public String toString() {
        StringBuilder stringBuilder = new StringBuilder(64);
        int trackCount = this.tracks.size;
        for (int j = 0; j < trackCount; ++j) {
            TrackEntry entry = this.tracks.get(j);
            if (entry == null) continue;
            if (stringBuilder.length() > 0) {
                stringBuilder.append(", ");
            }
            stringBuilder.append(entry.toString());
        }
        if (stringBuilder.length() == 0) {
            return "<none>";
        }
        return stringBuilder.toString();
    }
}

