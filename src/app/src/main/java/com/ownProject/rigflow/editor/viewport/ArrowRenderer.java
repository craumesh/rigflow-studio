package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TransformableModel;
import com.ownProject.rigflow.editor.tool.BoneCreateTool;

public final class ArrowRenderer {
    private final LineRenderer lineRenderer;
    private final float[] vertices = new float[20];
    private final Color lineColor = new Color(1.0f, 0.15f, 0.075f, 0.5f);
    private final Color arrowHeadColor = new Color(1.0f, 0.15f, 0.075f, 0.75f);
    private AtlasRegion arrowHeadRegion;

    public ArrowRenderer() {
        this.lineRenderer = EditorGlobals.viewport.lineRenderer;
        this.arrowHeadRegion = EditorGlobals.ui.textureAtlas.findRegion("editor/line-arrow");
        float whiteBits;
        this.vertices[2] = whiteBits = Color.WHITE.toFloatBits();
        this.vertices[7] = whiteBits;
        this.vertices[12] = whiteBits;
        this.vertices[17] = whiteBits;
    }

    public void drawBoneParentArrows() {
        if (!(EditorGlobals.editor.selectionMgr.selectionBox instanceof BoneCreateTool)) {
            return;
        }
        BoneCreateTool createTool = (BoneCreateTool)EditorGlobals.editor.selectionMgr.selectionBox;
        BoneModel bone = null;
        if (createTool.createdBone != null) {
            bone = createTool.createdBone;
        } else if (EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget instanceof BoneModel) {
            bone = (BoneModel)EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget;
        }
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        this.lineRenderer.begin();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
            if (!skeletonModel.visible) continue;
            int boneCount = skeletonModel.bones.size;
            for (int k = 0; k < boneCount; ++k) {
                BoneModel currentBone = skeletonModel.bones.get(k);
                if (!currentBone.active || !currentBone.visible || bone != null && !currentBone.isAncestorOf(bone)) continue;
                BoneModel parentBone = currentBone.parent;
                if (parentBone == null) continue;
                this.drawBoneToBoneArrow(currentBone, parentBone);
            }
        }
        this.lineRenderer.end();
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    public void drawBoneArrow(BoneModel fromBone, BoneModel toBone) {
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        this.lineRenderer.begin();
        this.drawBoneToBoneArrow(fromBone, toBone);
        this.lineRenderer.end();
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    public void drawConstraintArrows(Array<BoneModel> bones, TransformableModel target) {
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        this.lineRenderer.begin();
        int lastIndex = bones.size - 1;
        for (int j = 0; j < lastIndex; ++j) {
            this.drawBoneToBoneArrow(bones.get(j), bones.get(j + 1));
        }
        if (target != null && bones.notEmpty()) {
            BoneModel lastBone = bones.peek();
            Vector2 lastBoneMiddle = Editor.localToWorld(lastBone, EditorGlobals.tempVec2(lastBone.length / 2.0f, 0.0f));
            Vector2 worldPosition = target.getWorldPosition(EditorGlobals.tempVec2B);
            this.lineRenderer.setColor(this.lineColor);
            this.lineRenderer.drawLine(lastBoneMiddle, worldPosition, 2.8f, true);
            this.lineRenderer.setColor(this.arrowHeadColor);
            this.drawArrowHead(worldPosition.x, worldPosition.y, worldPosition.sub(lastBoneMiddle).angleDeg());
        }
        this.lineRenderer.end();
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    public void drawPathConstraintArrows(Array<BoneModel> bones, SlotModel slotModel) {
        if (!slotModel.visible) {
            return;
        }
        AttachmentModel resolvedAttachment = slotModel.getResolvedAttachment();
        if (!(resolvedAttachment instanceof TransformableModel)) {
            return;
        }
        this.drawConstraintArrows(bones, (TransformableModel)resolvedAttachment);
    }

    private void drawBoneToBoneArrow(BoneModel fromBone, BoneModel toBone) {
        Vector2 fromPos = Editor.localToWorld(fromBone, EditorGlobals.tempVec2(fromBone.length / 2.0f, 0.0f));
        Vector2 toPos = Editor.localToWorld(toBone, EditorGlobals.setTempVec2B(toBone.length / 2.0f, 0.0f));
        this.lineRenderer.setColor(this.lineColor);
        this.lineRenderer.drawLine(fromPos, toPos, 2.8f, true);
        this.lineRenderer.setColor(this.arrowHeadColor);
        this.drawArrowHead(toPos.x, toPos.y, toPos.sub(fromPos).angleDeg());
    }

    public void drawArrow(float startX, float startY, float endX, float endY, Color shaftColor, Color headColor) {
        this.lineRenderer.setColor(shaftColor);
        this.lineRenderer.drawLine(startX, startY, endX, endY, 2.8f, true);
        this.lineRenderer.setColor(headColor);
        this.drawArrowHead(endX, endY, (float)Math.atan2(endY - startY, endX - startX) * MathUtils.radiansToDegrees);
    }

    private void drawArrowHead(float x, float y, float angleDeg) {
        float headScale = EditorGlobals.viewport.camera.zoom;
        if (headScale > 1.66f) {
            headScale = 1.66f;
        }
        this.lineRenderer.draw(this.arrowHeadRegion, x - 17.0f * headScale, y - 6.5f * headScale, 17.0f * headScale, 6.5f * headScale, 18.0f * headScale, 13.0f * headScale, 1.0f, 1.0f, angleDeg);
    }
}

