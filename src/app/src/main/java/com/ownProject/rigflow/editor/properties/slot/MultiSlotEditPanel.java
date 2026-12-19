package com.ownProject.rigflow.editor.properties.slot;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DuplicateKeyedItemsDialog;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.ColorableModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.runtime.BlendMode;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MultiSlotEditPanel extends SlotPropertyPanel {
    public Array<SlotModel> slots = new Array<>();
    private Array<ColorableModel> darkColors = new Array<>();

    public MultiSlotEditPanel() {
        this.boneSelectBox.setDisabled(true);
        this.items.set(0, "icon-new-disabled");
        this.boneSelectBox.setIconNames(this.items);
        this.setParentButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!setParentButton.isChecked()) {
                    setParentButton.setChecked(false);
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                InteractiveEditMode.chooseSlotsParent(slots, setParentButton);
            }
        });
        this.hoverSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                int blendIndex = hoverSelectBox.getSelectedIndex();
                if (hoverSelectBox.getItems().first().length() == 0) {
                    if (blendIndex == 0) {
                        return;
                    }
                    --blendIndex;
                    hoverSelectBox.getSelection().setProgrammaticChangeEvents(false);
                    hoverSelectBox.setItems(EditorGlobals.localize("Normal"), EditorGlobals.localize("Additive"), EditorGlobals.localize("Multiply"), EditorGlobals.localize("Screen"));
                    hoverSelectBox.setSelectedIndex(blendIndex);
                    hoverSelectBox.getSelection().setProgrammaticChangeEvents(true);
                }
                UndoManager.beginGroup();
                BlendMode blendMode = BlendMode.blendModeArray[blendIndex];
                for (SlotModel slot : slots) {
                    UndoManager.record(slot);
                    slot.blendMode = blendMode;
                }
                UndoManager.commitGroup();
            }
        });
        this.keyNoneButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                for (SlotModel slot : new Array<>(slots)) {
                    AnimationKeyStateManager.keySlotColor(slot);
                }
            }
        });
        this.tintBlackCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                boolean hasDarkColor = tintBlackCheckBox.isChecked();
                UndoManager.beginGroup();
                for (SlotModel slot : new Array<>(slots)) {
                    UndoManager.record(slot);
                    slot.hasDarkColor = hasDarkColor;
                }
                UndoManager.commitGroup();
                setDarkColorVisible(hasDarkColor);
                if (hasDarkColor) {
                    slotDarkColorButton.setModels(darkColors);
                }
            }
        });
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteSlots();
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.slots).show(EditorGlobals.stage);
    }

    @Override
    public void onDuplicate() {
        new DuplicateKeyedItemsDialog(this.slots);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        this.label.setText(selectedNodes.size + " " + EditorGlobals.localize("Slots"));
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.slots.clear();
        this.darkColors.clear();
        BlendMode blendMode = null;
        boolean hasMixedBlendModes = false;
        Boolean tintBlackState = null;
        for (ItemTreeNode slotNode : selectedNodes) {
            Object value = slotNode.getValue();
            SlotModel slotModel = value instanceof DrawOrderEntryModel ? ((DrawOrderEntryModel)value).slotModel : (SlotModel)value;
            if (blendMode == null) {
                blendMode = slotModel.blendMode;
            }
            if (blendMode != slotModel.blendMode) {
                hasMixedBlendModes = true;
            }
            if (tintBlackState == null) {
                tintBlackState = slotModel.hasDarkColor;
            }
            if (tintBlackState != slotModel.hasDarkColor) {
                tintBlackState = Boolean.FALSE;
            }
            this.slots.add(slotModel);
            this.darkColors.add(slotModel.darkColorSource);
        }
        this.slotColorButton.setModels(this.slots);
        if (tintBlackState) {
            this.slotDarkColorButton.setModels(this.darkColors);
        }
        this.setDarkColorVisible(tintBlackState);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.hoverSelectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.hoverSelectBox.getSelection().setProgrammaticChangeEvents(false);
        if (hasMixedBlendModes) {
            this.hoverSelectBox.setItems("", EditorGlobals.localize("Normal"), EditorGlobals.localize("Additive"), EditorGlobals.localize("Multiply"), EditorGlobals.localize("Screen"));
            this.hoverSelectBox.setSelectedIndex(0);
        } else {
            this.hoverSelectBox.setItems(EditorGlobals.localize("Normal"), EditorGlobals.localize("Additive"), EditorGlobals.localize("Multiply"), EditorGlobals.localize("Screen"));
            this.hoverSelectBox.setSelectedIndex(blendMode.ordinal());
        }
        this.hoverSelectBox.getSelection().setProgrammaticChangeEvents(true);
        this.propertyGroupBox.highlightLabel(EditorGlobals.localize("Blending"), EditorGlobals.editor.animateMode);
        this.tintBlackCheckBox.setProgrammaticChangeEvents(false);
        this.tintBlackCheckBox.setChecked(tintBlackState);
        this.tintBlackCheckBox.setProgrammaticChangeEvents(true);
        this.tintBlackCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.updateKeyButtonState();
    }

    public void updateKeyButtonState() {
        boolean isKeyDisabled = true;
        if (EditorGlobals.editor.animateMode && !EditorGlobals.editor.isPlayingAnimation()) {
            for (SlotModel slot : this.slots) {
                if (slot.skeleton.getSelectedAnimation(true) != null) {
                    isKeyDisabled = false;
                    break;
                }
            }
        }
        this.keyNoneButton.setDisabled(isKeyDisabled);
        if (!isKeyDisabled) {
            int keyState = 0;
            for (SlotModel animatedSlot : this.slots) {
                AnimationModel animation = animatedSlot.skeleton.getSelectedAnimation(true);
                if (animation == null) continue;
                int slotKeyState = AnimationKeyStateManager.getSlotColorState(animatedSlot, animation);
                if (keyState != 0 && slotKeyState != keyState) {
                    keyState = AnimationKeyStateManager.STATE_UNCHANGED;
                    break;
                }
                keyState = slotKeyState;
            }
            this.keyNoneButton.setStyle(EditorGlobals.ui.keyLeftStyles[keyState - 1]);
        }
    }
}

