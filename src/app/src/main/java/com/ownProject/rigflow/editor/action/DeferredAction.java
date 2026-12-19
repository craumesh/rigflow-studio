package com.ownProject.rigflow.editor.action;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public abstract class DeferredAction {
    public final boolean requiresChanges;
    public static final DeferredAction cancelModeAction = new DeferredAction(false) {
        @Override
        public void execute() {
            EditorGlobals.editor.cancelMode();
        }
    };

    public DeferredAction(boolean requiresChanges) {
        this.requiresChanges = requiresChanges;
    }

    public abstract void execute();
}

