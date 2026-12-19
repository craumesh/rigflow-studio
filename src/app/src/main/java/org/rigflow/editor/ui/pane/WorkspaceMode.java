package org.rigflow.editor.ui.pane;

import org.rigflow.editor.action.ActionContextFlags;

/**
 * Defines which editor workspace mode(s) a view is available in.
 */
public enum WorkspaceMode {
    ANIMATE(ActionContextFlags.ANIMATE),
    BOTH(ActionContextFlags.BOTH);

    public final int contextFlag;

    private WorkspaceMode(int contextFlag) {
        this.contextFlag = contextFlag;
    }

    public boolean isAvailableIn(boolean animateMode) {
        return this == BOTH || animateMode;
    }
}
