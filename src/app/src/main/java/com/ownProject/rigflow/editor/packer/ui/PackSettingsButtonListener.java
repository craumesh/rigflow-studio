package com.ownProject.rigflow.editor.packer.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.PackedExportPanel;

public final class PackSettingsButtonListener extends ChangeListener {
    private PackedExportPanel packedExportPanel;

    public PackSettingsButtonListener(PackedExportPanel panel) {
        this.packedExportPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        new TexturePackerSettingsDialog(this.packedExportPanel.packSourceSelectBox.getSelected().equals(EditorGlobals.localize("Image folders")), false).show(EditorGlobals.stage);
    }
}

