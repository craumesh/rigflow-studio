package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.ui.dialog.NewSlotDialog;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import static com.ownProject.rigflow.test.Assert.*;
import com.ownProject.rigflow.editor.ui.dialog.NewAttachmentNameDialog;
import com.ownProject.rigflow.editor.mesh.weights.PathEditMode;

/**
 * Paths: New... > Path draws a path by clicking points in the viewport, Edit Path drags a point, and a path
 * constraint made from the bone panel puts a bone at the start of the path.
 */
public class PathGuiTest {
    /** The clicked points, in world space (the root bone sits at the origin, so they are also the root's local space). */
    private static final float[][] POINTS = {{-120, 60}, {0, 150}, {120, 60}};

    /** Each path point is three vertices (handle, anchor, handle); returns the anchor of point i. */
    private static Vector2 anchor(PathAttachmentModel path, int i) {
        return GuiApp.ui(() -> {
            FloatArray v = new FloatArray();
            ((WeightVertex)path.weights).collectBoneVertices(v);
            return new Vector2(v.get((3 * i + 1) * 2), v.get((3 * i + 1) * 2 + 1));
        });
    }

    private static void assertNear(String what, float x, float y, Vector2 actual) {
        assertTrue(what + ": (" + x + ", " + y + ") != " + actual, Math.abs(actual.x - x) < 1 && Math.abs(actual.y - y) < 1);
    }

    @Test(timeout = 300000)
    public void drawEditAndConstrainAlongAPath() throws Exception {
        Cleanup.run(PathGuiTest::drawEditAndConstrainAlongAPathBody, GuiProjectFixture::cancelModeAndCloseDialogs);
    }

    private static void drawEditAndConstrainAlongAPathBody() {
        GuiApp.startEditing();
        GuiApp.newProject();
        SkeletonModel skeleton = GuiApp.skeleton();
        BoneModel root = GuiApp.ui(() -> (BoneModel)skeleton.bones.first());

        // New path: name it, then the editor is in Edit Path > New. Each click adds a point.
        GuiApp.selectInTree(root);
        GuiApp.boneMenu("Path");
        GuiApp.confirmDialog(NewAttachmentNameDialog.class);
        GuiApp.waitForMode("PathEditMode");
        assertTrue("Edit Path > New", GuiApp.ui(() -> PathEditMode.pathEditDialog.editPathNewButton.isChecked()));
        for (float[] p : POINTS) {
            Vector2 at = GuiApp.ui(() -> GuiApp.world(p[0], p[1]));
            GuiApp.click(at);
        }
        PathAttachmentModel path = GuiApp.ui(() -> {
            for (Object a : skeleton.attachments) if (a instanceof PathAttachmentModel) return (PathAttachmentModel)a;
            return null;
        });
        assertNotNull("the path attachment", path);
        assertEquals("vertices (3 per point)", 9L, (long)GuiApp.ui(() -> path.weights == null ? -1 : ((WeightVertex)path.weights).weights.size));
        for (int i = 0; i < POINTS.length; i++) assertNear("point " + i, POINTS[i][0], POINTS[i][1], anchor(path, i));

        // Leave Edit Path (the path is kept: it has at least two points), open it again and drag the middle point down.
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.tree.propertyPanels.pathAttachmentPropertyPanel.editPathButton));
        GuiApp.waitForMode("EditorActionManager");
        assertFalse("open path", GuiApp.ui(() -> path.closed));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.tree.propertyPanels.pathAttachmentPropertyPanel.editPathButton));
        GuiApp.waitForMode("PathEditMode");
        // A drag starts once the mouse leaves the 10-unit dead zone, and the point then follows the mouse from there
        // (it does not jump by the dead zone). So first nudge past the dead zone, then drag 50 units down.
        float pickUp = GuiApp.ui(() -> EditorGlobals.ui.topBar.viewportZoomPanel.targetZoom * 10 + 2);
        Vector2 middle = GuiApp.ui(() -> GuiApp.world(POINTS[1][0], POINTS[1][1]));
        GuiApp.moveTo(middle.x, middle.y);
        GuiApp.settle();
        GuiApp.mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        GuiApp.settle();
        for (int step = 0; step <= 5; step++) {
            float dy = pickUp + 10 * step;
            Vector2 at = GuiApp.ui(() -> GuiApp.world(POINTS[1][0], POINTS[1][1] - dy));
            GuiApp.moveTo(at.x, at.y);
            GuiApp.settle();
        }
        GuiApp.mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, false);
        GuiApp.settle();
        assertNear("dragged point", POINTS[1][0], POINTS[1][1] - 50, anchor(path, 1));
        assertNear("other point", POINTS[0][0], POINTS[0][1], anchor(path, 0));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.tree.propertyPanels.pathAttachmentPropertyPanel.editPathButton));
        GuiApp.waitForMode("EditorActionManager");

        // A bone constrained to the path at position 0 sits on the path's first point.
        BoneModel rider = GuiApp.createBone(root, 40, -80);
        GuiApp.selectInTree(rider);
        GuiApp.boneMenu("Path Constraint");
        GuiApp.waitForMode("NewPathConstraintTargetMode");
        Vector2 onPath = GuiApp.ui(() -> GuiApp.world(POINTS[2][0], POINTS[2][1]));
        GuiApp.moveTo(onPath.x, onPath.y);
        GuiApp.settle();
        GuiApp.click(onPath);
        GuiApp.confirmDialog(NewSlotDialog.class);
        GuiApp.waitFor("the path constraint", 5000, () -> skeleton.pathConstraints.size == 1);
        PathConstraintModel pc = GuiApp.ui(() -> (PathConstraintModel)skeleton.pathConstraints.first());
        assertSame("constrained bone", rider, GuiApp.ui(() -> pc.bones.first()));
        assertSame("target slot", GuiApp.ui(() -> ((AttachmentModel)path).slot), GuiApp.ui(() -> pc.targetSlot));
        GuiApp.settle();
        assertNear("rider on the path start", POINTS[0][0], POINTS[0][1], GuiApp.ui(() -> new Vector2(rider.getWorldX(), rider.getWorldY())));

        GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
        GuiApp.waitFor("undo to remove the constraint", 5000, () -> skeleton.pathConstraints.size == 0
                && Math.abs(rider.getWorldX()) < 1 && Math.abs(rider.getWorldY()) < 1);

        // Deleting every point stops at the two-point minimum; the points go in ascending order whatever order they
        // were selected in (they pass through a hashed IntSet, whose order libGDX 1.14 changed), so the first point
        // goes and the other two stay.
        GuiApp.ui(() -> {
            com.ownProject.rigflow.editor.undo.UndoManager.beginGroup();
            com.ownProject.rigflow.editor.tool.PathVertexEdits.deletePathVertices(path, com.badlogic.gdx.utils.IntArray.with(14, 2, 8));
            com.ownProject.rigflow.editor.undo.UndoManager.commitGroup();
            path.updateAttachment();
            return null;
        });
        assertEquals("two points left", 6L, (long)GuiApp.ui(() -> ((WeightVertex)path.weights).weights.size));
        assertNear("first left: the dragged middle point", POINTS[1][0], POINTS[1][1] - 50, anchor(path, 0));
        assertNear("second left: the last point", POINTS[2][0], POINTS[2][1], anchor(path, 1));
    }
}
