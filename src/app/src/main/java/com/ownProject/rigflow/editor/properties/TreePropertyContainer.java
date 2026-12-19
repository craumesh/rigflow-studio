package com.ownProject.rigflow.editor.properties;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;

public abstract class TreePropertyContainer extends Table {
    public Table contentTable;
    public Table headerButtonsTable;
    public Label label = new Label("", EditorGlobals.skin);

    public TreePropertyContainer() {
        super(EditorGlobals.skin);
        this.label.setColor(EditorUi.headerColor);
        this.label.setEllipsis(true);
        this.contentTable = new Table(EditorGlobals.skin);
        this.contentTable.defaults().space(6.0f);
        this.headerButtonsTable = new Table(EditorGlobals.skin);
        this.headerButtonsTable.padRight(0.0f).defaults().space(2.0f).size(26.0f, EditorGlobals.buttonHeight);
        this.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_INSPECTOR));
        this.pad(8.0f, 10.0f, 10.0f, 10.0f);
        this.defaults().space(6.0f);
        this.add(this.label).padLeft(0.0f).left().center().expandX().fillX().width(0.0f);
        this.add(this.headerButtonsTable).padLeft(4.0f).center();
        this.row();
        this.add(this.contentTable).padLeft(0.0f).expand().fill().colspan(2);
    }

    public final boolean isCurrentPropertyPanel() {
        TreePanel treePanel = EditorGlobals.tree;
        return this == treePanel.treePropertyContainer;
    }

    public abstract void setSelection(Array<ItemTreeNode> selectedNodes);
}

