package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.PathAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathReverseListener extends ChangeListener {
    private PathAttachmentPropertyPanel pathAttachmentPropertyPanel;

    public PathReverseListener(PathAttachmentPropertyPanel panel) {
        this.pathAttachmentPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.editor.cancelMode();
        if (!this.pathAttachmentPropertyPanel.isCurrentPropertyPanel()) {
            return;
        }
        PathAttachmentModel path = (PathAttachmentModel)this.pathAttachmentPropertyPanel.attachmentModel;
        Array<WeightedVertexData> weights = path.weights.weights;
        UndoManager.beginAndRecord(weights);
        weights.reverse();
        if (path.closed) {
            WeightedVertexData lastWeight = weights.removeIndex(weights.size - 1);
            WeightedVertexData secondLastWeight = weights.removeIndex(weights.size - 1);
            WeightedVertexData thirdLastWeight = weights.removeIndex(weights.size - 1);
            weights.insert(0, lastWeight);
            weights.insert(0, secondLastWeight);
            weights.insert(0, thirdLastWeight);
        }
        int vertexCount = weights.size;
        int valuesPerVertex = path.weights.bones.size << 1;
        float[] tempValues = (new float[valuesPerVertex]);
        FloatArray deformValues = new FloatArray();
        for (AnimationModel animation : path.getActiveSkeleton().animations) {
            for (AnimationKey animationKey : animation.collectDeformKeys(path)) {
                UndoManager.record(animationKey.deformOffsets);
                animationKey.deformOffsets.copyTo(deformValues, true);
                this.reverseVertexData(deformValues.items, valuesPerVertex, vertexCount, tempValues, path.closed);
                animationKey.deformOffsets.setValues(deformValues);
            }
            animation.rebuildAnimation();
        }
        UndoManager.record(path.weights.floatItems);
        this.reverseVertexData(path.weights.floatItems.items, valuesPerVertex, vertexCount, tempValues, path.closed);
        path.updateAttachment();
        EditorGlobals.ui.updateToolbar();
    }

    private void reverseVertexData(float[] data, int stride, int vertexCount, float[] temp, boolean closed) {
        int lastIndex = vertexCount - 1;
        int halfCount = vertexCount / 2;
        for (int j = 0; j < halfCount; ++j) {
            int mirrorIndex = lastIndex - j;
            EditorGlobals.arrayCopy(data, j * stride, temp, 0, stride);
            EditorGlobals.arrayCopy(data, mirrorIndex * stride, data, j * stride, stride);
            EditorGlobals.arrayCopy(temp, 0, data, mirrorIndex * stride, stride);
        }
        if (closed) {
            float[] last = new float[stride];
            float[] secondLast = new float[stride];
            float[] thirdLast = new float[stride];
            EditorGlobals.arrayCopy(data, (vertexCount - 1) * stride, last, 0, stride);
            EditorGlobals.arrayCopy(data, (vertexCount - 2) * stride, secondLast, 0, stride);
            EditorGlobals.arrayCopy(data, (vertexCount - 3) * stride, thirdLast, 0, stride);
            EditorGlobals.arrayCopy(data, 0, data, 3 * stride, (vertexCount - 3) * stride);
            EditorGlobals.arrayCopy(last, 0, data, stride << 1, stride);
            EditorGlobals.arrayCopy(secondLast, 0, data, stride, stride);
            EditorGlobals.arrayCopy(thirdLast, 0, data, 0, stride);
        }
    }
}

