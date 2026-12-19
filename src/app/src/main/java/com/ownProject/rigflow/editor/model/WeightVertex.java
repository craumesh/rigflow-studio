package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ObjectSet;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.tool.mode.KeyOffsetMode;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;
import java.util.Arrays;

public class WeightVertex {
    static final Vector2 scratchPoint = new Vector2();
    static final Vector2 scratchPoint2 = new Vector2();
    @ModelField(id=1001, group="identity")
    public VertexAttachmentModel vertexAttachmentModel;
    @ModelField(id=4001, group="collection")
    public Array<BoneModel> bones = new Array<>();
    @ModelField(id=4002, group="collection")
    public Array<WeightedVertexData> weights = new Array<>();
    @ModelField(id=2001, group="setup")
    public FloatArray floatItems = new FloatArray();
    final IntArray runtimeBones = new IntArray();
    final FloatArray runtimeVertices = new FloatArray();

    public WeightVertex() {
    }

    public WeightVertex(VertexAttachmentModel attachment) {
        this.vertexAttachmentModel = attachment;
        int vertexCoordCount = attachment.vertices.size;
        for (int j = 0; j < vertexCoordCount; j += 2) {
            this.weights.add(new WeightedVertexData());
        }
    }

    public WeightVertex(WeightVertex other, VertexAttachmentModel attachment) {
        this.vertexAttachmentModel = attachment;
        this.bones = new Array<>(other.bones.size);
        this.bones.addAll(other.bones);
        this.weights = new Array<>(other.weights.size);
        int vertexCount = other.weights.size;
        for (int j = 0; j < vertexCount; ++j) {
            this.weights.add(other.weights.get(j).copy());
        }
        this.floatItems = new FloatArray(other.floatItems);
    }

    public WeightVertex(WeightVertex other, VertexAttachmentModel attachment, SkeletonModel skeletonModel) {
        this.vertexAttachmentModel = attachment;
        this.bones = new Array<>(other.bones.size);
        int boneCount = other.bones.size;
        for (int index = 0; index < boneCount; ++index) {
            BoneModel sourceBone = other.bones.get(index);
            BoneModel targetBone = skeletonModel.findBone(sourceBone.name);
            if (targetBone == null) {
                throw new RuntimeException("Weighted bone not found: " + sourceBone.name);
            }
            this.bones.add(targetBone);
        }
        this.weights = new Array<>(other.weights.size);
        int vertexCount = other.weights.size;
        for (int index = 0; index < vertexCount; ++index) {
            this.weights.add(other.weights.get(index).copy());
        }
        this.floatItems = new FloatArray(other.floatItems);
    }

    public void copyFrom(WeightVertex other) {
        this.vertexAttachmentModel = other.vertexAttachmentModel;
        this.bones.clear();
        this.bones.addAll(other.bones);
        this.weights.clear();
        this.weights.ensureCapacity(other.weights.size);
        int vertexCount = other.weights.size;
        for (int j = 0; j < vertexCount; ++j) {
            this.weights.add(other.weights.get(j).copy());
        }
        this.floatItems.size = 0;
        this.floatItems.addAll(other.floatItems);
    }

    public void update() {
        IntArray boneIndices = this.runtimeBones;
        FloatArray packedVertices = this.runtimeVertices;
        Object[] boneItems = this.bones.items;
        int boneCount = this.bones.size;
        int vertexCount = this.weights.size;
        packedVertices.setSize(vertexCount * boneCount * 3);
        float[] packedData = packedVertices.shrink();
        Object[] weightItems = this.weights.items;
        int outIdx = 0;
        for (int vertexIdx = 0; vertexIdx < vertexCount; ++vertexIdx) {
            WeightedVertexData vertexData = (WeightedVertexData)weightItems[vertexIdx];
            float[] boneWeights = vertexData.floatItems.items;
            float[] vertexPositions = vertexData.boneLocalPositions.items;
            int coordIdx = 0;
            for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                packedData[outIdx] = vertexPositions[coordIdx];
                packedData[outIdx + 1] = vertexPositions[coordIdx + 1];
                packedData[outIdx + 2] = boneWeights[boneIdx];
                coordIdx += 2;
                outIdx += 3;
            }
        }
        int stride = boneCount + 1;
        boneIndices.setSize(vertexCount * stride);
        int[] boneIndexData = boneIndices.shrink();
        int totalBoneEntries = vertexCount * stride;
        for (int idx = 0; idx < totalBoneEntries; idx += stride) {
            boneIndexData[idx] = boneCount;
        }
        for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
            BoneModel bone = (BoneModel)boneItems[boneIdx];
            int boneIndex = bone.index;
            for (int idx = boneIdx + 1; idx < totalBoneEntries; idx += stride) {
                boneIndexData[idx] = boneIndex;
            }
        }
        int oldDeformSize = this.floatItems.size;
        int deformSize = (boneCount << 1) * this.weights.size;
        if (oldDeformSize != deformSize) {
            this.floatItems.setSize(deformSize);
            if (oldDeformSize < deformSize) {
                Arrays.fill(this.floatItems.items, oldDeformSize, deformSize, 0.0f);
            }
        }
        this.floatItems.shrink();
    }

    public void addBone(BoneModel bone, float initialWeight, boolean recordUndo) {
        if (bone == null) {
            throw new IllegalArgumentException("bone cannot be null.");
        }
        if (initialWeight != 0.0f && initialWeight != 1.0f) {
            throw new IllegalArgumentException();
        }
        if (recordUndo) {
            UndoManager.record(this.bones);
        }
        this.bones.add(bone);
        int vertexIndex = 0;
        int coordIndex = 0;
        int vertexCount = this.weights.size;
        while (vertexIndex < vertexCount) {
            float vx = this.vertexAttachmentModel.vertices.get(coordIndex);
            float vy = this.vertexAttachmentModel.vertices.get(coordIndex + 1);
            Vector2 localPos = Editor.worldToLocal(bone, this.vertexAttachmentModel.toWorld(scratchPoint.set(vx, vy)));
            WeightedVertexData vertexData = this.weights.get(vertexIndex);
            if (recordUndo) {
                UndoManager.record(vertexData.boneLocalPositions);
                UndoManager.record(vertexData.floatItems);
            }
            vertexData.boneLocalPositions.add(localPos.x);
            vertexData.boneLocalPositions.add(localPos.y);
            vertexData.floatItems.add(initialWeight);
            ++vertexIndex;
            coordIndex += 2;
        }
    }

    public void setBone(int index, BoneModel newBone, boolean recordUndo) {
        if (index < 0) {
            throw new IllegalArgumentException("index cannot < 0");
        }
        if (index >= this.bones.size) {
            throw new IllegalArgumentException("index cannot >= " + this.bones.size);
        }
        if (newBone == null) {
            throw new IllegalArgumentException("newBone cannot be null.");
        }
        if (recordUndo) {
            UndoManager.record(this.bones);
        }
        this.bones.set(index, newBone);
    }

    public void updateBoneBinding(int index, BoneModel newBone, boolean recordUndo) {
        if (index < 0) {
            throw new IllegalArgumentException("index cannot < 0");
        }
        if (index >= this.bones.size) {
            throw new IllegalArgumentException("index cannot >= " + this.bones.size);
        }
        if (newBone == null) {
            throw new IllegalArgumentException("newBone cannot be null.");
        }
        int vertexIndex = 0;
        int coordIndex = 0;
        int vertexCount = this.weights.size;
        while (vertexIndex < vertexCount) {
            float vx = this.vertexAttachmentModel.vertices.get(coordIndex);
            float vy = this.vertexAttachmentModel.vertices.get(coordIndex + 1);
            Vector2 localPos = Editor.worldToLocal(newBone, this.vertexAttachmentModel.toWorld(scratchPoint.set(vx, vy)));
            WeightedVertexData vertexData = this.weights.get(vertexIndex);
            if (recordUndo) {
                UndoManager.record(vertexData.boneLocalPositions);
            }
            vertexData.boneLocalPositions.set(index << 1, localPos.x);
            vertexData.boneLocalPositions.set((index << 1) + 1, localPos.y);
            ++vertexIndex;
            coordIndex += 2;
        }
    }

    public WeightedVertexData insertVertex(int vertexCoordIndex, float x, float y) {
        WeightedVertexData vertexData = new WeightedVertexData();
        this.weights.insert(vertexCoordIndex >> 1, vertexData);
        int boneCount = this.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel bone = this.bones.get(j);
            Vector2 localPos = Editor.worldToLocal(bone, this.vertexAttachmentModel.toWorld(scratchPoint.set(x, y)));
            vertexData.floatItems.add(j == 0 ? 1.0f : 0.0f);
            vertexData.boneLocalPositions.add(localPos.x);
            vertexData.boneLocalPositions.add(localPos.y);
        }
        this.insertDeformVertex(vertexCoordIndex);
        return vertexData;
    }

    public void collectBoneVertices(FloatArray outVertices) {
        outVertices.size = 0;
        int vertexCount = this.weights.size;
        for (int j = 0; j < vertexCount; ++j) {
            outVertices.addAll(this.weights.get(j).boneLocalPositions);
        }
    }

    public void updateBindings() {
        int vertexIndex = 0;
        int coordIndex = 0;
        int vertexCount = this.weights.size;
        while (vertexIndex < vertexCount) {
            float worldX = this.vertexAttachmentModel.worldVertices.get(coordIndex);
            float worldY = this.vertexAttachmentModel.worldVertices.get(coordIndex + 1);
            WeightedVertexData vertexData = this.weights.get(vertexIndex);
            UndoManager.record(vertexData.boneLocalPositions);
            vertexData.boneLocalPositions.size = 0;
            int boneCount = this.bones.size;
            for (int j = 0; j < boneCount; ++j) {
                BoneModel bone = this.bones.get(j);
                Vector2 localPos = Editor.worldToLocal(bone, scratchPoint.set(worldX, worldY));
                vertexData.boneLocalPositions.add(localPos.x);
                vertexData.boneLocalPositions.add(localPos.y);
            }
            ++vertexIndex;
            coordIndex += 2;
        }
    }

    public void updateBindingsFromSetup() {
        int vertexIndex = 0;
        int coordIndex = 0;
        int vertexCount = this.weights.size;
        while (vertexIndex < vertexCount) {
            float localX = this.vertexAttachmentModel.vertices.get(coordIndex);
            float localY = this.vertexAttachmentModel.vertices.get(coordIndex + 1);
            WeightedVertexData vertexData = this.weights.get(vertexIndex);
            UndoManager.record(vertexData.boneLocalPositions);
            vertexData.boneLocalPositions.size = 0;
            int boneCount = this.bones.size;
            for (int j = 0; j < boneCount; ++j) {
                BoneModel bone = this.bones.get(j);
                Vector2 localPos = this.vertexAttachmentModel.slot.bone.localToBoneLocal(bone, scratchPoint.set(localX, localY));
                vertexData.boneLocalPositions.add(localPos.x);
                vertexData.boneLocalPositions.add(localPos.y);
            }
            ++vertexIndex;
            coordIndex += 2;
        }
    }

    public void removeBone(BoneModel bone) {
        int boneIndex = this.bones.indexOf(bone, true);
        if (boneIndex == -1) {
            throw new RuntimeException();
        }
        Array<BoneModel> removedBones = Array.with(this.bones.get(boneIndex));
        int vertexCount = this.weights.size;
        for (int vertexIdx = 0; vertexIdx < vertexCount; ++vertexIdx) {
            WeightedVertexData vertexData = this.weights.get(vertexIdx);
            UndoManager.record(vertexData.floatItems);
            this.adjustVertexWeights(vertexData.floatItems, 0, removedBones, vertexIdx << 1, 0.0f, KeyOffsetMode.absolute, 0.0f, true);
        }
        UndoManager.record(this.bones);
        this.bones.removeIndex(boneIndex);
        vertexCount = this.weights.size;
        for (int vertexIdx = 0; vertexIdx < vertexCount; ++vertexIdx) {
            WeightedVertexData vertexData = this.weights.get(vertexIdx);
            UndoManager.record(vertexData.boneLocalPositions);
            vertexData.boneLocalPositions.removeIndex((boneIndex << 1) + 1);
            vertexData.boneLocalPositions.removeIndex(boneIndex << 1);
            vertexData.floatItems.removeIndex(boneIndex);
        }
    }

    public boolean reorderBone(BoneModel bone, int targetIndex) {
        int oldIndex = this.bones.indexOf(bone, true);
        if (oldIndex == targetIndex) {
            return false;
        }
        UndoManager.record(this.bones);
        this.bones.removeIndex(oldIndex);
        this.bones.insert(targetIndex, bone);
        int vertexCount = this.weights.size;
        for (int j = 0; j < vertexCount; ++j) {
            WeightedVertexData vertexData = this.weights.get(j);
            UndoManager.record(vertexData.floatItems);
            float movedWeight = vertexData.floatItems.removeIndex(oldIndex);
            vertexData.floatItems.insert(targetIndex, movedWeight);
            UndoManager.record(vertexData.boneLocalPositions);
            float movedY = vertexData.boneLocalPositions.removeIndex((oldIndex << 1) + 1);
            float movedX = vertexData.boneLocalPositions.removeIndex(oldIndex << 1);
            vertexData.boneLocalPositions.insert(targetIndex << 1, movedY);
            vertexData.boneLocalPositions.insert(targetIndex << 1, movedX);
        }
        this.reorderDeformBone(oldIndex, targetIndex);
        return true;
    }

    public void translateSetupVertex(int vertexCoordIndex, float deltaX, float deltaY, BoneModel sourceBone) {
        WeightedVertexData vertexPositions = this.weights.get(vertexCoordIndex >> 1);
        FloatArray boneLocalPositions = vertexPositions.boneLocalPositions;
        UndoManager.record(boneLocalPositions);
        int coordIdx = 0;
        int boneIdx = 0;
        int coordCount = boneLocalPositions.size;
        while (coordIdx < coordCount) {
            Vector2 localDelta = sourceBone.localToBoneLocal(this.bones.get(boneIdx), scratchPoint.set(deltaX, deltaY));
            boneLocalPositions.incr(coordIdx, localDelta.x);
            boneLocalPositions.incr(coordIdx + 1, localDelta.y);
            coordIdx += 2;
            ++boneIdx;
        }
    }

    public void translateDeformVertex(int vertexCoordIndex, float deltaX, float deltaY, BoneModel sourceBone) {
        UndoManager.record(this.floatItems);
        int boneCount = this.bones.size;
        int offsetIdx = vertexCoordIndex * boneCount;
        int endIdx = offsetIdx + (boneCount << 1);
        int boneIdx = 0;
        while (offsetIdx < endIdx) {
            BoneModel targetBone = this.bones.get(boneIdx);
            Vector2 localDelta = EditorGlobals.setTempVec2C(deltaX, deltaY);
            sourceBone.localToBoneLocal(targetBone, localDelta);
            this.floatItems.incr(offsetIdx, localDelta.x);
            this.floatItems.incr(offsetIdx + 1, localDelta.y);
            offsetIdx += 2;
            ++boneIdx;
        }
    }

    public void adjustVertexWeights(FloatArray startWeights, int startOffset, Array<BoneModel> targetBones, int vertexCoordIndex, float weightValue, KeyOffsetMode mode, float alpha, boolean fallbackSingleBone) {
        int boneCount = this.bones.size;
        FloatArray vertexWeights = this.weights.get(vertexCoordIndex >> 1).floatItems;
        BoneModel lastOtherBone = null;
        float otherWeightsSum = 0.0f;
        for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
            BoneModel bone = this.bones.get(boneIdx);
            if (targetBones.contains(bone, true)) continue;
            lastOtherBone = bone;
            otherWeightsSum += startWeights.get(startOffset + boneIdx);
        }
        if (otherWeightsSum == 0.0f) {
            if (fallbackSingleBone && lastOtherBone != null) {
                vertexWeights.size = 0;
                for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                    BoneModel bone = this.bones.get(boneIdx);
                    vertexWeights.add(bone == lastOtherBone ? 1.0f : 0.0f);
                }
            }
            return;
        }
        switch (mode) {
            case relativeToCurrent:
                weightValue /= targetBones.size;
                float currentTargetSum = 0.0f;
                for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                    BoneModel relCurrentBone = this.bones.get(boneIdx);
                    if (!targetBones.contains(relCurrentBone, true)) continue;
                    currentTargetSum += vertexWeights.get(boneIdx);
                }
                if (!(currentTargetSum + weightValue * targetBones.size > 1.0f)) break;
                weightValue = (1.0f - currentTargetSum) / targetBones.size;
                break;
            case relativeToStart:
                weightValue /= targetBones.size;
                float startTargetSum = 0.0f;
                for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                    BoneModel relStartBone = this.bones.get(boneIdx);
                    if (!targetBones.contains(relStartBone, true)) continue;
                    startTargetSum += startWeights.get(startOffset + boneIdx);
                }
                if (!(startTargetSum + weightValue * targetBones.size > 1.0f)) break;
                weightValue = (1.0f - startTargetSum) / targetBones.size;
                break;
            case absolute:
                if (!(weightValue * targetBones.size > 1.0f)) break;
                weightValue = 1.0f / targetBones.size;
                break;
            case interpolate:
                weightValue /= targetBones.size;
                if (!(weightValue * alpha * targetBones.size > 1.0f)) break;
                weightValue = 1.0f / targetBones.size;
        }
        float remainingWeight = 1.0f;
        for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
            BoneModel targetBone = this.bones.get(boneIdx);
            if (!targetBones.contains(targetBone, true)) continue;
            float newWeight = 0.0f;
            switch (mode) {
                case relativeToCurrent:
                    newWeight = MathUtils.clamp(vertexWeights.get(boneIdx) + weightValue, 0.0f, 1.0f);
                    break;
                case relativeToStart:
                    newWeight = MathUtils.clamp(startWeights.get(startOffset + boneIdx) + weightValue, 0.0f, 1.0f);
                    if (weightValue > 0.0f) {
                        newWeight = Math.max(vertexWeights.get(boneIdx), newWeight);
                        break;
                    }
                    newWeight = Math.min(vertexWeights.get(boneIdx), newWeight);
                    break;
                case absolute:
                    newWeight = MathUtils.clamp(weightValue, 0.0f, 1.0f);
                    break;
                case interpolate:
                    float clampedTarget = MathUtils.clamp(weightValue, 0.0f, 1.0f);
                    float initialWeight = startWeights.get(startOffset + boneIdx);
                    newWeight = initialWeight + (clampedTarget - initialWeight) * alpha;
                    newWeight = clampedTarget > initialWeight ? Math.max(vertexWeights.get(boneIdx), newWeight) : Math.min(vertexWeights.get(boneIdx), newWeight);
            }
            vertexWeights.set(boneIdx, newWeight);
            remainingWeight -= newWeight;
        }
        for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
            BoneModel otherBone = this.bones.get(boneIdx);
            if (targetBones.contains(otherBone, true)) continue;
            float scaledWeight = remainingWeight * (startWeights.get(startOffset + boneIdx) / otherWeightsSum);
            vertexWeights.set(boneIdx, MathUtils.clamp(scaledWeight, 0.0f, 1.0f));
        }
    }

    public float[] exportVertices() {
        FloatArray output = new FloatArray();
        if (this.vertexAttachmentModel.weighted) {
            int vertexCount = this.weights.size;
            for (int j = 0; j < vertexCount; ++j) {
                WeightedVertexData vertexData = this.weights.get(j);
                FloatArray boneWeights = vertexData.floatItems;
                FloatArray boneLocalPositions = vertexData.boneLocalPositions;
                int nonZeroCount = 0;
                int boneCount = this.bones.size;
                for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                    if (boneWeights.get(boneIdx) == 0.0f) continue;
                    ++nonZeroCount;
                }
                output.add(nonZeroCount);
                int coordIdx = 0;
                for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                    float weight = boneWeights.get(boneIdx);
                    if (weight != 0.0f) {
                        output.add(this.bones.get(boneIdx).index);
                        output.add(EditorGlobals.roundDecimals(boneLocalPositions.get(coordIdx), 2));
                        output.add(EditorGlobals.roundDecimals(boneLocalPositions.get(coordIdx + 1), 2));
                        output.add(EditorGlobals.roundDecimals(weight, 5));
                    }
                    coordIdx += 2;
                }
            }
        } else {
            if (this.bones.size != 1) {
                throw new IllegalStateException();
            }
            int unweightedCount = this.weights.size;
            for (int j = 0; j < unweightedCount; ++j) {
                WeightedVertexData unweightedVertex = this.weights.get(j);
                output.add(EditorGlobals.roundDecimals(unweightedVertex.boneLocalPositions.get(0), 2));
                output.add(EditorGlobals.roundDecimals(unweightedVertex.boneLocalPositions.get(1), 2));
            }
        }
        return output.toArray();
    }

    public FloatArray exportDeformVertices(SparseFloatArray deformOffsets) {
        FloatArray output = new FloatArray();
        int vertexCount = this.weights.size;
        for (int j = 0; j < vertexCount; ++j) {
            WeightedVertexData boneWeights = this.weights.get(j);
            FloatArray floatItems = boneWeights.floatItems;
            int nonZeroCount = 0;
            int boneCount = this.bones.size;
            for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                if (floatItems.get(boneIdx) == 0.0f) continue;
                ++nonZeroCount;
            }
            if (nonZeroCount == 0) continue;
            int offsetIdx = (j << 1) * boneCount;
            for (int boneIdx = 0; boneIdx < boneCount; ++boneIdx) {
                float weight = floatItems.get(boneIdx);
                if (weight != 0.0f) {
                    output.add(deformOffsets.get(offsetIdx));
                    output.add(deformOffsets.get(offsetIdx + 1));
                }
                offsetIdx += 2;
            }
        }
        return output;
    }

    public boolean hasBone(BoneModel bone) {
        return this.bones.contains(bone, true);
    }

    public void addDeformBone(BoneModel bone) {
        BoneModel firstBone = this.bones.first();
        int vertexStride = this.bones.size << 1;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> deformKeys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (deformKeys.isEmpty()) continue;
            for (AnimationKey deformKey : deformKeys) {
                UndoManager.record(deformKey.deformOffsets);
                for (int j = deformKey.deformOffsets.size - vertexStride; j >= 0; j -= vertexStride) {
                    Vector2 convertedDelta = firstBone.localToBoneLocal(bone, scratchPoint.set(deformKey.deformOffsets.get(j), deformKey.deformOffsets.get(j + 1)));
                    deformKey.deformOffsets.insert(j + vertexStride, convertedDelta.y);
                    deformKey.deformOffsets.insert(j + vertexStride, convertedDelta.x);
                }
            }
            animation.rebuildAnimation();
        }
        UndoManager.record(this.floatItems);
        for (int j = this.floatItems.size - vertexStride; j >= 0; j -= vertexStride) {
            Vector2 setupDelta = firstBone.localToBoneLocal(bone, scratchPoint.set(this.floatItems.get(j), this.floatItems.get(j + 1)));
            this.floatItems.insert(j + vertexStride, setupDelta.y);
            this.floatItems.insert(j + vertexStride, setupDelta.x);
        }
    }

    public void removeDeformBone(BoneModel bone, ObjectSet<AnimationModel> modifiedAnimations) {
        int boneOffset = this.bones.indexOf(bone, true) << 1;
        if (boneOffset < 0) {
            throw new RuntimeException("boneIndex cannot be <= 0: " + boneOffset);
        }
        int vertexStride = this.bones.size << 1;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> deformKeys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (deformKeys.isEmpty()) continue;
            for (AnimationKey deformKey : deformKeys) {
                UndoManager.record(deformKey.deformOffsets);
                for (int j = deformKey.deformOffsets.size - vertexStride; j >= 0; j -= vertexStride) {
                    deformKey.deformOffsets.removeIndex(j + boneOffset);
                    deformKey.deformOffsets.removeIndex(j + boneOffset);
                }
            }
            modifiedAnimations.add(animation);
        }
        UndoManager.record(this.floatItems);
        for (int j = this.floatItems.size - vertexStride; j >= 0; j -= vertexStride) {
            this.floatItems.removeIndex(j + boneOffset);
            this.floatItems.removeIndex(j + boneOffset);
        }
    }

    public void convertDeformBone(BoneModel oldBone, BoneModel newBone) {
        if (this.bones.size != 1) {
            throw new RuntimeException();
        }
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> deformKeys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (deformKeys.isEmpty()) continue;
            for (AnimationKey animationKey : deformKeys) {
                UndoManager.record(animationKey.deformOffsets);
                int coordCount = animationKey.deformOffsets.size;
                for (int coordIdx = 0; coordIdx < coordCount; coordIdx += 2) {
                    Vector2 convertedDelta = oldBone.localToBoneLocal(newBone, scratchPoint.set(animationKey.deformOffsets.get(coordIdx), animationKey.deformOffsets.get(coordIdx + 1)));
                    animationKey.deformOffsets.set(coordIdx, convertedDelta.x);
                    animationKey.deformOffsets.set(coordIdx + 1, convertedDelta.y);
                }
            }
        }
        UndoManager.record(this.floatItems);
        int setupCoordCount = this.floatItems.size;
        for (int j = 0; j < setupCoordCount; j += 2) {
            Vector2 localPos = oldBone.localToBoneLocal(newBone, scratchPoint.set(this.floatItems.get(j), this.floatItems.get(j + 1)));
            this.floatItems.set(j, localPos.x);
            this.floatItems.set(j + 1, localPos.y);
        }
    }

    public void reorderDeformBone(int fromIndex, int toIndex) {
        int fromOffset = fromIndex << 1;
        int toOffset = toIndex << 1;
        int vertexStride = this.bones.size << 1;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> deformKeys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (deformKeys.isEmpty()) continue;
            for (AnimationKey animationKey : deformKeys) {
                UndoManager.record(animationKey.deformOffsets);
                for (int j = animationKey.deformOffsets.size - vertexStride; j >= 0; j -= vertexStride) {
                    float movedX = animationKey.deformOffsets.removeIndex(j + fromOffset);
                    float movedY = animationKey.deformOffsets.removeIndex(j + fromOffset);
                    animationKey.deformOffsets.insert(j + toOffset, movedY);
                    animationKey.deformOffsets.insert(j + toOffset, movedX);
                }
            }
        }
        UndoManager.record(this.floatItems);
        for (int j = this.floatItems.size - vertexStride; j >= 0; j -= vertexStride) {
            float setupMovedX = this.floatItems.removeIndex(j + fromOffset);
            float setupMovedY = this.floatItems.removeIndex(j + fromOffset);
            this.floatItems.insert(j + toOffset, setupMovedY);
            this.floatItems.insert(j + toOffset, setupMovedX);
        }
    }

    public void translateKeyVertex(AnimationKey key, int vertexCoordIndex, float deltaX, float deltaY, BoneModel sourceBone) {
        SparseFloatArray deformData = key.deformOffsets;
        UndoManager.record(deformData);
        int boneCount = this.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            int offsetIdx = vertexCoordIndex * boneCount + (j << 1);
            Vector2 localDelta = sourceBone.localToBoneLocal(this.bones.get(j), scratchPoint.set(deltaX, deltaY));
            deformData.incr(offsetIdx, localDelta.x);
            deformData.incr(offsetIdx + 1, localDelta.y);
        }
    }

    public void insertDeformVertex(int vertexCoordIndex) {
        int boneCount = this.bones.size;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> deformKeys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (deformKeys.isEmpty()) continue;
            for (AnimationKey deformKey : deformKeys) {
                UndoManager.record(deformKey.deformOffsets);
                for (int j = 0; j < boneCount; ++j) {
                    deformKey.deformOffsets.insert(vertexCoordIndex * boneCount, 0.0f);
                    deformKey.deformOffsets.insert(vertexCoordIndex * boneCount, 0.0f);
                }
            }
            animation.rebuildAnimation();
        }
        UndoManager.record(this.floatItems);
        for (int j = 0; j < boneCount; ++j) {
            this.floatItems.insert(vertexCoordIndex * boneCount, 0.0f);
            this.floatItems.insert(vertexCoordIndex * boneCount, 0.0f);
        }
    }

    public void removeDeformVertex(int vertexCoordIndex) {
        int boneCount = this.bones.size;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> deformKeys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (deformKeys.isEmpty()) continue;
            for (AnimationKey deformKey : deformKeys) {
                UndoManager.record(deformKey.deformOffsets);
                for (int j = (boneCount << 1) - 2; j >= 0; j -= 2) {
                    deformKey.deformOffsets.removeIndex(vertexCoordIndex * boneCount + j + 1);
                    deformKey.deformOffsets.removeIndex(vertexCoordIndex * boneCount + j);
                }
            }
            animation.rebuildAnimation();
        }
        UndoManager.record(this.floatItems);
        for (int j = (boneCount << 1) - 2; j >= 0; j -= 2) {
            this.floatItems.removeIndex(vertexCoordIndex * boneCount + j + 1);
            this.floatItems.removeIndex(vertexCoordIndex * boneCount + j);
        }
    }

    public void removeVertexWeight(int vertexCoordIndex) {
        this.weights.removeIndex(vertexCoordIndex >> 1);
    }

    public void moveVertexWeight(int fromCoordIndex, int toCoordIndex) {
        this.copyVertexWeight(fromCoordIndex, toCoordIndex);
        if (toCoordIndex < fromCoordIndex) {
            fromCoordIndex += 2;
        }
        this.removeVertexWeight(fromCoordIndex);
    }

    public void copyVertexWeight(int fromCoordIndex, int toCoordIndex) {
        this.weights.insert(toCoordIndex >> 1, this.weights.get(fromCoordIndex >> 1));
    }

    public boolean isVertexDeformed(int vertexCoordIndex) {
        int offset = this.vertexAttachmentModel.weights.bones.size * vertexCoordIndex;
        return this.floatItems.get(offset) != 0.0f || this.floatItems.get(offset + 1) != 0.0f;
    }

    public void resetDeformVertex(int vertexCoordIndex) {
        UndoManager.record(this.floatItems);
        int boneCount = this.bones.size;
        for (int j = (boneCount << 1) - 2; j >= 0; j -= 2) {
            this.floatItems.items[vertexCoordIndex * boneCount + j] = 0.0f;
            this.floatItems.items[vertexCoordIndex * boneCount + j + 1] = 0.0f;
        }
    }
}

