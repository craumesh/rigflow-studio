package org.rigflow.editor.path;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.model.PathAttachmentModel;
import org.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import org.rigflow.editor.undo.UndoManager;

public final class PathConstantSpeedListener extends ChangeListener {
    private PathAttachmentPropertyPanel pathAttachmentPropertyPanel;

    public PathConstantSpeedListener(PathAttachmentPropertyPanel panel) {
        this.pathAttachmentPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)this.pathAttachmentPropertyPanel.attachmentModel;
        UndoManager.beginAndRecord(pathAttachmentModel);
        pathAttachmentModel.constantSpeed = this.pathAttachmentPropertyPanel.constantSpeedCheckBox.isChecked();
        UndoManager.commitGroup();
    }
}

