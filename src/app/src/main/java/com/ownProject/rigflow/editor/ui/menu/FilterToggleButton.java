package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.tooltip.HoverTooltipListener;

public class FilterToggleButton extends ImageButton {
    public final HoverTooltipListener tooltipListener;
    private ImageTextButton resetButton;
    public final ImageTextButton filterButton;
    final Table buttonsTable;
    Cell<SelectionPopupMenu> menuCell;
    public final SelectionPopupMenu selectionPopupMenu;
    public Table belowTable;
    public Table aboveTable;
    float tooltipPrefHeight;
    private Drawable filterDrawable;
    private Drawable filterActiveDrawable;
    boolean isSelectionUpdatePending;
    private Array<String> selectedItems;

    public FilterToggleButton(Array<String> selectedItems, boolean isFilterEnabled) {
        super(EditorGlobals.skin, "filter");
        this.selectedItems = selectedItems;
        this.setStyle(new ImageButtonStyle(this.getStyle()));
        this.tooltipListener = new HoverTooltipListener(this, true) {
            @Override
            public void showPopup() {
                this.container.clearActions();
                menuCell.height(Value.prefHeight);
                this.table.invalidateHierarchy();
                this.container.pack();
                tooltipPrefHeight = this.container.getPrefHeight();
                super.showPopup();
                filterButton.setChecked(true);
            }

            @Override
            protected float getPopupHeight() {
                return tooltipPrefHeight;
            }

            @Override
            protected void onShowBelow() {
                float menuHeight = menuCell.getPrefHeight();
                this.table.clearChildren();
                this.table.add(buttonsTable).row();
                menuCell = this.table.add(selectionPopupMenu).height(menuHeight).growX().padBottom(1.0f);
                this.table.row();
                if (belowTable != null) {
                    this.table.add(belowTable).fillX();
                }
                selectionPopupMenu.pad(6.0f, 0.0f, -1.0f, 0.0f);
                selectionPopupMenu.invalidateHierarchy();
                this.container.pack();
            }

            @Override
            protected void onShowAbove() {
                float menuHeight = menuCell.getPrefHeight();
                this.table.clearChildren();
                if (aboveTable != null) {
                    this.table.add(aboveTable).fillX().row();
                }
                menuCell = this.table.add(selectionPopupMenu).height(menuHeight).growX();
                this.table.row();
                this.table.add(buttonsTable);
                selectionPopupMenu.pad(0.0f, 0.0f, 6.0f, 0.0f);
                selectionPopupMenu.invalidateHierarchy();
                this.container.pack();
            }
        };
        this.addListener(this.tooltipListener);
        this.filterDrawable = EditorGlobals.skin.getDrawable("icon-filter");
        this.filterActiveDrawable = EditorGlobals.skin.getDrawable("icon-filter-active");
        this.selectionPopupMenu = new SelectionPopupMenu() {
            @Override
            public PopupMenuItemButton addItem(String iconName, String text, Object userObject) {
                PopupMenuItemButton button = super.addItem(iconName, text, userObject);
                if (selectedItems.isEmpty() || selectedItems.contains((String)button.getUserObject(), false)) {
                    button.setChecked(true);
                }
                return button;
            }

            @Override
            public void draw(Batch batch, float parentAlpha) {
                super.draw(batch, parentAlpha);
                drawMenuOverlay(batch, parentAlpha);
            }
        };
        this.selectionPopupMenu.setClip(true);
        this.selectionPopupMenu.pad(5.0f, 0.0f, 0.0f, 0.0f).setBackground((Drawable)null);
        this.filterButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Filter"), "filter");
        this.filterButton.setChecked(isFilterEnabled);
        this.resetButton = new ImageTextButton(EditorGlobals.localize("Reset"), EditorGlobals.skin, "reset") {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                this.setDisabled(!filterButton.isChecked());
                super.draw(batch, parentAlpha);
            }
        };
        this.buttonsTable = new Table();
        this.buttonsTable.defaults().space(6.0f);
        this.buttonsTable.add(this.filterButton);
        this.buttonsTable.add(this.resetButton);
        this.tooltipListener.table.pad(4.0f);
        this.tooltipListener.table.add(this.buttonsTable).row();
        this.menuCell = this.tooltipListener.table.add(this.selectionPopupMenu);
        this.selectionPopupMenu.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isSelectionUpdatePending) {
                    return;
                }
                isSelectionUpdatePending = true;
                addAction(new Action() {
                    @Override
                    public boolean act(float delta) {
                        FilterToggleButton.this.isSelectionUpdatePending = false;
                        selectedItems.clear();
                        for (Actor actor : FilterToggleButton.this.selectionPopupMenu.getChildren()) {
                            PopupMenuItemButton selectionPopupMenuImageUpButton = (PopupMenuItemButton)actor;
                            String name = (String)selectionPopupMenuImageUpButton.getUserObject();
                            if (!selectionPopupMenuImageUpButton.isChecked()) continue;
                            selectedItems.add(name);
                        }
                        if (selectedItems.size == FilterToggleButton.this.selectionPopupMenu.getChildren().size) {
                            selectedItems.clear();
                        }
                        FilterToggleButton.this.onFilterChanged();
                        EditorGlobals.prefs.save();
                        return true;
                    }
                });
            }
        });
        this.filterButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                selectionPopupMenu.clearActions();
                float fromHeight = selectionPopupMenu.getHeight();
                float toHeight = filterButton.isChecked() ? selectionPopupMenu.getPrefHeight() : 0.0f;
                selectionPopupMenu.addAction(new TemporalAction(EditorGlobals.advancedPrefs.animations ? 0.3f : 0.1f) {
                    @Override
                    public void update(float percent) {
                        FilterToggleButton.this.menuCell.height(Math.round(Interpolation.fade.apply(fromHeight, toHeight, percent)));
                        FilterToggleButton.this.selectionPopupMenu.invalidateHierarchy();
                        FilterToggleButton.this.tooltipListener.container.pack();
                    }
                });
                if (!filterButton.isChecked()) {
                    tooltipListener.hidePopup();
                }
            }
        });
        this.resetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                resetFilter();
            }
        });
        this.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (this.getPressedButton() == Input.Buttons.RIGHT) {
                    filterButton.toggle();
                }
            }
        });
    }

    public void resetFilter() {
        this.selectionPopupMenu.setAllChecked(true);
    }

    protected void drawMenuOverlay(Batch batch, float parentAlpha) {
    }

    public final void syncMenuSelection() {
        this.tooltipListener.container.pack();
        for (Actor actor : this.selectionPopupMenu.getChildren()) {
            PopupMenuItemButton selectionPopupMenuImageUpButton = (PopupMenuItemButton)actor;
            String name = (String)selectionPopupMenuImageUpButton.getUserObject();
            selectionPopupMenuImageUpButton.setProgrammaticChangeEvents(false);
            selectionPopupMenuImageUpButton.setChecked(this.selectedItems.isEmpty() || this.selectedItems.contains(name, false));
            selectionPopupMenuImageUpButton.setProgrammaticChangeEvents(true);
        }
    }

    protected void onFilterChanged() {
    }

    public boolean isFilterActive() {
        if (!this.filterButton.isChecked()) return false;
        if (!this.selectedItems.notEmpty()) return false;
        for (Actor actor : this.selectionPopupMenu.getChildren()) {
            if (!((PopupMenuItemButton)actor).isChecked()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        boolean isActive = this.isFilterActive();
        this.setChecked(isActive || this.tooltipListener.container.hasParent());
        this.getStyle().imageUp = isActive ? this.filterActiveDrawable : this.filterDrawable;
        ImageTextButton imageTextButton = this.filterButton;
        imageTextButton.getStyle().imageUp = isActive ? this.filterActiveDrawable : this.filterDrawable;
        super.draw(batch, parentAlpha);
    }
}

