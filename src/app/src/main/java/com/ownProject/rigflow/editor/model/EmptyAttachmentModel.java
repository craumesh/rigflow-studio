package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;

public final class EmptyAttachmentModel extends AttachmentModel {
    private Attachment attachment;
    Color color = new Color();
    public final SkinPlaceholderModel placeholder;

    public EmptyAttachmentModel(SkinPlaceholderModel placeholder) {
        this.placeholder = placeholder;
        this.attachment = new EmptyAttachment(this);
        this.name = "[none]";
    }

    @Override
    public Attachment getAttachment() {
        return this.attachment;
    }

    @Override
    public boolean isCurrentAttachment() {
        return false;
    }

    @Override
    public float getHitDistance(Vector2 point) {
        return -1.0f;
    }

    @Override
    public boolean isViewportVisible(boolean forSelection, boolean animateMode) {
        return false;
    }

    @Override
    public Color getColor() {
        return this.color;
    }

    @Override
    public String getTypeName() {
        return "none";
    }

    @Override
    public String toString() {
        return "[none]";
    }
}

