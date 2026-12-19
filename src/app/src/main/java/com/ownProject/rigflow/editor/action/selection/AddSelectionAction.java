package com.ownProject.rigflow.editor.action.selection;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.action.EditorActionRegistry;

public final class AddSelectionAction extends EditorAction {
    private int slotIndex;
    private EditorActionRegistry actionRegistry;

    public AddSelectionAction(EditorActionRegistry registry, int slotIndex) {
        this.actionRegistry = registry;
        this.slotIndex = slotIndex;
    }

    @Override
    public boolean execute() {
        return this.actionRegistry.restoreSelection(this.slotIndex, false);
    }
}

