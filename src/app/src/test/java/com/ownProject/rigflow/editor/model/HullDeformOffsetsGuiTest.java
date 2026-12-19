package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that editing the hull of a mesh that is weighted to two or more bones mixes up the deform
 * offsets. Moving an inner vertex into the hull copies the vertex's offset block with a loop that inserts at the target (before the source
 * block) and then goes on reading the source at its old place, which the first insert has moved: the later bones get the values of the
 * vertex in front. Taking a vertex out of the hull moves its block to the end with a loop that appends the bones from the last to the first, so the
 * bones of the block come in reverse order.
 * <p>
 * The mesh "m" (imported through Import Data) has 6 vertices, the hull 0 to 3 and the inner vertices 4 and 5, each weighted to the three bones
 * root, b1 and b2. Its animation "anim" has two deform keys. The test puts a recognizable value in every place: vertex * 100 + bone * 10 + 0 (x)
 * or 1 (y), plus 1000 for the second key and 2000 for the setup offsets (floatItems), so each block says where it came from.
 * <ul>
 * <li>(a) MeshAttachmentModel.insertIntoHull moves the inner vertex 4 into the hull before hull vertex 2 (so the vertices read 0, 1, 4, 2, 3, 5): the
 * new hull vertex has the block of the old vertex 4 with its bones in the same order and the other blocks are the old ones;</li>
 * <li>(b) MeshAttachmentModel.removeFromHull takes hull vertex 1 out of the hull (the vertices read 0, 2, 3, 4, 5, 1): the block is at the end,
 * the bones in the same order, the other blocks are the old ones.</li>
 * </ul>
 */
public class HullDeformOffsetsGuiTest {
    private static final int BONES = 3;

    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"hull_deform\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"b1\", \"parent\": \"root\" }, { \"name\": \"b2\", \"parent\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\", \"attachment\": \"m\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": { \"s\": { \"m\": { \"type\": \"mesh\",\n"
            + "  \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1, 0.35, 0.5, 0.65, 0.5 ],\n"
            + "  \"triangles\": [ 0, 1, 4, 1, 5, 4, 1, 2, 5, 2, 3, 5, 3, 4, 5, 3, 0, 4 ],\n"
            + "  \"vertices\": [\n"
            + vertex(-10, -10) + ",\n" + vertex(10, -10) + ",\n" + vertex(10, 10) + ",\n" + vertex(-10, 10) + ",\n" + vertex(-3, 0) + ",\n" + vertex(3, 0) + " ],\n"
            + "  \"hull\": 4, \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 20, \"height\": 20 } } } } ],\n"
            + "\"animations\": { \"anim\": { \"deform\": { \"default\": { \"s\": { \"m\": [ { \"time\": 0 }, { \"time\": 1 } ] } } } } }\n"
            + "}\n";

    /** One vertex weighted to the three bones (all at the origin, so the local position is the world position). */
    private static String vertex(float x, float y) {
        return "    3, 0, " + x + ", " + y + ", 0.5, 1, " + x + ", " + y + ", 0.3, 2, " + x + ", " + y + ", 0.2";
    }

    /** The offsets of the vertices in this order, each as its block (bone 0 x, y, bone 1 x, y, bone 2 x, y), every value saying where it came from. */
    private static float[] blocks(int[] vertexOrder, float add) {
        float[] values = new float[vertexOrder.length * BONES * 2];
        int index = 0;
        for (int vertex : vertexOrder) {
            for (int bone = 0; bone < BONES; bone++) {
                values[index++] = vertex * 100 + bone * 10 + add;
                values[index++] = vertex * 100 + bone * 10 + 1 + add;
            }
        }
        return values;
    }

    private SkeletonModel skeleton;
    private MeshAttachmentModel mesh;
    private Array<AnimationKey> keys;

    private void build() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        skeleton = GuiJsonImport.intoNewProject(JSON, "hull_deform");
        mesh = GuiApp.ui(() -> {
            for (AttachmentModel a : skeleton.attachments) if (a instanceof MeshAttachmentModel) return (MeshAttachmentModel)a;
            return null;
        });
        assertNotNull("the mesh m", mesh);
        keys = GuiApp.ui(() -> {
            Array<AnimationKey> found = new Array<>();
            for (AnimationModel animation : skeleton.animations) found.addAll(animation.collectDeformKeys(mesh));
            return found;
        });
        assertEquals("the deform keys of the mesh", 2L, (long)keys.size);
        assertEquals("the mesh's bones", (long)BONES, (long)(int)GuiApp.ui(() -> mesh.meshWeights.bones.size));
        assertEquals("the mesh's vertices", 6L, (long)(int)GuiApp.ui(() -> mesh.meshWeights.weights.size));
        assertEquals("the hull", 8L, (long)(int)GuiApp.ui(() -> mesh.hullLength));
        assertEquals("the size of a deform key's offsets", 36L, (long)(int)GuiApp.ui(() -> keys.get(0).deformOffsets.size));
        // The marked values, in vertex order 0..5.
        int[] setupOrder = {0, 1, 2, 3, 4, 5};
        GuiApp.ui(() -> {
            UndoManager.clearHistory();
            keys.get(0).deformOffsets.setValues(new FloatArray(blocks(setupOrder, 0)));
            keys.get(1).deformOffsets.setValues(new FloatArray(blocks(setupOrder, 1000)));
            mesh.meshWeights.floatItems.clear();
            mesh.meshWeights.floatItems.addAll(blocks(setupOrder, 2000));
            return null;
        });
    }

    private void assertOffsets(String when, int[] vertexOrder) {
        assertEquals(when + ": the deform key 0", describe(blocks(vertexOrder, 0)), describe(GuiApp.ui(() -> keys.get(0).deformOffsets.toFloatArray().toArray())));
        assertEquals(when + ": the deform key 1", describe(blocks(vertexOrder, 1000)), describe(GuiApp.ui(() -> keys.get(1).deformOffsets.toFloatArray().toArray())));
        assertEquals(when + ": the setup offsets", describe(blocks(vertexOrder, 2000)), describe(GuiApp.ui(() -> mesh.meshWeights.floatItems.toArray())));
    }

    /** Six values to a line, one line to a vertex block, so a failure shows which block is wrong. */
    private static String describe(float[] values) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i % (BONES * 2) == 0) text.append("\n  [");
            text.append(Math.round(values[i] * 10) / 10f);
            text.append(i % (BONES * 2) == BONES * 2 - 1 ? "]" : " ");
        }
        return text.toString();
    }

    /** The inner vertex 4 goes into the hull before hull vertex 2: the order of the blocks is 0, 1, 4, 2, 3, 5. */
    @Test(timeout = 300000)
    public void movingAnInnerVertexIntoTheHullKeepsItsOffsetBlock() throws Exception {
        build();
        GuiApp.ui(() -> {
            UndoManager.beginGroup();
            IntArray vertices = new IntArray();
            vertices.add(8); // vertex 4
            mesh.insertIntoHull(vertices, 4);
            return null;
        });
        GuiApp.settle();
        GuiApp.checkErrors();
        assertEquals("the number of vertices", 6L, (long)(int)GuiApp.ui(() -> mesh.vertices.size / 2));
        assertEquals("the hull", 10L, (long)(int)GuiApp.ui(() -> mesh.hullLength));
        assertOffsets("after moving vertex 4 into the hull", new int[]{0, 1, 4, 2, 3, 5});
    }

    /** Hull vertex 1 comes out of the hull: its block goes to the end, bones in the same order. */
    @Test(timeout = 300000)
    public void takingAVertexOutOfTheHullKeepsItsOffsetBlock() throws Exception {
        build();
        GuiApp.ui(() -> {
            UndoManager.beginGroup();
            mesh.removeFromHull(2);
            return null;
        });
        GuiApp.settle();
        GuiApp.checkErrors();
        assertEquals("the number of vertices", 6L, (long)(int)GuiApp.ui(() -> mesh.vertices.size / 2));
        assertEquals("the hull", 6L, (long)(int)GuiApp.ui(() -> mesh.hullLength));
        assertOffsets("after taking vertex 1 out of the hull", new int[]{0, 2, 3, 4, 5, 1});
    }
}
