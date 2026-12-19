package com.ownProject.rigflow.editor.properties.slot;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DuplicateSlotKeysDialog;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.runtime.BlendMode;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameSlotDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.concurrent.atomic.AtomicReference;

public final class SlotEditPanel extends SlotPropertyPanel {
    public SlotEditPanel() {
        new EditorTooltip(this.setParentButton, EditorGlobals.localizeTooltip("Sets the slot's parent bone"), "Set Parent");
        this.setParentButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!setParentButton.isChecked()) {
                    setParentButton.setChecked(false);
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                InteractiveEditMode.chooseSlotParent(slotModel, setParentButton);
            }
        });
        this.boneSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SlotModel slot = slotModel;
                if (boneSelectBox.getSelectedIndex() == 0) {
                    return;
                }
                if (boneSelectBox.getSelected().equals(EditorGlobals.localize("Bone"))) {
                    BoneModel parentBone = slot.bone;
                    UndoManager.beginGroup();
                    BoneModel newBone = new BoneModel();
                    newBone.skeleton = slot.skeleton;
                    newBone.name = EditorGlobals.uniqueName(slot.name, slot.skeleton.bones, null);
                    newBone.parent = parentBone;
                    newBone.color.set(parentBone.color);
                    newBone.setupX = parentBone.length;
                    newBone.transformMode = TransformMode.normal;
                    for (SkinModel skinModel : parentBone.skins) {
                        skinModel.addBone(newBone);
                    }
                    if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                        Vector2 parentOrigin = Editor.worldToLocal(parentBone, new Vector2());
                        newBone.setupX = parentOrigin.x;
                        newBone.setupY = parentOrigin.y;
                    }
                    UndoManager.record(newBone.skeleton.bones);
                    newBone.skeleton.addBone(newBone);
                    newBone.skeleton.updateWorldTransform();
                    EditorGlobals.tree.treeHierarchyHelper.dropItem(slot.getItemTreeNode(false), slot, newBone, false);
                    EditorGlobals.tree.treeHierarchyHelper.finishDrop();
                    EditorGlobals.editor.updateSlotVisibility(newBone.skeleton);
                    EditorGlobals.tree.rebuildSkeletonTree(newBone.skeleton);
                    if (!EditorGlobals.isShiftDown()) {
                        EditorGlobals.actions.selectOnly(newBone);
                    }
                    EditorGlobals.tree.selectOnly();
                } else if (boneSelectBox.getSelected().equals(EditorGlobals.localize("Bounding Box"))) {
                    EditorGlobals.projectActions.showNewBoundingBoxDialog(slot.bone, slot, null);
                } else if (boneSelectBox.getSelected().equals(EditorGlobals.localize("Clipping"))) {
                    EditorGlobals.projectActions.showNewClippingDialog(slot.bone, slot, null);
                } else if (boneSelectBox.getSelected().equals(EditorGlobals.localize("Point"))) {
                    EditorGlobals.projectActions.showNewPointDialog(slot.bone, slot, null);
                } else if (boneSelectBox.getSelected().equals(EditorGlobals.localize("Path"))) {
                    EditorGlobals.projectActions.showNewPathDialog(slot.bone, slot, null);
                } else if (boneSelectBox.getSelected().equals(EditorGlobals.localize("Skin Placeholder"))) {
                    EditorGlobals.projectActions.showNewSkinPlaceholderDialog(slot.bone, slot, null, new AtomicReference<>(), null);
                } else if (boneSelectBox.getSelected().equals(EditorGlobals.localize("Skeleton Attachment"))) {
                    EditorGlobals.projectActions.showNewSkeletonAttachmentDialog(slot.bone, slot, null);
                }
                boneSelectBox.setSelectedIndex(0);
            }
        });
        this.keyNoneButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                AnimationKeyStateManager.keySlotColor(slotModel);
            }
        });
        this.hoverSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(slotModel);
                slotModel.blendMode = BlendMode.blendModeArray[hoverSelectBox.getSelectedIndex()];
            }
        });
        this.tintBlackCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(slotModel);
                slotModel.hasDarkColor = tintBlackCheckBox.isChecked();
                setDarkColorVisible(slotModel.hasDarkColor);
                slotDarkColorButton.setModel(slotModel.darkColorSource);
                UndoManager.commitGroup();
            }
        });
    }

    @Override
    public void onFocus() {
        EditorGlobals.tree.selectItem(this.slotModel, false);
        EditorGlobals.tree.scrollToSelection(true);
    }

    @Override
    public void onDuplicate() {
        DuplicateSlotKeysDialog dialog = new DuplicateSlotKeysDialog(this, EditorGlobals.localize("Duplicate"));
        dialog.text(EditorGlobals.localize("This slot has been keyed in animations.") + "\n\n" + EditorGlobals.localize("Do you want to duplicate the keys?"));
        dialog.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE);
        if (!this.slotModel.isAnimated()) {
            dialog.result(Boolean.FALSE);
        } else {
            dialog.show(EditorGlobals.stage);
        }
    }

    @Override
    public void onRename() {
        new RenameSlotDialog(this.slotModel).show(EditorGlobals.stage);
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteSlots();
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode node = selection.first();
        Object value = node.getValue();
        boolean isSkeletonPart = value instanceof DrawOrderEntryModel;
        this.showSlot(isSkeletonPart ? ((DrawOrderEntryModel)value).slotModel : (SlotModel)value, isSkeletonPart);
    }

    public void showSlot(SlotModel slot, boolean fromSkeletonPart) {
        this.slotModel = slot;
        this.label.setText(EditorGlobals.localize("Slot") + ": " + slot.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.boneSelectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.boneSelectBox.setIconNames(this.items);
        this.hoverSelectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.hoverSelectBox.getSelection().setProgrammaticChangeEvents(false);
        this.hoverSelectBox.setSelectedIndex(slot.blendMode.ordinal());
        this.hoverSelectBox.getSelection().setProgrammaticChangeEvents(true);
        this.propertyGroupBox.highlightLabel(EditorGlobals.localize("Blending"), EditorGlobals.editor.animateMode);
        this.tintBlackCheckBox.setProgrammaticChangeEvents(false);
        this.tintBlackCheckBox.setChecked(slot.hasDarkColor);
        this.tintBlackCheckBox.setProgrammaticChangeEvents(true);
        this.tintBlackCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.slotColorButton.setModel(slot);
        this.slotDarkColorButton.setModel(slot.darkColorSource);
        this.setDarkColorVisible(slot.hasDarkColor);
        this.updateKeyNoneButton();
        boolean bonesVisible = !EditorGlobals.prefs.treeFilter || EditorGlobals.prefs.treeFilters.isEmpty() || EditorGlobals.prefs.treeFilters.contains("bones", false);
        this.setFocusButtonVisible(fromSkeletonPart && bonesVisible, true);
    }

    public void updateKeyNoneButton() {
        AnimationModel animation = this.slotModel.skeleton.getSelectedAnimation(true);
        boolean disabled = animation == null || !EditorGlobals.editor.animateMode || EditorGlobals.editor.isPlayingAnimation();
        ImageButton keyButton = this.keyNoneButton;
        this.keyNoneButton.setDisabled(disabled);
        keyButton = this.keyNoneButton;
        if (!keyButton.isDisabled()) {
            int keyState = AnimationKeyStateManager.getSlotColorState(this.slotModel, animation);
            this.keyNoneButton.setStyle(EditorGlobals.ui.tooltipIconStyles[keyState - 1]);
        }
    }
}

