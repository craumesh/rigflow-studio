package com.ownProject.rigflow.editor.properties.skin;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DuplicateKeyedItemsDialog;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.DeletableModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.DuplicatableModel;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.ConfirmDeleteItemsDialog;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SkinAttachmentsPropertyPanel extends PropertyPanelBase {
    final Array selectedItems = new Array();
    final Array<SkinModel> itemSkins = new Array<>();
    private ImageButton skinRemoveButton;

    public SkinAttachmentsPropertyPanel() {
        this.padBottom(0.0f);
        this.skinRemoveButton = EditorGlobals.createImageButton("skinRemove", UiStyleNames.BTN_GHOST_ACTION);
        this.skinRemoveButton.pad(0.0f);
        this.skinRemoveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Array<BoneModel> bones = new Array<>();
                Array<SkinModel> boneSkins = new Array<>();
                Array<ConstraintModel> constraints = new Array<>();
                Array<SkinModel> constraintSkins = new Array<>();
                int itemCount = selectedItems.size;
                for (int j = 0; j < itemCount; ++j) {
                    Object item = selectedItems.get(j);
                    SkinModel skinModel = itemSkins.get(j);
                    if (item instanceof BoneModel) {
                        bones.add((BoneModel)item);
                        boneSkins.add(skinModel);
                        continue;
                    }
                    if (!(item instanceof ConstraintModel)) continue;
                    constraints.add((ConstraintModel)item);
                    constraintSkins.add(skinModel);
                }
                UndoManager.setBatching(true);
                SkinMembershipService.removeBonesFromSkins(bones, boneSkins);
                SkinMembershipService.removeConstraintsFromSkins(constraints, constraintSkins);
                UndoManager.setBatching(false);
            }
        });
        new EditorTooltip(this.skinRemoveButton, EditorGlobals.localizeTooltip("Remove the items from the skin"));
    }

    @Override
    public void onDuplicate() {
        new DuplicateKeyedItemsDialog(this.selectedItems);
    }

    @Override
    public void onDelete() {
        new ConfirmDeleteItemsDialog(this.selectedItems).show(EditorGlobals.stage);
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.selectedItems).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        this.selectedItems.clear();
        this.itemSkins.clear();
        boolean canRename = true;
        boolean canDelete = true;
        boolean canDuplicate = !EditorGlobals.editor.animateMode;
        int nodeCount = selectedNodes.size;
        for (int j = 0; j < nodeCount; ++j) {
            ItemTreeNode node = selectedNodes.get(j);
            Object item = node.getValue();
            if (item instanceof DrawOrderEntryModel) {
                item = ((DrawOrderEntryModel)item).slotModel;
            }
            this.selectedItems.add(item);
            if (!(item instanceof SelectableModel)) {
                canRename = false;
            }
            if (!(item instanceof DeletableModel)) {
                canDelete = false;
            }
            if (!(item instanceof DuplicatableModel)) {
                canDuplicate = false;
            }
            if (item instanceof BoneModel) {
                if (((BoneModel)item).parent == null) {
                    canDuplicate = false;
                    canDelete = false;
                }
            } else if (!(item instanceof ConstraintModel)) {
                continue;
            }
            Object parentValue = node.getParent().getValue();
            if (parentValue instanceof SkinModel) {
                this.itemSkins.add((SkinModel)parentValue);
            }
        }
        this.renameButton.setDisabled(!canRename);
        this.deleteButton.setDisabled(!canDelete);
        this.duplicateButton.setDisabled(!canDuplicate);
        if (this.itemSkins.size != this.selectedItems.size) {
            this.itemSkins.clear();
        }
        this.setFocusButtonVisible(false, false);
        Cell<ImageButton> cell = this.headerButtonsTable.getCell(this.deleteButton);
        if (cell == null) {
            cell = this.headerButtonsTable.getCell(this.skinRemoveButton);
        }
        cell.setActor((this.itemSkins.notEmpty() ? this.skinRemoveButton : this.deleteButton));
        this.label.setText(EditorGlobals.tree.propertyPanels.formatSelectionTitle(this.selectedItems));
    }
}

