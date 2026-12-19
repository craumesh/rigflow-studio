package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.slot.SlotPropertyPanel;

public final class SelectDrawOrderRootListener extends ChangeListener {
    private SlotPropertyPanel slotPropertyPanel;

    public SelectDrawOrderRootListener(SlotPropertyPanel panel) {
        this.slotPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.tree.selectItem(this.slotPropertyPanel.slotModel.drawOrderPart, false);
        EditorGlobals.tree.scrollToSelection(true);
    }
}

