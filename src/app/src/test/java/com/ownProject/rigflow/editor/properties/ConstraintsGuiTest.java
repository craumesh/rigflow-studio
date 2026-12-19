package com.ownProject.rigflow.editor.properties;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import org.lwjgl.glfw.GLFW;

import static com.ownProject.rigflow.test.Assert.*;
import com.ownProject.rigflow.editor.properties.constraint.NewIkConstraintNameDialog;
import com.ownProject.rigflow.editor.ui.dialog.NewTransformConstraintNameDialog;

/**
 * Constraints made from the bone panel's New... menu: choose the target bone in the viewport, name the constraint,
 * then check that it moves the constrained bone, and undo.
 * <p>
 * Each test builds a root with two child bones that start at the root's origin: "arm" along +x, "target" along +y.
 */
public class ConstraintsGuiTest {
    private SkeletonModel skeleton;
    private BoneModel arm, target;
    private Vector2 onTarget;

    private void armAndTarget() {
        GuiApp.startEditing();
        GuiApp.newProject();
        skeleton = GuiApp.skeleton();
        BoneModel root = GuiApp.ui(() -> (BoneModel)skeleton.bones.first());
        arm = GuiApp.createBone(root, 120, 0);
        target = GuiApp.createBone(root, 0, 120);
        // Halfway along the target bone, away from the arm.
        onTarget = GuiApp.ui(() -> GuiApp.world(target.getWorldX(), target.getWorldY() + 60));
    }

    private void chooseTarget() {
        GuiApp.moveTo(onTarget.x, onTarget.y);
        GuiApp.settle();
        GuiApp.click(onTarget);
    }

    private static void undo() {
        GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
    }

    @Test(timeout = 300000)
    public void ikConstraintFollowsItsTarget() throws Exception {
        Cleanup.run(this::ikConstraintFollowsItsTargetBody, GuiProjectFixture::cancelModeAndCloseDialogs);
    }

    private void ikConstraintFollowsItsTargetBody() {
        armAndTarget();
        GuiApp.selectInTree(arm);
        GuiApp.boneMenu("IK Constraint");
        GuiApp.waitForMode("NewIkConstraintMode");
        chooseTarget();
        GuiApp.confirmDialog(NewIkConstraintNameDialog.class);
        GuiApp.waitFor("the IK constraint", 5000, () -> skeleton.ikConstraints.size == 1);
        IkConstraintModel ik = GuiApp.ui(() -> (IkConstraintModel)skeleton.ikConstraints.first());
        assertSame("constrained bone", arm, GuiApp.ui(() -> ik.bones.first()));
        assertSame("target bone", target, GuiApp.ui(() -> ik.targetBone));

        // Both bones start at the root's origin, so the arm has nothing to aim at yet. Move the target up with the
        // Translate tool: the arm turns to point straight up at it (90 degrees in world space).
        GuiApp.selectInTree(target);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateButton));
        GuiApp.drag(onTarget, GuiApp.ui(() -> GuiApp.world(target.getWorldX(), target.getWorldY() + 160)));
        GuiApp.waitFor("the target to move", 5000, () -> target.getWorldY() > 50);
        GuiApp.settle();
        float rotation = GuiApp.ui(() -> arm.getWorldRotationX());
        assertTrue("arm aims at the target: " + rotation, Math.abs(rotation - 90) < 2);

        // Undo the move (the arm drops back), then the constraint.
        undo();
        GuiApp.waitFor("undo to move the target back", 5000, () -> Math.abs(target.getWorldY()) < 1 && Math.abs(arm.getWorldRotationX()) < 2);
        undo();
        GuiApp.waitFor("undo to remove the constraint", 5000, () -> skeleton.ikConstraints.size == 0);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateButton));
    }

    @Test(timeout = 300000)
    public void transformConstraintMixesTheTargetRotation() throws Exception {
        Cleanup.run(this::transformConstraintMixesTheTargetRotationBody, GuiProjectFixture::cancelModeAndCloseDialogs);
    }

    private void transformConstraintMixesTheTargetRotationBody() {
        armAndTarget();
        GuiApp.selectInTree(arm);
        GuiApp.boneMenu("Transform Constraint");
        GuiApp.waitForMode("NewTransformConstraintMode");
        chooseTarget();
        GuiApp.confirmDialog(NewTransformConstraintNameDialog.class);
        GuiApp.waitFor("the transform constraint", 5000, () -> skeleton.transformConstraints.size == 1);
        TransformConstraintModel tc = GuiApp.ui(() -> (TransformConstraintModel)skeleton.transformConstraints.first());
        assertSame("constrained bone", arm, GuiApp.ui(() -> tc.bones.first()));
        assertSame("target bone", target, GuiApp.ui(() -> tc.targetBone));
        // A new transform constraint follows its target fully (every mix 100%): the arm takes the target's rotation.
        for (String mix : new String[]{"rotate", "translate", "scale", "shear"}) {
            float value = GuiApp.ui(() -> mix.equals("rotate") ? tc.getRotateMix() : mix.equals("translate") ? tc.getTranslateMix()
                    : mix.equals("scale") ? tc.getScaleMix() : tc.getShearMix());
            assertTrue(mix + " mix starts at 100%: " + value, value == 1);
        }
        GuiApp.settle();
        float rotation = GuiApp.ui(() -> arm.getWorldRotationX());
        assertTrue("arm takes the target's rotation: " + rotation, Math.abs(rotation - 90) < 0.5f);

        // The constraint's properties are shown. Type 0 into the Rotate mix: the arm keeps its own rotation again.
        NumericSlider rotateMix = GuiApp.ui(() -> GuiApp.getField(EditorGlobals.tree.propertyPanels.transformConstraintEditPanel, "rotationMixSlider"));
        GuiApp.replaceText(GuiApp.ui(() -> rotateMix.textField), "0");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("the rotate mix", 5000, () -> tc.getRotateMix() == 0);
        GuiApp.settle();
        float own = GuiApp.ui(() -> arm.getWorldRotationX());
        assertTrue("arm back to its own rotation: " + own, Math.abs(own) < 0.5f);
        assertTrue("translate mix untouched", GuiApp.ui(() -> tc.getTranslateMix()) == 1);

        undo();
        GuiApp.waitFor("undo to restore the mix", 5000, () -> tc.getRotateMix() == 1 && Math.abs(arm.getWorldRotationX() - 90) < 0.5f);
        undo();
        GuiApp.waitFor("undo to remove the constraint", 5000, () -> skeleton.transformConstraints.size == 0);
    }

    @Test(timeout = 300000)
    public void ikConstraintInASkinOnlyWorksWithThatSkin() throws Exception {
        Cleanup.run(this::ikConstraintInASkinOnlyWorksWithThatSkinBody, GuiProjectFixture::cancelModeAndCloseDialogs);
    }

    private void ikConstraintInASkinOnlyWorksWithThatSkinBody() {
        armAndTarget();
        GuiApp.selectInTree(arm);
        GuiApp.boneMenu("IK Constraint");
        GuiApp.waitForMode("NewIkConstraintMode");
        chooseTarget();
        GuiApp.confirmDialog(NewIkConstraintNameDialog.class);
        GuiApp.waitFor("the IK constraint", 5000, () -> skeleton.ikConstraints.size == 1);
        IkConstraintModel ik = GuiApp.ui(() -> (IkConstraintModel)skeleton.ikConstraints.first());
        GuiApp.selectInTree(target);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.translateButton));
        GuiApp.drag(onTarget, GuiApp.ui(() -> GuiApp.world(target.getWorldX(), target.getWorldY() + 160)));
        GuiApp.waitFor("the arm to aim up", 5000, () -> Math.abs(arm.getWorldRotationX() - 90) < 2);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateButton));

        // A new skin (it becomes the active skin), then Add to Skin and pick the constraint in the tree.
        GuiApp.click(GuiApp.label("Skins"));
        GuiApp.choose(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.tree.propertyPanels.skinsPanel, "skinSelectBox")), "Skin");
        GuiApp.waitFor("the skin name dialog", 5000, () -> EditorGlobals.ui.getTopDialog() != null && !EditorGlobals.ui.getTopDialog().hasActions());
        GuiApp.key(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL);
        GuiApp.typeFast("armor");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("the new skin", 5000, () -> skeleton.skins.size == 1 && EditorGlobals.ui.getTopDialog() == null);
        SkinModel skin = GuiApp.ui(() -> (SkinModel)skeleton.skins.first());
        GuiApp.waitFor("the skin active", 5000, () -> skeleton.skin == skin);
        GuiApp.click(GuiApp.ui(() -> skin.getItemTreeNode(false).getActor()));
        GuiApp.click(GuiApp.ui(() -> GuiApp.<com.badlogic.gdx.scenes.scene2d.Actor>getField(EditorGlobals.tree.propertyPanels.skinPropertyPanel, "addToSkinButton")));
        GuiApp.waitForMode("BindBonesMode");
        GuiApp.ui(() -> {
            ik.getItemTreeNode(false).expandTo();
            return null;
        });
        GuiApp.settle();
        GuiApp.click(GuiApp.ui(() -> ik.getItemTreeNode(false).getActor()));
        GuiApp.waitFor("the constraint in the skin", 5000, () -> skin.constraints.contains(ik, true) && ik.skins.contains(skin, true));
        GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
        GuiApp.waitForMode("EditorActionManager");
        GuiApp.settle();
        assertTrue("active with its skin: arm still aims up", Math.abs(GuiApp.ui(() -> arm.getWorldRotationX()) - 90) < 2);

        // Hide the skin (the dot on its tree row): no active skin, so the constraint is off and the arm drops back.
        GuiApp.click(GuiApp.ui(() -> skin.getItemTreeNode(false).visibilityWidget));
        GuiApp.waitFor("no active skin", 5000, () -> skeleton.skin == null);
        GuiApp.waitFor("the constraint off", 5000, () -> !ik.active && Math.abs(arm.getWorldRotationX()) < 2);

        // Show it again: the constraint is back on.
        GuiApp.click(GuiApp.ui(() -> skin.getItemTreeNode(false).visibilityWidget));
        GuiApp.waitFor("the skin active again", 5000, () -> skeleton.skin == skin);
        GuiApp.waitFor("the constraint on", 5000, () -> ik.active && Math.abs(arm.getWorldRotationX() - 90) < 2);
    }
}
