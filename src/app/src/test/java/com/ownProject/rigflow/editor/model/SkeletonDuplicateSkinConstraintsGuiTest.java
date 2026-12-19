package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that duplicating a skeleton leaves the constraints that belong to a skin out of the
 * skin copy's constraint list. The copy constructor builds the skins (and so SkinModel's copy, which looks its constraints up by name)
 * before it builds the constraints, so the lookup finds nothing. A constraint is active when the active skin's constraint list has it, so
 * the constraint in a skin is never active in the copy.
 * <p>
 * The skeleton (imported through Import Data) has the transform constraint "c" and the skin "S" that has it, and a bone "b" in S.
 * The skeleton is duplicated the way the skeleton panel's Duplicate does it (SkeletonPropertyPanel.onDuplicate: a new undo group,
 * SkeletonModel.duplicate, the trees rebuilt). Expected in the copy: the skin S' lists the constraint c' (the copy's constraint of that name),
 * c'.skins lists S', and with S' the active skin c' is active.
 */
public class SkeletonDuplicateSkinConstraintsGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"dup_skin_constraints\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"b\", \"parent\": \"root\", \"x\": 30 }, { \"name\": \"t\", \"parent\": \"root\", \"y\": 40 } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\" } ],\n"
            + "\"transform\": [ { \"name\": \"c\", \"bones\": [ \"b\" ], \"target\": \"t\" } ],\n"
            + "\"skins\": [\n"
            + "  { \"name\": \"default\", \"attachments\": {} },\n"
            + "  { \"name\": \"S\", \"bones\": [ \"b\" ], \"transform\": [ \"c\" ] }\n"
            + "]\n"
            + "}\n";

    @Test(timeout = 300000)
    public void duplicatedSkeletonKeepsTheSkinsConstraintsAndTheyAreActive() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        SkeletonModel source = GuiJsonImport.intoNewProject(JSON, "dup_skin_constraints");
        SkinModel sourceSkin = GuiApp.ui(() -> {
            for (SkinModel skin : source.skins) if (skin.name.equals("S")) return skin;
            return null;
        });
        TransformConstraintModel sourceConstraint = GuiApp.ui(() -> source.findTransformConstraint("c"));
        assertNotNull("skin S", sourceSkin);
        assertNotNull("constraint c", sourceConstraint);
        assertTrue("the source skin lists c", GuiApp.ui(() -> sourceSkin.constraints.contains(sourceConstraint, true)));

        SkeletonModel copy = GuiApp.ui(() -> {
            EditorGlobals.tree.propertyPanels.skeletonPropertyPanel.setSkeletonModel(source);
            EditorGlobals.tree.propertyPanels.skeletonPropertyPanel.onDuplicate();
            for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) if (skeleton != source) return skeleton;
            return null;
        });
        GuiApp.settle();
        assertNotNull("the duplicated skeleton", copy);
        SkinModel copySkin = GuiApp.ui(() -> {
            for (SkinModel skin : copy.skins) if (skin.name.equals("S")) return skin;
            return null;
        });
        TransformConstraintModel copyConstraint = GuiApp.ui(() -> copy.findTransformConstraint("c"));
        assertNotNull("skin S in the copy", copySkin);
        assertNotNull("constraint c in the copy", copyConstraint);
        assertTrue("the copy's constraint is a new object", copyConstraint != sourceConstraint);
        assertTrue("c'.skins lists S' (the copy's own skin)", GuiApp.ui(() -> copyConstraint.skins.contains(copySkin, true)));
        assertTrue("S'.constraints lists c' (" + GuiApp.ui(() -> copySkin.constraints.toString()) + ")", GuiApp.ui(() -> copySkin.constraints.contains(copyConstraint, true)));

        // With S' the active skin the constraint that belongs to it is active.
        GuiApp.ui(() -> {
            copy.setSkinActive(copySkin, true, false);
            copy.updateRuntimeSkeleton(false, true);
            return null;
        });
        assertSame("S' is the copy's active skin", copySkin, GuiApp.ui(() -> copy.skin));
        assertTrue("c' is active while S' is the active skin", GuiApp.ui(() -> copyConstraint.active));
    }
}
