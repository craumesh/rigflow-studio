package org.rigflow.editor.mesh;

import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.MeshWeights;
import org.rigflow.editor.model.RegionAttachmentModel;

/** Turns a flat rectangle of art into an evenly divided mesh that a warp deformer can bend. */
public final class GridMeshConverter {
    private static final int MIN_CELLS = 6;
    private static final int MAX_CELLS = 24;

    private GridMeshConverter() {
    }

    /**
     * A new mesh for the slot with the same picture in the same place, or null when the attachment needs no
     * conversion or cannot be converted: meshes with more than four vertices, with weights, linked meshes, and
     * meshes with deform keys. The bone's world transform must be up to date.
     *
     * @param cellSize wanted cell size in world units
     */
    public static MeshAttachmentModel toGrid(AttachmentModel source, float cellSize) {
        MeshAttachmentModel mesh;
        if (source instanceof RegionAttachmentModel region) {
            region.updateAttachment();
            mesh = new MeshAttachmentModel(region);
        } else if (source instanceof MeshAttachmentModel old && old.vertices.size == 8 && !old.weighted
                && !old.isLinkedMesh() && old.linkedMeshes.isEmpty() && !old.isKeyedInAnimations()) {
            mesh = new MeshAttachmentModel(old, old.slot.skeleton);
        } else {
            return null;
        }
        return divide(mesh, cellSize) ? mesh : null;
    }

    private static boolean divide(MeshAttachmentModel mesh, float cellSize) {
        // Corners by texture coordinate: the picture stays put whatever order the vertices came in.
        float[] corners = new float[8];
        int found = 0;
        for (int i = 0; i < 8; i += 2) {
            float u = mesh.regionUvs.get(i);
            float v = mesh.regionUvs.get(i + 1);
            if (u != 0.0f && u != 1.0f || v != 0.0f && v != 1.0f) return false;
            int corner = (v == 0.0f ? 0 : 2) + (u == 0.0f ? 0 : 1);
            corners[corner * 2] = mesh.vertices.get(i);
            corners[corner * 2 + 1] = mesh.vertices.get(i + 1);
            found |= 1 << corner;
        }
        if (found != 15) return false;

        int cols = cells((float) Math.hypot(corners[2] - corners[0], corners[3] - corners[1]), cellSize);
        int rows = cells((float) Math.hypot(corners[4] - corners[0], corners[5] - corners[1]), cellSize);
        int[][] index = new int[rows + 1][cols + 1];
        mesh.vertices.clear();
        mesh.regionUvs.clear();
        mesh.edges.clear();
        mesh.triangles.clear();
        // The editor wants the outline first, in order, and the inner vertices after it. The outline starts at the
        // bottom right and runs the same way as in MeshAttachmentModel(RegionAttachmentModel).
        for (int c = cols; c > 0; c--) index[rows][c] = add(mesh, corners, c, rows, cols, rows);
        for (int r = rows; r > 0; r--) index[r][0] = add(mesh, corners, 0, r, cols, rows);
        for (int c = 0; c < cols; c++) index[0][c] = add(mesh, corners, c, 0, cols, rows);
        for (int r = 0; r < rows; r++) index[r][cols] = add(mesh, corners, cols, r, cols, rows);
        int outline = mesh.vertices.size;
        mesh.hullLength = outline;
        for (int i = 0; i + 2 < outline; i += 2) mesh.edges.addAll(i, i + 2);
        mesh.edges.addAll(0, outline - 2);
        for (int r = 1; r < rows; r++) {
            for (int c = 1; c < cols; c++) index[r][c] = add(mesh, corners, c, r, cols, rows);
        }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                short a = (short) index[r][c];
                short b = (short) index[r][c + 1];
                short d = (short) index[r + 1][c];
                short e = (short) index[r + 1][c + 1];
                mesh.triangles.addAll(a, b, d);
                mesh.triangles.addAll(b, e, d);
            }
        }
        mesh.meshWeights = new MeshWeights(mesh);
        mesh.weights = mesh.meshWeights;
        mesh.weights.addBone(mesh.slot.bone, 1.0f, false);
        mesh.updateTriangleOrder();
        mesh.updateAttachment();
        return true;
    }

    private static int cells(float length, float cellSize) {
        return Math.max(MIN_CELLS, Math.min(MAX_CELLS, Math.round(length / cellSize)));
    }

    /** Adds the grid point; row 0 is the top of the picture. */
    private static int add(MeshAttachmentModel mesh, float[] corners, int c, int r, int cols, int rows) {
        float u = (float) c / cols;
        float v = (float) r / rows;
        for (int axis = 0; axis < 2; axis++) {
            float top = corners[axis] + (corners[2 + axis] - corners[axis]) * u;
            float bottom = corners[4 + axis] + (corners[6 + axis] - corners[4 + axis]) * u;
            mesh.vertices.add(top + (bottom - top) * v);
        }
        mesh.regionUvs.add(u, v);
        return mesh.vertices.size / 2 - 1;
    }
}
