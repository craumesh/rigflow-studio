package com.ownProject.rigflow.editor.properties.event;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class DuplicateEventDialog extends EditorDialog {
    private EventModel sourceEvent;
    private EventEditPanel eventEditPanel;

    DuplicateEventDialog(EventEditPanel eventEditPanel, String title, EventModel event) {
        super(title);
        this.eventEditPanel = eventEditPanel;
        this.sourceEvent = event;
    }

    @Override
    public void onResult(Object result) {
        UndoManager.beginGroup();
        EventModel duplicate = (EventModel)this.sourceEvent.duplicate((Boolean)result);
        EditorGlobals.tree.rebuildSkeletonTree(this.eventEditPanel.eventModel.skeleton);
        EditorGlobals.tree.selectItem(duplicate, true);
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
    }
}

