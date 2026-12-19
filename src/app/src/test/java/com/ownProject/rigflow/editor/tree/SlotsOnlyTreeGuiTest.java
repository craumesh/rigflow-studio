package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.importer.ImportDataDialog;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuItemButton;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.TestFixtures;
import com.ownProject.rigflow.test.Test;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that with the tree filter set to slots only (bones off), rebuilding the
 * tree throws a ClassCastException (TreePanel's sort comparator casts the Slots node values, DrawOrderEntryModels, to
 * NamedItem) and leaves the tree marked as rebuilding.
 * <p>
 * An imported skeleton has the slots a, b, c (drawn in that order). The bones button of the tree's filter menu is
 * unchecked and the filter switched on exactly as the filter menu's own update does (the checked items go into
 * prefs.treeFilters, then TreeFilterPanel.onFilterChanged rebuilds all trees). Expected: no exception, and the
 * "Slots" node lists c, b, a, the slot drawn last first. (slotsOnlyFilterRebuildsTheTree)
 * <p>
 * slotsOnlyTreeSortsAttachmentsByName: the sort no longer skips the slot nodes' own children. A skeleton whose slot "a"
 * holds the mesh attachments "b" and "a" is shown with bones filtered out. The import keeps the attachments in name order,
 * so the test puts b before a in the skeleton's attachment list before each rebuild. The attachment nodes under the slot
 * node "a" are expected in the order a, b. After the filter is set back to bones and slots, the attachments under the slot
 * "a" are expected in the same order.
 */
public class SlotsOnlyTreeGuiTest {
    private static final String JSON = "{\n"
            + "\"skeleton\": { \"hash\": \"slots_only\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"a\", \"bone\": \"root\" }, { \"name\": \"b\", \"bone\": \"root\" }, { \"name\": \"c\", \"bone\": \"root\" } ]\n"
            + "}\n";

    /** Slot "a" holds the mesh attachments "b" and "a", listed in that order, so a sorted tree differs from the file order. */
    private static final String JSON_WITH_ATTACHMENTS = "{\n"
            + "\"skeleton\": { \"hash\": \"slots_only_b\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n"
            + "\"slots\": [ { \"name\": \"a\", \"bone\": \"root\" }, { \"name\": \"b\", \"bone\": \"root\" } ],\n"
            + "\"skins\": [ { \"name\": \"default\", \"attachments\": { \"a\": {\n"
            + "  \"b\": { \"type\": \"mesh\", \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ], \"triangles\": [ 0, 1, 2, 0, 2, 3 ], \"vertices\": [ -8, -8, 8, -8, 8, 8, -8, 8 ],\n"
            + "      \"hull\": 4, \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 16, \"height\": 16 },\n"
            + "  \"a\": { \"type\": \"mesh\", \"uvs\": [ 0, 0, 1, 0, 1, 1, 0, 1 ], \"triangles\": [ 0, 1, 2, 0, 2, 3 ], \"vertices\": [ -8, -8, 8, -8, 8, 8, -8, 8 ],\n"
            + "      \"hull\": 4, \"edges\": [ 0, 2, 2, 4, 4, 6, 6, 0 ], \"width\": 16, \"height\": 16 } } } } ]\n"
            + "}\n";

    private static void importSkeleton() throws Exception {
        importSkeleton(JSON, "slots");
    }

    private static void importSkeleton(String json, String skeletonName) throws Exception {
        File folder = Files.createTempDirectory("rigflow-slots-tree").toFile();
        File file = new File(folder, skeletonName + ".json");
        Cleanup.run(() -> importFrom(file, json, skeletonName), () -> GuiProjectFixture.forgetRecent(RecentPathType.importDataFile, false, file),
                () -> TestFixtures.deleteRecursively(folder));
    }

    private static void importFrom(File file, String json, String skeletonName) throws Exception {
        Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
        GuiApp.menuItem("Import Data...");
        GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog);
        ImportDataDialog dialog = (ImportDataDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        if (!GuiApp.ui(dialog.fileRadio::isChecked)) GuiApp.click(dialog.fileRadio);
        GuiApp.replaceText(dialog.filePathField, file.getAbsolutePath());
        GuiApp.replaceText(dialog.skeletonNameField, skeletonName);
        GuiApp.clickButton("Import");
        GuiApp.waitFor("the imported skeleton", 60000, () -> !EditorGlobals.ui.isDialogOpen() && EditorGlobals.editor.project.skeletons.size >= 1
                && skeletonName.equals(((SkeletonModel)EditorGlobals.editor.project.skeletons.peek()).name));
        GuiApp.settle();
    }

    /** Rebuilding the tree with the bones filtered out does not throw, and the Slots node lists the slots last drawn first. */
    @Test(timeout = 300000)
    public void slotsOnlyFilterRebuildsTheTree() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        importSkeleton();
        SkeletonModel skeleton = GuiApp.ui(() -> (SkeletonModel)EditorGlobals.editor.project.skeletons.peek());
        TreeFilterPanel filter = GuiApp.ui(() -> EditorGlobals.tree.treeFilterPanel);
        boolean filterWasOn = GuiApp.ui(() -> filter.filterButton.isChecked());
        boolean bonesWasOn = GuiApp.ui(() -> filter.bonesButton.isChecked());
        String[] treeFiltersWas = GuiApp.ui(() -> EditorGlobals.prefs.treeFilters.toArray(String.class));
        Cleanup.run(() -> {
            String error = GuiApp.ui(() -> {
                filter.bonesButton.setProgrammaticChangeEvents(false);
                filter.bonesButton.setChecked(false);
                filter.bonesButton.setProgrammaticChangeEvents(true);
                filter.filterButton.setChecked(true);
                Array<String> selected = EditorGlobals.prefs.treeFilters;
                selected.clear();
                for (Actor actor : filter.selectionPopupMenu.getChildren()) {
                    PopupMenuItemButton item = (PopupMenuItemButton)actor;
                    if (item.isChecked()) selected.add((String)item.getUserObject());
                }
                assertFalse("bones are off in the filter", selected.contains("bones", false));
                assertTrue("slots are on in the filter", selected.contains("slots", false));
                try {
                    filter.onFilterChanged();
                    return null;
                } catch (Throwable t) {
                    return t.toString() + (t.getStackTrace().length > 0 ? " at " + t.getStackTrace()[0] : "");
                }
            });
            assertNull("rebuilding the tree with bones filtered out threw", error);
            GuiApp.settle();
            GuiApp.checkErrors();
            String order = GuiApp.ui(() -> {
                ItemTreeNode skeletonNode = skeleton.getItemTreeNode(false);
                ItemTreeNode slotsNode = skeletonNode == null ? null : skeletonNode.findNode(skeleton.slotsNode);
                if (slotsNode == null) return "no Slots node under the skeleton";
                StringBuilder names = new StringBuilder();
                for (Object childObject : slotsNode.getChildren()) {
                    ItemTreeNode child = (ItemTreeNode)childObject;
                    if (names.length() > 0) names.append(',');
                    names.append(((DrawOrderEntryModel)child.getValue()).slotModel.name);
                }
                return names.toString();
            });
            assertEquals("slot nodes under Slots, last drawn first", "c,b,a", order);
        }, () -> restoreFilter(filter, bonesWasOn, filterWasOn, treeFiltersWas));
    }

    /**
     * Puts the tree filter back to what the test found: the bones button, the filter list of the prefs, the filter button, and the
     * "rebuilding" flag a failed rebuild leaves set (the finding), then rebuilds the trees once more.
     */
    private static void restoreFilter(TreeFilterPanel filter, boolean bonesWasOn, boolean filterWasOn, String[] treeFiltersWas) {
        GuiApp.ui(() -> {
            try {
                Field rebuilding = TreePanel.class.getDeclaredField("rebuilding");
                rebuilding.setAccessible(true);
                rebuilding.setBoolean(EditorGlobals.tree, false);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
            filter.bonesButton.setProgrammaticChangeEvents(false);
            filter.bonesButton.setChecked(bonesWasOn);
            filter.bonesButton.setProgrammaticChangeEvents(true);
            EditorGlobals.prefs.treeFilters.clear();
            EditorGlobals.prefs.treeFilters.addAll(treeFiltersWas);
            filter.filterButton.setChecked(filterWasOn);
            filter.onFilterChanged();
            return null;
        });
        GuiApp.settle();
    }

    /** Sets the bones button and the filter the way the filter menu's own update does, then rebuilds the trees; returns an error text or null. */
    private static String applyFilter(TreeFilterPanel filter, boolean bonesOn, Runnable beforeRebuild) {
        return GuiApp.ui(() -> {
            beforeRebuild.run();
            filter.bonesButton.setProgrammaticChangeEvents(false);
            filter.bonesButton.setChecked(bonesOn);
            filter.bonesButton.setProgrammaticChangeEvents(true);
            filter.filterButton.setChecked(true);
            Array<String> selected = EditorGlobals.prefs.treeFilters;
            selected.clear();
            for (Actor actor : filter.selectionPopupMenu.getChildren()) {
                PopupMenuItemButton item = (PopupMenuItemButton)actor;
                if (item.isChecked()) selected.add((String)item.getUserObject());
            }
            try {
                filter.onFilterChanged();
                return null;
            } catch (Throwable t) {
                return t.toString() + (t.getStackTrace().length > 0 ? " at " + t.getStackTrace()[0] : "");
            }
        });
    }

    /** Puts the attachments of this slot in the skeleton's list in the order b, a, and fails when they are not in that order afterwards. */
    private static void putAttachmentsInReverseNameOrder(SkeletonModel skeleton, SlotModel slot) {
        AttachmentModel first = null, second = null;
        int firstIndex = -1, secondIndex = -1;
        for (int i = 0; i < skeleton.attachments.size; i++) {
            AttachmentModel attachment = skeleton.attachments.get(i);
            if (attachment.slot != slot) continue;
            if (attachment.name.equals("a")) {
                first = attachment;
                firstIndex = i;
            } else if (attachment.name.equals("b")) {
                second = attachment;
                secondIndex = i;
            }
        }
        assertNotNull("attachment a", first);
        assertNotNull("attachment b", second);
        if (firstIndex < secondIndex) { // a is listed first: swap
            skeleton.attachments.set(firstIndex, second);
            skeleton.attachments.set(secondIndex, first);
        }
        int indexOfA = skeleton.attachments.indexOf(first, true), indexOfB = skeleton.attachments.indexOf(second, true);
        assertTrue("b is listed before a in the skeleton's attachments (so sorting is what is tested)", indexOfB < indexOfA);
    }

    /** The names of the attachment nodes under the node that shows this value, in the order the tree lists them. */
    private static String attachmentOrder(SkeletonModel skeleton, Object slotNodeValue, boolean underSlotsNode) {
        return GuiApp.ui(() -> {
            ItemTreeNode skeletonNode = skeleton.getItemTreeNode(false);
            ItemTreeNode searchRoot = skeletonNode == null ? null : (underSlotsNode ? skeletonNode.findNode(skeleton.slotsNode) : skeletonNode);
            ItemTreeNode slotNode = searchRoot == null ? null : (ItemTreeNode)searchRoot.findNode(slotNodeValue);
            if (slotNode == null) return "no slot node";
            StringBuilder names = new StringBuilder();
            for (Object childObject : slotNode.getChildren()) {
                Object value = ((ItemTreeNode)childObject).getValue();
                if (!(value instanceof AttachmentModel)) return "a child that is not an attachment: " + value;
                if (names.length() > 0) names.append(',');
                names.append(((AttachmentModel)value).name);
            }
            return names.toString();
        });
    }

    /** With bones filtered out, and again with bones and slots shown, the attachment nodes under slot "a" are sorted by name (a, b). */
    @Test(timeout = 300000)
    public void slotsOnlyTreeSortsAttachmentsByName() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        importSkeleton(JSON_WITH_ATTACHMENTS, "attachments");
        SkeletonModel skeleton = GuiApp.ui(() -> (SkeletonModel)EditorGlobals.editor.project.skeletons.peek());
        TreeFilterPanel filter = GuiApp.ui(() -> EditorGlobals.tree.treeFilterPanel);
        boolean filterWasOn = GuiApp.ui(() -> filter.filterButton.isChecked());
        boolean bonesWasOn = GuiApp.ui(() -> filter.bonesButton.isChecked());
        String[] treeFiltersWas = GuiApp.ui(() -> EditorGlobals.prefs.treeFilters.toArray(String.class));
        Cleanup.run(() -> {
            SlotModel slotA = GuiApp.ui(() -> {
                for (SlotModel slot : skeleton.slots) if (slot.name.equals("a")) return slot;
                return null;
            });
            assertNotNull("slot a", slotA);
            assertNull("rebuilding the tree with bones filtered out threw", applyFilter(filter, false, () -> putAttachmentsInReverseNameOrder(skeleton, slotA)));
            GuiApp.settle();
            GuiApp.checkErrors();
            Object drawOrderPart = GuiApp.ui(() -> slotA.drawOrderPart);
            assertEquals("attachments under slot a, bones filtered out", "a,b", attachmentOrder(skeleton, drawOrderPart, true));

            assertNull("rebuilding the tree with bones and slots shown threw", applyFilter(filter, true, () -> putAttachmentsInReverseNameOrder(skeleton, slotA)));
            GuiApp.settle();
            GuiApp.checkErrors();
            assertEquals("attachments under slot a, bones and slots shown", "a,b", attachmentOrder(skeleton, slotA, false));
        }, () -> restoreFilter(filter, bonesWasOn, filterWasOn, treeFiltersWas));
    }
}
