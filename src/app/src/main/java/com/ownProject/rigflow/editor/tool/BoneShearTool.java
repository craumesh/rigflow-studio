package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.LineRenderer;
import com.ownProject.rigflow.editor.viewport.PieRenderer;
import com.ownProject.rigflow.editor.viewport.ToolHandleRenderer;

public final class BoneShearTool extends SelectionBox {
    private boolean isAxisXHovered;
    private boolean isAxisYHovered;
    private boolean isShearingX;
    private float startShearX;
    private float startShearY;

    public BoneShearTool() {
        super(TransformToolType.OTHER, BoneModel.class);
    }

    @Override
    public void render() {
        boolean hoverY = this.isAxisYHovered;
        boolean hoverX = this.isAxisXHovered;
        BoneModel bone = (BoneModel)this.activeTarget;
        ToolHandleRenderer renderer = EditorGlobals.viewport.toolHandleRenderer;
        PieRenderer drawHelper = EditorGlobals.viewport.pieRenderer;
        Matrix4 transformMatrix = renderer.lineRenderer.getTransformMatrix();
        float handleScale = renderer.camera.zoom * EditorGlobals.editor.uiScale;
        float worldX = bone.getWorldX();
        float worldY = bone.getWorldY();
        float arcWidth = renderer.editorToolShearCircleRegion.getRegionWidth();
        float arcHeight = renderer.editorToolShearCircleRegion.getRegionHeight();
        float axisAngleX = EditorGlobals.editor.getAxisAngleX(bone, AxisSpace.local) - 90.0f;
        float axisAngleY = EditorGlobals.editor.getAxisAngleY(bone, AxisSpace.local) - 90.0f;
        float shearX = bone.getActiveShearX();
        float shearY = bone.getActiveShearY();
        bone.setActiveShearX(0.0f);
        bone.setActiveShearY(0.0f);
        bone.updateRuntimeBones();
        float unshearedAngleX = EditorGlobals.editor.getAxisAngleX(bone, AxisSpace.local) - 90.0f;
        float unshearedAngleY = EditorGlobals.editor.getAxisAngleY(bone, AxisSpace.local) - 90.0f;
        bone.setActiveShearX(shearX);
        bone.setActiveShearY(shearY);
        bone.updateRuntimeBones();
        transformMatrix.trn(worldX, worldY, 0.0f);
        transformMatrix.scl(handleScale, handleScale, 1.0f);
        float arcSweep;
        if (shearX != 0.0f) {
            float arcStartX = axisAngleX;
            arcSweep = EditorGlobals.normalizeAngle(axisAngleX - unshearedAngleX);
            if (arcSweep < 0.0f) {
                arcStartX -= arcSweep;
                arcSweep = -arcSweep;
            }
            transformMatrix.rotate(0.0f, 0.0f, 1.0f, arcStartX);
            renderer.setToolColor(ToolHandleRenderer.AXIS_X_COLOR);
            LineRenderer shearXRenderer = renderer.lineRenderer;
            TextureRegion editorToolShearCircleRegion = renderer.editorToolShearCircleRegion;
            drawHelper.begin(transformMatrix, shearXRenderer.getProjectionMatrix(), editorToolShearCircleRegion.getTexture());
            LineRenderer lineRenderer = renderer.lineRenderer;
            drawHelper.drawSlice(renderer.editorToolShearCircleRegion, -arcWidth / 2.0f, -arcHeight / 2.0f, arcWidth, arcHeight, 0.0f, arcSweep, lineRenderer.getColor());
            LineRenderer lines = renderer.lineRenderer;
            drawHelper.drawSlice(renderer.editorToolShearCircleRegion, -arcWidth / 2.0f, -arcHeight / 2.0f, arcWidth, arcHeight, 180.0f, EditorGlobals.normalizeAngle(arcSweep + 180.0f), lines.getColor());
            drawHelper.end();
            transformMatrix.rotate(0.0f, 0.0f, 1.0f, -arcStartX);
        }
        if (shearY != 0.0f) {
            float arcStartY = axisAngleY;
            arcSweep = EditorGlobals.normalizeAngle(axisAngleY - unshearedAngleY);
            if (arcSweep < 0.0f) {
                arcStartY -= arcSweep;
                arcSweep = -arcSweep;
            }
            transformMatrix.rotate(0.0f, 0.0f, 1.0f, arcStartY);
            renderer.setToolColor(ToolHandleRenderer.AXIS_Y_COLOR);
            LineRenderer shearYRenderer = renderer.lineRenderer;
            TextureRegion editorToolShearCircleRegion = renderer.editorToolShearCircleRegion;
            drawHelper.begin(transformMatrix, shearYRenderer.getProjectionMatrix(), editorToolShearCircleRegion.getTexture());
            LineRenderer lineRenderer = renderer.lineRenderer;
            drawHelper.drawSlice(renderer.editorToolShearCircleRegion, -arcWidth / 2.0f, -arcHeight / 2.0f, arcWidth, arcHeight, 0.0f, arcSweep, lineRenderer.getColor());
            LineRenderer lines = renderer.lineRenderer;
            drawHelper.drawSlice(renderer.editorToolShearCircleRegion, -arcWidth / 2.0f, -arcHeight / 2.0f, arcWidth, arcHeight, 180.0f, EditorGlobals.normalizeAngle(arcSweep + 180.0f), lines.getColor());
            drawHelper.end();
            transformMatrix.rotate(0.0f, 0.0f, 1.0f, -arcStartY);
        }
        transformMatrix.scl(1.0f / handleScale, 1.0f / handleScale, 1.0f);
        transformMatrix.trn(-worldX, -worldY, 0.0f);
        renderer.lineRenderer.begin();
        float iconWidth = renderer.editorToolShearLineDrawable.getMinWidth();
        float iconHeight = renderer.editorToolShearLineDrawable.getMinHeight();
        if (shearX != 0.0f) {
            renderer.setToolColor(ToolHandleRenderer.AXIS_X_COLOR);
            renderer.editorToolShearLineDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, unshearedAngleX);
            renderer.editorToolShearLineDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, unshearedAngleX + 180.0f);
        }
        if (shearY != 0.0f) {
            renderer.setToolColor(ToolHandleRenderer.AXIS_Y_COLOR);
            renderer.editorToolShearLineDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, unshearedAngleY);
            renderer.editorToolShearLineDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, unshearedAngleY + 180.0f);
        }
        iconWidth = renderer.editorToolShearLineShadowDrawable.getMinWidth();
        iconHeight = renderer.editorToolShearLineShadowDrawable.getMinHeight();
        if (hoverY) {
            renderer.setToolColor(hoverX ? ToolHandleRenderer.AXIS_HOVER_COLOR : ToolHandleRenderer.AXIS_X_COLOR);
            renderer.editorToolShearLineShadowDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, axisAngleX);
            renderer.editorToolShearLineShadowDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, axisAngleX + 180.0f);
        }
        renderer.setToolColor(hoverY ? ToolHandleRenderer.AXIS_HOVER_COLOR : ToolHandleRenderer.AXIS_Y_COLOR);
        renderer.editorToolShearLineShadowDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, axisAngleY);
        renderer.editorToolShearLineShadowDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, axisAngleY + 180.0f);
        if (!hoverY) {
            renderer.setToolColor(hoverX ? ToolHandleRenderer.AXIS_HOVER_COLOR : ToolHandleRenderer.AXIS_X_COLOR);
            renderer.editorToolShearLineShadowDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, axisAngleX);
            renderer.editorToolShearLineShadowDrawable.draw(renderer.lineRenderer, Math.round(worldX - iconWidth / 2.0f), Math.round(worldY), iconWidth / 2.0f, 0.0f, iconWidth, iconHeight, handleScale, handleScale, axisAngleX + 180.0f);
        }
        renderer.lineRenderer.end();
        renderer.lineRenderer.setColor(Color.WHITE);
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        if (this.isAxisXHovered) {
            this.isShearingX = true;
        } else if (this.isAxisYHovered) {
            this.isShearingX = false;
        }
        this.startShearX = ((BoneModel)this.activeTarget).getActiveShearX();
        this.startShearY = ((BoneModel)this.activeTarget).getActiveShearY();
        return true;
    }

    @Override
    public void onDrag(Vector2 cursor) {
        BoneModel boneModel = (BoneModel)this.activeTarget;
        if (boneModel.isFullyConstrained(false, false, false, false, true)) {
            return;
        }
        Vector2 dragStart = EditorGlobals.setTempVec2A(this.dragStart);
        Vector2 currentPos = EditorGlobals.setTempVec2B(cursor);
        float startAngle = (float)Math.atan2(dragStart.y - boneModel.getWorldY(), dragStart.x - boneModel.getWorldX()) * MathUtils.radiansToDegrees;
        float currentAngle = (float)Math.atan2(currentPos.y - boneModel.getWorldY(), currentPos.x - boneModel.getWorldX()) * MathUtils.radiansToDegrees;
        if (boneModel.transformMode == TransformMode.normal && boneModel.parent != null && boneModel.parent.getReflectionSign() < 0.0f) {
            currentAngle = -currentAngle;
            startAngle = -startAngle;
        }
        float shearDelta = this.isShearingX ? this.startShearX + currentAngle - startAngle - boneModel.getActiveShearX() : this.startShearY + currentAngle - startAngle - boneModel.getActiveShearY();
        if (EditorGlobals.isShiftDown()) {
            shearDelta -= (currentAngle - startAngle) % 15.0f;
        }
        for (BoneModel bone : (Iterable<BoneModel>)this.dragItems) {
            if (bone.isFullyConstrained(false, false, false, false, true)) continue;
            UndoManager.record(bone);
            if (this.isShearingX) {
                bone.setActiveShearX(EditorGlobals.normalizeAngle(bone.getActiveShearX() + shearDelta));
                BoneTransformHelper.compensateShear(bone, shearDelta, 0.0f);
            } else {
                bone.setActiveShearY(EditorGlobals.normalizeAngle(bone.getActiveShearY() + shearDelta));
                BoneTransformHelper.compensateShear(bone, 0.0f, shearDelta);
            }
            bone.updateRuntimeBones();
            if (this.isShearingX) {
                BoneShearTool.adjustSelectedShearKeys(bone, shearDelta, 0.0f);
                continue;
            }
            BoneShearTool.adjustSelectedShearKeys(bone, 0.0f, shearDelta);
        }
        boneModel.skeleton.updateRuntimeSkeleton(false, false);
        SkeletonModel skeletonModel = boneModel.skeleton;
        EditorGlobals.editor.updateSlotVisibility(skeletonModel, true);
        AnimationKeyStateManager.scheduleAutoKey(false);
    }

    @Override
    public void onMouseMoved(Vector2 cursor, boolean isOffscreen) {
        BoneModel bone = (BoneModel)this.activeTarget;
        float angleX = EditorGlobals.editor.getAxisAngleX(bone, AxisSpace.local);
        float angleY = EditorGlobals.editor.getAxisAngleY(bone, AxisSpace.local);
        float zoomScale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        float handleLength = 140.0f;
        Vector2 handleStart = EditorGlobals.rotateVector(EditorGlobals.tempVec2(handleLength * zoomScale / 2.0f, 0.0f), angleX).add(bone.getWorldX(), bone.getWorldY());
        Vector2 handleEnd = EditorGlobals.rotateVector(EditorGlobals.setTempVec2B(handleLength * zoomScale / 2.0f, 0.0f), angleX + 180.0f).add(bone.getWorldX(), bone.getWorldY());
        float distanceX = Intersector.distanceSegmentPoint(handleStart, handleEnd, cursor);
        handleStart = EditorGlobals.rotateVector(EditorGlobals.tempVec2(handleLength * zoomScale / 2.0f, 0.0f), angleY).add(bone.getWorldX(), bone.getWorldY());
        handleEnd = EditorGlobals.rotateVector(EditorGlobals.setTempVec2B(handleLength * zoomScale / 2.0f, 0.0f), angleY + 180.0f).add(bone.getWorldX(), bone.getWorldY());
        float distanceY = Intersector.distanceSegmentPoint(handleStart, handleEnd, cursor);
        this.isAxisXHovered = distanceX < 15.0f * zoomScale && distanceX < distanceY;
        this.isAxisYHovered = distanceY <= 15.0f * zoomScale && distanceY < distanceX;
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isAxisXHovered = false;
            this.isAxisYHovered = false;
        }
        return this.isAxisXHovered || this.isAxisYHovered;
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        return false;
    }

    public static void adjustSelectedShearKeys(BoneModel bone, float deltaX, float deltaY) {
        if (!EditorGlobals.editor.animateMode) {
            return;
        }
        if (!EditorGlobals.ui.dopesheet.dopesheet.adjustButton.isChecked()) {
            return;
        }
        OrderedSetIterator<AnimationKey> orderedSetIterator = EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectedKeys.iterator();
        while (orderedSetIterator.hasNext()) {
            AnimationKey animationKey = orderedSetIterator.next();
            if (animationKey.timeline.timelineGroup.bone != bone || animationKey.timeline.timelineClass != ShearTimeline.class) continue;
            UndoManager.record(animationKey);
            animationKey.setValueX(animationKey.getValueX() + deltaX);
            animationKey.setValueY(animationKey.getValueY() + deltaY);
            EditorUi.adjustFlashTime = 0.1f;
        }
    }
}

