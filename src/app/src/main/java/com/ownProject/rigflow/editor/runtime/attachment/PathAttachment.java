package com.ownProject.rigflow.editor.runtime.attachment;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.runtime.RigMath;

public class PathAttachment extends VertexAttachment {
    public float[] lengths;
    public boolean closed;
    public boolean constantSpeed;
    public final Color color = new Color(1.0f, 0.5f, 0.0f, 1.0f);

    public PathAttachment(String name) {
        super(name);
    }

    @Override
    public Attachment copy() {
        PathAttachment pathAttachment = new PathAttachment(this.name);
        this.copyTo(pathAttachment);
        pathAttachment.lengths = new float[this.lengths.length];
        RigMath.copyArray(this.lengths, 0, pathAttachment.lengths, 0, this.lengths.length);
        pathAttachment.closed = this.closed;
        pathAttachment.constantSpeed = this.constantSpeed;
        pathAttachment.color.set(this.color);
        return pathAttachment;
    }
}

