package org.rigflow.editor.runtime.attachment;

import org.rigflow.editor.runtime.Skeleton;

public final class SkeletonAttachment extends Attachment {
    public Skeleton skeleton;

    public SkeletonAttachment(String name) {
        super(name);
    }

    @Override
    public Attachment copy() {
        SkeletonAttachment result = new SkeletonAttachment(this.name);
        result.skeleton = this.skeleton;
        return result;
    }
}

