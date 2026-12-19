package com.ownProject.rigflow.editor.properties;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;

public abstract class PropertyPanelBase extends TreePropertyContainer {
    public ImageButton focusButton;
    public ImageButton duplicateButton = new UnpaddedImageButton("duplicate");
    public ImageButton renameButton = new UnpaddedImageButton("rename");
    public ImageButton deleteButton = new UnpaddedImageButton("delete");
    private boolean focusVisible;
    private boolean inBoneHierarchy;

    public PropertyPanelBase() {
        this.headerButtonsTable.add(this.duplicateButton);
        this.headerButtonsTable.add(this.renameButton);
        this.headerButtonsTable.add(this.deleteButton);
        new EditorTooltip(this.duplicateButton, EditorGlobals.localizeTooltip("Duplicate"));
        new EditorTooltip(this.renameButton, EditorGlobals.localizeTooltip("Rename"));
        new EditorTooltip(this.deleteButton, EditorGlobals.localizeTooltip("Delete"));
        this.duplicateButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                onDuplicate();
            }
        });
        this.deleteButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                onDelete();
            }
        });
        this.renameButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                onRename();
            }
        });
    }

    public void onDuplicate() {
    }

    public void onDelete() {
    }

    public void onRename() {
    }

    public void onFocus() {
    }

    public void setFocusButtonVisible(boolean showFocus, boolean boneHierarchy) {
        if (this.focusVisible == showFocus && this.inBoneHierarchy == boneHierarchy) {
            return;
        }
        this.focusVisible = showFocus;
        this.inBoneHierarchy = boneHierarchy;
        Array<Actor> buttons = new Array<>(this.headerButtonsTable.getChildren());
        if (this.focusButton != null) {
            buttons.removeValue(this.focusButton, true);
        }
        this.headerButtonsTable.clearChildren();
        if (showFocus) {
            if (this.focusButton == null) {
                this.focusButton = EditorGlobals.createImageButton("focus", UiStyleNames.BTN_GHOST_ACTION);
                this.focusButton.pad(0.0f);
                this.focusButton.getImageCell().pad(0.0f);
                this.focusButton.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent changeEvent, Actor actor) {
                        onFocus();
                    }
                });
                if (boneHierarchy) {
                    new EditorTooltip(this.focusButton, EditorGlobals.localizeTooltip("Select in the bone hierarchy"));
                } else {
                    new EditorTooltip(this.focusButton, EditorGlobals.localizeTooltip("Select in the tree"));
                }
            }
            buttons.insert(0, this.focusButton);
        }
        for (Actor actor : buttons) {
            this.headerButtonsTable.add(actor);
        }
    }
}

