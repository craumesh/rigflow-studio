package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.SkeletonAttachment;

public class SkeletonAttachmentModel extends AttachmentModel {
    public static final Vector2 scratchPoint = new Vector2();
    @ModelField(id=1101, group="identity")
    public SkeletonModel attachedSkeleton;
    public SkeletonAttachment runtimeAttachment = new SkeletonAttachment("");

    public SkeletonAttachmentModel() {
    }

    public SkeletonAttachmentModel(SkeletonAttachmentModel skeletonAttachmentModel, SkeletonModel skeletonModel) {
        super(skeletonAttachmentModel, skeletonModel);
        this.attachedSkeleton = skeletonAttachmentModel.attachedSkeleton;
    }

    @Override
    public void updateAttachment() {
        super.updateAttachment();
        Skeleton skeleton = this.attachedSkeleton == null ? null : this.attachedSkeleton.runtimeSkeleton;
        this.runtimeAttachment.skeleton = skeleton;
    }

    @Override
    public float getHitDistance(Vector2 point) {
        return -1.0f;
    }

    @Override
    public Attachment getAttachment() {
        return this.runtimeAttachment;
    }

    @Override
    public Color getColor() {
        return new Color();
    }

    @Override
    public String getTypeName() {
        return "skeleton attachment";
    }
}

