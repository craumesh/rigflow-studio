package org.rigflow.editor.ui.dialog;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.EditorModelBase;
import org.rigflow.editor.model.EventModel;
import org.rigflow.editor.model.SelectableModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SkinModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.RigNameLink;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.editor.utils.UnstableOrderedSet;
import java.util.IdentityHashMap;
import java.util.Map;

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
            Map<SelectableModel, String> oldNames = new IdentityHashMap<>();
            for (Object item : this.items) {
                SelectableModel selectableModel = (SelectableModel)item;
                SlotModel slotModel = item instanceof AttachmentModel ? ((AttachmentModel)item).slot : null;
                Array<SelectableModel> siblings = new Array<>(selectableModel.getNameSiblings());
                siblings.removeValue(selectableModel, true);
                UndoManager.record(selectableModel);
                oldNames.put(selectableModel, selectableModel.getItemName());
                selectableModel.setItemName(EditorGlobals.uniqueName(name, siblings, slotModel), true);
                affectedSkeletons.add(selectableModel.getActiveSkeleton());
            }
            RigNameLink.follow(oldNames);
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

