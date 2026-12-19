package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.menu.FilterToggleButton;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuItemButton;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;

public class TreeFilterPanel extends FilterToggleButton {
    PopupMenuItemButton bonesButton;
    PopupMenuItemButton slotsButton;
    PopupMenuItemButton regionsButton;
    PopupMenuItemButton meshesButton;
    PopupMenuItemButton boundingBoxesButton;
    PopupMenuItemButton clippingButton;
    PopupMenuItemButton pathsButton;
    PopupMenuItemButton pointsButton;
    PopupMenuItemButton skinPlaceholdersButton;
    EditorCheckBox textSearchFiltersCheckBox = new EditorCheckBox(EditorGlobals.localize("Text search filters"));
    EditorCheckBox aboveTextSearchFiltersCheckBox;

    public TreeFilterPanel() {
        super(EditorGlobals.prefs.treeFilters, EditorGlobals.prefs.treeFilter);
        this.textSearchFiltersCheckBox.getLabelCell().space(2.0f);
        this.textSearchFiltersCheckBox.setProgrammaticChangeEvents(false);
        this.textSearchFiltersCheckBox.setChecked(EditorGlobals.prefs.textSearchFilters);
        this.aboveTextSearchFiltersCheckBox = new EditorCheckBox(EditorGlobals.localize("Text search filters"));
        this.aboveTextSearchFiltersCheckBox.getLabelCell().space(2.0f);
        this.aboveTextSearchFiltersCheckBox.setProgrammaticChangeEvents(false);
        this.aboveTextSearchFiltersCheckBox.setChecked(EditorGlobals.prefs.textSearchFilters);
        this.belowTable = EditorGlobals.rowTable(0);
        this.belowTable.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz-light"))).pad(4.0f, 1.0f, 4.0f, 2.0f).height(1.0f).growX().colspan(2).row();
        this.belowTable.add(this.textSearchFiltersCheckBox).left().padLeft(4.0f).padRight(3.0f).padBottom(1.0f);
        this.aboveTable = EditorGlobals.rowTable(0);
        this.aboveTable.add(this.aboveTextSearchFiltersCheckBox).left().padTop(-1.0f).padLeft(4.0f).padRight(3.0f).padBottom(1.0f).row();
        this.aboveTable.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz-light"))).pad(4.0f, 0.0f, 4.0f, 3.0f).height(1.0f).growX().colspan(2);
        this.bonesButton = this.selectionPopupMenu.addItem("icon-bone", EditorGlobals.localize("Bones"), "bones");
        this.slotsButton = this.selectionPopupMenu.addItem("icon-slot-colored", EditorGlobals.localize("Slots"), "slots");
        this.regionsButton = this.selectionPopupMenu.addItem("icon-region", EditorGlobals.localize("Regions"), "regions");
        this.meshesButton = this.selectionPopupMenu.addItem("icon-mesh", EditorGlobals.localize("Meshes"), "meshes");
        this.boundingBoxesButton = this.selectionPopupMenu.addItem("icon-boundingBox-colored", EditorGlobals.localize("Bounding Boxes"), "bounds");
        this.clippingButton = this.selectionPopupMenu.addItem("icon-clipping-colored", EditorGlobals.localize("Clipping"), "clipping");
        this.pathsButton = this.selectionPopupMenu.addItem("icon-path-colored", EditorGlobals.localize("Paths"), "paths");
        this.pointsButton = this.selectionPopupMenu.addItem("icon-point-colored", EditorGlobals.localize("Points"), "points");
        this.skinPlaceholdersButton = this.selectionPopupMenu.addItem("icon-skinPlaceholder", EditorGlobals.localize("Skin Placeholders"), "placeholders");
        this.bonesButton.getImageCell().padLeft(5.0f);
        this.slotsButton.getImageCell().padLeft(5.0f);
        this.regionsButton.getImageCell().padLeft(5.0f);
        this.meshesButton.getImageCell().padLeft(5.0f);
        this.boundingBoxesButton.getImageCell().padLeft(5.0f);
        this.clippingButton.getImageCell().padLeft(4.0f);
        this.pathsButton.getImageCell().padLeft(5.0f);
        this.pointsButton.getImageCell().padLeft(5.0f);
        this.skinPlaceholdersButton.getImageCell().padLeft(5.0f);
        this.bonesButton.getLabelCell().padLeft(0.0f);
        this.slotsButton.getLabelCell().padLeft(1.0f);
        this.regionsButton.getLabelCell().padLeft(1.0f);
        this.meshesButton.getLabelCell().padLeft(0.0f);
        this.boundingBoxesButton.getLabelCell().padLeft(1.0f);
        this.clippingButton.getLabelCell().padLeft(1.0f);
        this.pathsButton.getLabelCell().padLeft(0.0f);
        this.pointsButton.getLabelCell().padLeft(0.0f);
        this.skinPlaceholdersButton.getLabelCell().padLeft(2.0f);
        this.syncMenuSelection();
        this.filterButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                onFilterChanged();
                EditorGlobals.prefs.save();
            }
        });
        this.textSearchFiltersCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                aboveTextSearchFiltersCheckBox.setChecked(textSearchFiltersCheckBox.isChecked());
                onFilterChanged();
                EditorGlobals.prefs.save();
            }
        });
        this.aboveTextSearchFiltersCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                textSearchFiltersCheckBox.setChecked(aboveTextSearchFiltersCheckBox.isChecked());
                onFilterChanged();
                EditorGlobals.prefs.save();
            }
        });
        new EditorTooltip(this.aboveTextSearchFiltersCheckBox, EditorGlobals.localizeTooltip("When checked, searching the tree hides all items that do not match"));
        new EditorTooltip(this.textSearchFiltersCheckBox, EditorGlobals.localizeTooltip("When checked, searching the tree hides all items that do not match"));
    }

    @Override
    public final void resetFilter() {
        super.resetFilter();
        this.textSearchFiltersCheckBox.setChecked(false);
        this.aboveTextSearchFiltersCheckBox.setChecked(false);
        this.onFilterChanged();
        EditorGlobals.prefs.save();
    }

    @Override
    public final void onFilterChanged() {
        EditorGlobals.prefs.treeFilter = this.isFilterActive();
        EditorGlobals.prefs.textSearchFilters = this.textSearchFiltersCheckBox.isChecked();
        EditorGlobals.editor.cancelMode();
        TreePanel treePanel = EditorGlobals.tree;
        treePanel.rebuildAllTrees(true);
        treePanel = EditorGlobals.tree;
        treePanel.selectOnly(null);
        EditorGlobals.tree.updateSearchFilter();
    }

    @Override
    public final boolean isFilterActive() {
        if (super.isFilterActive()) {
            return true;
        }
        return this.filterButton.isChecked() && this.textSearchFiltersCheckBox.isChecked();
    }

    public final boolean isTextSearchFilterActive() {
        return this.isFilterActive() && this.textSearchFiltersCheckBox.isChecked();
    }
}

