package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array.ArrayIterator;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;

public final class SkinPlaceholderModel extends AttachmentModel implements OrderableModel, PostLoadNormalizable {
    @ModelField(id=1101, group="identity")
    public boolean expanded;
    public transient EmptyAttachmentModel emptyAttachmentModel = new EmptyAttachmentModel(this);

    public SkinPlaceholderModel() {
    }

    public SkinPlaceholderModel(SkinPlaceholderModel placeholder, SkeletonModel skeletonModel) {
        super(placeholder, skeletonModel);
        this.expanded = placeholder.expanded;
    }

    @Override
    public void normalizeLoaded() {
        if (ProjectIO.loadVersion() < 16) {
            this.expanded = this.legacyExportFlag;
        }
    }

    @Override
    public Attachment getAttachment() {
        return null;
    }

    @Override
    public float getHitDistance(Vector2 point) {
        return -1.0f;
    }

    public AttachmentModel getCurrentSkinAttachment() {
        if (!this.isCurrentAttachment()) {
            return null;
        }
        return this.getSkinAttachment();
    }

    public AttachmentModel getSkinAttachment() {
        if (this.slot == null) {
            return null;
        }
        SkinModel skinModel = this.slot.skeleton.skin;
        if (skinModel == null) {
            return null;
        }
        Object[] attachmentItems = skinModel.attachments.items;
        int count = skinModel.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = (AttachmentModel)attachmentItems[j];
            if (attachment.skinPlaceholder != this) continue;
            return attachment;
        }
        return null;
    }

    public AttachmentModel getSkinAttachmentOrEmpty() {
        SkinModel skinModel = this.slot.skeleton.skin;
        if (skinModel == null) {
            return null;
        }
        Object[] attachmentItems = skinModel.attachments.items;
        int count = skinModel.attachments.size;
        for (int j = 0; j < count; ++j) {
            AttachmentModel attachment = (AttachmentModel)attachmentItems[j];
            if (attachment.skinPlaceholder != this) continue;
            return attachment;
        }
        return this.emptyAttachmentModel;
    }

    @Override
    public void rebindToBone(BoneModel bone) {
        super.rebindToBone(bone);
        for (AttachmentModel attachment : new ArrayIterator<AttachmentModel>(this.slot.skeleton.attachments)) {
            if (attachment.skinPlaceholder != this) continue;
            attachment.rebindToBone(bone);
        }
    }

    @Override
    public void setSlot(SlotModel slotModel, boolean keepWorldTransform) {
        super.setSlot(slotModel, keepWorldTransform);
        for (AttachmentModel attachment : new ArrayIterator<AttachmentModel>(this.slot.skeleton.attachments)) {
            if (attachment.skinPlaceholder != this) continue;
            attachment.setSlot(slotModel, false);
        }
    }

    @Override
    public void moveToBone(BoneModel bone) {
        super.moveToBone(bone);
        for (AttachmentModel attachment : new ArrayIterator<AttachmentModel>(this.slot.skeleton.attachments)) {
            if (attachment.skinPlaceholder != this) continue;
            attachment.moveToBone(bone);
        }
    }

    @Override
    public String getTypeName() {
        return "placeholder";
    }

    @Override
    public Color getColor() {
        AttachmentModel attachment = this.getSkinAttachmentOrEmpty();
        if (attachment == null) {
            return this.emptyAttachmentModel.color.set(1.0f, 1.0f, 1.0f, 1.0f);
        }
        return attachment.getColor();
    }

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    @Override
    public void setExpanded(boolean enabled) {
        this.expanded = enabled;
    }
}

