package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathFreezeTransformListener extends ChangeListener {
    private PathAttachmentPropertyPanel pathAttachmentPropertyPanel;

    public PathFreezeTransformListener(PathAttachmentPropertyPanel panel) {
        this.pathAttachmentPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.editor.cancelMode();
        if (!this.pathAttachmentPropertyPanel.isCurrentPropertyPanel()) {
            return;
        }
        PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)this.pathAttachmentPropertyPanel.attachmentModel;
        UndoManager.beginAndRecord(pathAttachmentModel);
        pathAttachmentModel.rotation = 0.0f;
        pathAttachmentModel.scaleX = 1.0f;
        pathAttachmentModel.setupScaleY = 1.0f;
        EditorGlobals.ui.updateToolbar();
    }
}

