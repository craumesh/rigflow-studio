package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonRenderer;

public class SkeletonAnimationDrawable extends BaseDrawable {
    private SkeletonRenderer skeletonRenderer;
    private Skeleton skeleton;
    private boolean shouldRestoreBlend = true;

    public SkeletonAnimationDrawable(SkeletonRenderer skeletonRenderer, Skeleton skeleton) {
        this.skeletonRenderer = skeletonRenderer;
        this.skeleton = skeleton;
    }

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        int blendSrc = batch.getBlendSrcFunc();
        int blendDst = batch.getBlendDstFunc();
        int blendSrcAlpha = batch.getBlendSrcFuncAlpha();
        int blendDstAlpha = batch.getBlendDstFuncAlpha();
        this.skeleton.setPosition(x, y);
        this.skeleton.updateWorldTransform();
        this.skeletonRenderer.draw(batch, this.skeleton);
        if (this.shouldRestoreBlend) {
            batch.setBlendFunctionSeparate(blendSrc, blendDst, blendSrcAlpha, blendDstAlpha);
        }
    }

    public final Skeleton getSkeleton() {
        return this.skeleton;
    }
}

