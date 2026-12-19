package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.ui.widget.LazyOverlayDrawable;

public final class AttachmentSkinWarningDrawable extends LazyOverlayDrawable {
    private AttachmentModel attachmentModel;

    public AttachmentSkinWarningDrawable(Drawable baseDrawable, AttachmentModel attachment) {
        super(baseDrawable);
        this.attachmentModel = attachment;
    }

    @Override
    public String computeOverlayIconName() {
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.attachmentModel;
        for (BoneModel bone : vertexAttachmentModel.weights.bones) {
            if (!bone.skinDependent || vertexAttachmentModel.skin != null && vertexAttachmentModel.skin.bones.contains(bone, true)) continue;
            return "icon-overlay-warning";
        }
        return null;
    }
}

