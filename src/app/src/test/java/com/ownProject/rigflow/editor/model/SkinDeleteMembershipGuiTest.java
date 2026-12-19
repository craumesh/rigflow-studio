package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that deleting a skin leaves it in the skins list of the bones and constraints that
 * belonged to it. A bone or constraint that was only in that skin then stays "skin dependent" and is never active again (no other skin
 * has it), and the dead skin is written to the project and to the export ("skin": true).
 * <p>
 * The skeleton (imported through Import Data) has the bone "b" and the transform constraint "c", both only in the skin "S"; the skin
 * "other" has neither. The skin is deleted the way the tree's Delete does it: a new undo group, SkinModel.delete, then the trees are rebuilt.
 * Expected after the delete: S is in neither b.skins nor c.skins, so b and c belong to no skin and are active (whichever skin is active,
 * or none); one undo brings S back to the skeleton, to b.skins and to c.skins. A project file whose bone and constraint still list a skin
 * that the skeleton does not have (what the old delete saved) loads with that skin removed from both lists.
 */
public class SkinDeleteMembershipGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"skin_delete\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"b\", \"parent\": \"root\", \"x\": 30 }, { \"name\": \"t\", \"parent\": \"root\", \"y\": 40 } ],\n"
            + "\"slots\": [ { \"name\": \"s\", \"bone\": \"root\" } ],\n"
            + "\"transform\": [ { \"name\": \"c\", \"bones\": [ \"b\" ], \"target\": \"t\" } ],\n"
            + "\"skins\": [\n"
            + "  { \"name\": \"default\", \"attachments\": {} },\n"
            + "  { \"name\": \"S\", \"bones\": [ \"b\" ], \"transform\": [ \"c\" ] },\n"
            + "  { \"name\": \"other\" }\n"
            + "]\n"
            + "}\n";

    private SkeletonModel skeleton;
    private SkinModel skinS, other;
    private BoneModel b;
    private TransformConstraintModel c;

    private void build() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        skeleton = GuiJsonImport.intoNewProject(JSON, "skin_delete");
        skinS = GuiApp.ui(() -> skin("S"));
        other = GuiApp.ui(() -> skin("other"));
        b = GuiApp.ui(() -> skeleton.findBone("b"));
        c = GuiApp.ui(() -> skeleton.findTransformConstraint("c"));
        assertNotNull("skin S", skinS);
        assertNotNull("skin other", other);
        assertNotNull("bone b", b);
        assertNotNull("constraint c", c);
        // The import itself builds the two-way membership (what the test starts from).
        assertTrue("b is in S", GuiApp.ui(() -> b.skins.contains(skinS, true) && skinS.bones.contains(b, true)));
        assertTrue("c is in S", GuiApp.ui(() -> c.skins.contains(skinS, true) && skinS.constraints.contains(c, true)));
        assertEquals("b is in one skin", 1L, (long)(int)GuiApp.ui(() -> b.skins.size));
        assertEquals("c is in one skin", 1L, (long)(int)GuiApp.ui(() -> c.skins.size));
        // Not hiding skin bones in the viewport would make every bone active, whatever its skins.
        assertTrue("the preference that hides inactive skin bones is on", GuiApp.ui(() -> EditorGlobals.prefs.hideSkinBones));
    }

    private SkinModel skin(String name) {
        for (SkinModel skin : skeleton.skins) if (skin.name.equals(name)) return skin;
        return null;
    }

    /** The tree's Delete for a skin (DeleteSkinsConfirmDialog.onResult): a new undo group, SkinModel.delete, the trees rebuilt. */
    private void deleteSkinLikeTheTree(SkinModel skin) {
        GuiApp.ui(() -> {
            UndoManager.beginGroup();
            skin.delete();
            EditorGlobals.tree.rebuildAllTrees(true);
            return null;
        });
        GuiApp.settle();
    }

    private void assertNoDeadSkinReferences(String when) {
        assertFalse(when + ": the skeleton still lists S", GuiApp.ui(() -> skeleton.skins.contains(skinS, true)));
        assertFalse(when + ": b.skins still has the deleted skin S (" + GuiApp.ui(() -> b.skins.toString()) + ")", GuiApp.ui(() -> b.skins.contains(skinS, true)));
        assertFalse(when + ": c.skins still has the deleted skin S (" + GuiApp.ui(() -> c.skins.toString()) + ")", GuiApp.ui(() -> c.skins.contains(skinS, true)));
    }

    private void assertBoneAndConstraintActive(String when) {
        GuiApp.ui(() -> {
            skeleton.updateRuntimeSkeleton(false, true);
            return null;
        });
        assertFalse(when + ": b is still skin dependent", GuiApp.ui(() -> b.skinDependent));
        assertTrue(when + ": b is active", GuiApp.ui(() -> b.active));
        assertTrue(when + ": c is active", GuiApp.ui(() -> c.active));
    }

    /** Another skin is the active one when S is deleted. */
    @Test(timeout = 300000)
    public void deletedSkinLeavesBoneAndConstraintActiveWhileAnotherSkinIsActive() throws Exception {
        build();
        GuiApp.ui(() -> {
            skeleton.setSkinActive(other, true, false);
            return null;
        });
        deleteSkinLikeTheTree(skinS);
        assertNoDeadSkinReferences("another skin active");
        assertBoneAndConstraintActive("another skin active");
        assertSame("the other skin is still the active one", other, GuiApp.ui(() -> skeleton.skin));
    }

    /** No skin is active when S is deleted. */
    @Test(timeout = 300000)
    public void deletedSkinLeavesBoneAndConstraintActiveWhileNoSkinIsActive() throws Exception {
        build();
        GuiApp.ui(() -> {
            skeleton.setSkinActive(skinS, false, false);
            skeleton.skin = null;
            return null;
        });
        deleteSkinLikeTheTree(skinS);
        assertNoDeadSkinReferences("no skin active");
        assertBoneAndConstraintActive("no skin active");
        assertNull("no skin is active", GuiApp.ui(() -> skeleton.skin));
    }

    /** One undo takes the delete back: the skin and its two-way membership. */
    @Test(timeout = 300000)
    public void undoOfTheDeleteBringsTheSkinAndItsMembersBack() throws Exception {
        build();
        GuiApp.ui(() -> {
            skeleton.setSkinActive(other, true, false);
            return null;
        });
        deleteSkinLikeTheTree(skinS);
        assertNoDeadSkinReferences("after the delete");
        GuiApp.ui(() -> {
            UndoManager.undo();
            return null;
        });
        GuiApp.settle();
        assertTrue("undo: the skeleton lists S again", GuiApp.ui(() -> skeleton.skins.contains(skinS, true)));
        assertTrue("undo: b.skins has S again", GuiApp.ui(() -> b.skins.contains(skinS, true)));
        assertTrue("undo: c.skins has S again", GuiApp.ui(() -> c.skins.contains(skinS, true)));
        assertTrue("undo: S has b again", GuiApp.ui(() -> skinS.bones.contains(b, true)));
        assertTrue("undo: S has c again", GuiApp.ui(() -> skinS.constraints.contains(c, true)));
    }

    /**
     * A project saved while the bone and the constraint list a skin that the skeleton does not have (the state the old delete left): the
     * state is made directly, so the test does not depend on the delete. The skin is taken out of the skeleton's list and its folder only.
     */
    @Test(timeout = 300000)
    public void loadingAProjectWhoseBoneAndConstraintListADeletedSkinDropsIt() throws Exception {
        build();
        GuiApp.ui(() -> {
            skeleton.skins.removeValue(skinS, true);
            skinS.folder.removeItem(skinS);
            if (skeleton.skin == skinS) skeleton.skin = null;
            return null;
        });
        assertTrue("the saved state: b still lists S", GuiApp.ui(() -> b.skins.contains(skinS, true)));
        assertTrue("the saved state: c still lists S", GuiApp.ui(() -> c.skins.contains(skinS, true)));
        assertFalse("the saved state: the skeleton does not list S", GuiApp.ui(() -> skeleton.skins.contains(skinS, true)));
        File dir = Files.createTempDirectory("rigflow-skin-delete").toFile();
        File file = new File(dir, "dead-skin.rigflow");
        Cleanup.run(() -> {
            boolean saved = GuiApp.ui(() -> EditorGlobals.editor.projectIO.saveProject(EditorGlobals.editor.project, new FileHandle(file), false));
            assertTrue("the project is saved", saved && file.isFile());
            Project loaded = GuiApp.ui(() -> new ProjectIO().loadProject(new FileHandle(file)));
            SkeletonModel loadedSkeleton = GuiApp.ui(() -> {
                for (SkeletonModel s : loaded.skeletons) if (s.name.equals("skin_delete")) return s;
                return null;
            });
            assertNotNull("the loaded skeleton", loadedSkeleton);
            BoneModel loadedBone = GuiApp.ui(() -> loadedSkeleton.findBone("b"));
            TransformConstraintModel loadedConstraint = GuiApp.ui(() -> loadedSkeleton.findTransformConstraint("c"));
            assertNotNull("the loaded bone b", loadedBone);
            assertNotNull("the loaded constraint c", loadedConstraint);
            assertEquals("the loaded skeleton has no skin S", 0L, (long)GuiApp.ui(() -> {
                long count = 0;
                for (SkinModel skin : loadedSkeleton.skins) if (skin.name.equals("S")) ++count;
                return count;
            }));
            assertEquals("the loaded bone b lists no skin (" + GuiApp.ui(() -> loadedBone.skins.toString()) + ")", 0L, (long)(int)GuiApp.ui(() -> loadedBone.skins.size));
            assertEquals("the loaded constraint c lists no skin (" + GuiApp.ui(() -> loadedConstraint.skins.toString()) + ")", 0L, (long)(int)GuiApp.ui(() -> loadedConstraint.skins.size));
        }, () -> TestFixtures.deleteRecursively(dir));
    }
}
