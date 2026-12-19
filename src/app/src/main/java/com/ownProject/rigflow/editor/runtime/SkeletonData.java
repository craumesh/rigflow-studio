package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.animation.Animation;
import com.ownProject.rigflow.editor.runtime.animation.EventData;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;

public final class SkeletonData {
    public String name;
    public final Array<BoneData> bones = new Array<>();
    public final Array<SlotData> slots = new Array<>();
    public final Array<Skin> skins = new Array<>();
    public Skin defaultSkin;
    public final Array<EventData> events = new Array<>();
    public final Array<Animation> animations = new Array<>();
    public final Array<IkConstraintData> ikConstraints = new Array<>();
    public final Array<TransformConstraintData> transformConstraints = new Array<>();
    public final Array<PathConstraintData> pathConstraints = new Array<>();
    public final Array<SpringPhysicsConstraintData> physicsConstraints = new Array<>();
    public float x;
    public float y;
    public float width;
    public float height;
    public String version;
    public String hash;
    public float fps = 30.0f;
    public String imagesPath;
    public String audioPath;

    public BoneData findBone(String boneName) {
        if (boneName == null) {
            throw new IllegalArgumentException("boneName cannot be null.");
        }
        Array<BoneData> allBones = this.bones;
        int count = allBones.size;
        for (int j = 0; j < count; ++j) {
            BoneData boneData = allBones.get(j);
            if (!boneData.name.equals(boneName)) continue;
            return boneData;
        }
        return null;
    }

    public SlotData findSlot(String slotName) {
        if (slotName == null) {
            throw new IllegalArgumentException("slotName cannot be null.");
        }
        Array<SlotData> allSlots = this.slots;
        int count = allSlots.size;
        for (int j = 0; j < count; ++j) {
            SlotData slotData = allSlots.get(j);
            if (!slotData.name.equals(slotName)) continue;
            return slotData;
        }
        return null;
    }

    public Skin findSkin(String skinName) {
        if (skinName == null) {
            throw new IllegalArgumentException("skinName cannot be null.");
        }
        for (Skin skin : this.skins) {
            if (!skin.name.equals(skinName)) continue;
            return skin;
        }
        return null;
    }

    public EventData findEvent(String eventDataName) {
        if (eventDataName == null) {
            throw new IllegalArgumentException("eventDataName cannot be null.");
        }
        for (EventData eventData : this.events) {
            if (!eventData.name.equals(eventDataName)) continue;
            return eventData;
        }
        return null;
    }

    public Animation findAnimation(String animationName) {
        if (animationName == null) {
            throw new IllegalArgumentException("animationName cannot be null.");
        }
        Array<Animation> allAnimations = this.animations;
        int count = allAnimations.size;
        for (int j = 0; j < count; ++j) {
            Animation animation = allAnimations.get(j);
            if (!animation.name.equals(animationName)) continue;
            return animation;
        }
        return null;
    }

    public IkConstraintData findIkConstraint(String constraintName) {
        if (constraintName == null) {
            throw new IllegalArgumentException("constraintName cannot be null.");
        }
        Array<IkConstraintData> allIkConstraints = this.ikConstraints;
        int count = allIkConstraints.size;
        for (int j = 0; j < count; ++j) {
            IkConstraintData ikConstraintData = allIkConstraints.get(j);
            if (!ikConstraintData.name.equals(constraintName)) continue;
            return ikConstraintData;
        }
        return null;
    }

    public TransformConstraintData findTransformConstraint(String constraintName) {
        if (constraintName == null) {
            throw new IllegalArgumentException("constraintName cannot be null.");
        }
        Array<TransformConstraintData> allTransformConstraints = this.transformConstraints;
        int count = allTransformConstraints.size;
        for (int j = 0; j < count; ++j) {
            TransformConstraintData transformConstraintData = allTransformConstraints.get(j);
            if (!transformConstraintData.name.equals(constraintName)) continue;
            return transformConstraintData;
        }
        return null;
    }

    public PathConstraintData findPathConstraint(String constraintName) {
        if (constraintName == null) {
            throw new IllegalArgumentException("constraintName cannot be null.");
        }
        Array<PathConstraintData> allPathConstraints = this.pathConstraints;
        int count = allPathConstraints.size;
        for (int j = 0; j < count; ++j) {
            PathConstraintData pathConstraintData = allPathConstraints.get(j);
            if (!pathConstraintData.name.equals(constraintName)) continue;
            return pathConstraintData;
        }
        return null;
    }

    public SpringPhysicsConstraintData findPhysicsConstraint(String constraintName) {
        if (constraintName == null) {
            throw new IllegalArgumentException("constraintName cannot be null.");
        }
        Array<SpringPhysicsConstraintData> allPhysicsConstraints = this.physicsConstraints;
        int count = allPhysicsConstraints.size;
        for (int j = 0; j < count; ++j) {
            SpringPhysicsConstraintData physicsConstraintData = allPhysicsConstraints.get(j);
            if (!physicsConstraintData.name.equals(constraintName)) continue;
            return physicsConstraintData;
        }
        return null;
    }

    public String toString() {
        return this.name != null ? this.name : super.toString();
    }
}

