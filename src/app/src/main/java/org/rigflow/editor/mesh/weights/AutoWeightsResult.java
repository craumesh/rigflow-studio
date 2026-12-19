package org.rigflow.editor.mesh.weights;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.model.BoneModel;

public final class AutoWeightsResult {
    public float[] bonePoints;
    public Array<BoneModel> bones;
    public int[] boneSegments;
    public int[] bonePointIndices;
    public float[] vertices;
    public int fixedLength;
    public int hullLength;
    public short[] triangles;
    public int[] edges;
    public float[] meshUvs;
    public float[] meshVertices;
    public short[] meshTriangles;
    public int[] meshEdges;
}

