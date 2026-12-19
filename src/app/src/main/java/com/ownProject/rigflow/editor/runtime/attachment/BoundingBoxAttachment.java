package com.ownProject.rigflow.editor.runtime.attachment;
import com.badlogic.gdx.graphics.Color;

public class BoundingBoxAttachment extends VertexAttachment {
    public final Color color = new Color(0x60F000FF);

    public BoundingBoxAttachment(String name) {
        super(name);
    }

    @Override
    public Attachment copy() {
        BoundingBoxAttachment copy = new BoundingBoxAttachment(this.name);
        this.copyTo(copy);
        copy.color.set(this.color);
        return copy;
    }
}

