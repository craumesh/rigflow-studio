package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class AttachmentFilterButton extends ImageButton {

    public AttachmentFilterButton(Skin skin, String styleName) {
        super(skin, styleName);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        Array<String> treeFilters = EditorGlobals.prefs.treeFilters;
        this.setChecked(EditorGlobals.prefs.treeFilter && (treeFilters.isEmpty() || treeFilters.contains("regions", false) || treeFilters.contains("meshes", false) || treeFilters.contains("bounds", false) || treeFilters.contains("placeholders", false) || treeFilters.contains("paths", false) || treeFilters.contains("clipping", false) || treeFilters.contains("points", false)));
        super.draw(batch, parentAlpha);
    }
}

