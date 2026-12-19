package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MultiIkConstraintEditPanel extends IkConstraintPropertyPanel {
    Array<IkConstraintModel> selectedConstraints = new Array<>();
    boolean isUpdating;

    public MultiIkConstraintEditPanel() {
        super(true, true, false);
        this.duplicateButton.setDisabled(true);
        this.positiveCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginGroup();
                for (IkConstraintModel item : selectedConstraints) {
                    UndoManager.record(item);
                    item.setBendDirection(positiveCheckBox.isChecked() ? 1 : -1);
                    AnimationKeyStateManager.refreshKeyState(item);
                }
                AnimationKeyStateManager.scheduleAutoKey(true);
                UndoManager.commitGroup();
            }
        });
        this.stretchCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginGroup();
                for (IkConstraintModel item : selectedConstraints) {
                    UndoManager.record(item);
                    item.setStretch(stretchCheckBox.isChecked());
                    AnimationKeyStateManager.refreshKeyState(item);
                }
                AnimationKeyStateManager.scheduleAutoKey(true);
                UndoManager.commitGroup();
            }
        });
        this.compressCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginGroup();
                for (IkConstraintModel item : selectedConstraints) {
                    UndoManager.record(item);
                    if (item.bones.size == 1) {
                        item.setCompress(compressCheckBox.isChecked());
                    }
                    AnimationKeyStateManager.refreshKeyState(item);
                }
                AnimationKeyStateManager.scheduleAutoKey(true);
                UndoManager.commitGroup();
            }
        });
        this.uniformCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                UndoManager.beginGroup();
                for (IkConstraintModel item : selectedConstraints) {
                    UndoManager.record(item);
                    if (item.bones.size != 1) continue;
                    item.uniform = uniformCheckBox.isChecked();
                }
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
                    UndoManager.beginGroup();
                    for (IkConstraintModel item : selectedConstraints) {
                        UndoManager.record(item);
                    }
                }
                for (IkConstraintModel constraint : selectedConstraints) {
                    constraint.setMix(ikmixSlider.value / 100.0f);
                    AnimationKeyStateManager.refreshKeyState(constraint);
                }
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        });
        this.iksoftSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdating) {
                    return;
                }
                if (iksoftSlider.shouldRecordUndo) {
                    UndoManager.beginGroup();
                    for (IkConstraintModel item : selectedConstraints) {
                        UndoManager.record(item);
                    }
                }
                for (IkConstraintModel constraint : selectedConstraints) {
                    constraint.setSoftness(iksoftSlider.value);
                    AnimationKeyStateManager.refreshKeyState(constraint);
                }
                AnimationKeyStateManager.scheduleAutoKey(true);
            }
        });
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteIkConstraints();
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.selectedConstraints).show(EditorGlobals.stage);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (EditorGlobals.editor.animateMode) {
            IkConstraintModel ikConstraint = this.selectedConstraints.first();
            this.isUpdating = true;
            if (!EditorGlobals.isEqual(this.ikmixSlider.value, ikConstraint.animateMix * 100.0f, 0.01f)) {
                this.ikmixSlider.setValue(ikConstraint.animateMix * 100.0f);
            }
            if (!EditorGlobals.isEqual(this.iksoftSlider.value, ikConstraint.animateSoftness, 1.0E-4f)) {
                this.iksoftSlider.setValue(ikConstraint.animateSoftness);
            }
            this.positiveCheckBox.setChecked(ikConstraint.animateBendDirection > 0);
            this.stretchCheckBox.setChecked(ikConstraint.animateStretch);
            this.isUpdating = false;
        }
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        this.label.setText(nodes.size + " " + EditorGlobals.localize("IK Constraints"));
        this.isUpdating = true;
        this.selectedConstraints.clear();
        boolean allBendPositive = true;
        boolean allCompress = true;
        boolean allStretch = true;
        boolean allUniform = true;
        this.positiveCheckBox.setDisabled(false);
        this.compressCheckBox.setDisabled(false);
        this.uniformCheckBox.setDisabled(false);
        this.iksoftSlider.setDisabled(false);
        for (ItemTreeNode itemTreeNode : nodes) {
            IkConstraintModel constraint = (IkConstraintModel)itemTreeNode.getValue();
            this.selectedConstraints.add(constraint);
            boolean isSingleBone = constraint.bones.size == 1;
            boolean isMultiBone = !isSingleBone;
            if (allBendPositive && constraint.getBendDirection() != 1) {
                allBendPositive = false;
            }
            if (allUniform && (!constraint.uniform || isMultiBone)) {
                allUniform = false;
            }
            if (allStretch && !constraint.isStretch()) {
                allStretch = false;
            }
            if (allCompress && (!constraint.isCompress() || isMultiBone)) {
                allCompress = false;
            }
            if (isSingleBone) {
                this.positiveCheckBox.setDisabled(true);
                this.iksoftSlider.setDisabled(true);
            }
            if (!isMultiBone) continue;
            this.compressCheckBox.setDisabled(true);
            this.uniformCheckBox.setDisabled(true);
        }
        this.positiveCheckBox.setChecked(allBendPositive && !this.positiveCheckBox.isDisabled());
        this.uniformCheckBox.setChecked(allUniform && !this.uniformCheckBox.isDisabled());
        this.stretchCheckBox.setChecked(allStretch);
        this.compressCheckBox.setChecked(allCompress && !this.compressCheckBox.isDisabled());
        this.ikmixSlider.setDisabled(false);
        this.ikmixSlider.setValue(this.selectedConstraints.first().getMix() * 100.0f);
        this.iksoftSlider.setValue(this.selectedConstraints.first().getSoftness());
        this.isUpdating = false;
    }
}

