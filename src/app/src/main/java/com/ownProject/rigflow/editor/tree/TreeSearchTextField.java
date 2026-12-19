package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.ui.find.SearchNavigationListener;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;

public final class TreeSearchTextField extends EditorTextField {
    private Drawable errorBackground;
    private Drawable focusBackground;
    public final TreePanel treePanel;

    TreeSearchTextField(TreePanel treePanel, String text, Drawable errorBackground, Drawable focusBackground) {
        super(text);
        this.treePanel = treePanel;
        this.errorBackground = errorBackground;
        this.focusBackground = focusBackground;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.getStyle().focusedBackground = this.treePanel.searchInvalid ? this.errorBackground : this.focusBackground;
        super.draw(batch, parentAlpha);
    }

    @Override
    public InputListener createInputListener() {
        return new SearchNavigationListener(this);
    }
}

