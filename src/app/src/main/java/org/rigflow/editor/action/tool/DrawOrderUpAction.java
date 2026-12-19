package org.rigflow.editor.action.tool;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.action.EditorActionRegistry;

public final class DrawOrderUpAction extends EditorAction {
    private EditorActionRegistry actionRegistry;

    public DrawOrderUpAction(EditorActionRegistry editorActionRegistry) {
        this.actionRegistry = editorActionRegistry;
    }

    @Override
    public boolean execute() {
        return this.actionRegistry.moveDrawOrderUp(1);
    }
}

