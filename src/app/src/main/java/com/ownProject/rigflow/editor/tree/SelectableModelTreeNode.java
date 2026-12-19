package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SelectableModel;

public class SelectableModelTreeNode extends Node {
    public SelectableModelTreeNode(SelectableModel model) {
        this.setActor(new Label("", EditorGlobals.skin) {
            @Override
            public void layout() {
                this.setText(model.getItemName());
                super.layout();
            }

            @Override
            public void draw(Batch batch, float x) {
                float originalY = this.getY();
                boolean shouldShiftY = EditorGlobals.fontSize != 11;
                if (shouldShiftY) {
                    this.setY(originalY + 1.0f);
                }
                super.draw(batch, x);
                if (shouldShiftY) {
                    this.setY(originalY);
                }
                SelectableModel value = (SelectableModel)getValue();
                boolean isActiveHierarchy = value == ((ItemTree)getTree()).hierarchyModel;
                if (isActiveHierarchy) {
                    batch.setColor(EditorGlobals.tempColorWithAlpha(this.getColor(), 0.6f));
                    batch.draw(EditorGlobals.whiteRegion, this.getX() - 1.0f, this.getY() + 3.0f, this.getGlyphLayout().width + 2.0f, 1.0f);
                }
            }

            @Override
            public float getPrefHeight() {
                return EditorGlobals.lineHeight;
            }
        });
        this.setValue(model);
    }
}

