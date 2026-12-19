package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.properties.constraint.TransformConstraintEditPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that dragging a bone in the bone list of a constraint panel (ColorPickerButton, used by the
 * path and transform constraint panels) reorders the constraint's own bones array at once, because the list holds the constraint's array and not a
 * copy, and nothing is recorded for undo.
 * <p>
 * The skeleton (imported through Import Data) has the bones a, b and d and the transform constraint "c" with the bones a, b, d (target "t"). The panel shows
 * c; the drag goes through the bone list's DragListener entry points (touchDown, touchDragged, touchUp, which call dragStart, drag and dragStop) as a
 * real drag does: one press on the first bone's row, three moves that each change the order (to the second row, to the third row, back to the
 * second row) and one release. Before the drag an earlier change is recorded (c's x offset set to 5), so a second undo would show the drag recording
 * nothing or more than one step. Expected: after the drag the bones read b, a, d; one undo gives a, b, d (not the state of an earlier move) and leaves
 * the offset 5; a second undo gives the offset 0.
 */
public class ConstraintBonesDragGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"constraint_drag\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"a\", \"parent\": \"root\", \"x\": 20 }, { \"name\": \"b\", \"parent\": \"root\", \"x\": 40 },\n"
            + "  { \"name\": \"d\", \"parent\": \"root\", \"x\": 60 }, { \"name\": \"t\", \"parent\": \"root\", \"y\": 40 } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\" } ],\n"
            + "\"transform\": [ { \"name\": \"c\", \"bones\": [ \"a\", \"b\", \"d\" ], \"target\": \"t\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": {} } ]\n"
            + "}\n";

    private SkeletonModel skeleton;
    private TransformConstraintModel c;
    private BoneModel a, b;
    private ColorPickerButton button;

    private void build() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        skeleton = GuiJsonImport.intoNewProject(JSON, "constraint_drag");
        c = GuiApp.ui(() -> skeleton.findTransformConstraint("c"));
        a = GuiApp.ui(() -> skeleton.findBone("a"));
        b = GuiApp.ui(() -> skeleton.findBone("b"));
        assertNotNull("constraint c", c);
        assertEquals("c's bones", "a,b,d", bones());
        TransformConstraintEditPanel panel = GuiApp.ui(() -> EditorGlobals.tree.propertyPanels.transformConstraintEditPanel);
        button = GuiApp.getField(panel, "bonesButton");
        GuiApp.ui(() -> {
            panel.setConstraint(c, null);
            button.boneList.pack();
            return null;
        });
        assertEquals("the list shows the three bones", 3L, (long)(int)GuiApp.ui(() -> button.boneList.getChildren().size));
    }

    private String bones() {
        return GuiApp.ui(() -> {
            StringBuilder names = new StringBuilder();
            for (BoneModel bone : c.bones) names.append(names.length() > 0 ? "," : "").append(bone.name);
            return names.toString();
        });
    }

    /** A point in the bone list's own coordinates that hits the row of this child. */
    private Vector2 pointOnRow(int childIndex) {
        Vector2 point = GuiApp.ui(() -> {
            Actor row = button.boneList.getChildren().get(childIndex);
            for (float x = row.getX() + 2; x < row.getX() + row.getWidth(); x += 2) {
                float y = row.getY() + row.getHeight() / 2;
                Actor hit = button.boneList.hit(x, y, true);
                if (hit != null && button.findActor(hit) == row) return new Vector2(x, y);
            }
            return null;
        });
        assertNotNull("a point that hits row " + childIndex + " of the bone list", point);
        return point;
    }

    @Test(timeout = 300000)
    public void draggingABoneInTheListReordersAndIsOneUndoStep() throws Exception {
        build();
        // An earlier recorded change, so the undo history shows where the drag's record ends.
        GuiApp.ui(() -> {
            UndoManager.clearHistory();
            UndoManager.beginAndRecord(c);
            c.offsetX = 5;
            UndoManager.commitGroup();
            return null;
        });
        DragListener drag = GuiApp.ui(() -> {
            for (EventListener listener : button.boneList.getListeners()) if (listener instanceof DragListener) return (DragListener)listener;
            return null;
        });
        assertNotNull("the bone list's drag listener", drag);
        // The points of the three row slots (the list is laid out the same after a reorder, so a slot keeps its place).
        Vector2 slot0 = pointOnRow(0), slot1 = pointOnRow(1), slot2 = pointOnRow(2);
        assertTrue("the rows are further apart than a tap (" + slot0 + ", " + slot1 + ", " + slot2 + ")", slot0.dst(slot1) > 15 && slot1.dst(slot2) > 15);
        // A real drag is one press, many moves and one release, and every move that crosses a row changes the order. Three moves
        // that all change the order: a to the second slot, to the third slot, back to the second slot.
        GuiApp.ui(() -> {
            assertTrue("the press is taken", drag.touchDown(new InputEvent(), slot0.x, slot0.y, 0, Input.Buttons.LEFT));
            return null;
        });
        moveTo(drag, slot1, "b,a,d", "the first move");
        moveTo(drag, slot2, "b,d,a", "the second move");
        moveTo(drag, slot1, "b,a,d", "the third move");
        GuiApp.ui(() -> {
            drag.touchUp(new InputEvent(), slot1.x, slot1.y, 0, Input.Buttons.LEFT);
            return null;
        });
        GuiApp.settle();
        GuiApp.checkErrors();
        assertEquals("c's bones after the drag", "b,a,d", bones());

        // One undo takes the whole drag back. A record per move (the regression this test is for) would leave the state of the
        // second move here, "b,d,a".
        GuiApp.ui(() -> {
            UndoManager.undo();
            return null;
        });
        GuiApp.settle();
        assertEquals("c's bones after one undo (the drag is one undo step)", "a,b,d", bones());
        assertEquals("the earlier change is still there after one undo", (Object)5f, (Object)GuiApp.ui(() -> c.offsetX));
        GuiApp.ui(() -> {
            UndoManager.undo();
            return null;
        });
        GuiApp.settle();
        assertEquals("the earlier change is undone by the second undo", (Object)0f, (Object)GuiApp.ui(() -> c.offsetX));
        assertEquals("c's bones after two undos", "a,b,d", bones());
    }

    /** One mouse move of the drag, then the list is laid out again (as the next frame does) and the order is checked. */
    private void moveTo(DragListener drag, Vector2 point, String expectedBones, String what) {
        GuiApp.ui(() -> {
            drag.touchDragged(new InputEvent(), point.x, point.y, 0);
            button.boneList.validate();
            return null;
        });
        assertEquals("c's bones after " + what + " of the drag", expectedBones, bones());
    }
}
