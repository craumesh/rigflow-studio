package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;

public class BoundingBoxAttachmentModel extends VertexAttachmentModel {
    public static final Color defaultColor = new Color(0x60F000FF);
    public final EditorBoundingBoxAttachment runtimeAttachment = new EditorBoundingBoxAttachment(this);

    public BoundingBoxAttachmentModel() {
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color.set(defaultColor);
    }

    public BoundingBoxAttachmentModel(BoundingBoxAttachmentModel boundingBox, SkeletonModel skeletonModel) {
        super(boundingBox, skeletonModel);
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color.set(defaultColor);
    }

    @Override
    public void updateAttachment() {
        super.updateAttachment();
        int[] array = this.weights.runtimeBones.items;
        EditorBoundingBoxAttachment attachment = this.runtimeAttachment;
        this.runtimeAttachment.bones = array;
        float[] floatArray = this.weights.runtimeVertices.items;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.vertices = floatArray;
        int vertexCount = this.weights.weights.size << 1;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.worldVerticesLength = vertexCount;
        attachment = this.runtimeAttachment;
        int worldVerticesLength = attachment.worldVerticesLength;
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
            Vector2 localPoint = EditorGlobals.setTempVec2D(worldVertices[j], worldVertices[j + 1]).mul(inverseBoneMatrix);
            localVertices[j] = localPoint.x;
            localVertices[j + 1] = localPoint.y;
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
        return "bounding box";
    }
}

