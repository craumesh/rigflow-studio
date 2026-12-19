package com.ownProject.rigflow.editor.runtime.attachment;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.RigMath;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Slot;

public abstract class VertexAttachment extends Attachment {
    private static int nextId;
    public final int id = (VertexAttachment.generateId() & 0xFFFF) << 11;
    public int[] bones;
    public float[] vertices;
    public int worldVerticesLength;
    public VertexAttachment deformAttachment = this;

    public VertexAttachment(String name) {
        super(name);
    }

    public void computeWorldVertices(Slot slot, int start, int count, float[] worldVertices, int offset, int stride) {
        count = offset + (count >> 1) * stride;
        Skeleton skeleton = slot.bone.skeleton;
        FloatArray deformArray = slot.deform;
        float[] verticesArray = this.vertices;
        int[] bonesArray = this.bones;
        if (this.bones == null) {
            if (deformArray.size > 0) {
                verticesArray = deformArray.items;
            }
            Bone bone = slot.bone;
            float boneX = bone.worldX;
            float boneY = bone.worldY;
            float matA = bone.a;
            float matB = bone.b;
            float matC = bone.c;
            float matD = bone.d;
            while (offset < count) {
                float vx = verticesArray[start];
                float vy = verticesArray[start + 1];
                worldVertices[offset] = vx * matA + vy * matB + boneX;
                worldVertices[offset + 1] = vx * matC + vy * matD + boneY;
                start += 2;
                offset += stride;
            }
            return;
        }
        int boneOffset = 0;
        int skipCount = 0;
        int vertexIndex;
        for (int j = 0; j < start; j += 2) {
            vertexIndex = bonesArray[boneOffset];
            boneOffset += vertexIndex + 1;
            skipCount += vertexIndex;
        }
        Object[] skeletonBones = skeleton.bones.items;
        if (deformArray.size == 0) {
            int weightIndex = skipCount * 3;
            for (vertexIndex = offset; vertexIndex < count; vertexIndex += stride) {
                float wx = 0.0f;
                float wy = 0.0f;
                start = bonesArray[boneOffset++];
                start += boneOffset;
                while (boneOffset < start) {
                    Bone bone = (Bone)skeletonBones[bonesArray[boneOffset]];
                    float weightX = verticesArray[weightIndex];
                    float weightY = verticesArray[weightIndex + 1];
                    float weight = verticesArray[weightIndex + 2];
                    wx += (weightX * bone.a + weightY * bone.b + bone.worldX) * weight;
                    wy += (weightX * bone.c + weightY * bone.d + bone.worldY) * weight;
                    ++boneOffset;
                    weightIndex += 3;
                }
                worldVertices[vertexIndex] = wx;
                worldVertices[vertexIndex + 1] = wy;
            }
        } else {
            float[] deform = deformArray.items;
            int deformWeightIndex = skipCount * 3;
            int deformIndex = skipCount << 1;
            for (int j = offset; j < count; j += stride) {
                float deformedX = 0.0f;
                float deformedY = 0.0f;
                int boneEnd = bonesArray[boneOffset++];
                boneEnd += boneOffset;
                while (boneOffset < boneEnd) {
                    Bone deformBone = (Bone)skeletonBones[bonesArray[boneOffset]];
                    float deformVx = verticesArray[deformWeightIndex] + deform[deformIndex];
                    float deformVy = verticesArray[deformWeightIndex + 1] + deform[deformIndex + 1];
                    float deformWeight = verticesArray[deformWeightIndex + 2];
                    deformedX += (deformVx * deformBone.a + deformVy * deformBone.b + deformBone.worldX) * deformWeight;
                    deformedY += (deformVx * deformBone.c + deformVy * deformBone.d + deformBone.worldY) * deformWeight;
                    ++boneOffset;
                    deformWeightIndex += 3;
                    deformIndex += 2;
                }
                worldVertices[j] = deformedX;
                worldVertices[j + 1] = deformedY;
            }
        }
    }

    final void copyTo(VertexAttachment attachment) {
        if (this.bones != null) {
            attachment.bones = new int[this.bones.length];
            RigMath.copyArray(this.bones, 0, attachment.bones, 0, this.bones.length);
        } else {
            attachment.bones = null;
        }
        if (this.vertices != null) {
            attachment.vertices = new float[this.vertices.length];
            RigMath.copyArray(this.vertices, 0, attachment.vertices, 0, this.vertices.length);
        } else {
            attachment.vertices = null;
        }
        attachment.worldVerticesLength = this.worldVerticesLength;
        attachment.deformAttachment = this.deformAttachment;
    }

    private static synchronized int generateId() {
        return nextId++;
    }
}

