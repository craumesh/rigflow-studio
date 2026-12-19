package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;

public final class CopiedBoneTransform {
    final float x;
    final float y;
    final float scaleX;
    final float scaleY;
    final float rotation;
    final float shearX;
    final float shearY;
    final float worldX;
    final float worldY;
    final float worldRotation;

    public CopiedBoneTransform(BoneModel bone) {
        this.rotation = bone.getActiveRotation();
        this.x = bone.getActiveX();
        this.y = bone.getActiveY();
        this.scaleX = bone.getActiveScaleX();
        this.scaleY = bone.getActiveScaleY();
        this.shearX = bone.getActiveShearX();
        this.shearY = bone.getActiveShearY();
        this.worldX = bone.getWorldX();
        this.worldY = bone.getWorldY();
        this.worldRotation = bone.getWorldRotationX();
    }

    public void applyToBone(BoneModel bone) {
        if (EditorGlobals.prefs.axisType == AxisSpace.local) {
            bone.setActiveRotation(this.rotation);
            bone.setActiveX(this.x);
            bone.setActiveY(this.y);
            bone.setActiveScaleX(this.scaleX);
            bone.setActiveScaleY(this.scaleY);
            bone.setActiveShearX(this.shearX);
            bone.setActiveShearY(this.shearY);
        } else if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            boolean isMultiBoneIk = bone.isInMultiBoneIk();
            if (!(isMultiBoneIk && bone.isSecondIkBone())) {
                Vector2 localPos = Editor.worldToLocal(bone.parent, EditorGlobals.tempVec2(this.worldX, this.worldY));
                bone.setActiveX(localPos.x);
                bone.setActiveY(localPos.y);
                boolean isFirstIkBoneOfChain = isMultiBoneIk && bone.isFirstIkBone();
                if (!isFirstIkBoneOfChain) {
                    if (bone.parent == null) {
                        bone.setActiveRotation(this.worldRotation);
                    } else {
                        bone.setActiveRotation(bone.runtimeBone.worldToLocalRotation(this.worldRotation));
                    }
                }
            }
        }
        bone.skeleton.updateWorldTransform();
        AnimationKeyStateManager.scheduleAutoKey(false);
    }
}

