package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.importer.ImportDataDialog;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that dropping a skin placeholder that has a linked mesh onto another slot
 * throws a ClassCastException (TreeHierarchyEditHelper.moveAttachment keeps the linked meshes' slots and skins in two
 * lists and casts them the wrong way round when it puts them back) after part of the move is already done.
 * <p>
 * The skeleton (imported through Import Data, as ImportDataGuiTest does) has slots s1 and s2, a mesh "p" in the default
 * skin of s1, and in the skin "alt" the placeholder "m" holding the linked mesh "m-alt" of "p". The placeholder is
 * dropped on slot s2 through the tree's own drop target (the Target the tree registers in the editor's DragAndDrop): its
 * drag(...) is what the hover calls and must allow the drop (it also sets the drop target node), then its drop(...) is what the
 * mouse release calls (TreeHierarchyEditHelper.performDrop). Expected: the hover allows the drop, no exception, the placeholder
 * and its linked mesh (still in the skin "alt", still named "m-alt", still attached to the placeholder) are in s2.
 */
public class PlaceholderLinkedMeshDropGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"placeholder_drop\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"s1\", \"bone\": \"root\" }, { \"name\": \"s2\", \"bone\": \"root\" } ],\n"
            + "\"skins\": [\n"
            + "  { \"name\": \"default\", \"attachments\": { \"s1\": { \"p\": { \"type\": \"mesh\", \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ],\n"
            + "      \"triangles\": [ 0, 1, 2, 0, 2, 3 ], \"vertices\": [ -8, -8, 8, -8, 8, 8, -8, 8 ], \"hull\": 4,\n"
            + "      \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 16, \"height\": 16 } } } },\n"
            + "  { \"name\": \"alt\", \"attachments\": { \"s1\": { \"m\": { \"type\": \"linkedmesh\", \"name\": \"m-alt\", \"parent\": \"p\" } } } }\n"
            + "]\n"
            + "}\n";

    private static void importSkeleton() throws Exception {
        File folder = Files.createTempDirectory("rigflow-placeholder-drop").toFile();
        File file = new File(folder, "linked.json");
        Cleanup.run(() -> importFrom(file), () -> GuiProjectFixture.forgetRecent(RecentPathType.importDataFile, false, file),
                () -> TestFixtures.deleteRecursively(folder));
    }

    private static void importFrom(File file) throws Exception {
        Files.write(file.toPath(), JSON.getBytes(StandardCharsets.UTF_8));
        GuiApp.menuItem("Import Data...");
        GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog);
        ImportDataDialog dialog = (ImportDataDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        if (!GuiApp.ui(dialog.fileRadio::isChecked)) GuiApp.click(dialog.fileRadio);
        GuiApp.replaceText(dialog.filePathField, file.getAbsolutePath());
        GuiApp.replaceText(dialog.skeletonNameField, "linked");
        GuiApp.clickButton("Import");
        GuiApp.waitFor("the imported skeleton", 60000, () -> !EditorGlobals.ui.isDialogOpen() && EditorGlobals.editor.project.skeletons.size >= 1
                && "linked".equals(((SkeletonModel)EditorGlobals.editor.project.skeletons.peek()).name));
        GuiApp.settle();
    }

    private static SlotModel slot(SkeletonModel skeleton, String name) {
        for (SlotModel slot : skeleton.slots) if (slot.name.equals(name)) return slot;
        return null;
    }

    @Test(timeout = 300000)
    public void droppingAPlaceholderWithALinkedMeshOnAnotherSlot() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        importSkeleton();
        SkeletonModel skeleton = GuiApp.ui(() -> (SkeletonModel)EditorGlobals.editor.project.skeletons.peek());
        SlotModel s1 = slot(skeleton, "s1"), s2 = slot(skeleton, "s2");
        assertNotNull("slot s1", s1);
        assertNotNull("slot s2", s2);
        SkinModel alt = GuiApp.ui(() -> {
            for (SkinModel skin : skeleton.skins) if (skin.name.equals("alt")) return skin;
            return null;
        });
        assertNotNull("skin alt", alt);
        SkinPlaceholderModel placeholder = GuiApp.ui(() -> {
            for (AttachmentModel a : skeleton.attachments) if (a instanceof SkinPlaceholderModel && a.name.equals("m")) return (SkinPlaceholderModel)a;
            return null;
        });
        assertNotNull("placeholder m", placeholder);
        MeshAttachmentModel linked = GuiApp.ui(() -> {
            for (AttachmentModel a : skeleton.attachments)
                if (a instanceof MeshAttachmentModel && a.skinPlaceholder == placeholder && ((MeshAttachmentModel)a).isLinkedMesh()) return (MeshAttachmentModel)a;
            return null;
        });
        assertNotNull("the linked mesh of the placeholder (as imported)", linked);
        assertEquals("linked mesh name before", "m-alt", GuiApp.ui(() -> linked.name));
        assertSame("linked mesh skin before", alt, GuiApp.ui(() -> linked.skin));
        assertSame("placeholder slot before", s1, GuiApp.ui(() -> placeholder.slot));

        // The tree shows the row of slot s2 (every parent expanded, laid out), so the drag can hover it.
        GuiApp.ui(() -> {
            for (Tree.Node parent = s2.getItemTreeNode(false).getParent(); parent != null; parent = parent.getParent()) parent.setExpanded(true);
            return null;
        });
        GuiApp.settle();

        TreeHierarchyEditHelper helper = GuiApp.ui(() -> EditorGlobals.tree.treeHierarchyHelper);
        Array<Target> targets = GuiApp.getField(GuiApp.ui(() -> EditorGlobals.ui.dragAndDrop), "targets");
        // The drop target of the tree, as the tree registered it (the viewport has a target of its own): what the hover calls.
        Target treeTarget = GuiApp.ui(() -> {
            for (Target target : targets) if (target.getActor() == helper.selectionHistory) return target;
            return null;
        });
        assertNotNull("the tree's drop target in the editor's DragAndDrop", treeTarget);
        Source treeSource = new Source(GuiApp.ui(() -> helper.selectionHistory)) {
            @Override
            public Payload dragStart(InputEvent event, float x, float y, int pointer) {
                return null;
            }
        };
        Payload payload = new Payload();
        Array<ItemTreeNode> draggedNodes = new Array<>();
        draggedNodes.add(GuiApp.ui(() -> placeholder.getItemTreeNode(false)));
        payload.setObject(draggedNodes);
        payload.setDragActor(new Actor());
        // The hover over the row of s2: the y of that row in the tree (the tree maps it back to its node).
        float hoverY = GuiApp.ui(() -> {
            Actor row = s2.getItemTreeNode(false).getActor();
            return row.getY() + row.getHeight() / 2;
        });
        assertSame("the point over the row of s2 is the node of s2 in the tree", GuiApp.ui(() -> s2.getItemTreeNode(false)), GuiApp.ui(() -> helper.selectionHistory.getNodeAt(hoverY)));
        // During the drag the tree asks the target whether this drop is allowed (and it sets the drop target node); the drop is made
        // only if it says yes. If it said no, the drop below could not be reached with the mouse.
        assertTrue("the tree's drop target allows dropping the placeholder on slot s2 while dragging", GuiApp.ui(() -> treeTarget.drag(treeSource, payload, 10, hoverY, 0)));

        String error = GuiApp.ui(() -> {
            try {
                treeTarget.drop(treeSource, payload, 10, hoverY, 0); // what the mouse release calls: performDrop for the dragged nodes
                return null;
            } catch (Throwable t) {
                UndoManager.setBatching(false); // performDrop leaves the batch open when it throws
                return t.toString() + (t.getStackTrace().length > 0 ? " at " + t.getStackTrace()[0] : "");
            }
        });
        assertNull("dropping the placeholder on slot s2 threw", error);
        GuiApp.settle();
        GuiApp.checkErrors();
        assertSame("the placeholder is in s2", s2, GuiApp.ui(() -> placeholder.slot));
        assertSame("the linked mesh is in s2", s2, GuiApp.ui(() -> linked.slot));
        assertEquals("the linked mesh keeps its name", "m-alt", GuiApp.ui(() -> linked.name));
        assertSame("the linked mesh keeps its skin", alt, GuiApp.ui(() -> linked.skin));
        assertSame("the linked mesh still belongs to the placeholder", placeholder, GuiApp.ui(() -> linked.skinPlaceholder));
    }
}
