package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.action.EditorActionRegistry;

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

