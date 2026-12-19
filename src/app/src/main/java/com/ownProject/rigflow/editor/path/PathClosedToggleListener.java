package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.PathEditMode;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathClosedToggleListener extends ClickListener {
    private PathAttachmentPropertyPanel pathAttachmentPropertyPanel;

    public PathClosedToggleListener(PathAttachmentPropertyPanel panel) {
        this.pathAttachmentPropertyPanel = panel;
    }

    @Override
    public void clicked(InputEvent inputEvent, float x, float y) {
        if (EditorGlobals.editor.selectionMgr instanceof PathEditMode) {
            ((PathEditMode)EditorGlobals.editor.selectionMgr).newPathSelectionBox.finishHull();
        }
        PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)this.pathAttachmentPropertyPanel.attachmentModel;
        UndoManager.beginAndRecord(pathAttachmentModel);
        UndoManager.record(pathAttachmentModel.edges);
        pathAttachmentModel.closed = this.pathAttachmentPropertyPanel.closedCheckBox.isChecked();
        if (pathAttachmentModel.closed) {
            PathAttachmentModel closedPath = pathAttachmentModel;
            closedPath.addEdge(closedPath.vertices.size - 4, 2);
        } else {
            PathAttachmentModel openPath = pathAttachmentModel;
            openPath.removeEdgeBetween(openPath.vertices.size - 4, 2);
        }
        UndoManager.commitGroup();
    }
}

