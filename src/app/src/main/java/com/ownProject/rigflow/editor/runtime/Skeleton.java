package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintPipeline;
import com.ownProject.rigflow.editor.runtime.constraint.ConstraintSolver;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.IkConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.SpringPhysicsConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraint;
import com.ownProject.rigflow.editor.runtime.constraint.TransformConstraintData;
import com.ownProject.rigflow.editor.runtime.constraint.UpdatableConstraint;

public final class Skeleton {
    private SkeletonData skeletonData;
    public final Array<Bone> bones;
    public final Array<Slot> slots;
    public Array<Slot> drawOrder;
    public final Array<ConstraintSolver> ikConstraints;
    public final Array<ConstraintSolver> transformConstraints;
    public final Array<ConstraintSolver> pathConstraints;
    public final Array<ConstraintSolver> physicsConstraints;
    public Array<UpdatableConstraint> updateCache = new Array<>();
    private Array<Bone> updateCacheReset = new Array<>();
    private Skin skin;
    public final Color color;
    public float time;
    float scaleX = 1.0f;
    float scaleY = 1.0f;
    public float x;
    public float y;

    public Skeleton(SkeletonData data) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        this.skeletonData = data;
        this.bones = new Array<>(data.bones.size);
        Bone bone;
        for (BoneData boneData : data.bones) {
            if (boneData.parent == null) {
                bone = new Bone(boneData, this, null);
            } else {
                Bone parentBone = this.bones.get(boneData.parent.index);
                bone = new Bone(boneData, this, parentBone);
                parentBone.children.add(bone);
            }
            this.bones.add(bone);
        }
        this.slots = new Array<>(data.slots.size);
        this.drawOrder = new Array<>(data.slots.size);
        for (SlotData slotData : data.slots) {
            bone = this.bones.get(slotData.boneData.index);
            Slot slot = new Slot(slotData, bone);
            this.slots.add(slot);
            this.drawOrder.add(slot);
        }
        this.ikConstraints = new Array<>(data.ikConstraints.size);
        for (IkConstraintData ikData : data.ikConstraints) {
            this.ikConstraints.add(new IkConstraint(ikData, this));
        }
        this.transformConstraints = new Array<>(data.transformConstraints.size);
        for (TransformConstraintData transformData : data.transformConstraints) {
            this.transformConstraints.add(new TransformConstraint(transformData, this));
        }
        this.pathConstraints = new Array<>(data.pathConstraints.size);
        for (PathConstraintData pathData : data.pathConstraints) {
            this.pathConstraints.add(new PathConstraint(pathData, this));
        }
        this.physicsConstraints = new Array<>(data.physicsConstraints.size);
        for (SpringPhysicsConstraintData physicsData : data.physicsConstraints) {
            this.physicsConstraints.add(new SpringPhysicsConstraint(physicsData, this));
        }
        this.color = new Color(1.0f, 1.0f, 1.0f, 1.0f);
        this.rebuildUpdateCache();
    }

    public Array<Bone> getUpdateCacheReset() {
        return this.updateCacheReset;
    }

    public Skin getActiveSkin() {
        return this.skin;
    }

    public Skin getDefaultSkin() {
        return this.skeletonData.defaultSkin;
    }

    public void rebuildUpdateCache() {
        ConstraintPipeline.rebuildCache(this);
    }

    public void updateWorldTransform() {
        Array<Bone> resetBones = this.updateCacheReset;
        int resetCount = resetBones.size;
        for (int i = 0; i < resetCount; ++i) {
            Bone bone = resetBones.get(i);
            bone.ax = bone.x;
            bone.ay = bone.y;
            bone.arotation = bone.rotation;
            bone.ascaleX = bone.scaleX;
            bone.ascaleY = bone.scaleY;
            bone.ashearX = bone.shearX;
            bone.ashearY = bone.shearY;
            bone.appliedValid = true;
        }
        Array<UpdatableConstraint> cache = this.updateCache;
        int cacheSize = cache.size;
        for (int i = 0; i < cacheSize; ++i) {
            cache.get(i).updateConstraint();
        }
    }

    /** Queues elapsed simulation time on all active spring physics constraints. */
    public void stepPhysics(float deltaSeconds) {
        int count = this.physicsConstraints.size;
        for (int i = 0; i < count; ++i) {
            ConstraintSolver solver = this.physicsConstraints.get(i);
            if (solver instanceof SpringPhysicsConstraint physics) {
                physics.step(deltaSeconds);
            }
        }
    }

    /** Resets all spring physics simulation states to their rest/kinematic poses. */
    public void resetPhysics() {
        int count = this.physicsConstraints.size;
        for (int i = 0; i < count; ++i) {
            ConstraintSolver solver = this.physicsConstraints.get(i);
            if (solver instanceof SpringPhysicsConstraint physics) {
                physics.resetSimulation();
            }
        }
    }

    public void setToSetupPose() {
        this.setBonesToSetupPose();
        Array<Slot> allSlots = this.slots;
        RigMath.copyArray(allSlots.items, 0, this.drawOrder.items, 0, allSlots.size);
        int slotCount = allSlots.size;
        for (int i = 0; i < slotCount; ++i) {
            allSlots.get(i).setToSetupPose();
        }
    }

    public void setBonesToSetupPose() {
        Array<Bone> allBones = this.bones;
        int boneCount = allBones.size;
        for (int i = 0; i < boneCount; ++i) {
            allBones.get(i).setToSetupPose();
        }
        ConstraintPipeline.resetAllToSetupPose(this);
    }

    public Bone getRootBone() {
        if (this.bones.size == 0) {
            return null;
        }
        return this.bones.first();
    }

    public Bone findBone(String boneName) {
        if (boneName == null) {
            throw new IllegalArgumentException("boneName cannot be null.");
        }
        Array<Bone> allBones = this.bones;
        int boneCount = allBones.size;
        for (int j = 0; j < boneCount; ++j) {
            Bone bone = allBones.get(j);
            if (!bone.boneData.name.equals(boneName)) continue;
            return bone;
        }
        return null;
    }

    public Slot findSlot(String slotName) {
        if (slotName == null) {
            throw new IllegalArgumentException("slotName cannot be null.");
        }
        Array<Slot> allSlots = this.slots;
        int slotCount = allSlots.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = allSlots.get(j);
            if (!slot.slotData.name.equals(slotName)) continue;
            return slot;
        }
        return null;
    }

    public void setDrawOrder(Array<Slot> newDrawOrder) {
        if (newDrawOrder == null) {
            throw new IllegalArgumentException("drawOrder cannot be null.");
        }
        this.drawOrder = newDrawOrder;
    }

    public Attachment getAttachment(int slotIndex, String attachmentName) {
        if (attachmentName == null) {
            throw new IllegalArgumentException("attachmentName cannot be null.");
        }
        if (this.skin != null) {
            Attachment attachment = this.skin.getAttachment(slotIndex, attachmentName);
            if (attachment != null) {
                return attachment;
            }
        }
        if (this.skeletonData.defaultSkin != null) {
            return this.skeletonData.defaultSkin.getAttachment(slotIndex, attachmentName);
        }
        return null;
    }

    public void getBounds(Vector2 offset, Vector2 size, FloatArray temp) {
        if (offset == null) {
            throw new IllegalArgumentException("offset cannot be null.");
        }
        if (size == null) {
            throw new IllegalArgumentException("size cannot be null.");
        }
        if (temp == null) {
            throw new IllegalArgumentException("temp cannot be null.");
        }
        Array<Slot> slotsInOrder = this.drawOrder;
        float minX = Integer.MAX_VALUE;
        float minY = Integer.MAX_VALUE;
        float maxX = Integer.MIN_VALUE;
        float maxY = Integer.MIN_VALUE;
        int slotCount = slotsInOrder.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = slotsInOrder.get(j);
            if (!slot.bone.active) continue;
            int verticesLength = 0;
            float[] vertices = null;
            Attachment attachment = slot.attachment;
            if (attachment instanceof RegionAttachment) {
                verticesLength = 8;
                vertices = temp.setSize(8);
                ((RegionAttachment)attachment).computeWorldVertices(slot.bone, vertices, 0, 2);
            } else if (attachment instanceof MeshAttachment) {
                MeshAttachment meshAttachment = (MeshAttachment)attachment;
                verticesLength = meshAttachment.worldVerticesLength;
                vertices = temp.setSize(verticesLength);
                meshAttachment.computeWorldVertices(slot, 0, verticesLength, vertices, 0, 2);
            }
            if (vertices == null) continue;
            for (int k = 0; k < verticesLength; k += 2) {
                float vx = vertices[k];
                float vy = vertices[k + 1];
                minX = Math.min(minX, vx);
                minY = Math.min(minY, vy);
                maxX = Math.max(maxX, vx);
                maxY = Math.max(maxY, vy);
            }
        }
        offset.set(minX, minY);
        size.set(maxX - minX, maxY - minY);
    }

    public void setPosition(float positionX, float positionY) {
        this.x = positionX;
        this.y = positionY;
    }

    public String toString() {
        return this.skeletonData.name != null ? this.skeletonData.name : super.toString();
    }
}

