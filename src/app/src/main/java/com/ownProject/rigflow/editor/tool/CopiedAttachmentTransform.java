package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;

public final class CopiedAttachmentTransform {
    float localX;
    float localY;
    float scaleX;
    float scaleY;
    float localRotation;
    float worldX;
    float worldY;
    float worldScaleX;
    float worldScaleY;
    float worldRotation;

    public CopiedAttachmentTransform(RegionAttachmentModel regionAttachmentModel) {
        this.localX = regionAttachmentModel.x;
        this.localY = regionAttachmentModel.y;
        this.scaleX = regionAttachmentModel.scaleX;
        this.scaleY = regionAttachmentModel.scaleY;
        this.localRotation = regionAttachmentModel.rotation;
        Vector2 worldPos = regionAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
        this.worldX = worldPos.x;
        this.worldY = worldPos.y;
        this.worldRotation = regionAttachmentModel.rotation + regionAttachmentModel.slot.bone.getWorldRotationX();
    }

    public CopiedAttachmentTransform(PointAttachmentModel pointAttachmentModel) {
        this.localX = pointAttachmentModel.x;
        this.localY = pointAttachmentModel.y;
        this.localRotation = pointAttachmentModel.rotation;
        Vector2 worldPos = pointAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
        this.worldX = worldPos.x;
        this.worldY = worldPos.y;
        this.worldRotation = pointAttachmentModel.getWorldRotation();
    }

    public CopiedAttachmentTransform(VertexAttachmentModel vertexAttachmentModel) {
        Vector2 pos = vertexAttachmentModel.getCenter(EditorGlobals.tempVec2A);
        this.worldX = pos.x;
        this.worldY = pos.y;
        this.worldRotation = vertexAttachmentModel.getActiveRotation() + vertexAttachmentModel.slot.bone.getWorldRotationX();
        vertexAttachmentModel.toLocal(pos);
        this.localX = pos.x;
        this.localY = pos.y;
        this.scaleX = vertexAttachmentModel.getScaleX();
        this.scaleY = vertexAttachmentModel.getScaleY();
        this.localRotation = vertexAttachmentModel.getActiveRotation();
    }

    public void applyTo(AttachmentModel attachment) {
        float rotation;
        float y;
        float x;
        if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            Vector2 localPos = Editor.worldToLocal(attachment.slot.bone, EditorGlobals.tempVec2(this.worldX, this.worldY));
            x = localPos.x;
            y = localPos.y;
            rotation = this.worldRotation - attachment.slot.bone.getWorldRotationX();
        } else {
            x = this.localX;
            y = this.localY;
            rotation = this.localRotation;
        }
        float targetScaleX = this.scaleX;
        float targetScaleY = this.scaleY;
        attachment.setLocalTransform(x, y, rotation, targetScaleX, targetScaleY);
        attachment.getActiveSkeleton().updateWorldTransform();
    }
}

