package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;

public class ClippingAttachmentModel extends VertexAttachmentModel {
    public static final Color defaultColor = new Color(0xCE3A3AFF);
    @ModelField(id=1201, group="identity")
    public SlotModel endSlot;
    public final EditorClippingAttachment runtimeAttachment = new EditorClippingAttachment(this);

    public ClippingAttachmentModel() {
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color.set(defaultColor);
    }

    public ClippingAttachmentModel(ClippingAttachmentModel clipping, SkeletonModel skeletonModel) {
        super(clipping, skeletonModel);
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color.set(defaultColor);
        this.endSlot = skeletonModel.findSlot(clipping.endSlot.name);
        if (this.endSlot == null) {
            throw new RuntimeException("Clipping end slot not found: " + clipping.endSlot.name);
        }
    }

    @Override
    public void updateAttachment() {
        super.updateAttachment();
        if (this.endSlot == null) {
            this.endSlot = this.slot;
        }
        SlotData endSlotData = this.endSlot.runtimeSlot.slotData;
        this.runtimeAttachment.endSlot = endSlotData;
        int[] bones = this.weights.runtimeBones.items;
        this.runtimeAttachment.bones = bones;
        float[] vertices = this.weights.runtimeVertices.items;
        this.runtimeAttachment.vertices = vertices;
        int verticesLength = this.weights.weights.size << 1;
        this.runtimeAttachment.worldVerticesLength = verticesLength;
        int worldVerticesLength = this.runtimeAttachment.worldVerticesLength;
        float[] worldVertices = this.worldVertices.setSize(worldVerticesLength);
        this.runtimeAttachment.computeWorldVertices(this.slot.runtimeSlot, 0, worldVerticesLength, worldVertices, 0, 2);
        float[] localVertices = this.vertices.setSize(worldVerticesLength);
        Matrix3 inverseBoneMatrix;
        try {
            inverseBoneMatrix = EditorGlobals.tempMatrix3.set(this.slot.bone.getWorldMatrix()).inv();
        }
        catch (GdxRuntimeException e) {
            inverseBoneMatrix = EditorGlobals.tempMatrix3;
        }
        for (int j = 0; j < worldVerticesLength; j += 2) {
            Vector2 local = EditorGlobals.setTempVec2D(worldVertices[j], worldVertices[j + 1]).mul(inverseBoneMatrix);
            localVertices[j] = local.x;
            localVertices[j + 1] = local.y;
        }
    }

    @Override
    public VertexAttachment getAttachment() {
        return this.runtimeAttachment;
    }

    @Override
    public float getActiveRotation() {
        return this.rotation;
    }

    @Override
    public float getScaleX() {
        return this.scaleX;
    }

    @Override
    public float getScaleY() {
        return this.setupScaleY;
    }

    @Override
    public void setRotation(float degrees) {
        this.rotation = degrees;
    }

    @Override
    public void setScaleX(float x) {
        this.scaleX = x;
    }

    @Override
    public void setScaleY(float x) {
        this.setupScaleY = x;
    }

    @Override
    public String getTypeName() {
        return "clipping";
    }
}

