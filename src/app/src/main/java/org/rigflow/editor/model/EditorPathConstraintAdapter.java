package org.rigflow.editor.model;

import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.SkeletonData;
import org.rigflow.editor.runtime.attachment.Attachment;
import org.rigflow.editor.runtime.attachment.PathAttachment;
import org.rigflow.editor.runtime.constraint.PathConstraint;

public final class EditorPathConstraintAdapter extends PathConstraint {
    public PathConstraintModel pathConstraintModel;

    public EditorPathConstraintAdapter(PathConstraintModel model, MutablePathConstraintData data) {
        super(data, new Skeleton(new SkeletonData()));
        this.pathConstraintModel = model;
    }

    @Override
    public void updateConstraint() {
        Attachment attachment = this.slot.attachment;
        if (!(attachment instanceof PathAttachment)) {
            return;
        }
        PathAttachment pathAttachment = (PathAttachment)attachment;
        if (pathAttachment.worldVerticesLength < 12) {
            return;
        }
        super.updateConstraint();
    }
}

