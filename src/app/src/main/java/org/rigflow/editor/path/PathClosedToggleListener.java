package org.rigflow.editor.path;

import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.mesh.weights.PathEditMode;
import org.rigflow.editor.model.PathAttachmentModel;
import org.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import org.rigflow.editor.undo.UndoManager;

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

