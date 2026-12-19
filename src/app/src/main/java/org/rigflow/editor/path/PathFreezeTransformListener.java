package org.rigflow.editor.path;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.PathAttachmentModel;
import org.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import org.rigflow.editor.undo.UndoManager;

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

