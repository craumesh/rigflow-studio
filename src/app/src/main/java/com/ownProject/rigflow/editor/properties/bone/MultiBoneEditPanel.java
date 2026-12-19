package com.ownProject.rigflow.editor.properties.bone;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DuplicateKeyedItemsDialog;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class MultiBoneEditPanel extends BonePropertyPanel {
    final Array<BoneModel> selectedBones = new Array<>();
    final Array<SkinModel> selectedSkins = new Array<>();

    public MultiBoneEditPanel() {
        this.selectCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                for (BoneModel item : selectedBones) {
                    UndoManager.record(item);
                    item.exportEnabled = selectCheckBox.isChecked();
                }
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.splitButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.projectActions.showSplitBonesDialog(selectedBones);
            }
        });
        this.iconSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        if (MultiBoneEditPanel.this.selectedBones.isEmpty()) {
                            return;
                        }
                        if (MultiBoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Transform Constraint"))) {
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.skeletonModel = MultiBoneEditPanel.this.selectedBones.first().skeleton;
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.startNewTransformConstraint();
                        } else if (MultiBoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("IK Constraint"))) {
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.skeletonModel = MultiBoneEditPanel.this.selectedBones.first().skeleton;
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.startNewIkConstraint();
                        } else if (MultiBoneEditPanel.this.iconSelectBox.getSelected().equals(EditorGlobals.localize("Path Constraint"))) {
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.skeletonModel = MultiBoneEditPanel.this.selectedBones.first().skeleton;
                            EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.startNewPathConstraint();
                        }
                        MultiBoneEditPanel.this.iconSelectBox.setSelectedIndex(0);
                    }
                });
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
                InteractiveEditMode.chooseBonesParent(selectedBones, setParentButton);
            }
        });
        this.addToSkinButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                int selectionSize = selectedBones.size;
                for (int i = 0; i < selectionSize; ++i) {
                    BoneModel bone = selectedBones.get(i);
                    bone.skeleton.skin.addBone(bone);
                }
                UnstableOrderedSet<SkinModel> skins = new UnstableOrderedSet<>();
                int skinBoneCount = selectedBones.size;
                for (int i = 0; i < skinBoneCount; ++i) {
                    BoneModel bone = selectedBones.get(i);
                    SkinMembershipService.propagateBoneToSkins(bone, Array.with(bone.skeleton.skin));
                    skins.add(bone.skeleton.skin);
                }
                SkinMembershipService.commitAndRebuildTrees(skins.iterator().toArray());
            }
        });
        this.lengthField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    Float commonLength = null;
                    if (selectedBones.notEmpty()) {
                        float firstLength = selectedBones.first().length;
                        boolean allEqual = true;
                        for (int i = 1; i < selectedBones.size; ++i) {
                            if (selectedBones.get(i).length != firstLength) {
                                allEqual = false;
                                break;
                            }
                        }
                        if (allEqual) {
                            commonLength = firstLength;
                        }
                    }
                    float length = BonePropertyPanel.parseBoneLength(lengthField.getText(), commonLength);
                    if (Float.isFinite(length)) {
                        UndoManager.beginGroup();
                        for (BoneModel bone : selectedBones) {
                            UndoManager.record(bone);
                            bone.length = length;
                        }
                        lengthField.setValue(length);
                        UndoManager.commitGroup();
                        EditorGlobals.tree.syncSelectionState();
                    } else if (commonLength != null) {
                        lengthField.setValue(commonLength);
                    } else {
                        lengthField.setText("");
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
                UndoManager.beginGroup();
                for (BoneModel bone : selectedBones) {
                    if (bone.parent == null) continue;
                    UndoManager.record(bone);
                    applyTransformMode(bone);
                    BonePropertyPanel.updateBoneRotationAfterInheritToggle(bone);
                }
                refreshBoneControls();
                EditorGlobals.editor.updateAllSkeletons();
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
                UndoManager.beginGroup();
                for (BoneModel bone : selectedBones) {
                    UndoManager.record(bone);
                    applyTransformMode(bone);
                }
                refreshBoneControls();
                EditorGlobals.editor.updateAllSkeletons();
                EditorGlobals.ui.updateToolbar();
                boolean scaleChecked = scaleCheckBox.isChecked();
                CheckBox reflectionCheckBox = MultiBoneEditPanel.this.reflectionCheckBox;
                MultiBoneEditPanel.this.reflectionCheckBox.setDisabled(scaleChecked);
                if (scaleCheckBox.isChecked()) {
                    MultiBoneEditPanel.this.reflectionCheckBox.setChecked(true);
                }
                UndoManager.commitGroup();
            }
        });
        this.reflectionCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (reflectionCheckBox.isDisabled()) {
                    return;
                }
                UndoManager.beginGroup();
                for (BoneModel bone : selectedBones) {
                    BoneModel selectedBone = bone;
                    UndoManager.record(bone);
                    applyTransformMode(selectedBone);
                }
                refreshBoneControls();
                EditorGlobals.editor.updateAllSkeletons();
                EditorGlobals.ui.updateToolbar();
                UndoManager.commitGroup();
            }
        });
        this.nameCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                UndoManager.beginGroup();
                for (BoneModel bone : selectedBones) {
                    UndoManager.record(bone);
                    bone.showName = nameCheckBox.isChecked();
                }
                UndoManager.commitGroup();
            }
        });
        this.skinRemoveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SkinMembershipService.removeBonesFromSkins(selectedBones, selectedSkins);
            }
        });
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.selectedBones).show(EditorGlobals.stage);
    }

    @Override
    public void onDuplicate() {
        new DuplicateKeyedItemsDialog(this.selectedBones);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        this.label.setText(nodes.size + " " + EditorGlobals.localize("Bones"));
        Boolean exportState = null;
        boolean hasRootBone = false;
        boolean allHaveSkin = true;
        boolean allInSkin = true;
        this.selectedBones.clear();
        this.selectedSkins.clear();
        for (ItemTreeNode selectedNode : nodes) {
            BoneModel bone = (BoneModel)selectedNode.getValue();
            this.selectedBones.add(bone);
            if (bone.parent == null) {
                hasRootBone = true;
            }
            if (bone.skeleton.skin == null) {
                allHaveSkin = false;
            } else if (allInSkin && !bone.skeleton.skin.bones.contains(bone, true)) {
                allInSkin = false;
            }
            Object parentValue = selectedNode.getParent().getValue();
            if (parentValue instanceof SkinModel) {
                this.selectedSkins.add((SkinModel)parentValue);
            }
            if (exportState == null) {
                exportState = bone.exportEnabled;
            }
            if (exportState == bone.exportEnabled) continue;
            exportState = Boolean.FALSE;
        }
        this.refreshBoneControls();
        this.reset(hasRootBone, true);
        this.setParentButton.setDisabled(hasRootBone || EditorGlobals.editor.animateMode);
        this.iconSelectBox.setDisabled(hasRootBone || EditorGlobals.editor.animateMode);
        this.selectCheckBox.setProgrammaticChangeEvents(false);
        this.selectCheckBox.setChecked(exportState);
        this.selectCheckBox.setProgrammaticChangeEvents(true);
        this.splitButton.setDisabled(EditorGlobals.editor.animateMode || hasRootBone);
        this.boneColorButton.setModels(this.selectedBones);
        this.lengthField.setDisabled(EditorGlobals.editor.animateMode);
        this.boneIconButton.setDisabled(EditorGlobals.editor.animateMode);
        this.propertyGroupBox.highlightLabel(EditorGlobals.localize("Length"), EditorGlobals.editor.animateMode);
        this.propertyGroupBox.highlightLabel(EditorGlobals.localize("Inherit"), EditorGlobals.editor.animateMode);
        if (this.selectedSkins.size != this.selectedBones.size) {
            this.selectedSkins.clear();
        }
        this.setFocusButtonVisible(false, true);
        Cell<Actor> cell = this.headerButtonsTable.getCell(this.deleteButton);
        if (cell == null) {
            cell = this.headerButtonsTable.getCell(this.skinRemoveButton);
        }
        cell.setActor((this.selectedSkins.notEmpty() ? this.skinRemoveButton : this.deleteButton));
        this.addToSkinButton.setDisabled(hasRootBone || EditorGlobals.editor.animateMode || !allHaveSkin || allInSkin);
    }

     void refreshBoneControls() {
        String iconName = null;
        Boolean inheritRotation = null;
        Boolean inheritScale = null;
        Boolean inheritReflection = null;
        Boolean nameChecked = null;
        float length = -1.0f;
        boolean hasRootBone = false;
        boolean inMultiBoneIk = false;
        for (BoneModel bone : this.selectedBones) {
            if (length == -1.0f) {
                length = bone.length;
            }
            if (length != bone.length) {
                length = -2.0f;
            }
            if (iconName == null) {
                iconName = bone.iconName;
                super.selectIcon(iconName, length);
            }
            if (inheritScale == null) {
                inheritScale = bone.inheritsScale();
            }
            if (inheritScale.booleanValue() != bone.inheritsScale()) {
                inheritScale = Boolean.FALSE;
            }
            if (inheritRotation == null) {
                inheritRotation = bone.inheritsRotation();
            }
            if (inheritRotation.booleanValue() != bone.inheritsRotation()) {
                inheritRotation = Boolean.FALSE;
            }
            if (inheritReflection == null) {
                inheritReflection = bone.inheritsReflection();
            }
            if (inheritReflection.booleanValue() != bone.inheritsReflection()) {
                inheritReflection = Boolean.FALSE;
            }
            if (nameChecked == null) {
                nameChecked = bone.showName;
            }
            if (nameChecked != bone.showName) {
                nameChecked = Boolean.FALSE;
            }
            if (bone.parent == null) {
                hasRootBone = true;
            }
            if (inMultiBoneIk) continue;
            inMultiBoneIk = bone.isInMultiBoneIk();
        }
        if (length >= 0.0f) {
            this.lengthField.setValue(length);
        } else {
            this.lengthField.setText("");
        }
        this.rotationCheckBox.setChecked(inheritRotation);
        this.scaleCheckBox.setChecked(inheritScale);
        this.reflectionCheckBox.setChecked(inheritReflection);
        this.nameCheckBox.setChecked(nameChecked);
        this.rotationCheckBox.setDisabled(EditorGlobals.editor.animateMode || hasRootBone || inMultiBoneIk);
        this.scaleCheckBox.setDisabled(EditorGlobals.editor.animateMode || hasRootBone || inMultiBoneIk);
        this.reflectionCheckBox.setDisabled(EditorGlobals.editor.animateMode || hasRootBone || inMultiBoneIk || this.scaleCheckBox.isChecked() || !this.scaleCheckBox.isChecked() && !this.rotationCheckBox.isChecked());
        this.deleteButton.setDisabled(hasRootBone);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode || hasRootBone);
        if (inMultiBoneIk) {
            this.rotationCheckBox.addListener(this.rotationTooltip);
            this.scaleCheckBox.addListener(this.scaleTooltip);
            this.reflectionCheckBox.addListener(this.reflectionTooltip);
        } else {
            this.rotationCheckBox.removeListener(this.rotationTooltip);
            this.scaleCheckBox.removeListener(this.scaleTooltip);
            this.reflectionCheckBox.removeListener(this.reflectionTooltip);
        }
    }
}

