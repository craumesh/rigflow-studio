package org.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.tool.mode.ClippingEndSlotPicker;

public final class ClippingEndSlotEditListener extends ChangeListener {
    public final ClippingEditPanel panel;

    ClippingEndSlotEditListener(ClippingEditPanel clippingEditPanel) {
        this.panel = clippingEditPanel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.ui.showToast(EditorGlobals.localize("Choose a new end slot."));
        EditorGlobals.editor.setMode(new ClippingEndSlotPicker(this));
    }
}

