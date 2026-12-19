package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.ImageFilePropertyPanel;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;

public final class SetParentToggleListener extends ChangeListener {
    private ImageFilePropertyPanel propertyContainer;

    public SetParentToggleListener(ImageFilePropertyPanel container) {
        this.propertyContainer = container;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (!this.propertyContainer.setParentButton.isChecked()) {
            this.propertyContainer.setParentButton.setChecked(false);
            EditorGlobals.editor.cancelMode();
            return;
        }
        InteractiveEditMode.chooseAttachmentsParent(Array.with(this.propertyContainer.imageFileItem.createRootAttachmentModel()), this.propertyContainer.setParentButton, true);
    }
}

