package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that the Match button of the transform constraint panel changes the constraint's offsets
 * without an undo record. The change cannot be undone, and the editor's "unsaved changes" check, which reads the undo history, does not see it.
 * With no constrained bone the button throws (bones.first() on an empty list).
 * <p>
 * The skeleton (imported through Import Data) has the bones "arm" (at (50, 0), turned 20 degrees) and "target" (at (0, 40), turned 60 degrees)
 * under the root, and the transform constraint "c" (bone arm, target "target", every mix 0, so the constraint leaves the arm where it is). The
 * panel shows c and the button is pressed through its change event (button.toggle(), what a click does). Match in world space gives the offsets of
 * the arm in the target's frame: rotation 20 - 60 = -40, and the arm's world position (50, 0) in the target's local frame: x = 50 cos 60 - 40 sin 60
 * = -9.641, y = -50 sin 60 - 40 cos 60 = -63.301. Expected: the offsets are these values, the undo history is no longer "saved", one undo gives
 * the offsets back (0, 0, 0). With no constrained bone the press throws nothing and leaves the offsets as they were.
 */
public class ConstraintMatchGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"constraint_match\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"arm\", \"parent\": \"root\", \"x\": 50, \"rotation\": 20 },\n"
            + "  { \"name\": \"target\", \"parent\": \"root\", \"y\": 40, \"rotation\": 60 } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\" } ],\n"
            + "\"transform\": [ { \"name\": \"c\", \"bones\": [ \"arm\" ], \"target\": \"target\", \"rotateMix\": 0, \"translateMix\": 0, \"scaleMix\": 0, \"shearMix\": 0 } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": {} } ]\n"
            + "}\n";

    private SkeletonModel skeleton;
    private TransformConstraintModel c;
    private TransformConstraintEditPanel panel;
    private ImageTextButton matchButton;

    private void build() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        skeleton = GuiJsonImport.intoNewProject(JSON, "constraint_match");
        c = GuiApp.ui(() -> skeleton.findTransformConstraint("c"));
        assertNotNull("constraint c", c);
        panel = GuiApp.ui(() -> EditorGlobals.tree.propertyPanels.transformConstraintEditPanel);
        matchButton = GuiApp.getField(panel, "matchButton");
        assertEquals("c has one bone", 1L, (long)(int)GuiApp.ui(() -> c.bones.size));
        assertNear("the offset rotation starts at 0", 0f, GuiApp.ui(() -> c.offsetRotation), 0f);
        GuiApp.ui(() -> {
            panel.setConstraint(c, null);
            UndoManager.clearHistory();
            UndoManager.markClean();
            return null;
        });
        assertTrue("the project is saved before the press", GuiApp.ui(UndoManager::isClean));
        assertFalse("the Match button is enabled", GuiApp.ui(matchButton::isDisabled));
    }

    private static void assertNear(String message, float expected, float actual, float tolerance) {
        assertTrue(message + ": expected " + expected + ", got " + actual, Math.abs(expected - actual) <= tolerance);
    }

    private float[] offsets() {
        return GuiApp.ui(() -> new float[]{c.offsetRotation, c.offsetX, c.offsetY, c.offsetScaleX, c.offsetScaleY, c.offsetShearY});
    }

    /** Presses Match through its change event on the render thread; returns the exception text or null. */
    private String pressMatch() {
        return GuiApp.ui(() -> {
            try {
                matchButton.toggle();
                return null;
            } catch (Throwable t) {
                return t + (t.getCause() == null ? "" : " caused by " + t.getCause());
            }
        });
    }

    @Test(timeout = 300000)
    public void matchSetsTheOffsetsAndIsUndoable() throws Exception {
        build();
        assertNull("pressing Match threw", pressMatch());
        float[] after = offsets();
        assertNear("offset rotation after Match", -40f, after[0], 0.01f);
        assertNear("offset x after Match", -9.641f, after[1], 0.01f);
        assertNear("offset y after Match", -63.301f, after[2], 0.01f);
        assertFalse("after Match the undo history is not saved (the unsaved-changes check sees it)", GuiApp.ui(UndoManager::isClean));
        GuiApp.ui(() -> {
            UndoManager.undo();
            return null;
        });
        GuiApp.settle();
        float[] undone = offsets();
        assertNear("offset rotation after undo", 0f, undone[0], 0.001f);
        assertNear("offset x after undo", 0f, undone[1], 0.001f);
        assertNear("offset y after undo", 0f, undone[2], 0.001f);
    }

    @Test(timeout = 300000)
    public void matchWithoutConstrainedBonesChangesNothingAndThrowsNothing() throws Exception {
        build();
        float[] before = offsets();
        // The constraint has no bones only during this one call on the render thread (the frames never see it).
        String[] error = new String[1];
        GuiApp.ui(() -> {
            Array<BoneModel> saved = new Array<>(c.bones);
            try {
                c.bones.clear();
                panel.setConstraint(c, null);
                error[0] = pressMatch();
            } finally {
                c.bones.addAll(saved);
                panel.setConstraint(c, null);
            }
            return null;
        });
        assertNull("pressing Match with no constrained bone threw", error[0]);
        float[] after = offsets();
        for (int i = 0; i < before.length; i++) assertNear("offset " + i + " with no constrained bone", before[i], after[i], 0f);
        assertEquals("c has its bone back", 1L, (long)(int)GuiApp.ui(() -> c.bones.size));
    }
}
