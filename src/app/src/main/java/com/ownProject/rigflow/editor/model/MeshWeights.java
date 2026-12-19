package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;

public class MeshWeights extends WeightVertex {
    final ShortArray shortItems = new ShortArray(32);
    final IntArray intItems = new IntArray();

    public MeshWeights() {
    }

    public MeshWeights(MeshAttachmentModel mesh) {
        super(mesh);
    }

    public MeshWeights(WeightVertex weightVertex, MeshAttachmentModel mesh) {
        super(weightVertex, mesh);
    }

    public MeshWeights(MeshWeights source, MeshAttachmentModel mesh, SkeletonModel skeletonModel) {
        super(source, mesh, skeletonModel);
    }

    private void checkNotLinked() {
        if (this.getMesh().isLinkedMesh()) {
            throw new UnsupportedOperationException();
        }
    }

    private MeshAttachmentModel getMesh() {
        return (MeshAttachmentModel)this.vertexAttachmentModel;
    }

    public void shareWeightsWith(MeshWeights parentWeights) {
        this.bones = parentWeights.bones;
        this.weights = parentWeights.weights;
        this.floatItems = this.getMesh().inheritDeform ? parentWeights.floatItems : new FloatArray(parentWeights.floatItems);
    }

    @Override
    public void addBone(BoneModel bone, float initialWeight, boolean recordUndo) {
        this.checkNotLinked();
        super.addBone(bone, initialWeight, recordUndo);
    }

    @Override
    public void removeBone(BoneModel bone) {
        this.checkNotLinked();
        super.removeBone(bone);
    }

    @Override
    public WeightedVertexData insertVertex(int vertexCoordIndex, float x, float y) {
        this.checkNotLinked();
        return super.insertVertex(vertexCoordIndex, x, y);
    }

    @Override
    public void addDeformBone(BoneModel bone) {
        this.checkNotLinked();
        this.addDeformBoneLocal(bone);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.addDeformBoneLocal(bone);
        }
    }

    private void addDeformBoneLocal(BoneModel bone) {
        super.addDeformBone(bone);
    }

    @Override
    public void removeDeformBone(BoneModel bone, ObjectSet<AnimationModel> modifiedAnimations) {
        this.checkNotLinked();
        this.removeBoneOffsetsLocal(bone, modifiedAnimations);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.removeBoneOffsetsLocal(bone, modifiedAnimations);
        }
    }

    private void removeBoneOffsetsLocal(BoneModel bone, ObjectSet<AnimationModel> modifiedAnimations) {
        super.removeDeformBone(bone, modifiedAnimations);
    }

    @Override
    public void convertDeformBone(BoneModel oldBone, BoneModel newBone) {
        this.checkNotLinked();
        this.convertBoneOffsetsLocal(oldBone, newBone);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.convertBoneOffsetsLocal(oldBone, newBone);
        }
    }

    private void convertBoneOffsetsLocal(BoneModel oldBone, BoneModel newBone) {
        super.convertDeformBone(oldBone, newBone);
    }

    @Override
    public void reorderDeformBone(int from, int to) {
        this.checkNotLinked();
        this.reorderDeformBoneLocal(from, to);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.reorderDeformBoneLocal(from, to);
        }
    }

    private void reorderDeformBoneLocal(int from, int to) {
        super.reorderDeformBone(from, to);
    }

    @Override
    public void translateKeyVertex(AnimationKey key, int vertexCoordIndex, float deltaX, float deltaY, BoneModel sourceBone) {
        this.checkNotLinked();
        super.translateKeyVertex(key, vertexCoordIndex, deltaX, deltaY, sourceBone);
    }

    @Override
    public void insertDeformVertex(int vertex) {
        this.checkNotLinked();
        this.insertVertexOffsetsLocal(vertex);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.insertVertexOffsetsLocal(vertex);
        }
    }

    private void insertVertexOffsetsLocal(int vertex) {
        super.insertDeformVertex(vertex);
    }

    @Override
    public void removeDeformVertex(int vertex) {
        this.checkNotLinked();
        this.removeVertexOffsetsLocal(vertex);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.removeVertexOffsetsLocal(vertex);
        }
    }

    private void removeVertexOffsetsLocal(int vertex) {
        super.removeDeformVertex(vertex);
    }

    public void copyVertexOffsets(int from, int to) {
        this.checkNotLinked();
        this.copyVertexOffsetsLocal(from, to);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.copyVertexOffsetsLocal(from, to);
        }
    }

    private void copyVertexOffsetsLocal(int from, int to) {
        int boneCount = this.bones.size;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> keys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (keys.isEmpty()) continue;
            for (AnimationKey key : keys) {
                UndoManager.record(key.deformOffsets);
                MeshWeights.copyBlock(key.deformOffsets, from * boneCount, to * boneCount, boneCount << 1);
            }
            animation.rebuildAnimation();
        }
        UndoManager.record(this.floatItems);
        MeshWeights.copyBlock(this.floatItems, from * boneCount, to * boneCount, boneCount << 1);
    }

    /** Inserts at {@code to} a copy of the {@code length} values at {@code from} (an index before the insert). */
    private static void copyBlock(FloatArray values, int from, int to, int length) {
        float[] block = new float[length];
        for (int i = 0; i < length; ++i) {
            block[i] = values.get(from + i);
        }
        for (int i = length - 1; i >= 0; --i) {
            values.insert(to, block[i]);
        }
    }

    /** The same as {@link #copyBlock(FloatArray, int, int, int)}, for the offsets of a deform key. */
    private static void copyBlock(SparseFloatArray values, int from, int to, int length) {
        float[] block = new float[length];
        for (int i = 0; i < length; ++i) {
            block[i] = values.get(from + i);
        }
        for (int i = length - 1; i >= 0; --i) {
            values.insert(to, block[i]);
        }
    }

    /** The same as {@link #moveBlockToEnd(FloatArray, int, int)}, for the offsets of a deform key. */
    private static void moveBlockToEnd(SparseFloatArray values, int from, int length) {
        float[] block = new float[length];
        for (int i = 0; i < length; ++i) {
            block[i] = values.removeIndex(from);
        }
        for (float value : block) {
            values.add(value);
        }
    }

    /** Moves the {@code length} values at {@code from} to the end, in the same order. */
    private static void moveBlockToEnd(FloatArray values, int from, int length) {
        float[] block = new float[length];
        for (int i = 0; i < length; ++i) {
            block[i] = values.removeIndex(from);
        }
        values.addAll(block);
    }

    public void moveVertexOffsetsToEnd(int vertex) {
        this.checkNotLinked();
        this.moveVertexOffsetsToEndLocal(vertex);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.moveVertexOffsetsToEndLocal(vertex);
        }
    }

    private void moveVertexOffsetsToEndLocal(int vertex) {
        int boneCount = this.bones.size;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> keys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (keys.isEmpty()) continue;
            for (AnimationKey key : keys) {
                UndoManager.record(key.deformOffsets);
                MeshWeights.moveBlockToEnd(key.deformOffsets, vertex * boneCount, boneCount << 1);
            }
            animation.rebuildAnimation();
        }
        UndoManager.record(this.floatItems);
        MeshWeights.moveBlockToEnd(this.floatItems, vertex * boneCount, boneCount << 1);
    }

    public void removeVerticesOffsets(IntArray vertices, int offset) {
        this.checkNotLinked();
        this.removeVerticesOffsetsLocal(vertices, offset);
        for (MeshAttachmentModel mesh : this.getMesh().linkedMeshes) {
            if (!mesh.hasOwnDeform()) continue;
            mesh.meshWeights.removeVerticesOffsetsLocal(vertices, offset);
        }
    }

    private void removeVerticesOffsetsLocal(IntArray vertices, int offset) {
        int boneCount = this.bones.size;
        for (AnimationModel animation : this.vertexAttachmentModel.getActiveSkeleton().animations) {
            Array<AnimationKey> keys = animation.collectDeformKeys(this.vertexAttachmentModel);
            if (keys.isEmpty()) continue;
            for (AnimationKey key : keys) {
                UndoManager.record(key.deformOffsets);
                for (int j = vertices.size - 1; j >= 0; --j) {
                    int vertex = vertices.get(j) + offset;
                    for (int k = (boneCount << 1) - 2; k >= 0; k -= 2) {
                        key.deformOffsets.removeIndex(vertex * boneCount + k + 1);
                        key.deformOffsets.removeIndex(vertex * boneCount + k);
                    }
                }
            }
            animation.rebuildAnimation();
        }
        UndoManager.record(this.floatItems);
        for (int j = vertices.size - 1; j >= 0; --j) {
            int vertex = vertices.get(j) + offset;
            for (int k = (boneCount << 1) - 2; k >= 0; k -= 2) {
                this.floatItems.removeIndex(vertex * boneCount + k + 1);
                this.floatItems.removeIndex(vertex * boneCount + k);
            }
        }
    }

    public void sortTrianglesByBone(ShortArray triangles) {
        if (this.bones.size == 1) {
            return;
        }
        if (this.bones.isEmpty()) {
            throw new RuntimeException("Mesh should not have zero weighted bones.");
        }
        this.intItems.size = 0;
        int indexCount = triangles.size;
        for (int j = 0; j < indexCount; j += 3) {
            float maxWeight = 0.0f;
            int bestBone = 0;
            int boneCount = this.bones.size;
            for (int k = 0; k < boneCount; ++k) {
                float weightSum = 0.0f;
                for (int corner = 0; corner < 3; ++corner) {
                    WeightedVertexData vertexWeights = this.weights.get(triangles.get(j + corner));
                    weightSum += vertexWeights.floatItems.get(k);
                }
                if (!(weightSum > maxWeight)) continue;
                maxWeight = weightSum;
                bestBone = k;
                if (weightSum > 1.5f) break;
            }
            this.intItems.add(bestBone);
        }
        this.shortItems.size = 0;
        this.shortItems.addAll(triangles);
        triangles.size = 0;
        for (int j = this.bones.size - 1; j >= 0; --j) {
            for (indexCount = this.intItems.size - 1; indexCount >= 0; --indexCount) {
                if (this.intItems.get(indexCount) != j) continue;
                triangles.add(this.shortItems.get(indexCount * 3));
                triangles.add(this.shortItems.get(indexCount * 3 + 1));
                triangles.add(this.shortItems.get(indexCount * 3 + 2));
            }
        }
    }
}

