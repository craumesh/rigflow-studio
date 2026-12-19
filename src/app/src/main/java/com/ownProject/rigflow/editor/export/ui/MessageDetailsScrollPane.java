package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;

final class MessageDetailsScrollPane extends EditorScrollPane {
    private Table contentTable;
    private MessageDetailsDialog dialog;

    MessageDetailsScrollPane(MessageDetailsDialog dialog, Actor actor, String styleName, Table contentTable) {
        super(actor, styleName);
        this.dialog = dialog;
        this.contentTable = contentTable;
    }

    @Override
    public void layout() {
        super.layout();
        float padRight = this.isScrollY() ? -10.0f : 0.0f;
        if (this.dialog.getPadRight() != padRight) {
            this.dialog.detailsCell.padRight(padRight);
            this.contentTable.invalidateHierarchy();
        }
    }
}

