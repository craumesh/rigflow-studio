package org.rigflow.editor.tree;

import org.rigflow.editor.ui.widget.LabeledDrawable;

public final class LabeledIconDrawable extends TreeNodeIconDrawable {
    private LabeledDrawable labeledDrawable;

    public LabeledIconDrawable(LabeledDrawable labeledDrawable) {
        this.labeledDrawable = labeledDrawable;
    }

    @Override
    protected String getDrawableName() {
        return this.labeledDrawable.getOverlayIconName();
    }
}

