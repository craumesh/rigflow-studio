package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.tool.mode.NewIkConstraintMode;
import com.ownProject.rigflow.editor.tool.mode.NewTransformConstraintMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class ConstraintsPropertyContainer extends TreePropertyContainer {
    public SkeletonModel skeletonModel;
    public IconSelectBox newConstraintSelectBox;
    private ImageTextButton cancelButton;
    private ImageTextButton resetButton;
    private Cell<OverlayStack> resetCell;

    public ConstraintsPropertyContainer() {
        this.label.setText(EditorGlobals.localize("Constraints"));
        this.cancelButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel");
        this.resetButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Reset"), "reset");
        Array<String> icons = Array.with("icon-new", "icon-constraintIK-colored", "icon-constraintPath-colored", "icon-constraintTransform-colored", "icon-new-disabled");
        this.newConstraintSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("IK Constraint"), EditorGlobals.localize("Path Constraint"), EditorGlobals.localize("Transform Constraint")), icons, "icons");
        Table buttonsTable = new Table();
        buttonsTable.add(new OverlayStack(this.newConstraintSelectBox));
        this.resetCell = buttonsTable.add(new OverlayStack(this.resetButton)).padLeft(-3.0f);
        this.contentTable.add(buttonsTable);
        this.cancelButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                cancelNewConstraint();
            }
        });
        this.newConstraintSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (newConstraintSelectBox.getSelectedIndex() == 0) {
                    return;
                }
                String selected = newConstraintSelectBox.getSelected();
                EditorGlobals.editor.cancelMode();
                if (selected.equals(EditorGlobals.localize("Transform Constraint"))) {
                    startNewTransformConstraint();
                } else if (selected.equals(EditorGlobals.localize("Path Constraint"))) {
                    startNewPathConstraint();
                } else if (selected.equals(EditorGlobals.localize("IK Constraint"))) {
                    startNewIkConstraint();
                }
            }
        });
        this.resetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(skeletonModel.constraints);
                skeletonModel.computeConstraintOrder(skeletonModel.constraints);
                EditorGlobals.tree.rebuildSkeletonTree(skeletonModel, true, true);
            }
        });
        new EditorTooltip(this.resetButton, EditorGlobals.localizeTooltip("Resets the constraint order to reasonable defaults"));
    }

    public void startNewPathConstraint() {
        Array<Object> objects = new Array<>();
        for (ItemTreeNode node : EditorGlobals.tree.uiSelection) {
            objects.add(node.getValue());
        }
        boolean hasBone = false;
        for (Object item : objects) {
            if (item instanceof BoneModel) {
                hasBone = true;
                break;
            }
        }
        if (!hasBone) {
            objects.clear();
            objects.addAll(EditorGlobals.editor.selectionMgr.selected.orderedItems());
        }
        if (objects.isEmpty()) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or more bones to create a path constraint."));
            this.cancelButton.toggle();
            return;
        }
        Array<BoneModel> bones = new Array<>();
        for (Object item : objects) {
            if (!(item instanceof BoneModel)) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or more bones to create a path constraint."));
                this.cancelButton.toggle();
                return;
            }
            BoneModel bone = (BoneModel)item;
            if (bone.skeleton != this.skeletonModel) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("The selected bones must be in the same skeleton."));
                this.cancelButton.toggle();
                return;
            }
            if (bone.parent == null) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("A path constraint cannot be applied to the root bone."));
                this.cancelButton.toggle();
                return;
            }
            bones.add(bone);
        }
        this.resetCell.setActor(this.cancelButton);
        TreePanel treePanel = EditorGlobals.tree;
        treePanel.setPropertyPanel(treePanel.propertyPanels.constraintsPropertyContainer);
        EditorGlobals.editor.setMode(new NewPathConstraintTargetMode(bones));
    }

    public void startNewTransformConstraint() {
        Array<Object> objects = new Array<>();
        for (ItemTreeNode node : EditorGlobals.tree.uiSelection) {
            objects.add(node.getValue());
        }
        boolean hasBone = false;
        for (Object item : objects) {
            if (item instanceof BoneModel) {
                hasBone = true;
                break;
            }
        }
        if (!hasBone) {
            objects.clear();
            objects.addAll(EditorGlobals.editor.selectionMgr.selected.orderedItems());
        }
        if (objects.isEmpty()) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or more bones to create a transform constraint."));
            this.cancelButton.toggle();
            return;
        }
        Array<BoneModel> bones = new Array<>();
        for (Object item : objects) {
            if (!(item instanceof BoneModel)) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or more bones to create a transform constraint."));
                this.cancelButton.toggle();
                return;
            }
            BoneModel bone = (BoneModel)item;
            if (bone.skeleton != this.skeletonModel) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("The selected bones must be in the same skeleton."));
                this.cancelButton.toggle();
                return;
            }
            if (bone.parent == null) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("A transform constraint cannot be applied to the root bone."));
                this.cancelButton.toggle();
                return;
            }
            bones.add(bone);
        }
        this.resetCell.setActor(this.cancelButton);
        TreePanel treePanel = EditorGlobals.tree;
        treePanel.setPropertyPanel(treePanel.propertyPanels.constraintsPropertyContainer);
        EditorGlobals.editor.setMode(new NewTransformConstraintMode(bones));
    }

    public void startNewIkConstraint() {
        if (EditorGlobals.editor.selectionMgr.selected.size < 1 || EditorGlobals.editor.selectionMgr.selected.size > 2) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or two bones to create an IK constraint."));
            this.cancelButton.toggle();
            return;
        }
        OrderedSetIterator selection = EditorGlobals.editor.selectionMgr.selected.iterator();
        Object first = selection.next();
        BoneModel parentBone;
        BoneModel childBone = null;
        if (!selection.hasNext()) {
            if (!(first instanceof BoneModel)) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or two bones to create an IK constraint."));
                this.cancelButton.toggle();
                return;
            }
            parentBone = (BoneModel)first;
            if (parentBone.skeleton != this.skeletonModel) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("The selected bones must be in the same skeleton."));
                this.cancelButton.toggle();
                return;
            }
        } else {
            Object second = selection.next();
            if (!(first instanceof BoneModel) || !(second instanceof BoneModel)) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or two bones to create an IK constraint."));
                this.cancelButton.toggle();
                return;
            }
            parentBone = (BoneModel)first;
            childBone = (BoneModel)second;
            if (childBone.parent != parentBone) {
                BoneModel swap = parentBone;
                parentBone = childBone;
                childBone = swap;
            }
            if (childBone.parent != parentBone) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("One of the selected bones must be an immediate child of the other."));
                this.cancelButton.toggle();
                return;
            }
            if (parentBone.skeleton != this.skeletonModel || parentBone.skeleton != childBone.skeleton) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("The selected bones must be in the same skeleton."));
                this.cancelButton.toggle();
                return;
            }
            if (parentBone.transformMode != TransformMode.normal || childBone.transformMode != TransformMode.normal) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("For two bone IK, the bones must inherit rotation and scale."));
                this.cancelButton.toggle();
                return;
            }
        }
        if (parentBone.parent == null) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("An IK constraint cannot be applied to the root bone."));
            this.cancelButton.toggle();
            return;
        }
        this.resetCell.setActor(this.cancelButton);
        TreePanel treePanel = EditorGlobals.tree;
        treePanel.setPropertyPanel(treePanel.propertyPanels.constraintsPropertyContainer);
        EditorGlobals.editor.setMode(new NewIkConstraintMode(parentBone, childBone));
    }

    public void cancelNewConstraint() {
        EditorGlobals.editor.cancelMode();
        this.resetCell.setActor(new OverlayStack(this.resetButton));
        this.newConstraintSelectBox.setSelectedIndex(0);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        this.skeletonModel = (SkeletonModel)nodes.first().getParent().getValue();
    }
}

