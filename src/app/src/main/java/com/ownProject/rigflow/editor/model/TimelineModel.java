package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ColorTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.Timeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class TimelineModel implements PostLoadNormalizable, TooltipProvider {
    @ModelField(id=1001, group="identity")
    public TimelineGroupModel timelineGroup;
    @ModelField(id=1002, group="identity")
    public Class<?> timelineClass;
    @ModelField(id=4001, group="collection")
    public Array<AnimationKey> keys = new Array<>();
    @ModelField(id=1003, group="identity")
    public SlotModel slot;
    @ModelField(id=1004, group="identity")
    public EventModel event;
    @ModelField(id=1005, group="identity")
    public VertexAttachmentModel targetAttachment;
    @ModelField(id=1006, group="identity")
    public IkConstraintModel ikConstraint;
    @ModelField(id=1007, group="identity")
    public TransformConstraintModel transformConstraint;
    @ModelField(id=1008, group="identity")
    public PathConstraintModel pathConstraint;
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public boolean legacyVisible;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public int legacyId;
    public Timeline runtimeTimeline;
    public Label rowLabel;
    public AnimationKey lastDraggedKey;
    public AnimationKey previewKey;
    private final FloatArray curves = new FloatArray();

    public TimelineModel() {
    }

    public TimelineModel(TimelineModel source, TimelineGroupModel group, boolean requireAttachment) {
        this.timelineGroup = group;
        this.timelineClass = source.timelineClass;
        for (AnimationKey key : source.keys) {
            this.keys.add(new AnimationKey(key, group, this));
        }
        if (source.slot != null) {
            this.slot = group.animation.skeleton.findSlot(source.slot.name);
            if (this.slot == null) {
                throw new RuntimeException("Slot not found: " + source.slot);
            }
        }
        if (source.event != null) {
            this.event = (EventModel)group.animation.skeleton.eventsRoot.findItemByPath(source.event.getFullPath());
            if (this.event == null) {
                throw new RuntimeException("Event data not found: " + source.event);
            }
        }
        if (source.targetAttachment != null) {
            if (source.getActiveSkeleton() == group.animation.skeleton) {
                this.targetAttachment = source.targetAttachment;
            } else {
                if (source.targetAttachment.skin == null) {
                    this.targetAttachment = (VertexAttachmentModel)group.animation.skeleton.findAttachmentModel(this.slot, source.targetAttachment.name);
                } else {
                    SkinModel skinModel = (SkinModel)group.animation.skeleton.skinsRoot.findItemByPath(source.targetAttachment.skin.getFullPath());
                    if (skinModel == null) {
                        if (requireAttachment) {
                            throw new RuntimeException("Polygon skin not found: " + source.targetAttachment.skin.getFullPath());
                        }
                    } else {
                        this.targetAttachment = (VertexAttachmentModel)skinModel.findPlaceholderAttachment(this.slot, source.targetAttachment.skinPlaceholder.name);
                    }
                }
                if (this.targetAttachment == null && requireAttachment) {
                    throw new RuntimeException("Polygon not found: " + source.targetAttachment);
                }
            }
        }
        if (source.ikConstraint != null) {
            this.ikConstraint = group.animation.skeleton.findIkConstraint(source.ikConstraint.name);
            if (this.ikConstraint == null) {
                throw new RuntimeException("IK constraint not found: " + source.ikConstraint.name);
            }
        }
        if (source.transformConstraint != null) {
            this.transformConstraint = group.animation.skeleton.findTransformConstraint(source.transformConstraint.name);
            if (this.transformConstraint == null) {
                throw new RuntimeException("Transform constraint not found: " + source.transformConstraint.name);
            }
        }
        if (source.pathConstraint != null) {
            this.pathConstraint = group.animation.skeleton.findPathConstraint(source.pathConstraint.name);
            if (this.pathConstraint == null) {
                throw new RuntimeException("Path constraint not found: " + source.pathConstraint.name);
            }
        }
    }

    public void copyFrom(TimelineModel source, TimelineGroupModel group) {
        this.timelineGroup = group;
        this.timelineClass = source.timelineClass;
        this.keys.ensureCapacity(Math.max(0, source.keys.size - this.keys.size));
        this.keys.size = source.keys.size;
        int keyCount = source.keys.size;
        for (int j = 0; j < keyCount; ++j) {
            AnimationKey sourceKey = source.keys.get(j);
            AnimationKey destKey = this.keys.get(j);
            if (destKey == null) {
                destKey = new AnimationKey();
                this.keys.set(j, destKey);
            }
            destKey.copyFrom(sourceKey);
            destKey.timelineGroupModel = group;
            destKey.timeline = this;
        }
        this.slot = source.slot;
        this.event = source.event;
        this.targetAttachment = source.targetAttachment;
        this.ikConstraint = source.ikConstraint;
        this.transformConstraint = source.transformConstraint;
        this.pathConstraint = source.pathConstraint;
    }

    @Override
    public void normalizeLoaded() {
        if (this.timelineClass == ColorTimeline.class) {
            this.timelineClass = TwoColorTimeline.class;
            int keyCount = this.keys.size;
            for (int j = 0; j < keyCount; ++j) {
                AnimationKey key = this.keys.get(j);
                key.color.set(key.value1, key.value2, key.value3, key.value4);
                key.darkColor.set(0.0f, 0.0f, 0.0f, 1.0f);
            }
        }
    }

    @Override
    public void validateLoaded() {
        int keyCount = this.keys.size;
        for (int j = 0; j < keyCount; ++j) {
            AnimationKey key = this.keys.get(j);
            if (key.timelineGroupModel != this.timelineGroup) {
                key.timelineGroupModel = this.timelineGroup;
                ProjectIO.addWarning("Fixed group for animation key: " + EditorGlobals.describeTimeline(this));
            }
            if (key.timeline != null && key.timeline != this) {
                key.timeline = this;
                ProjectIO.addWarning("Fixed item for animation key: " + EditorGlobals.describeTimeline(this));
            }
            if (this.targetAttachment == null) continue;
            int vertexCount = this.targetAttachment.getDeformArraySize();
            if (key.deformOffsets.size > vertexCount) {
                key.deformOffsets.truncate(vertexCount);
                ProjectIO.addWarning("Deform keys truncated: " + EditorGlobals.describeTimeline(this));
            }
            vertexCount = this.targetAttachment.getDeformArraySize();
            if (key.deformOffsets.size == vertexCount) continue;
            ProjectIO.addWarning("Fixed deform keys (wrong vertex count): " + EditorGlobals.describeTimeline(this));
            while (key.deformOffsets.size < vertexCount) {
                key.deformOffsets.add(0.0f);
            }
            key.deformOffsets.truncate(vertexCount);
        }
    }

    public void clearRuntimeTimeline() {
        this.runtimeTimeline = null;
    }

    public boolean buildTimeline(float fps, int boneIndex) {
        Class<?> currentClass = this.runtimeTimeline == null ? null : this.runtimeTimeline.getClass();
        int keyCount = this.keys.size;
        if (TranslateTimeline.class.isAssignableFrom(this.timelineClass)) {
            if (this.timelineClass == TranslateTimeline.class) {
                if (currentClass != TranslateTimeline.class || ((TranslateTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                    this.runtimeTimeline = new TranslateTimeline(keyCount);
                    this.curves.size = 0;
                }
            } else if (this.timelineClass == ScaleTimeline.class) {
                if (currentClass != ScaleTimeline.class || ((TranslateTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                    this.runtimeTimeline = new ScaleTimeline(keyCount);
                    this.curves.size = 0;
                }
            } else if (this.timelineClass == ShearTimeline.class) {
                if (currentClass != ShearTimeline.class || ((TranslateTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                    this.runtimeTimeline = new ShearTimeline(keyCount);
                    this.curves.size = 0;
                }
            } else {
                throw new RuntimeException();
            }
            TranslateTimeline translateTimeline = (TranslateTimeline)this.runtimeTimeline;
            if (boneIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            translateTimeline.boneIndex = boneIndex;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                translateTimeline.setFrame(keyIndex, animationKey.time / fps, animationKey.getValueX(), animationKey.getValueY());
            }
            this.applyCurves(translateTimeline);
            return true;
        }
        if (this.timelineClass == AttachmentTimeline.class) {
            int slotIndex = this.timelineGroup.animation.skeleton.getSlotIndex(this.slot);
            if (currentClass != AttachmentTimeline.class || ((AttachmentTimeline)this.runtimeTimeline).frames.length != keyCount) {
                this.runtimeTimeline = new AttachmentTimeline(keyCount);
                this.curves.size = 0;
            }
            AttachmentTimeline attachmentTimeline = (AttachmentTimeline)this.runtimeTimeline;
            if (slotIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            attachmentTimeline.slotIndex = slotIndex;
            for (int j = 0; j < keyCount; ++j) {
                AnimationKey animationKey = this.keys.get(j);
                attachmentTimeline.setFrame(j, animationKey.time / fps, animationKey.attachmentModel == null ? null : animationKey.attachmentModel.name);
            }
            return true;
        }
        if (this.timelineClass == TwoColorTimeline.class) {
            int colorSlotIndex = this.timelineGroup.animation.skeleton.getSlotIndex(this.slot);
            if (currentClass != TwoColorTimeline.class || ((TwoColorTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                this.runtimeTimeline = new TwoColorTimeline(keyCount);
                this.curves.size = 0;
            }
            TwoColorTimeline twoColorTimeline = (TwoColorTimeline)this.runtimeTimeline;
            if (colorSlotIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            twoColorTimeline.slotIndex = colorSlotIndex;
            for (int j = 0; j < keyCount; ++j) {
                AnimationKey animationKey = this.keys.get(j);
                Color lightColor = animationKey.color;
                Color darkColor = this.slot.hasDarkColor ? animationKey.darkColor : Color.BLACK;
                twoColorTimeline.setFrame(j, animationKey.time / fps, lightColor.r, lightColor.g, lightColor.b, lightColor.a, darkColor.r, darkColor.g, darkColor.b);
            }
            this.applyCurves(twoColorTimeline);
            return true;
        }
        if (this.timelineClass == RotateTimeline.class) {
            if (currentClass != RotateTimeline.class || ((RotateTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                this.runtimeTimeline = new RotateTimeline(keyCount);
                this.curves.size = 0;
            }
            RotateTimeline rotateTimeline = (RotateTimeline)this.runtimeTimeline;
            if (boneIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            rotateTimeline.boneIndex = boneIndex;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                float angle = animationKey.getAngle();
                rotateTimeline.setFrame(keyIndex, animationKey.time / fps, angle);
            }
            this.applyCurves(rotateTimeline);
            return true;
        }
        if (this.timelineClass == EventTimeline.class) {
            if (currentClass != EventTimeline.class || ((EventTimeline)this.runtimeTimeline).frames.length != keyCount) {
                this.runtimeTimeline = new EventTimeline(keyCount);
                this.curves.size = 0;
            }
            EventTimeline eventTimeline = (EventTimeline)this.runtimeTimeline;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                animationKey.eventKey.update();
                float eventTime = animationKey.time / fps;
                animationKey.eventKey.mutableSkeletonEvent.setTime(eventTime);
                eventTimeline.setFrame(keyIndex, animationKey.eventKey.mutableSkeletonEvent);
            }
            return true;
        }
        if (this.timelineClass == DeformTimeline.class) {
            int deformSlotIndex = this.timelineGroup.animation.skeleton.getSlotIndex(this.slot);
            if (currentClass != DeformTimeline.class || ((DeformTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                this.runtimeTimeline = new DeformTimeline(keyCount);
                this.curves.size = 0;
            }
            DeformTimeline deformTimeline = (DeformTimeline)this.runtimeTimeline;
            VertexAttachment deformTarget = this.targetAttachment.getAttachment();
            deformTimeline.vertexAttachment = deformTarget;
            deformTimeline.setSlotIndex(deformSlotIndex);
            for (int j = 0; j < keyCount; ++j) {
                AnimationKey animationKey = this.keys.get(j);
                FloatArray deformVertices = animationKey.getDeformVertices();
                deformTimeline.setFrame(j, animationKey.time / fps, deformVertices.items);
            }
            this.applyCurves(deformTimeline);
            return true;
        }
        if (this.timelineClass == IkConstraintTimeline.class) {
            if (!this.ikConstraint.active) {
                return false;
            }
            if (currentClass != IkConstraintTimeline.class || ((IkConstraintTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                this.runtimeTimeline = new IkConstraintTimeline(keyCount);
                this.curves.size = 0;
            }
            IkConstraintTimeline ikConstraintTimeline = (IkConstraintTimeline)this.runtimeTimeline;
            int ikIndex = this.timelineGroup.animation.skeleton.runtimeSkeleton.ikConstraints.indexOf(this.ikConstraint.runtimeConstraint, true);
            if (ikIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            ikConstraintTimeline.ikConstraintIndex = ikIndex;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                ikConstraintTimeline.setFrame(keyIndex, animationKey.time / fps, animationKey.getMix(), animationKey.getSoftness(), animationKey.getBendDirection(), animationKey.isCompress(), animationKey.isStretch());
            }
            this.applyCurves(ikConstraintTimeline);
            return true;
        }
        if (this.timelineClass == TransformConstraintTimeline.class) {
            if (!this.transformConstraint.active) {
                return false;
            }
            if (currentClass != TransformConstraintTimeline.class || ((TransformConstraintTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                this.runtimeTimeline = new TransformConstraintTimeline(keyCount);
                this.curves.size = 0;
            }
            TransformConstraintTimeline transformTimeline = (TransformConstraintTimeline)this.runtimeTimeline;
            int transformIndex = this.timelineGroup.animation.skeleton.runtimeSkeleton.transformConstraints.indexOf(this.transformConstraint.runtimeConstraint, true);
            if (transformIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            transformTimeline.transformConstraintIndex = transformIndex;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                transformTimeline.setFrame(keyIndex, animationKey.time / fps, animationKey.getRotateMix(), animationKey.getTranslateMix(), animationKey.getScaleMix(), animationKey.getShearMix());
            }
            this.applyCurves(transformTimeline);
            return true;
        }
        if (PathConstraintPositionTimeline.class.isAssignableFrom(this.timelineClass)) {
            if (!this.pathConstraint.active) {
                return false;
            }
            if (this.timelineClass == PathConstraintSpacingTimeline.class) {
                if (currentClass != PathConstraintSpacingTimeline.class || ((PathConstraintPositionTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                    this.runtimeTimeline = new PathConstraintSpacingTimeline(keyCount);
                    this.curves.size = 0;
                }
            } else if (this.timelineClass == PathConstraintPositionTimeline.class) {
                if (currentClass != PathConstraintPositionTimeline.class || ((PathConstraintPositionTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                    this.runtimeTimeline = new PathConstraintPositionTimeline(keyCount);
                    this.curves.size = 0;
                }
            } else {
                throw new RuntimeException();
            }
            PathConstraintPositionTimeline pathPositionTimeline = (PathConstraintPositionTimeline)this.runtimeTimeline;
            int pathIndex = this.timelineGroup.animation.skeleton.runtimeSkeleton.pathConstraints.indexOf(this.pathConstraint.runtimeConstraint, true);
            if (pathIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            pathPositionTimeline.pathConstraintIndex = pathIndex;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                pathPositionTimeline.setFrame(keyIndex, animationKey.time / fps, animationKey.getPathValue());
            }
            this.applyCurves(pathPositionTimeline);
            return true;
        }
        if (this.timelineClass == PathConstraintMixTimeline.class) {
            if (!this.pathConstraint.active) {
                return false;
            }
            if (currentClass != PathConstraintMixTimeline.class || ((PathConstraintMixTimeline)this.runtimeTimeline).getFrameCount() != keyCount) {
                this.runtimeTimeline = new PathConstraintMixTimeline(keyCount);
                this.curves.size = 0;
            }
            PathConstraintMixTimeline pathMixTimeline = (PathConstraintMixTimeline)this.runtimeTimeline;
            int pathMixIndex = this.timelineGroup.animation.skeleton.runtimeSkeleton.pathConstraints.indexOf(this.pathConstraint.runtimeConstraint, true);
            if (pathMixIndex < 0) {
                throw new IllegalArgumentException("index must be >= 0.");
            }
            pathMixTimeline.pathConstraintIndex = pathMixIndex;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                pathMixTimeline.setFrame(keyIndex, animationKey.time / fps, animationKey.getRotateMix(), animationKey.getTranslateMix());
            }
            this.applyCurves(pathMixTimeline);
            return true;
        }
        if (this.timelineClass == DrawOrderTimeline.class) {
            if (currentClass != DrawOrderTimeline.class || ((DrawOrderTimeline)this.runtimeTimeline).frames.length != keyCount) {
                this.runtimeTimeline = new DrawOrderTimeline(keyCount);
                this.curves.size = 0;
            }
            DrawOrderTimeline drawOrderTimeline = (DrawOrderTimeline)this.runtimeTimeline;
            for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                AnimationKey animationKey = this.keys.get(keyIndex);
                Array<SlotModel> setupSlots = animationKey.timelineGroupModel.animation.skeleton.slots;
                int[] drawOrder = drawOrderTimeline.intValues[keyIndex];
                if (drawOrder == null || drawOrder.length != setupSlots.size) {
                    drawOrder = new int[setupSlots.size];
                }
                Array<SlotModel> orderedSlots = SkeletonSlotLookup.applyOffsets(animationKey.drawOrderOffsets, setupSlots);
                int slotCount = setupSlots.size;
                for (int j = 0; j < slotCount; ++j) {
                    drawOrder[j] = setupSlots.indexOf(orderedSlots.get(j), true);
                }
                drawOrderTimeline.setFrame(keyIndex, animationKey.time / fps, drawOrder);
            }
            return true;
        }
        throw new RuntimeException();
    }

    private void applyCurves(CurveTimeline curveTimeline) {
        int segmentCount = this.keys.size - 1;
        int keyIndex = this.curves.size;
        int curveOffset = segmentCount << 2;
        float[] curves = this.curves.setSize(curveOffset);
        while (keyIndex < curveOffset) {
            curves[keyIndex] = -1.0f;
            ++keyIndex;
        }
        keyIndex = 0;
        curveOffset = 0;
        while (keyIndex < segmentCount) {
            AnimationKey key = this.keys.get(keyIndex);
            if (key.curveType == CurveType.stepped || ModelUiBridge.isSteppedPlaybackEnabled()) {
                curveTimeline.setStepped(keyIndex);
                curves[curveOffset] = -1.0f;
            } else if (key.curveType == CurveType.curve) {
                if (curves[curveOffset] != key.cx1 || curves[curveOffset + 1] != key.cy1 || curves[curveOffset + 2] != key.cx2 || curves[curveOffset + 3] != key.cy2) {
                    curves[curveOffset] = key.cx1;
                    curves[curveOffset + 1] = key.cy1;
                    curves[curveOffset + 2] = key.cx2;
                    curves[curveOffset + 3] = key.cy2;
                    curveTimeline.setCurve(keyIndex, key.cx1, key.cy1, key.cx2, key.cy2);
                }
            } else if (key.curveType == CurveType.linear) {
                curveTimeline.setLinear(keyIndex);
                curves[curveOffset] = -1.0f;
            }
            ++keyIndex;
            curveOffset += 4;
        }
    }

    public AnimationKey findKeyAtTime(float time) {
        int keyCount = this.keys.size;
        for (int j = 0; j < keyCount; ++j) {
            AnimationKey key = this.keys.get(j);
            if (key.time != time) continue;
            return key;
        }
        return null;
    }

    public AnimationKey findAnimationKey(float time) {
        int keyCount = this.keys.size;
        for (int j = 0; j < keyCount; ++j) {
            AnimationKey key = this.keys.get(j);
            if (!(key.time >= time)) continue;
            return key;
        }
        return null;
    }

    public int indexOfKeyAtTime(float time) {
        int keyCount = this.keys.size;
        for (int j = 0; j < keyCount; ++j) {
            AnimationKey key = this.keys.get(j);
            if (key.time != time) continue;
            return j;
        }
        return -1;
    }

    public void insertKey(AnimationKey key, boolean recordUndo) {
        key.snapTime();
        if (recordUndo) {
            UndoManager.record(this.keys);
        }
        this.keys.removeValue(key, true);
        int keyCount = this.keys.size;
        for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
            AnimationKey existingKey = this.keys.get(keyIndex);
            if (existingKey.time == key.time) {
                this.keys.set(keyIndex, key);
                return;
            }
            if (!(existingKey.time > key.time)) continue;
            this.keys.insert(keyIndex, key);
            return;
        }
        this.keys.add(key);
    }

    public void removeKeyAtTime(float time) {
        int keyIndex = this.indexOfKeyAtTime(time);
        if (keyIndex == -1) {
            throw new RuntimeException("Key not found at frame: " + time);
        }
        UndoManager.record(this.keys);
        this.keys.removeIndex(keyIndex);
    }

    public String getDisplayName() {
        if (this.timelineClass == RotateTimeline.class) {
            return EditorGlobals.localize("Rotate");
        }
        if (this.timelineClass == TranslateTimeline.class) {
            return EditorGlobals.localize("Translate");
        }
        if (this.timelineClass == ScaleTimeline.class) {
            return EditorGlobals.localize("Scale");
        }
        if (this.timelineClass == ShearTimeline.class) {
            return EditorGlobals.localize("Shear");
        }
        if (this.timelineClass == AttachmentTimeline.class) {
            return EditorGlobals.localize("Attach") + ": " + this.slot.name;
        }
        if (this.timelineClass == TwoColorTimeline.class) {
            return EditorGlobals.localize("Color") + ": " + this.slot.name;
        }
        if (this.timelineClass == DeformTimeline.class) {
            return EditorGlobals.localize("Deform") + ": " + this.targetAttachment.name;
        }
        if (this.timelineClass == IkConstraintTimeline.class) {
            return EditorGlobals.localize("IK") + ": " + this.ikConstraint.name;
        }
        if (this.timelineClass == TransformConstraintTimeline.class) {
            return EditorGlobals.localize("Transform") + ": " + this.transformConstraint.name;
        }
        if (this.timelineClass == PathConstraintSpacingTimeline.class) {
            return EditorGlobals.localize("Path spacing") + ": " + this.pathConstraint.name;
        }
        if (this.timelineClass == PathConstraintPositionTimeline.class) {
            return EditorGlobals.localize("Path position") + ": " + this.pathConstraint.name;
        }
        if (this.timelineClass == PathConstraintMixTimeline.class) {
            return EditorGlobals.localize("Path mix") + ": " + this.pathConstraint.name;
        }
        if (this.timelineClass == EventTimeline.class) {
            return EditorGlobals.localize("Event") + ": " + this.event.name;
        }
        if (this.timelineClass == DrawOrderTimeline.class) {
            return EditorGlobals.localize("Draw order");
        }
        throw new RuntimeException();
    }

    public boolean isVisible() {
        if (this.timelineClass == DeformTimeline.class && this.targetAttachment.hasSkinPlaceholder()) {
            if (EditorGlobals.prefs.treeShowAllSkins) {
                return true;
            }
            if (this.targetAttachment.skinPlaceholder.getSkinAttachment() == this.targetAttachment) {
                return true;
            }
            if (this.targetAttachment instanceof MeshAttachmentModel) {
                for (MeshAttachmentModel mesh : ((MeshAttachmentModel)this.targetAttachment).linkedMeshes) {
                    if (!mesh.inheritDeform) continue;
                    if (!mesh.hasSkinPlaceholder()) {
                        return true;
                    }
                    if (mesh.skinPlaceholder.getSkinAttachment() != mesh) continue;
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    public TimelineModel copyToSlot(SlotModel targetSlot, boolean requireAttachment, boolean recordUndo) {
        AnimationModel animation = this.timelineGroup.animation;
        TimelineGroupModel targetGroup = animation.getBoneTimelineGroup(targetSlot.bone);
        if (targetGroup == null) {
            targetGroup = new TimelineGroupModel();
            targetGroup.animation = animation;
            targetGroup.bone = targetSlot.bone;
            if (recordUndo) {
                UndoManager.record(animation.summaryRebuildAction);
                UndoManager.record(animation.timelineGroups);
            }
            animation.timelineGroups.add(targetGroup);
        }
        if (targetGroup.findTimeline(targetSlot, this.event, this.targetAttachment, this.ikConstraint, this.transformConstraint, this.pathConstraint, this.timelineClass) != null) {
            return null;
        }
        TimelineModel copiedTimeline = new TimelineModel(this, targetGroup, requireAttachment);
        copiedTimeline.slot = targetSlot;
        if (recordUndo) {
            UndoManager.record(targetGroup.timelines);
        }
        targetGroup.timelines.add(copiedTimeline);
        EditorGlobals.sort.sort(targetGroup.timelines, ModelComparator.timelineComparator);
        return copiedTimeline;
    }

    private SkeletonModel getActiveSkeleton() {
        return this.slot.skeleton;
    }
}

