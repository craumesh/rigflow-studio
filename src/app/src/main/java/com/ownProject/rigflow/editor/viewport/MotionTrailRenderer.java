package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.MathUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Renders anti-aliased motion arc trails, per-frame spacing dots, velocity heat colors,
 * and keyframe diamond markers for selected bones using the skeleton's preview state.
 */
public final class MotionTrailRenderer {
    public record TrailSample(float frame, float x, float y, float speed, boolean isKeyframe, boolean isCurrent) {}

    private static final int MAX_TRACKED_BONES = 8;
    private static final Color COL_SLOW = new Color(0x38BDF8FF);
    private static final Color COL_MID = new Color(0x2DD4BFFF);
    private static final Color COL_FAST = new Color(0xF59E0BFF);
    private static final Color COL_PEAK = new Color(0xF43F5EFF);

    private final Color tmpColor = new Color();
    private final Color tmpNextColor = new Color();

    public static Color computeVelocityColor(float speed, float maxSpeed, Color out) {
        float t = maxSpeed > 0.0001f ? MathUtils.clamp(speed / maxSpeed, 0.0f, 1.0f) : 0.0f;
        if (t < 0.33f) {
            out.set(COL_SLOW).lerp(COL_MID, t / 0.33f);
        } else if (t < 0.66f) {
            out.set(COL_MID).lerp(COL_FAST, (t - 0.33f) / 0.33f);
        } else {
            out.set(COL_FAST).lerp(COL_PEAK, (t - 0.66f) / 0.34f);
        }
        return out;
    }

    public static Set<Integer> collectBoneKeyframeFrames(AnimationModel animation, BoneModel bone, boolean includeAncestors) {
        Set<Integer> keyFrames = new HashSet<>();
        if (animation == null || bone == null || animation.timelineGroups == null) {
            return keyFrames;
        }
        Set<Object> targets = new HashSet<>();
        BoneModel cursor = bone;
        while (cursor != null) {
            targets.add(cursor);
            if (!includeAncestors) {
                break;
            }
            cursor = cursor.parent;
        }
        for (int g = 0; g < animation.timelineGroups.size; g++) {
            TimelineGroupModel group = animation.timelineGroups.get(g);
            if (group == null || group.timelines == null) {
                continue;
            }
            if (group.bone != null && !targets.contains(group.bone)) {
                continue;
            }
            for (int t = 0; t < group.timelines.size; t++) {
                TimelineModel timeline = group.timelines.get(t);
                if (timeline == null || timeline.keys == null) {
                    continue;
                }
                for (int k = 0; k < timeline.keys.size; k++) {
                    AnimationKey key = timeline.keys.get(k);
                    if (key != null) {
                        keyFrames.add(Math.round(key.time));
                    }
                }
            }
        }
        return keyFrames;
    }

    public static List<TrailSample> sampleBoneTrail(
            SkeletonModel skeleton,
            BoneModel bone,
            AnimationModel animation,
            float currentFrame,
            int framesBefore,
            int framesAfter,
            float sampleStep,
            boolean trackTip) {
        List<TrailSample> samples = new ArrayList<>();
        if (skeleton == null || bone == null || animation == null || skeleton.previewSkeleton == null) {
            return samples;
        }
        float step = Math.max(0.25f, sampleStep);
        float maxFrame = Math.max(animation.getLastKeyTime(), currentFrame);
        float start = Math.max(0.0f, currentFrame - framesBefore);
        float end = Math.min(maxFrame, currentFrame + framesAfter);
        if (end <= start) {
            return samples;
        }

        Set<Integer> keyFrames = collectBoneKeyframeFrames(animation, bone, true);
        List<float[]> raw = new ArrayList<>();
        for (float f = start; f <= end + 0.001f; f += step) {
            float clamped = Math.min(f, end);
            skeleton.previewSkeleton.setPosition(0.0f, 0.0f);
            skeleton.previewSkeleton.setToSetupPose();
            animation.applyAtFrame(clamped, false, skeleton.previewSkeleton);
            float wx = bone.previewBone.worldX;
            float wy = bone.previewBone.worldY;
            if (trackTip && bone.length > 1.0f) {
                wx += bone.length * bone.previewBone.a;
                wy += bone.length * bone.previewBone.c;
            }
            raw.add(new float[]{clamped, wx, wy});
            if (clamped >= end) {
                break;
            }
        }

        for (int i = 0; i < raw.size(); i++) {
            float[] curr = raw.get(i);
            float speed = 0.0f;
            if (i > 0) {
                float[] prev = raw.get(i - 1);
                float dx = curr[1] - prev[1];
                float dy = curr[2] - prev[2];
                float dt = Math.max(0.001f, curr[0] - prev[0]);
                speed = (float) Math.hypot(dx, dy) / dt;
            }
            boolean isKey = keyFrames.contains(Math.round(curr[0]));
            boolean isCurrent = Math.abs(curr[0] - currentFrame) <= step * 0.51f;
            samples.add(new TrailSample(curr[0], curr[1], curr[2], speed, isKey, isCurrent));
        }
        return samples;
    }

    public void render(LineRenderer lineRenderer, OrthographicCamera camera) {
        if (!MotionTrailSettings.isEnabled()
                || EditorGlobals.editor == null
                || !EditorGlobals.editor.animateMode
                || EditorGlobals.editor.project == null
                || EditorGlobals.ui == null
                || EditorGlobals.ui.dopesheet == null
                || EditorGlobals.whiteRegion == null
                || lineRenderer == null
                || camera == null) {
            return;
        }

        List<BoneModel> selectedBones = new ArrayList<>(MAX_TRACKED_BONES);
        for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
            if (item instanceof BoneModel bone && bone.skeleton != null && bone.skeleton.visible) {
                selectedBones.add(bone);
                if (selectedBones.size() >= MAX_TRACKED_BONES) {
                    break;
                }
            }
        }
        if (selectedBones.isEmpty()) {
            return;
        }

        float currentFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        int before = MotionTrailSettings.getFramesBefore();
        int after = MotionTrailSettings.getFramesAfter();
        float step = MotionTrailSettings.getSampleStep();
        boolean trackTip = MotionTrailSettings.isTrackTip();
        boolean heat = MotionTrailSettings.isShowVelocityHeat();
        boolean showKeys = MotionTrailSettings.isShowKeyframeDiamonds();
        float zoom = Math.max(0.05f, camera.zoom);
        float maxRange = Math.max(1.0f, Math.max(before, after));

        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        lineRenderer.begin();
        try {
            for (BoneModel bone : selectedBones) {
                AnimationModel anim = bone.skeleton.getSelectedAnimation(true);
                if (anim == null) {
                    continue;
                }
                List<TrailSample> samples = sampleBoneTrail(bone.skeleton, bone, anim, currentFrame, before, after, step, trackTip);
                if (samples.size() < 2) {
                    continue;
                }
                float maxSpeed = 0.0f;
                for (TrailSample s : samples) {
                    if (s.speed() > maxSpeed) {
                        maxSpeed = s.speed();
                    }
                }

                for (int i = 0; i < samples.size() - 1; i++) {
                    TrailSample a = samples.get(i);
                    TrailSample b = samples.get(i + 1);
                    float fade = 1.0f - MathUtils.clamp(Math.abs(b.frame() - currentFrame) / maxRange, 0.0f, 1.0f) * 0.72f;
                    if (heat) {
                        computeVelocityColor(b.speed(), maxSpeed, this.tmpColor);
                    } else {
                        this.tmpColor.set(COL_SLOW);
                    }
                    this.tmpColor.a = 0.88f * fade;
                    lineRenderer.setColor(this.tmpColor);
                    lineRenderer.drawLine(a.x(), a.y(), b.x(), b.y(), 2.2f, false);
                }

                float dotSize = 4.0f * zoom;
                float keySize = 7.5f * zoom;
                for (TrailSample s : samples) {
                    float fade = 1.0f - MathUtils.clamp(Math.abs(s.frame() - currentFrame) / maxRange, 0.0f, 1.0f) * 0.65f;
                    if (s.isCurrent()) {
                        this.tmpNextColor.set(Color.WHITE);
                        this.tmpNextColor.a = 0.98f;
                        lineRenderer.setColor(this.tmpNextColor);
                        lineRenderer.draw(EditorGlobals.whiteRegion, s.x() - keySize * 0.55f, s.y() - keySize * 0.55f,
                                keySize * 0.55f, keySize * 0.55f, keySize * 1.1f, keySize * 1.1f, 1.0f, 1.0f, 45.0f);
                    } else if (showKeys && s.isKeyframe()) {
                        this.tmpNextColor.set(COL_FAST);
                        this.tmpNextColor.a = 0.95f * fade;
                        lineRenderer.setColor(this.tmpNextColor);
                        lineRenderer.draw(EditorGlobals.whiteRegion, s.x() - keySize * 0.5f, s.y() - keySize * 0.5f,
                                keySize * 0.5f, keySize * 0.5f, keySize, keySize, 1.0f, 1.0f, 45.0f);
                    } else {
                        if (heat) {
                            computeVelocityColor(s.speed(), maxSpeed, this.tmpNextColor);
                        } else {
                            this.tmpNextColor.set(COL_SLOW);
                        }
                        this.tmpNextColor.a = 0.85f * fade;
                        lineRenderer.setColor(this.tmpNextColor);
                        lineRenderer.draw(EditorGlobals.whiteRegion, s.x() - dotSize * 0.5f, s.y() - dotSize * 0.5f, dotSize, dotSize);
                    }
                }
            }
        } finally {
            lineRenderer.setColor(Color.WHITE);
            lineRenderer.end();
        }
    }
}
