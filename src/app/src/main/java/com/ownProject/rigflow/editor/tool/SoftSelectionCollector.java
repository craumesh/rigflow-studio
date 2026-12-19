package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ObjectSet;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;

public final class SoftSelectionCollector {
    private SelectionManager selectionManager;
    private PointQuadTree pointTree = new PointQuadTree();
    private final FloatArray queryResults = new FloatArray(false, 512);
    private ObjectSet<VertexSelection> stateSet;
    private final VertexSelection transformState = new VertexSelection(null, 0, -1, 0.0f);
    private Object[] attachments;
    private int attachmentCount;

    public void begin(SelectionManager manager) {
        this.selectionManager = manager;
        Array<VertexSelection> vertexStates = manager.selectedVertices;
        this.attachments = manager.selected.orderedItems().toArray();
        this.attachmentCount = this.attachments.length;
        float minX = Integer.MAX_VALUE;
        float minY = Integer.MAX_VALUE;
        float maxX = Integer.MIN_VALUE;
        float maxY = Integer.MIN_VALUE;
        for (int j = 0; j < this.attachmentCount; ++j) {
            VertexAttachmentModel attachment = (VertexAttachmentModel)this.attachments[j];
            float[] vertices = attachment.worldVertices.items;
            int vertexCount = attachment.worldVertices.size;
            for (int k = 0; k < vertexCount; k += 2) {
                float vertexX = vertices[k];
                float vertexY = vertices[k + 1];
                minX = Math.min(minX, vertexX);
                minY = Math.min(minY, vertexY);
                maxX = Math.max(maxX, vertexX);
                maxY = Math.max(maxY, vertexY);
            }
        }
        PointQuadTree tree = this.pointTree;
        tree.reset();
        tree.setBounds(minX, minY, maxX - minX, maxY - minY);
        int attachmentTotal = this.attachmentCount;
        for (int j = 0; j < attachmentTotal; ++j) {
            VertexAttachmentModel currentAttachment = (VertexAttachmentModel)this.attachments[j];
            float[] currentVertices = currentAttachment.worldVertices.items;
            int currentVertexCount = currentAttachment.worldVertices.size;
            vertexLoop: for (int k = 0; k < currentVertexCount; k += 2) {
                int stateCount = vertexStates.size;
                for (int stateIndex = 0; stateIndex < stateCount; ++stateIndex) {
                    VertexSelection state = vertexStates.get(stateIndex);
                    if (state.vertexAttachmentModel == currentAttachment && state.vertexIndex == k && state.weight == 1.0f) continue vertexLoop;
                }
                tree.add(j + k * this.attachmentCount, currentVertices[k], currentVertices[k + 1]);
            }
        }
        this.stateSet = new ObjectSet<>(vertexStates.size);
        this.stateSet.addAll(vertexStates);
    }

    public void collectSoftSelection(VertexAttachmentModel attachment, int vertexIndex, float radius, float feather) {
        PointQuadTree tree = this.pointTree;
        ObjectSet<VertexSelection> states = this.stateSet;
        VertexSelection lookupKey = this.transformState;
        int count = this.attachmentCount;
        Object[] attachmentArray = this.attachments;
        FloatArray results = this.queryResults;
        Array<VertexSelection> vertexStates = this.selectionManager.selectedVertices;
        boolean includeHull = EditorGlobals.ui.softSelectionPanel.hullVerticesCheckBox.isChecked();
        results.size = 0;
        tree.query(attachment.worldVertices.get(vertexIndex), attachment.worldVertices.get(vertexIndex + 1), radius, results);
        int resultCount = results.size;
        for (int resultIndex = 0; resultIndex < resultCount; resultIndex += 2) {
            float encodedIndex = results.get(resultIndex);
            int vertexOffset = (int)(encodedIndex / count);
            if (!includeHull && attachment.isHullVertex(vertexOffset)) continue;
            int attachmentIndex = (int)(encodedIndex % count);
            VertexAttachmentModel entry = (VertexAttachmentModel)attachmentArray[attachmentIndex];
            float weight = results.get(resultIndex + 1);
            weight = weight < feather ? weight / feather : 0.9999f;
            lookupKey.vertexAttachmentModel = entry;
            lookupKey.vertexIndex = vertexOffset;
            VertexSelection existing = states.get(lookupKey);
            if (existing != null) {
                if (!(existing.weight < weight)) continue;
                existing.weight = weight;
                continue;
            }
            VertexSelection transformState = new VertexSelection(entry, vertexOffset, -1, weight);
            states.add(transformState);
            vertexStates.add(transformState);
        }
    }

    public void end() {
        this.pointTree.reset();
        this.stateSet = null;
        this.attachments = null;
    }
}

