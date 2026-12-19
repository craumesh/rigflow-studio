package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.ToolHandleRenderer;

public final class BoneTipTool extends SelectionBox {
    private float startLength;
    private Matrix3 startWorldMatrix = new Matrix3();

    public BoneTipTool() {
        super(TransformToolType.OTHER, BoneModel.class);
    }

    @Override
    public void render() {
        BoneModel bone = (BoneModel)this.activeTarget;
        ToolHandleRenderer renderer = EditorGlobals.viewport.toolHandleRenderer;
        float height = renderer.camera.zoom * EditorGlobals.editor.uiScale;
        Vector2 tipPosition = Editor.localToWorld(bone, EditorGlobals.tempVec2(bone.length, 0.0f));
        float width = renderer.editorToolLengthDrawable.getMinWidth() * height;
        height = renderer.editorToolLengthDrawable.getMinHeight() * height;
        Matrix4 transformMatrix = renderer.lineRenderer.getTransformMatrix();
        transformMatrix.trn(tipPosition.x, tipPosition.y, 0.0f);
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, bone.getWorldRotationX() - 90.0f);
        renderer.lineRenderer.begin();
        renderer.setToolColor(ToolHandleRenderer.LENGTH_TOOL_COLOR);
        renderer.editorToolLengthDrawable.draw(renderer.lineRenderer, -width / 2.0f, -height / 2.0f, width, height);
        renderer.lineRenderer.end();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, -(bone.getWorldRotationX() - 90.0f));
        transformMatrix.trn(-tipPosition.x, -tipPosition.y, 0.0f);
        renderer.lineRenderer.setColor(Color.WHITE);
    }

    @Override
    public boolean onDragStart() {
        this.startLength = ((BoneModel)this.activeTarget).length;
        UndoManager.beginGroup();
        this.startWorldMatrix.set(((BoneModel)this.activeTarget).getWorldMatrix());
        return true;
    }

    @Override
    public void onDrag(Vector2 worldPoint) {
        Vector2 localPoint = Editor.inverseTransformPoint(this.startWorldMatrix, EditorGlobals.setTempVec2A(worldPoint));
        Vector2 dragStart = Editor.inverseTransformPoint(this.startWorldMatrix, EditorGlobals.setTempVec2B(this.dragStart));
        BoneModel boneModel = (BoneModel)this.activeTarget;
        float oldLength = boneModel.length;
        UndoManager.record(this.activeTarget);
        boneModel.length = Math.max(0.0f, this.startLength + localPoint.x - dragStart.x);
        float lengthDelta = boneModel.length - oldLength;
        for (BoneModel bone : (Iterable<BoneModel>)this.dragItems) {
            if (bone == this.activeTarget) continue;
            UndoManager.record(bone);
            bone.length += lengthDelta;
        }
        EditorGlobals.tree.syncSelectionState();
    }

    @Override
    public boolean isOverHandle() {
        return true;
    }
}

