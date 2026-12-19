package com.ownProject.rigflow.editor.importer;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies Import Data into an existing skeleton with Existing attachments: Ignore throws when the
 * source has a linked mesh. The loops that copy attachments skip a source mesh the target has already, so it is not among the meshes of the
 * copy, and the loop for linked meshes (which does not look for an existing attachment either) copies the linked mesh into the target before it
 * looks its parent up and throws "Source mesh not found". With the linked mesh in the target too, Ignore would also put a second one with
 * the same name there.
 * <p>
 * Every test builds the target skeleton "target" from a JSON file (Import Data into a new project) and then imports a second JSON file into it
 * through the dialog (Import into an existing skeleton, "New project" off). The source has the slot s1 with the mesh "m" and the linked mesh "lm"
 * (parent "m") in the default skin, and, in the full source, the skin "alt" with the placeholder "ph" that holds the linked mesh "lm-alt" (parent "m").
 * "Count" below counts every attachment of that name in the skeleton's attachments and in the skins' attachments, one for an attachment that is in both.
 * <ul>
 * <li>(a) Ignore, the target has "m" only: no error window, "lm" is added with the target's own "m" as its parent;</li>
 * <li>(a2) the same with the full source: "lm-alt" is in the skin "alt" with the target's "m" as its parent;</li>
 * <li>(b) Ignore, the target is the full source (it has "m", "lm", "lm-alt"): count of "lm" and of "lm-alt" is 1, and they are the ones that were there;</li>
 * <li>(c) Replace, the target is the full source: no error window, count 1 for "m", "lm" and "lm-alt", "m" is the new one, and so is the parent of both;</li>
 * <li>(d) Ignore, the target has a region "m" where the source has the mesh: no error window, no "lm" in the target, the region is still there, and
 * the warnings window has one line "Linked mesh skipped, parent mesh not found: ..." (build/screenshots/linked-mesh-merge-d-warnings.png).</li>
 * </ul>
 */
public class LinkedMeshMergeGuiTest {
    private static final String HEAD = "{\n"
            + "\"skeleton\": { \"hash\": \"linked_mesh_merge\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"s1\", \"bone\": \"root\" } ],\n"
            + "\"skins\": [\n";
    private static final String MESH = "{ \"type\": \"mesh\", \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ], \"triangles\": [ 0, 1, 2, 0, 2, 3 ],\n"
            + "      \"vertices\": [ -8, -8, 8, -8, 8, 8, -8, 8 ], \"hull\": 4, \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 16, \"height\": 16 }";
    private static final String TAIL = "\n]\n}\n";

    /** The default skin with the mesh m. */
    private static final String MESH_ONLY = HEAD + "  { \"name\": \"default\", \"attachments\": { \"s1\": { \"m\": " + MESH + " } } }" + TAIL;
    /** The default skin with the mesh m and its linked mesh lm. */
    private static final String WITH_LINKED = HEAD + "  { \"name\": \"default\", \"attachments\": { \"s1\": { \"m\": " + MESH + ",\n"
            + "      \"lm\": { \"type\": \"linkedmesh\", \"parent\": \"m\" } } } }" + TAIL;
    /** WITH_LINKED and a skin alt whose placeholder ph holds the linked mesh lm-alt of m. */
    private static final String FULL = HEAD + "  { \"name\": \"default\", \"attachments\": { \"s1\": { \"m\": " + MESH + ",\n"
            + "      \"lm\": { \"type\": \"linkedmesh\", \"parent\": \"m\" } } } },\n"
            + "  { \"name\": \"alt\", \"attachments\": { \"s1\": { \"ph\": { \"type\": \"linkedmesh\", \"name\": \"lm-alt\", \"parent\": \"m\" } } } }" + TAIL;
    /** A region where the other files have the mesh m. */
    private static final String REGION_M = HEAD + "  { \"name\": \"default\", \"attachments\": { \"s1\": { \"m\": { \"width\": 10, \"height\": 10 } } } }" + TAIL;

    /** A project with the skeleton "target" built from the JSON text (Import Data, new project). Returns the skeleton. */
    private static SkeletonModel targetFrom(File dir, String json) throws Exception {
        GuiApp.startEditing();
        ImportDialogDriver.closeDialogs();
        ImportDialogDriver.resetUndoState();
        GuiApp.newProject();
        File file = new File(dir, "target.json");
        ImportDialogDriver.write(file, json);
        ImportDataDialog dialog = ImportDialogDriver.open();
        ImportDialogDriver.chooseFileIntoNewProject(dialog, file, "target");
        ImportDialogDriver.pressImport(dialog);
        List<String> titles = ImportDialogDriver.openDialogTitles();
        assertFalse("building the target skeleton: an error window is open, dialogs " + titles + ", skeletons " + ImportDialogDriver.skeletonNames(), titles.contains(ImportDialogDriver.ERROR_TITLE));
        ImportDialogDriver.closeDialogs();
        SkeletonModel target = GuiApp.ui(() -> {
            for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) if (skeleton.name.equals("target")) return skeleton;
            return null;
        });
        assertNotNull("the skeleton target after Import Data (skeletons " + ImportDialogDriver.skeletonNames() + ", dialogs right after the import " + titles + ")", target);
        return target;
    }

    /** Imports the JSON text into the target skeleton through the dialog (Ignore or Replace). */
    private static void importInto(File dir, SkeletonModel target, String json, boolean replace) throws Exception {
        File file = new File(dir, "source.json");
        ImportDialogDriver.write(file, json);
        ImportDataDialog dialog = ImportDialogDriver.open();
        ImportDialogDriver.chooseFileIntoExistingSkeleton(dialog, file, target, replace);
        ImportDialogDriver.pressImport(dialog);
    }

    private static SlotModel slot(SkeletonModel skeleton) {
        return GuiApp.ui(() -> {
            for (SlotModel slot : skeleton.slots) if (slot.name.equals("s1")) return slot;
            return null;
        });
    }

    /** The attachment of the default skin with this name in the slot s1. */
    private static AttachmentModel defaultSkinAttachment(SkeletonModel skeleton, String name) {
        return GuiApp.ui(() -> skeleton.findAttachmentModel(slot(skeleton), name));
    }

    private static MeshAttachmentModel onlyMeshNamed(SkeletonModel skeleton, String name) {
        List<AttachmentModel> found = ImportDialogDriver.attachmentsNamed(skeleton, name);
        assertEquals("count of the attachments named " + name + " in the target: " + found, 1, found.size());
        assertTrue("the attachment " + name + " is a mesh: " + found.get(0), found.get(0) instanceof MeshAttachmentModel);
        return (MeshAttachmentModel)found.get(0);
    }

    private interface DirAction {
        void run(File dir) throws Exception;
    }

    private static void runWithCleanup(String prefix, DirAction body) throws Exception {
        File dir = TestFixtures.tempDir(prefix);
        Cleanup.run(
                () -> body.run(dir),
                ImportDialogDriver::resetUndoState,
                ImportDialogDriver::restoreDefaults,
                GuiApp::newProject,
                () -> TestFixtures.deleteRecursively(dir));
    }

    @Test(timeout = 300000)
    public void ignoreAddsTheLinkedMeshToTheParentThatIsInTheTarget() throws Exception {
        runWithCleanup("rigflow-linked-mesh-a", dir -> {
            SkeletonModel target = targetFrom(dir, MESH_ONLY);
            AttachmentModel parent = defaultSkinAttachment(target, "m");
            assertTrue("premise: the target has the mesh m", parent instanceof MeshAttachmentModel);

            importInto(dir, target, WITH_LINKED, false);

            ImportDialogDriver.assertNoErrorWindow("Ignore, the target has m only");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            assertSame("the mesh m of the target is still the one that was there", parent, defaultSkinAttachment(target, "m"));
            MeshAttachmentModel linked = onlyMeshNamed(target, "lm");
            assertTrue("lm is a linked mesh", GuiApp.ui(linked::isLinkedMesh));
            assertSame("parent of the new linked mesh lm", parent, GuiApp.ui(() -> linked.parentMesh));
            GuiApp.screenshot("linked-mesh-merge-a-imported");
        });
    }

    @Test(timeout = 300000)
    public void ignoreAddsThePlaceholderLinkedMeshToTheParentThatIsInTheTarget() throws Exception {
        runWithCleanup("rigflow-linked-mesh-a2", dir -> {
            SkeletonModel target = targetFrom(dir, MESH_ONLY);
            AttachmentModel parent = defaultSkinAttachment(target, "m");
            assertTrue("premise: the target has the mesh m", parent instanceof MeshAttachmentModel);

            importInto(dir, target, FULL, false);

            ImportDialogDriver.assertNoErrorWindow("Ignore, the target has m only, the source has a skin with a linked mesh");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            assertSame("the mesh m of the target is still the one that was there", parent, defaultSkinAttachment(target, "m"));
            assertSame("parent of the new linked mesh lm", parent, GuiApp.ui(() -> onlyMeshNamed(target, "lm").parentMesh));
            MeshAttachmentModel inSkin = onlyMeshNamed(target, "lm-alt");
            assertNotNull("lm-alt is in a skin", GuiApp.ui(() -> inSkin.skin));
            assertEquals("skin of lm-alt", "alt", GuiApp.ui(() -> inSkin.skin.name));
            assertEquals("placeholder of lm-alt", "ph", GuiApp.ui(() -> inSkin.skinPlaceholder.name));
            assertSame("parent of the new linked mesh lm-alt", parent, GuiApp.ui(() -> inSkin.parentMesh));
        });
    }

    @Test(timeout = 300000)
    public void ignoreDoesNotAddASecondLinkedMeshThatTheTargetHas() throws Exception {
        runWithCleanup("rigflow-linked-mesh-b", dir -> {
            SkeletonModel target = targetFrom(dir, FULL);
            AttachmentModel parent = defaultSkinAttachment(target, "m");
            MeshAttachmentModel linked = onlyMeshNamed(target, "lm");
            MeshAttachmentModel inSkin = onlyMeshNamed(target, "lm-alt");
            assertEquals("premise: skin of lm-alt in the target built from the full source", "alt", GuiApp.ui(() -> inSkin.skin.name));
            assertEquals("premise: placeholder of lm-alt in the target built from the full source", "ph", GuiApp.ui(() -> inSkin.skinPlaceholder.name));
            assertSame("premise: parent of lm-alt in the target built from the full source", parent, GuiApp.ui(() -> inSkin.parentMesh));
            int attachmentsBefore = GuiApp.ui(() -> target.attachments.size);

            importInto(dir, target, FULL, false);

            ImportDialogDriver.assertNoErrorWindow("Ignore, the target has m, lm and lm-alt");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            assertSame("count of lm is 1, and it is the one that was there", linked, onlyMeshNamed(target, "lm"));
            assertSame("count of lm-alt is 1, and it is the one that was there", inSkin, onlyMeshNamed(target, "lm-alt"));
            assertSame("the mesh m of the target is still the one that was there", parent, defaultSkinAttachment(target, "m"));
            assertEquals("attachments of the target after the import", attachmentsBefore, (long)GuiApp.ui(() -> target.attachments.size));
        });
    }

    @Test(timeout = 300000)
    public void replaceMakesTheNewMeshTheParentOfTheLinkedMeshes() throws Exception {
        runWithCleanup("rigflow-linked-mesh-c", dir -> {
            SkeletonModel target = targetFrom(dir, FULL);
            AttachmentModel oldParent = defaultSkinAttachment(target, "m");
            assertTrue("premise: the target has the mesh m", oldParent instanceof MeshAttachmentModel);

            importInto(dir, target, FULL, true);

            ImportDialogDriver.assertNoErrorWindow("Replace");
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            MeshAttachmentModel newParent = onlyMeshNamed(target, "m");
            assertTrue("the mesh m was replaced by the one of the source", newParent != oldParent);
            MeshAttachmentModel linked = onlyMeshNamed(target, "lm");
            MeshAttachmentModel inSkin = onlyMeshNamed(target, "lm-alt");
            assertSame("parent of lm after Replace", newParent, GuiApp.ui(() -> linked.parentMesh));
            assertSame("parent of lm-alt after Replace", newParent, GuiApp.ui(() -> inSkin.parentMesh));
        });
    }

    @Test(timeout = 300000)
    public void ignoreSkipsALinkedMeshWhoseParentSlotHoldsAnotherKindOfAttachment() throws Exception {
        runWithCleanup("rigflow-linked-mesh-d", dir -> {
            SkeletonModel target = targetFrom(dir, REGION_M);
            AttachmentModel region = defaultSkinAttachment(target, "m");
            assertTrue("premise: the target has a region m", region instanceof RegionAttachmentModel);
            int attachmentsBefore = GuiApp.ui(() -> target.attachments.size);

            importInto(dir, target, WITH_LINKED, false);

            GuiApp.screenshot("linked-mesh-merge-d-warnings");
            List<String> titles = ImportDialogDriver.openDialogTitles();
            assertFalse("Ignore, the target has a region m: an error window is open, dialogs " + titles, titles.contains(ImportDialogDriver.ERROR_TITLE));
            GuiApp.checkErrors();
            assertFalse("undo batching is off after the import", ImportDialogDriver.isBatching());
            assertEquals("lm attachments in the target (the attachments and the skins' attachments)", 0, ImportDialogDriver.attachmentsNamed(target, "lm").size());
            assertSame("the region m of the target is still there", region, defaultSkinAttachment(target, "m"));
            assertEquals("attachments of the target after the import", attachmentsBefore, (long)GuiApp.ui(() -> target.attachments.size));

            EditorDialog warnings = ImportDialogDriver.dialogTitled(ImportDialogDriver.WARNINGS_TITLE);
            assertNotNull("the warnings window (dialogs " + titles + ")", warnings);
            String text = ImportDialogDriver.textOf(warnings);
            int lines = 0;
            for (String line : text.split("\n")) if (line.contains("Linked mesh skipped, parent mesh not found")) lines++;
            assertEquals("lines \"Linked mesh skipped, parent mesh not found\" in the warnings window:\n" + text, 1, lines);
        });
    }
}
