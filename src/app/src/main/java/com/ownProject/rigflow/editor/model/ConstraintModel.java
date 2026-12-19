package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public abstract class ConstraintModel extends EditorModelBase implements DeletableModel, EditorNodeItem, SelectableModel {
    @ModelField(id=1001, group="identity")
    public SkeletonModel skeleton;
    @ModelField(id=1002, group="identity")
    public String name;
    @ModelField(id=4001, group="collection")
    public Array<SkinModel> skins = new Array<>();
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public boolean legacyVisible;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public int legacyId;
    public boolean constraintOrderVisited;
    public boolean active = true;

    public ConstraintModel() {
    }

    public ConstraintModel(ConstraintModel source, SkeletonModel skeleton) {
        this.skeleton = skeleton;
        this.name = source.name;
        for (SkinModel skinModel : source.skins) {
            skinModel = (SkinModel)skeleton.skinsRoot.findItemByPath(skinModel.getFullPath());
            if (skinModel == null) continue;
            this.skins.add(skinModel);
        }
    }

    public abstract BoneModel getTargetBone();

    public abstract Array<BoneModel> getBones();

    public abstract UndoableModel getTarget();

    public abstract String getTypeName();

    public void updateActive() {
        if (this.skins.isEmpty()) {
            this.active = true;
        } else {
            if (this.skeleton.skin == null) {
                this.active = false;
                return;
            }
            this.active = this.skeleton.skin.constraints.contains(this, true);
        }
        if (this.active && !this.getTargetBone().active) {
            this.active = false;
        }
    }

    @Override
    public void setItemName(String newName, boolean shouldSort) {
        this.name = newName;
        if (shouldSort) {
            for (SkinModel skinModel : this.skins) {
                EditorGlobals.recordAndSort(skinModel.constraints);
            }
            this.recordAndSort();
        }
    }

    protected abstract void recordAndSort();

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.skeleton;
    }

    public String toString() {
        return this.name;
    }
}

