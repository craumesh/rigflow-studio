package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyedItem;
import com.ownProject.rigflow.editor.model.DuplicatableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class DuplicateKeyedItemsDialog extends EditorDialog {
    private final Array<? extends DuplicatableModel> items;

    public DuplicateKeyedItemsDialog(Array<? extends DuplicatableModel> selectedItems) {
        super(EditorGlobals.localize("Duplicate"));
        this.items = selectedItems;
        this.text(EditorGlobals.localize("Items have been keyed in animations.") + "\n\n" + EditorGlobals.localize("Do you want to duplicate the keys?"));
        this.getContentTable().padBottom(6.0f).padTop(2.0f);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE);
        boolean hasKeyedItem = false;
        for (Object item : selectedItems) {
            if (item instanceof AnimationKeyedItem && ((AnimationKeyedItem)item).isAnimated()) {
                hasKeyedItem = true;
                break;
            }
        }
        if (!hasKeyedItem) {
            this.result(Boolean.FALSE);
        } else {
            this.show(EditorGlobals.stage);
        }
    }

    @Override
    public void onResult(Object result) {
        try {
            boolean duplicateKeys = (Boolean)result;
            UnstableOrderedSet<SkeletonModel> skeletons = new UnstableOrderedSet<>();
            boolean hasSkeleton = false;
            Array<Object> copies = new Array<>();
            EditorGlobals.tree.saveAndSyncSelection();
            UndoManager.beginGroup();
            for (DuplicatableModel duplicatableModel : this.items) {
                Object copy = duplicatableModel.duplicate(duplicateKeys);
                if (duplicatableModel instanceof SkeletonModel) {
                    hasSkeleton = true;
                }
                if (!hasSkeleton) {
                    skeletons.add(duplicatableModel.getActiveSkeleton());
                }
                copies.add(copy);
            }
            if (hasSkeleton) {
                EditorGlobals.tree.rebuildAllTrees();
            } else {
                for (SkeletonModel skeleton : skeletons) {
                    EditorGlobals.tree.rebuildSkeletonTree(skeleton);
                }
            }
            for (Object copiedItem : copies) {
                EditorGlobals.tree.addSelectedItem(copiedItem);
            }
            EditorGlobals.tree.refreshTree();
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
        }
        catch (RuntimeException e) {
            throw new RuntimeException("Error duplicating: " + this.items, e);
        }
    }
}

