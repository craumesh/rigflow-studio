package com.ownProject.rigflow.editor.action.selection;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.tool.StoredSelectionItem;
import com.ownProject.rigflow.editor.tool.StoredVertexSelection;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class StoreSelectionAction extends EditorAction {
    private int slot;

    public StoreSelectionAction(int slot) {
        this.slot = slot;
    }

    @Override
    public boolean execute() {
        OrderedSet<Object> selection = new OrderedSet<>();
        if (EditorGlobals.editor.dopesheetFocused && EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectedKeys.notEmpty()) {
            selection.addAll((OrderedSet)EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectedKeys);
        }
        if (EditorGlobals.actions.selected.notEmpty()) {
            selection.addAll((ObjectSet)EditorGlobals.actions.selected);
        }
        if (EditorGlobals.tree.uiSelection.notEmpty()) {
            for (ItemTreeNode node : EditorGlobals.tree.uiSelection.toArray()) {
                Object selectedObject = node.getValue();
                if (selectedObject instanceof DrawOrderEntryModel) {
                    selection.add(new StoredSelectionItem(((DrawOrderEntryModel)selectedObject).slotModel));
                    continue;
                }
                selection.add(new StoredSelectionItem(selectedObject));
            }
        }
        if (EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            selection.add(new StoredVertexSelection(EditorGlobals.editor.selectionMgr.selectedVertices));
        }
        if (selection.isEmpty()) {
            return false;
        }
        Array<Object> storedItems = EditorGlobals.editor.project.storedSelections[this.slot];
        if (storedItems == null) {
            storedItems = new Array<>();
            EditorGlobals.editor.project.storedSelections[this.slot] = storedItems;
        } else {
            storedItems.clear();
        }
        for (Object item : selection) {
            storedItems.add(item);
        }
        EditorGlobals.ui.showToast(EditorGlobals.localizeFormat("Selection %1 stored.", this.slot));
        return true;
    }
}

