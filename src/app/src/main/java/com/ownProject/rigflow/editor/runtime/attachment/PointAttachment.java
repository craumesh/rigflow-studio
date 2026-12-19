package com.ownProject.rigflow.editor.runtime.attachment;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.runtime.Bone;

public class PointAttachment extends Attachment {
    public float x;
    public float y;
    public float rotation;
    public final Color color = new Color(0.9451f, 0.9451f, 0.0f, 1.0f);

    public PointAttachment(String attachmentName) {
        super(attachmentName);
    }

    public final Vector2 computeWorldPosition(Bone bone, Vector2 out) {
        out.x = this.x * bone.a + this.y * bone.b + bone.worldX;
        out.y = this.x * bone.c + this.y * bone.d + bone.worldY;
        return out;
    }

    @Override
    public Attachment copy() {
        PointAttachment pointAttachment = new PointAttachment(this.name);
        pointAttachment.x = this.x;
        pointAttachment.y = this.y;
        pointAttachment.rotation = this.rotation;
        pointAttachment.color.set(this.color);
        return pointAttachment;
    }
}

