package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Tests whether that the Translate tool's active bone can be a descendant of another selected
 * bone (the child clicked first, its ancestor added with Ctrl). That state does not come out of the selection path: every time the selection changes,
 * EditorActionManager.onSelectionChanged (:454-464) puts the topmost selected ancestor at the front of the selected set, and then
 * SelectionManager.onSelectionChanged (:203) makes that first item the active target of the selection box (the Translate tool). The active target is
 * always the topmost selected bone, so the finding's premise never arises and the finding is not reproduced.
 * <p>
 * The skeleton (imported through Import Data) has the root and, under it, the bone p (at (40, 20), turned 30 degrees, scale X 1.5) with the child c
 * (at (50, 0) in p, turned -20 degrees) and the bone d (at (-60, 30), turned 15 degrees). The bones' child compensation (the toolbar's Bones button) is
 * off and the Translate tool is the active tool. The bones are selected with the selection manager's own calls (selectOnly for the first, toggleSelected
 * for the others, as a click and a Ctrl+click do). The drag goes through the tool's own entry points as one drag does: startDragging (which runs
 * onDragStart and a first onDrag), five touchDragged calls with the cursor 7 pixels to the right and 7 down each time (about 10 pixels), touchUp (onDragEnd).
 * It is done in one render-thread call, so no frame changes the tool's hover state in between. The cursor's movement in the world is the difference of the
 * world points of the first and the last cursor position, taken with the editor's own screenToWorld.
 * <ul>
 * <li>ClickOrder: c selected first and p added, and the other way round (p first, c added): right after the selection the first item of the selected set
 * and the Translate tool's active target are p; then p's world movement is the cursor's movement and c moves with p, for the local, parent and
 * world axis;</li>
 * <li>TreeRows: the same two orders, but with the editor's input path (a click on a tree row and a Ctrl+click on another, as GLFW delivers the mouse
 * and the Control key) instead of the selection manager's calls; the drag and the checks are the same, for the local axis;</li>
 * <li>controls: c alone; p selected first and d added (no ancestor relation): the active bone's world movement is the cursor's movement, for all
 * three axes. The positions are printed as TRANSLATE-HIERARCHY lines to compare with the results after a change.</li>
 * </ul>
 */
public class AncestorChildTranslateGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"ancestor_translate\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" },\n"
            + "  { \"name\": \"p\", \"parent\": \"root\", \"x\": 40, \"y\": 20, \"rotation\": 30, \"scaleX\": 1.5 },\n"
            + "  { \"name\": \"c\", \"parent\": \"p\", \"x\": 50, \"rotation\": -20 },\n"
            + "  { \"name\": \"d\", \"parent\": \"root\", \"x\": -60, \"y\": 30, \"rotation\": 15 } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": {} } ]\n"
            + "}\n";

    private static final int STEPS = 5, STEP_PIXELS = 7;

    private SkeletonModel skeleton;
    private BoneModel p, c, d;

    /** What a drag did: the cursor's movement in the world and the world movement of the watched bones (same order as asked). */
    private static final class Drag {
        Vector2 cursor;
        Vector2[] moved;
        String activeBone;
    }

    private void build() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        skeleton = GuiJsonImport.intoNewProject(JSON, "ancestor_translate");
        p = GuiApp.ui(() -> skeleton.findBone("p"));
        c = GuiApp.ui(() -> skeleton.findBone("c"));
        d = GuiApp.ui(() -> skeleton.findBone("d"));
        assertNotNull("bone p", p);
        assertNotNull("bone c", c);
        assertNotNull("bone d", d);
        assertSame("c's parent", p, GuiApp.ui(() -> c.parent));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateButton));
        GuiApp.settle();
    }

    private void finish() {
        GuiApp.ui(() -> {
            EditorGlobals.editor.selectionMgr.clearSelection();
            return null;
        });
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateButton));
        GuiApp.settle();
    }

    /**
     * Selects the bones in this order (as clicks do), checks the first selected item and the tool's active target when {@code expectedActive} is given,
     * drags with the Translate tool in the given axis space, and reports the movements of the watched bones.
     */
    private Drag drag(AxisSpace axis, BoneModel[] selection, BoneModel expectedActive, BoneModel... watched) {
        return drag(axis, selection, false, expectedActive, watched);
    }

    /**
     * Clicks the tree row of the first bone and Ctrl+clicks the rows of the others with the editor's input path (mouse moves, button presses and
     * the Control key as GLFW delivers them), so the selection comes out of the tree's click handling and not out of the selection manager's calls.
     */
    private void selectThroughTheTreeRows(BoneModel[] selection) {
        GuiApp.ui(() -> {
            EditorGlobals.editor.selectionMgr.clearSelection();
            for (BoneModel bone : selection) // every row of the bones must be shown: the parents of the nodes are expanded
                for (Tree.Node parent = bone.getItemTreeNode(false).getParent(); parent != null; parent = parent.getParent()) parent.setExpanded(true);
            return null;
        });
        GuiApp.settle();
        GuiApp.selectInTree(selection[0]);
        for (int i = 1; i < selection.length; i++) {
            BoneModel bone = selection[i];
            Actor row = GuiApp.ui(() -> bone.getItemTreeNode(false).getActor());
            GuiApp.rawKey(GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_PRESS, GLFW.GLFW_MOD_CONTROL);
            try {
                GuiApp.click(row);
            } finally {
                GuiApp.rawKey(GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_RELEASE, 0);
            }
        }
        GuiApp.settle();
    }

    private Drag drag(AxisSpace axis, BoneModel[] selection, boolean throughTheTree, BoneModel expectedActive, BoneModel... watched) {
        AxisSpace savedAxis = GuiApp.ui(() -> EditorGlobals.prefs.axisType);
        boolean savedCompensate = GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.bonesButton.isChecked());
        SelectionBox savedTool = GuiApp.ui(() -> EditorGlobals.actions.currentTool);
        // The editor starts with the Rotate tool (EditorActionManager) and keeps the last one picked: this test drags with
        // Translate, so it picks it itself (with the call the toolbar's Translate button ends in; ToolButtonsGuiTest clicks the button).
        GuiApp.ui(() -> {
            EditorGlobals.actions.setTool(EditorGlobals.actions.translateTool);
            return null;
        });
        try {
            if (throughTheTree) selectThroughTheTreeRows(selection);
            return GuiApp.ui(() -> {
                EditorGlobals.prefs.axisType = axis;
                EditorGlobals.ui.mainToolbar.bonesButton.setProgrammaticChangeEvents(false);
                EditorGlobals.ui.mainToolbar.bonesButton.setChecked(false);
                EditorGlobals.ui.mainToolbar.bonesButton.setProgrammaticChangeEvents(true);
                if (throughTheTree) {
                    assertEquals("the bones selected through the tree rows", (long)selection.length, (long)EditorGlobals.editor.selectionMgr.selected.size);
                    for (BoneModel bone : selection) assertTrue("selected through the tree rows: " + bone.name, EditorGlobals.editor.isSelected(bone));
                } else {
                    EditorGlobals.editor.selectionMgr.clearSelection();
                    EditorGlobals.editor.selectionMgr.selectOnly(selection[0]);
                    for (int i = 1; i < selection.length; i++) EditorGlobals.editor.selectionMgr.toggleSelected(selection[i]);
                }
                SelectionBox tool = EditorGlobals.editor.selectionMgr.selectionBox;
                assertTrue("the Translate tool is active, not " + tool.getClass().getSimpleName(), tool instanceof BoneTranslateTool);
                if (expectedActive != null) {
                    assertSame("the first item of the selected set", expectedActive, EditorGlobals.editor.selectionMgr.selected.orderedItems().first());
                    assertSame("the Translate tool's active target", expectedActive, tool.activeTarget);
                }
                assertTrue("the active target is a selected bone", tool.activeTarget instanceof BoneModel && EditorGlobals.editor.isSelected(tool.activeTarget));
                tool.stopDragging();
                tool.onMouseMoved(new Vector2(1.0e6f, 1.0e6f), false); // no axis handle is hovered
                BoneModel active = (BoneModel)tool.activeTarget;
                Vector2[] before = new Vector2[watched.length];
                for (int i = 0; i < watched.length; i++) before[i] = new Vector2(watched[i].getWorldX(), watched[i].getWorldY());
                Vector2 start = new Vector2(EditorGlobals.editor.worldToScreen(active.getWorldX(), active.getWorldY()));
                int sx = Math.round(start.x), sy = Math.round(start.y);
                Vector2 worldStart = new Vector2(EditorGlobals.editor.screenToWorld(sx, sy));
                Vector2 worldEnd = new Vector2(EditorGlobals.editor.screenToWorld(sx + STEPS * STEP_PIXELS, sy + STEPS * STEP_PIXELS));
                tool.dragStart.set(worldStart);
                tool.startDragging(sx, sy);
                for (int step = 1; step <= STEPS; step++) tool.touchDragged(sx + step * STEP_PIXELS, sy + step * STEP_PIXELS);
                tool.touchUp(Input.Buttons.LEFT);
                Drag result = new Drag();
                result.cursor = new Vector2(worldEnd).sub(worldStart);
                result.moved = new Vector2[watched.length];
                for (int i = 0; i < watched.length; i++) result.moved[i] = new Vector2(watched[i].getWorldX() - before[i].x, watched[i].getWorldY() - before[i].y);
                result.activeBone = active.name;
                return result;
            });
        } finally {
            GuiApp.ui(() -> {
                EditorGlobals.prefs.axisType = savedAxis;
                EditorGlobals.ui.mainToolbar.bonesButton.setProgrammaticChangeEvents(false);
                EditorGlobals.ui.mainToolbar.bonesButton.setChecked(savedCompensate);
                EditorGlobals.ui.mainToolbar.bonesButton.setProgrammaticChangeEvents(true);
                EditorGlobals.actions.setTool(savedTool); // the tool the class after this one starts with
                return null;
            });
        }
    }

    private static String text(Vector2 v) {
        return String.format(Locale.ROOT, "%.4f,%.4f", v.x, v.y);
    }

    private static void emit(String test, Drag drag, String... names) {
        StringBuilder value = new StringBuilder("active=" + drag.activeBone + " cursor=" + text(drag.cursor));
        for (int i = 0; i < names.length; i++) value.append(' ').append(names[i]).append('=').append(text(drag.moved[i]));
        GuiJsonImport.runnerOut().println("TRANSLATE-HIERARCHY " + test + " " + value);
    }

    private static void assertMoved(String what, Vector2 expected, Vector2 actual) {
        assertTrue(what + ": expected the world movement " + text(expected) + ", got " + text(actual),
                Math.abs(expected.x - actual.x) <= 1e-3f && Math.abs(expected.y - actual.y) <= 1e-3f);
    }

    // ------------------------------------------------------------------ c and its ancestor p selected

    /** The two bones are selected in the given order; the topmost one (p) is the first selected item and the active target either way. */
    private void ancestorAndChild(String name, AxisSpace axis, boolean childFirst) throws Exception {
        ancestorAndChild(name, axis, childFirst, false);
    }

    private void ancestorAndChild(String name, AxisSpace axis, boolean childFirst, boolean throughTheTree) throws Exception {
        build();
        try {
            BoneModel[] selection = childFirst ? new BoneModel[]{c, p} : new BoneModel[]{p, c};
            Drag drag = drag(axis, selection, throughTheTree, p, p, c);
            emit(name + "-" + axis, drag, "p", "c");
            assertMoved("p, axis " + axis, drag.cursor, drag.moved[0]);
            assertMoved("c is carried by p, axis " + axis, drag.moved[0], drag.moved[1]);
        } finally {
            finish();
        }
    }

    @Test(timeout = 300000)
    public void ancestorSelectedWithItsChildClickOrderLocalAxis() throws Exception {
        ancestorAndChild("pair-click-order", AxisSpace.local, true);
    }

    @Test(timeout = 300000)
    public void ancestorSelectedWithItsChildClickOrderParentAxis() throws Exception {
        ancestorAndChild("pair-click-order", AxisSpace.parent, true);
    }

    @Test(timeout = 300000)
    public void ancestorSelectedWithItsChildClickOrderWorldAxis() throws Exception {
        ancestorAndChild("pair-click-order", AxisSpace.world, true);
    }

    @Test(timeout = 300000)
    public void ancestorSelectedFirstThenItsChildReverseOrderLocalAxis() throws Exception {
        ancestorAndChild("pair-reverse-order", AxisSpace.local, false);
    }

    /**
     * The same order as the finding (the child first, its ancestor added with Ctrl), but made with the editor's input path: a click on the tree row
     * of c and a Ctrl+click on the tree row of p, not the selection manager's own calls. The invariant is the same: the first selected item and the
     * Translate tool's active target are p, and p's world movement is the cursor's movement with c carried along.
     */
    @Test(timeout = 300000)
    public void ancestorSelectedWithItsChildByClickingTheTreeRowsLocalAxis() throws Exception {
        ancestorAndChild("pair-tree-rows", AxisSpace.local, true, true);
    }

    /**
     * The same with the rows clicked the other way round (p first, then c with Ctrl). The tree gives the selection manager its selected nodes
     * in the order of its own selection set, so this order, and not the first one, is the one in which only the ancestor rule of
     * EditorActionManager.onSelectionChanged puts p in front of c.
     */
    @Test(timeout = 300000)
    public void ancestorSelectedFirstThenItsChildByClickingTheTreeRowsLocalAxis() throws Exception {
        ancestorAndChild("pair-tree-rows-reverse", AxisSpace.local, false, true);
    }

    // ------------------------------------------------------------------ controls

    private void singleBone(AxisSpace axis) throws Exception {
        build();
        try {
            Drag drag = drag(axis, new BoneModel[]{c}, null, c);
            emit("single-" + axis, drag, "c");
            assertMoved("c alone, axis " + axis, drag.cursor, drag.moved[0]);
        } finally {
            finish();
        }
    }

    @Test(timeout = 300000)
    public void singleBoneMovesWithTheCursorLocalAxis() throws Exception {
        singleBone(AxisSpace.local);
    }

    @Test(timeout = 300000)
    public void singleBoneMovesWithTheCursorParentAxis() throws Exception {
        singleBone(AxisSpace.parent);
    }

    @Test(timeout = 300000)
    public void singleBoneMovesWithTheCursorWorldAxis() throws Exception {
        singleBone(AxisSpace.world);
    }

    private void unrelatedBones(AxisSpace axis) throws Exception {
        build();
        try {
            Drag drag = drag(axis, new BoneModel[]{p, d}, null, p, d, c);
            emit("unrelated-" + axis, drag, "p", "d", "c");
            assertMoved("the active bone p, axis " + axis, drag.cursor, drag.moved[0]);
        } finally {
            finish();
        }
    }

    @Test(timeout = 300000)
    public void twoUnrelatedBonesTheActiveOneMovesWithTheCursorLocalAxis() throws Exception {
        unrelatedBones(AxisSpace.local);
    }

    @Test(timeout = 300000)
    public void twoUnrelatedBonesTheActiveOneMovesWithTheCursorParentAxis() throws Exception {
        unrelatedBones(AxisSpace.parent);
    }

    @Test(timeout = 300000)
    public void twoUnrelatedBonesTheActiveOneMovesWithTheCursorWorldAxis() throws Exception {
        unrelatedBones(AxisSpace.world);
    }
}
