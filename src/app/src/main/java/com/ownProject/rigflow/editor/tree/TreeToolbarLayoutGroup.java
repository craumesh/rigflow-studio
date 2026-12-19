package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.toolbar.ToolbarRowGroup;

final class TreeToolbarLayoutGroup extends ToolbarRowGroup {
    private ToolbarRowGroup filterButtonsGroup;
    private Container separatorContainer;
    private Table buttonsTable;
    private Container searchContainer;
    private TreePanel treePanel;

    TreeToolbarLayoutGroup(TreePanel treePanel, ToolbarRowGroup filterButtonsGroup, Container separatorContainer, Table buttonsTable, Container searchContainer) {
        this.treePanel = treePanel;
        this.filterButtonsGroup = filterButtonsGroup;
        this.separatorContainer = separatorContainer;
        this.buttonsTable = buttonsTable;
        this.searchContainer = searchContainer;
    }

    @Override
    public void validate() {
        if (!this.needsLayout()) {
            return;
        }
        this.clearChildren();
        this.filterButtonsGroup.clearChildren();
        this.filterButtonsGroup.addActor(this.treePanel.bonesToggleButton);
        this.filterButtonsGroup.addActor(this.treePanel.slotsToggleButton);
        this.filterButtonsGroup.addActor(this.treePanel.attachmentsToggleButton);
        float totalWidth = this.getWidth();
        float remainingWidth = totalWidth - (this.separatorContainer.getPrefWidth() + this.buttonsTable.getPrefWidth());
        if (remainingWidth < this.searchContainer.getMinWidth()) {
            this.searchContainer.prefWidth(Math.max(0.0f, totalWidth));
            this.addActor(this.searchContainer);
            this.addActor(this.buttonsTable);
            if (this.buttonsTable.getPrefWidth() > totalWidth) {
                this.filterButtonsGroup.removeActor(this.treePanel.bonesToggleButton);
            }
            if (this.buttonsTable.getPrefWidth() > totalWidth) {
                this.filterButtonsGroup.removeActor(this.treePanel.slotsToggleButton);
            }
            if (this.buttonsTable.getPrefWidth() > totalWidth) {
                this.filterButtonsGroup.removeActor(this.treePanel.attachmentsToggleButton);
            }
        } else {
            this.searchContainer.prefWidth(Math.min(remainingWidth, EditorGlobals.scaleCeil(250.0f)));
            this.addActor(this.searchContainer);
            this.addActor(this.separatorContainer);
            this.addActor(this.buttonsTable);
        }
        super.validate();
    }
}

