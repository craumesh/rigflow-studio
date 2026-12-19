package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.MultiImageFilePropertyPanel;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;

public final class ImageFilesSetParentToggleListener extends ChangeListener {
    private MultiImageFilePropertyPanel propertyContainer;

    public ImageFilesSetParentToggleListener(MultiImageFilePropertyPanel container) {
        this.propertyContainer = container;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (!this.propertyContainer.setParentButton.isChecked()) {
            this.propertyContainer.setParentButton.setChecked(false);
            EditorGlobals.editor.cancelMode();
            return;
        }
        InteractiveEditMode.chooseImagesParent(this.propertyContainer.items, this.propertyContainer.setParentButton);
    }
}

