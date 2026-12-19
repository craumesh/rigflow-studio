package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class RenameItemsDialog extends NameInputDialog {
    private final Array<? extends EditorModelBase> items;

    public RenameItemsDialog(Array<? extends EditorModelBase> selectedItems) {
        super(EditorGlobals.localize("Rename"), EditorGlobals.localize("Enter a new name for the items:"), null);
        this.items = selectedItems;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String name = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, name)) {
            return;
        }
        for (Object item : this.items) {
            if (item instanceof SkinModel && name.equalsIgnoreCase("default")) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name reserved"), EditorGlobals.localize("The skin name \"default\" is reserved.\nPlease enter a different name."), this);
                return;
            }
            if (!(item instanceof SkinModel) && !(item instanceof EventModel) && !(item instanceof AnimationModel)) continue;
            if (!this.containsSlash(this, name)) continue;
            return;
        }
        super.onResult(result);
    }

    @Override
    protected void applyName(String name) {
        try {
            UnstableOrderedSet<SkeletonModel> affectedSkeletons = new UnstableOrderedSet<>();
            for (Object item : this.items) {
                SelectableModel selectableModel = (SelectableModel)item;
                SlotModel slotModel = item instanceof AttachmentModel ? ((AttachmentModel)item).slot : null;
                Array<SelectableModel> siblings = new Array<>(selectableModel.getNameSiblings());
                siblings.removeValue(selectableModel, true);
                UndoManager.record(selectableModel);
                selectableModel.setItemName(EditorGlobals.uniqueName(name, siblings, slotModel), true);
                affectedSkeletons.add(selectableModel.getActiveSkeleton());
            }
            for (SkeletonModel skeleton : affectedSkeletons) {
                EditorGlobals.tree.rebuildSkeletonTree(skeleton);
            }
            EditorGlobals.ui.updateToolbar();
        }
        catch (RuntimeException e) {
            throw new RuntimeException("Error renaming: " + this.items, e);
        }
    }
}

