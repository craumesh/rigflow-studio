package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that pasting copied vertex positions moves a vertex by (X difference, target Y) instead of
 * (X difference, Y difference) whenever the X position differs: the condition {@code !isEqual(dx, 0) || !isEqual(targetY -= v.y, 0)} stops
 * at the first part, so the subtraction on the Y value is not done, and moveVertex gets the absolute Y as the Y delta. It is in two places in
 * CopiedVertexPositions.pasteTo: pasting onto another attachment (the selected vertices of the target or the same indices) and pasting onto the same
 * attachment when the count of selected vertices differs (the copied indices are used).
 * <p>
 * The skeleton (imported through Import Data) has the meshes "m1" (slot s1 on the root bone) and "m2" (slot s2 on the bone "r", turned 30 degrees and
 * moved to (20, 5), so local and world positions differ). Vertices 0 and 2 of a mesh are copied; the target has other positions, X and Y both
 * different. Expected after the paste: with the axis type local the vertices have the copied local coordinates, with world the copied world position
 * (tolerance 1e-4 local, 1e-3 world: the world case goes through the bone's transform and back in float).
 */
public class PasteVertexPositionsGuiTest {
    private static final String MESH_TAIL = "\"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ], \"triangles\": [ 0, 1, 2, 0, 2, 3 ], \"hull\": 4,\n"
            + "  \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 16, \"height\": 16 }";
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"paste_vertices\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"r\", \"parent\": \"root\", \"x\": 20, \"y\": 5, \"rotation\": 30 } ],\n"
            + "\"slots\": [ { \"name\": \"s1\", \"bone\": \"root\", \"attachment\": \"m1\" }, { \"name\": \"s2\", \"bone\": \"r\", \"attachment\": \"m2\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": {\n"
            + "  \"s1\": { \"m1\": { \"type\": \"mesh\", \"vertices\": [ -8, -8, 8, -8, 8, 8, -8, 8 ],\n  " + MESH_TAIL + " },\n"
            + "  \"s2\": { \"m2\": { \"type\": \"mesh\", \"vertices\": [ -5, -2, 11, -3, 12, 13, -9, 6 ],\n  " + MESH_TAIL + " }\n"
            + "} } ]\n"
            + "}\n";

    private SkeletonModel skeleton;
    private MeshAttachmentModel m1, m2;
    private AxisSpace savedAxis;

    private MeshAttachmentModel mesh(String name) {
        return GuiApp.ui(() -> {
            for (AttachmentModel a : skeleton.attachments) if (a instanceof MeshAttachmentModel && a.name.equals(name)) return (MeshAttachmentModel)a;
            return null;
        });
    }

    private void build(AxisSpace axis) throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        skeleton = GuiJsonImport.intoNewProject(JSON, "paste_vertices");
        m1 = mesh("m1");
        m2 = mesh("m2");
        assertNotNull("mesh m1", m1);
        assertNotNull("mesh m2", m2);
        assertFalse("setup mode", GuiApp.ui(() -> EditorGlobals.editor.animateMode));
        savedAxis = GuiApp.ui(() -> {
            AxisSpace previous = EditorGlobals.prefs.axisType;
            EditorGlobals.prefs.axisType = axis;
            m1.updateAttachment();
            m2.updateAttachment();
            return previous;
        });
        assertTrue("m1 is the current attachment of its slot (its vertices follow the bones)", GuiApp.ui(m1::isCurrentAttachment));
        assertTrue("m2 is the current attachment of its slot", GuiApp.ui(m2::isCurrentAttachment));
    }

    private void restore() {
        if (savedAxis != null) {
            GuiApp.ui(() -> {
                EditorGlobals.prefs.axisType = savedAxis;
                return null;
            });
            savedAxis = null;
        }
    }

    private static Array<VertexSelection> selection(MeshAttachmentModel mesh, int... coordIndices) {
        Array<VertexSelection> selected = new Array<>();
        for (int index : coordIndices) selected.add(new VertexSelection(mesh, index, -1, 1.0f));
        return selected;
    }

    private static float[] local(MeshAttachmentModel mesh, int... coordIndices) {
        return GuiApp.ui(() -> {
            float[] out = new float[coordIndices.length * 2];
            for (int i = 0; i < coordIndices.length; i++) {
                out[i * 2] = mesh.vertices.get(coordIndices[i]);
                out[i * 2 + 1] = mesh.vertices.get(coordIndices[i] + 1);
            }
            return out;
        });
    }

    private static float[] world(MeshAttachmentModel mesh, int... coordIndices) {
        return GuiApp.ui(() -> {
            float[] out = new float[coordIndices.length * 2];
            for (int i = 0; i < coordIndices.length; i++) {
                out[i * 2] = mesh.worldVertices.get(coordIndices[i]);
                out[i * 2 + 1] = mesh.worldVertices.get(coordIndices[i] + 1);
            }
            return out;
        });
    }

    private static void assertPositions(String what, float[] expected, float[] actual, float tolerance) {
        for (int i = 0; i < expected.length; i++)
            assertTrue(what + ": coordinate " + i + " is " + actual[i] + ", expected " + expected[i], Math.abs(expected[i] - actual[i]) <= tolerance);
    }

    /** Copies vertices 0 and 2 of m1 and pastes them onto the same indices of m2, which are selected there. */
    private void pasteOntoAnotherAttachment(AxisSpace axis) throws Exception {
        Cleanup.run(() -> {
            build(axis);
            int[] vertices = {0, 4};
            float[] expected = axis == AxisSpace.world ? world(m1, vertices) : local(m1, vertices);
            float[] before = axis == AxisSpace.world ? world(m2, vertices) : local(m2, vertices);
            assertTrue("the target starts elsewhere in X and Y", Math.abs(before[0] - expected[0]) > 1 && Math.abs(before[1] - expected[1]) > 1
                    && Math.abs(before[2] - expected[2]) > 1 && Math.abs(before[3] - expected[3]) > 1);
            boolean modified = GuiApp.ui(() -> {
                UndoManager.beginGroup();
                CopiedVertexPositions copied = new CopiedVertexPositions(m1, selection(m1, vertices));
                return copied.pasteTo(m2, selection(m2, vertices));
            });
            GuiApp.settle();
            GuiApp.checkErrors();
            assertTrue("the paste changed the target", modified);
            float tolerance = axis == AxisSpace.world ? 1e-3f : 1e-4f;
            assertPositions("pasted onto another attachment, axis " + axis, expected, axis == AxisSpace.world ? world(m2, vertices) : local(m2, vertices), tolerance);
        }, this::restore);
    }

    /** Copies vertices 0 and 2 of m2, moves them in X and Y, and pastes with no vertex selected: the copied indices of the same attachment are used. */
    private void pasteOntoTheSameAttachment(AxisSpace axis) throws Exception {
        Cleanup.run(() -> {
            build(axis);
            int[] vertices = {0, 4};
            float[] expected = axis == AxisSpace.world ? world(m2, vertices) : local(m2, vertices);
            CopiedVertexPositions copied = GuiApp.ui(() -> new CopiedVertexPositions(m2, selection(m2, vertices)));
            GuiApp.ui(() -> {
                UndoManager.beginGroup();
                m2.moveVertex(0, 7, 9);
                m2.moveVertex(4, -6, 9);
                m2.updateAttachment();
                return null;
            });
            float[] moved = axis == AxisSpace.world ? world(m2, vertices) : local(m2, vertices);
            assertTrue("the vertices were moved in X and Y", Math.abs(moved[0] - expected[0]) > 1 && Math.abs(moved[1] - expected[1]) > 1
                    && Math.abs(moved[2] - expected[2]) > 1 && Math.abs(moved[3] - expected[3]) > 1);
            boolean modified = GuiApp.ui(() -> copied.pasteTo(m2, new Array<VertexSelection>()));
            GuiApp.settle();
            GuiApp.checkErrors();
            assertTrue("the paste changed the attachment", modified);
            float tolerance = axis == AxisSpace.world ? 1e-3f : 1e-4f;
            assertPositions("pasted onto the same attachment, axis " + axis, expected, axis == AxisSpace.world ? world(m2, vertices) : local(m2, vertices), tolerance);
        }, this::restore);
    }

    @Test(timeout = 300000)
    public void pasteOntoAnotherAttachmentLocalAxis() throws Exception {
        pasteOntoAnotherAttachment(AxisSpace.local);
    }

    @Test(timeout = 300000)
    public void pasteOntoAnotherAttachmentWorldAxis() throws Exception {
        pasteOntoAnotherAttachment(AxisSpace.world);
    }

    @Test(timeout = 300000)
    public void pasteOntoTheSameAttachmentLocalAxis() throws Exception {
        pasteOntoTheSameAttachment(AxisSpace.local);
    }

    @Test(timeout = 300000)
    public void pasteOntoTheSameAttachmentWorldAxis() throws Exception {
        pasteOntoTheSameAttachment(AxisSpace.world);
    }
}
