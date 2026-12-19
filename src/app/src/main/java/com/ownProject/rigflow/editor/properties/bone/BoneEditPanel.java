package com.ownProject.rigflow.editor.properties.bone;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.properties.slot.SetSlotParentDialog;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameBoneDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.concurrent.atomic.AtomicReference;

public final class BoneEditPanel extends BonePropertyPanel {
    public BoneModel boneModel;
    SkinModel skinModel;

    public BoneEditPanel() {
        this.selectCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(boneModel);
                if (boneModel.exportEnabled != selectCheckBox.isChecked()) {
                    boneModel.exportEnabled = selectCheckBox.isChecked();
                    EditorGlobals.tree.refreshTree();
                }
                UndoManager.commitGroup();
            }
        });
        this.splitButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.projectActions.showSplitBonesDialog(Array.with(boneModel));
            }
        });
        this.setParentButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!setParentButton.isChecked()) {
                    setParentButton.setChecked(false);
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                InteractiveEditMode.chooseBoneParent(boneModel, setParentButton);
            }
        });
        this.addToSkinButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                boneModel.skeleton.skin.addBone(boneModel);
                SkinMembershipService.propagateBoneToSkins(boneModel, Array.with(boneModel.skeleton.skin));
                SkinMembershipService.commitAndRebuildTrees(Array.with(boneModel.skeleton.skin));
            }
        });
        this.iconSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        if (BoneEditPanel.this.boneModel == null) {
                            BoneEditPanel.this.iconSelectBox.setSelectedIndex(0);
                            return;
                        }
                        if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Bone"))) {
                            BoneModel parentBone = EditorGlobals.isShiftDown() && BoneEditPanel.this.boneModel.parent != null ? BoneEditPanel.this.boneModel.parent : BoneEditPanel.this.boneModel;
                            UndoManager.beginGroup();
                            BoneModel bone = new BoneModel();
                            bone.skeleton = BoneEditPanel.this.boneModel.skeleton;
                            bone.name = EditorGlobals.uniqueName(EditorGlobals.localize("bone#lowercase"), BoneEditPanel.this.boneModel.skeleton.bones, null);
                            bone.parent = parentBone;
                            bone.color.set(BoneEditPanel.this.boneModel.color);
                            bone.setupX = parentBone.length;
                            bone.transformMode = TransformMode.normal;
                            for (SkinModel skinModel : BoneEditPanel.this.boneModel.skins) {
                                skinModel.addBone(bone);
                            }
                            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                                Vector2 position = Editor.worldToLocal(parentBone, new Vector2());
                                bone.setupX = position.x;
                                bone.setupY = position.y;
                            }
                            UndoManager.record(bone.skeleton.bones);
                            bone.skeleton.addBone(bone);
                            bone.skeleton.updateWorldTransform();
                            EditorGlobals.editor.updateSlotVisibility(bone.skeleton, true);
                            EditorGlobals.tree.rebuildSkeletonTree(bone.skeleton, true, true);
                            if (!EditorGlobals.isShiftDown()) {
                                EditorGlobals.actions.selectOnly(bone);
                            }
                            EditorGlobals.tree.selectOnly(null);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Slot"))) {
                            new SetSlotParentDialog(BoneEditPanel.this.boneModel, null, true).show(EditorGlobals.stage);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Skin Placeholder"))) {
                            EditorGlobals.projectActions.showNewSkinPlaceholderDialog(BoneEditPanel.this.boneModel, null, null, new AtomicReference<>(), null);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Skeleton Attachment"))) {
                            EditorGlobals.projectActions.showNewSkeletonAttachmentDialog(BoneEditPanel.this.boneModel, null, null);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Bounding Box"))) {
                            EditorGlobals.projectActions.showNewBoundingBoxDialog(BoneEditPanel.this.boneModel, null, null);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Clipping"))) {
                            EditorGlobals.projectActions.showNewClippingDialog(BoneEditPanel.this.boneModel, null, null);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Point"))) {
                            EditorGlobals.projectActions.showNewPointDialog(BoneEditPanel.this.boneModel, null, null);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Path"))) {
                            EditorGlobals.projectActions.showNewPathDialog(BoneEditPanel.this.boneModel, null, null);
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("IK Constraint"))) {
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.skeletonModel = BoneEditPanel.this.boneModel.skeleton;
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.newConstraintSelectBox.setSelected(EditorGlobals.localize("IK Constraint"));
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Transform Constraint"))) {
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.skeletonModel = BoneEditPanel.this.boneModel.skeleton;
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.newConstraintSelectBox.setSelected(EditorGlobals.localize("Transform Constraint"));
                        } else if (BoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Path Constraint"))) {
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.skeletonModel = BoneEditPanel.this.boneModel.skeleton;
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.newConstraintSelectBox.setSelected(EditorGlobals.localize("Path Constraint"));
                        }
                        BoneEditPanel.this.iconSelectBox.setSelectedIndex(0);
                    }
                });
            }
        });
        this.lengthField.addListener(new InputListener() {
            private long lastStateHash;

            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    float length = BonePropertyPanel.parseBoneLength(lengthField.getText(), boneModel.length);
                    if (Float.isFinite(length)) {
                        if (UndoManager.getStateHash() != this.lastStateHash) {
                            UndoManager.beginAndRecord(boneModel);
                        }
                        boneModel.length = length;
                        lengthField.setValue(length);
                        EditorGlobals.tree.syncSelectionState();
                        this.lastStateHash = UndoManager.getStateHash();
                    } else {
                        lengthField.setValue(boneModel.length);
                    }
                    if (keycode == Keys.ENTER) {
                        EditorGlobals.stage.setKeyboardFocus(null);
                    }
                }
                return true;
            }
        });
        this.rotationCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (rotationCheckBox.isDisabled()) {
                    return;
                }
                UndoManager.beginAndRecord(boneModel);
                applyTransformMode(boneModel);
                updateInheritCheckBoxes();
                BonePropertyPanel.updateBoneRotationAfterInheritToggle(boneModel);
                EditorGlobals.editor.updateSkeleton(boneModel.skeleton);
                EditorGlobals.ui.updateToolbar();
                UndoManager.commitGroup();
            }
        });
        this.scaleCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (scaleCheckBox.isDisabled()) {
                    return;
                }
                UndoManager.beginAndRecord(boneModel);
                applyTransformMode(boneModel);
                updateInheritCheckBoxes();
                boneModel.runtimeBone.update();
                EditorGlobals.editor.updateSkeleton(boneModel.skeleton);
                EditorGlobals.ui.updateToolbar();
                UndoManager.commitGroup();
            }
        });
        this.reflectionCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (reflectionCheckBox.isDisabled()) {
                    return;
                }
                UndoManager.beginAndRecord(boneModel);
                applyTransformMode(boneModel);
                updateInheritCheckBoxes();
                boneModel.runtimeBone.update();
                EditorGlobals.editor.updateSkeleton(boneModel.skeleton);
                EditorGlobals.ui.updateToolbar();
                UndoManager.commitGroup();
            }
        });
        this.nameCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                UndoManager.beginAndRecord(boneModel);
                boneModel.showName = nameCheckBox.isChecked();
                UndoManager.commitGroup();
            }
        });
        this.skinRemoveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SkinMembershipService.removeBonesFromSkins(Array.with(boneModel), Array.with(skinModel));
            }
        });
    }

     void updateInheritCheckBoxes() {
        boolean disabled = false;
        this.reflectionCheckBox.setProgrammaticChangeEvents(disabled);
        switch (this.boneModel.transformMode) {
            case normal:
                this.rotationCheckBox.setChecked(true);
                this.scaleCheckBox.setChecked(true);
                this.reflectionCheckBox.setChecked(true);
                disabled = true;
                this.reflectionCheckBox.setDisabled(disabled);
                break;
            case noRotationOrReflection:
                this.rotationCheckBox.setChecked(false);
                this.scaleCheckBox.setChecked(true);
                this.reflectionCheckBox.setChecked(false);
                disabled = true;
                this.reflectionCheckBox.setDisabled(disabled);
                break;
            case noScale:
                this.rotationCheckBox.setChecked(true);
                this.scaleCheckBox.setChecked(false);
                this.reflectionCheckBox.setChecked(true);
                disabled = false;
                this.reflectionCheckBox.setDisabled(disabled);
                break;
            case noScaleOrReflection:
                this.rotationCheckBox.setChecked(true);
                this.scaleCheckBox.setChecked(false);
                disabled = false;
                this.reflectionCheckBox.setDisabled(disabled);
                this.reflectionCheckBox.setChecked(false);
                break;
            case onlyTranslation:
                this.rotationCheckBox.setChecked(false);
                this.scaleCheckBox.setChecked(false);
                this.reflectionCheckBox.setChecked(false);
                disabled = true;
                this.reflectionCheckBox.setDisabled(disabled);
        }
        disabled = true;
        this.reflectionCheckBox.setProgrammaticChangeEvents(disabled);
        boolean isInIkChain = this.boneModel.isInMultiBoneIk();
        disabled = EditorGlobals.editor.animateMode || this.boneModel.parent == null || isInIkChain;
        this.rotationCheckBox.setDisabled(disabled);
        disabled = EditorGlobals.editor.animateMode || this.boneModel.parent == null || isInIkChain;
        this.scaleCheckBox.setDisabled(disabled);
        if (!this.reflectionCheckBox.isDisabled()) {
            disabled = EditorGlobals.editor.animateMode || this.boneModel.parent == null || isInIkChain;
            this.reflectionCheckBox.setDisabled(disabled);
        }
        if (isInIkChain) {
            this.rotationCheckBox.addListener(this.rotationTooltip);
            this.scaleCheckBox.addListener(this.scaleTooltip);
            this.reflectionCheckBox.addListener(this.reflectionTooltip);
        } else {
            this.rotationCheckBox.removeListener(this.rotationTooltip);
            this.scaleCheckBox.removeListener(this.scaleTooltip);
            this.reflectionCheckBox.removeListener(this.reflectionTooltip);
        }
    }

    @Override
    public void onFocus() {
        EditorGlobals.tree.selectItem(this.boneModel, false);
        EditorGlobals.tree.scrollToSelection(true);
    }

    @Override
    public void onDuplicate() {
        DuplicateBoneDialog dialog = new DuplicateBoneDialog(this, EditorGlobals.localize("Duplicate"));
        dialog.text(EditorGlobals.localize("This bone has been keyed in animations.") + "\n\n" + EditorGlobals.localize("Do you want to duplicate the keys?"));
        dialog.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE);
        if (!this.boneModel.isAnimated()) {
            dialog.result(Boolean.FALSE);
        } else {
            dialog.show(EditorGlobals.stage);
        }
    }

    @Override
    public void onRename() {
        new RenameBoneDialog(this.boneModel).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        ItemTreeNode itemTreeNode = nodes.first();
        Object parentValue = itemTreeNode.getParent().getValue();
        this.setBone((BoneModel)itemTreeNode.getValue(), parentValue instanceof SkinModel ? (SkinModel)parentValue : null);
    }

    public void setBone(BoneModel selectedBone, SkinModel skin) {
        this.boneModel = selectedBone;
        this.skinModel = skin;
        this.label.setText(EditorGlobals.localize("Bone") + ": " + selectedBone.name);
        this.lengthField.setValue(selectedBone.length);
        this.updateInheritCheckBoxes();
        this.boneColorButton.setModel(selectedBone);
        this.deleteButton.setDisabled(selectedBone.parent == null);
        this.setParentButton.setDisabled(selectedBone.parent == null || EditorGlobals.editor.animateMode);
        this.addToSkinButton.setDisabled(selectedBone.parent == null || EditorGlobals.editor.animateMode || selectedBone.skeleton.skin == null || selectedBone.skeleton.skin.bones.contains(selectedBone, true));
        this.duplicateButton.setDisabled(selectedBone.parent == null || EditorGlobals.editor.animateMode);
        this.iconSelectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.lengthField.setDisabled(EditorGlobals.editor.animateMode);
        this.propertyGroupBox.highlightLabel(EditorGlobals.localize("Length"), EditorGlobals.editor.animateMode);
        this.propertyGroupBox.highlightLabel(EditorGlobals.localize("Inherit"), EditorGlobals.editor.animateMode);
        this.boneIconButton.setDisabled(EditorGlobals.editor.animateMode);
        this.splitButton.setDisabled(selectedBone.parent == null || EditorGlobals.editor.animateMode);
        this.nameCheckBox.setChecked(selectedBone.showName);
        this.selectCheckBox.setProgrammaticChangeEvents(false);
        this.selectCheckBox.setChecked(selectedBone.exportEnabled);
        this.selectCheckBox.setProgrammaticChangeEvents(true);
        this.reset(selectedBone.parent == null, false);
        this.selectIcon(selectedBone.iconName, selectedBone.length);
        this.setFocusButtonVisible(skin != null, true);
        Cell<Actor> cell = this.headerButtonsTable.getCell(this.deleteButton);
        if (cell == null) {
            cell = this.headerButtonsTable.getCell(this.skinRemoveButton);
        }
        cell.setActor((skin != null ? this.skinRemoveButton : this.deleteButton));
    }
}

