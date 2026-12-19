package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.action.EditorActionRegistry;

public final class DrawOrderDownFiveAction extends EditorAction {
    private EditorActionRegistry actionRegistry;

    public DrawOrderDownFiveAction(EditorActionRegistry editorActionRegistry) {
        this.actionRegistry = editorActionRegistry;
    }

    @Override
    public boolean execute() {
        return this.actionRegistry.moveDrawOrderDown(5);
    }
}

