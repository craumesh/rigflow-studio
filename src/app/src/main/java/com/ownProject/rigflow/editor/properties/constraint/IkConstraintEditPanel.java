package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.ui.Value.Fixed;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.tool.mode.AddIkConstraintBoneMode;
import com.ownProject.rigflow.editor.tool.mode.SelectIkConstraintBonesMode;
import com.ownProject.rigflow.editor.tool.mode.SetIkTargetBoneMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class IkConstraintEditPanel extends IkConstraintPropertyPanel {
    IkConstraintModel ikConstraintModel;
    boolean isUpdating;
    SkinModel skinModel;

    public IkConstraintEditPanel(boolean singleBone) {
        super(singleBone, !singleBone, true);
        this.duplicateButton.setDisabled(true);
        this.positiveCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginAndRecord(ikConstraintModel);
                ikConstraintModel.setBendDirection(positiveCheckBox.isChecked() ? 1 : -1);
                AnimationKeyStateManager.scheduleAutoKey(false);
                AnimationKeyStateManager.refreshKeyState(ikConstraintModel);
                UndoManager.commitGroup();
            }
        });
        this.stretchCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginAndRecord(ikConstraintModel);
                ikConstraintModel.setStretch(stretchCheckBox.isChecked());
                AnimationKeyStateManager.scheduleAutoKey(false);
                AnimationKeyStateManager.refreshKeyState(ikConstraintModel);
                UndoManager.commitGroup();
            }
        });
        this.compressCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginAndRecord(ikConstraintModel);
                ikConstraintModel.setCompress(compressCheckBox.isChecked());
                AnimationKeyStateManager.scheduleAutoKey(false);
                AnimationKeyStateManager.refreshKeyState(ikConstraintModel);
                UndoManager.commitGroup();
            }
        });
        this.uniformCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginAndRecord(ikConstraintModel);
                ikConstraintModel.uniform = uniformCheckBox.isChecked();
                UndoManager.commitGroup();
            }
        });
        this.ikmixSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                if (ikmixSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(ikConstraintModel);
                }
                ikConstraintModel.setMix(ikmixSlider.value / 100.0f);
                AnimationKeyStateManager.scheduleAutoKey(false);
                AnimationKeyStateManager.refreshKeyState(ikConstraintModel);
            }
        });
        this.iksoftSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                if (iksoftSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(ikConstraintModel);
                }
                ikConstraintModel.setSoftness(iksoftSlider.value);
                AnimationKeyStateManager.scheduleAutoKey(false);
                AnimationKeyStateManager.refreshKeyState(ikConstraintModel);
            }
        });
        this.parentBoneLabel.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                EditorGlobals.tree.selectItem(ikConstraintModel.bones.first(), true);
                EditorGlobals.editor.selectionMgr.selectOnly(ikConstraintModel.bones.first());
            }
        });
        this.childBoneLabel.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                if (ikConstraintModel.bones.size < 2) {
                    return;
                }
                EditorGlobals.tree.selectItem(ikConstraintModel.bones.get(1), true);
                EditorGlobals.editor.selectionMgr.selectOnly(ikConstraintModel.bones.get(1));
            }
        });
        this.targetBoneLabel.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                BoneModel bone = ikConstraintModel.targetBone;
                EditorGlobals.tree.selectItem(bone, true);
                EditorGlobals.editor.selectionMgr.selectOnly(ikConstraintModel.targetBone);
            }
        });
        this.editButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                EditorGlobals.editor.setMode(new SetIkTargetBoneMode(ikConstraintModel));
            }
        });
        this.editChildButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editChildButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                if (ikConstraintModel.bones.first().transformMode != TransformMode.normal) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("For two bone IK, the bones must inherit rotation and scale."));
                    editChildButton.setChecked(false);
                    return;
                }
                EditorGlobals.editor.setMode(new SelectIkConstraintBonesMode(ikConstraintModel));
            }
        });
        this.addChildButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginAndRecord(ikConstraintModel.bones);
                ikConstraintModel.bones.removeIndex(1);
                EditorGlobals.tree.syncSelectionState();
            }
        });
        this.editTargetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editTargetButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                EditorGlobals.editor.setMode(new AddIkConstraintBoneMode(ikConstraintModel));
            }
        });
        this.skinRemoveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SkinMembershipService.removeConstraintsFromSkins(Array.with(ikConstraintModel), Array.with(skinModel));
            }
        });
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (EditorGlobals.editor.animateMode) {
            if (!EditorGlobals.isEqual(this.ikmixSlider.value, this.ikConstraintModel.animateMix * 100.0f, 0.01f)) {
                this.isUpdating = true;
                this.ikmixSlider.setValue(this.ikConstraintModel.animateMix * 100.0f);
                this.isUpdating = false;
            }
            if (!EditorGlobals.isEqual(this.iksoftSlider.value, this.ikConstraintModel.animateSoftness, 1.0E-4f)) {
                this.isUpdating = true;
                this.iksoftSlider.setValue(this.ikConstraintModel.animateSoftness);
                this.isUpdating = false;
            }
            this.positiveCheckBox.setChecked(this.ikConstraintModel.animateBendDirection > 0);
            this.stretchCheckBox.setChecked(this.ikConstraintModel.animateStretch);
            this.compressCheckBox.setChecked(this.ikConstraintModel.animateCompress);
        }
    }

    @Override
    public void onFocus() {
        EditorGlobals.tree.selectItem(this.ikConstraintModel, false);
        EditorGlobals.tree.scrollToSelection(true);
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteIkConstraints();
    }

    @Override
    public void onRename() {
        RenameNamedItemDialog.forIkConstraint(this.ikConstraintModel).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        ItemTreeNode itemTreeNode = nodes.first();
        Object parentValue = itemTreeNode.getParent().getValue();
        this.showConstraint((IkConstraintModel)itemTreeNode.getValue(), parentValue instanceof SkinModel ? (SkinModel)parentValue : null);
    }

    public void showConstraint(IkConstraintModel constraint, SkinModel skinModel) {
        this.ikConstraintModel = constraint;
        this.skinModel = skinModel;
        if (constraint.bones.size == 1 && !this.isSingleBone) {
            throw new IllegalStateException();
        }
        this.label.setText(EditorGlobals.localize("IK Constraint") + ": " + constraint.name);
        this.isUpdating = true;
        this.ikmixSlider.setDisabled(false);
        this.ikmixSlider.setValue(constraint.getMix() * 100.0f);
        this.iksoftSlider.setDisabled(false);
        this.iksoftSlider.setValue(constraint.getSoftness());
        this.positiveCheckBox.setChecked(this.isTwoBone && constraint.getBendDirection() == 1);
        this.uniformCheckBox.setChecked(constraint.uniform);
        this.compressCheckBox.setChecked(constraint.isCompress());
        this.stretchCheckBox.setChecked(constraint.isStretch());
        this.parentBoneLabel.setBone(constraint.bones.first());
        this.childBoneLabel.setBone(this.isSingleBone ? null : constraint.bones.get(1));
        ((Table)this.childBoneLabel.getParent()).getCell(this.childBoneLabel).width(this.isSingleBone ? Fixed.valueOf(4.0f) : Value.prefWidth);
        this.targetBoneLabel.setBone(constraint.targetBone);
        this.isUpdating = false;
        this.setFocusButtonVisible(skinModel != null, false);
        Cell<ImageButton> cell = this.headerButtonsTable.getCell(this.deleteButton);
        if (cell == null) {
            cell = this.headerButtonsTable.getCell(this.skinRemoveButton);
        }
        cell.setActor(skinModel != null ? this.skinRemoveButton : this.deleteButton);
    }
}

