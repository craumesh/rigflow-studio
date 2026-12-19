package com.ownProject.rigflow.editor.action.tool;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.action.EditorActionRegistry;

public final class DrawOrderUpFiveAction extends EditorAction {
    private EditorActionRegistry actionRegistry;

    public DrawOrderUpFiveAction(EditorActionRegistry editorActionRegistry) {
        this.actionRegistry = editorActionRegistry;
    }

    @Override
    public boolean execute() {
        return this.actionRegistry.moveDrawOrderUp(5);
    }
}

