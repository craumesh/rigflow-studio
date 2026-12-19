package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.TreeFolderNodeModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.properties.slot.SlotIconState;
import com.ownProject.rigflow.test.ExportScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.lang.reflect.Field;
import java.util.Comparator;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless unit tests for tree panel decomposition: decomposition of {@link TreePanel} and
 * {@link TreeHierarchyEditHelper} into focused tree collaborators ({@link TreeSearchController},
 * {@link TreeNodeBuilder}, {@link TreePropertyRouter}, {@link TreeSelectionAndHoverController},
 * {@link TreeDropValidator}, {@link TreeReparentExecutor}, {@link TreeAttachmentTransferExecutor}).
 */
public class TreeDecompositionTest {
    private static ItemTreeNode allocateTreeNode(Object value, boolean reorderable) throws Exception {
        ItemTreeNode node = TestFixtures.allocate(ItemTreeNode.class);
        Field childrenField = Node.class.getDeclaredField("children");
        childrenField.setAccessible(true);
        childrenField.set(node, new Array<ItemTreeNode>());
        Field valueField = Node.class.getDeclaredField("value");
        valueField.setAccessible(true);
        valueField.set(node, value);
        node.hasReorderableChildren = reorderable;
        return node;
    }

    private static DrawOrderEntryModel createDrawOrderEntry(int index) throws Exception {
        DrawOrderEntryModel entry = TestFixtures.allocate(DrawOrderEntryModel.class);
        entry.drawOrderIndex = index;
        return entry;
    }

    private static AnimationModel createAnimation(String name, SkeletonModel skeleton, TreeFolderModel folder) throws Exception {
        AnimationModel anim = TestFixtures.allocate(AnimationModel.class);
        anim.name = name;
        anim.skeleton = skeleton;
        anim.folder = folder;
        folder.items.add(anim);
        return anim;
    }

    @Test(timeout = 120000)
    public void searchQueryParsingSupportsWildcardRegexAndInvalidRegex() {
        TreeSearchController.ParsedQuery emptyQuery = TreeSearchController.parseQuery("");
        assertNull("empty query produces null pattern", emptyQuery.pattern);
        assertFalse("empty query is valid", emptyQuery.invalid);

        TreeSearchController.ParsedQuery nullQuery = TreeSearchController.parseQuery(null);
        assertNull("null query produces null pattern", nullQuery.pattern);
        assertFalse("null query is valid", nullQuery.invalid);

        TreeSearchController.ParsedQuery wildcardQuery = TreeSearchController.parseQuery("arm_*_?");
        assertNotNull("wildcard pattern parsed", wildcardQuery.pattern);
        assertFalse("wildcard pattern is valid", wildcardQuery.invalid);
        assertTrue("wildcard matches expected string", wildcardQuery.pattern.matcher("arm_left_1").matches());
        assertTrue("wildcard matching is case-insensitive", wildcardQuery.pattern.matcher("ARM_right_a").matches());
        assertFalse("single-char ? does not match two chars", wildcardQuery.pattern.matcher("arm_left_12").matches());

        TreeSearchController.ParsedQuery literalMetaQuery = TreeSearchController.parseQuery("bone.1");
        assertNotNull("literal meta-char pattern parsed", literalMetaQuery.pattern);
        assertTrue("literal dot matches exact dot", literalMetaQuery.pattern.matcher("bone.1").matches());
        assertFalse("literal dot does not match arbitrary char", literalMetaQuery.pattern.matcher("boneX1").matches());

        TreeSearchController.ParsedQuery caseSensitiveRegex = TreeSearchController.parseQuery("/^bone_[0-9]+$/");
        assertNotNull("regex query parsed", caseSensitiveRegex.pattern);
        assertFalse("valid regex is not invalid", caseSensitiveRegex.invalid);
        assertTrue("regex matches target string", caseSensitiveRegex.pattern.matcher("bone_42").matches());
        assertFalse("regex without /i flag is case-sensitive", caseSensitiveRegex.pattern.matcher("BONE_42").matches());

        TreeSearchController.ParsedQuery caseInsensitiveRegex = TreeSearchController.parseQuery("/^bone_[0-9]+$/i");
        assertNotNull("case-insensitive regex parsed", caseInsensitiveRegex.pattern);
        assertFalse("valid /i regex is not invalid", caseInsensitiveRegex.invalid);
        assertTrue("/i regex matches uppercase", caseInsensitiveRegex.pattern.matcher("BONE_42").matches());

        TreeSearchController.ParsedQuery invalidRegex = TreeSearchController.parseQuery("/[unclosed/");
        assertTrue("malformed regex sets invalid flag", invalidRegex.invalid);
        assertNotNull("malformed regex falls back to literal wildcard pattern", invalidRegex.pattern);
        assertTrue("fallback literal pattern matches exact text", invalidRegex.pattern.matcher("/[unclosed/").matches());
    }

    @Test(timeout = 120000)
    public void nodeBuilderComparatorsAndDrawOrderIconState() throws Exception {
        TestFixtures.headless(() -> {
            try {
                // Verify treeOrderComparator orders Attachment < Slot < Bone < Other, then natural name order.
                RegionAttachmentModel attachment = TestFixtures.allocate(RegionAttachmentModel.class);
                attachment.name = "z_region";
                SlotModel slotA = TestFixtures.allocate(SlotModel.class);
                slotA.name = "slot2";
                SlotModel slotB = TestFixtures.allocate(SlotModel.class);
                slotB.name = "slot10";
                BoneModel boneA = TestFixtures.allocate(BoneModel.class);
                boneA.name = "bone_a";
                EventModel event = TestFixtures.allocate(EventModel.class);
                event.name = "a_event";

                ItemTreeNode attachmentNode = allocateTreeNode(attachment, false);
                ItemTreeNode slotNode2 = allocateTreeNode(slotA, false);
                ItemTreeNode slotNode10 = allocateTreeNode(slotB, false);
                ItemTreeNode boneNode = allocateTreeNode(boneA, false);
                ItemTreeNode eventNode = allocateTreeNode(event, false);

                Comparator<ItemTreeNode> treeCmp = TreeNodeBuilder.treeOrderComparator;
                assertTrue("attachment sorts before slot", treeCmp.compare(attachmentNode, slotNode2) < 0);
                assertTrue("slot sorts before bone", treeCmp.compare(slotNode2, boneNode) < 0);
                assertTrue("bone sorts before event/other", treeCmp.compare(boneNode, eventNode) < 0);
                assertTrue("natural name ordering puts slot2 before slot10", treeCmp.compare(slotNode2, slotNode10) < 0);

                // Verify nodeOrderComparator descending order and TreePanel alias identity.
                assertEquals("TreePanel.nodeOrderComparator aliases TreeNodeBuilder.nodeOrderComparator",
                        TreeNodeBuilder.nodeOrderComparator, TreePanel.nodeOrderComparator);
                ItemTreeNode drawLow = allocateTreeNode(createDrawOrderEntry(1), false);
                ItemTreeNode drawHigh = allocateTreeNode(createDrawOrderEntry(5), false);
                assertTrue("higher drawOrderIndex sorts first", TreePanel.nodeOrderComparator.compare(drawHigh, drawLow) < 0);
                assertTrue("lower drawOrderIndex sorts after", TreePanel.nodeOrderComparator.compare(drawLow, drawHigh) > 0);
                assertEquals("equal drawOrderIndex compares as 0", 0,
                        TreePanel.nodeOrderComparator.compare(drawHigh, allocateTreeNode(createDrawOrderEntry(5), false)));

                // Verify sortChildrenRecursive sorts normal nodes and skips direct children of reorderable nodes while sorting grandchildren.
                ItemTreeNode normalRoot = allocateTreeNode(boneA, false);
                ItemTreeNode reorderableChild = allocateTreeNode(slotA, true);
                normalRoot.getChildren().add(eventNode);
                normalRoot.getChildren().add(reorderableChild);
                normalRoot.getChildren().add(attachmentNode);

                ItemTreeNode grandSlot10 = allocateTreeNode(slotB, false);
                ItemTreeNode grandAttachment = allocateTreeNode(attachment, false);
                reorderableChild.getChildren().add(grandSlot10);
                reorderableChild.getChildren().add(grandAttachment);

                ItemTreeNode nestedSortable = allocateTreeNode(boneA, false);
                BoneModel boneB = TestFixtures.allocate(BoneModel.class);
                boneB.name = "bone_b";
                ItemTreeNode grandBoneB = allocateTreeNode(boneB, false);
                ItemTreeNode grandBoneA = allocateTreeNode(boneA, false);
                nestedSortable.getChildren().add(grandBoneB);
                nestedSortable.getChildren().add(grandBoneA);
                reorderableChild.getChildren().add(nestedSortable);

                TreeNodeBuilder.sortChildrenRecursive(normalRoot);
                assertEquals("normalRoot child 0 is attachment", attachmentNode, normalRoot.getChildren().get(0));
                assertEquals("normalRoot child 1 is slot", reorderableChild, normalRoot.getChildren().get(1));
                assertEquals("normalRoot child 2 is event", eventNode, normalRoot.getChildren().get(2));
                assertEquals("reorderable parent keeps direct child 0 order", grandSlot10, reorderableChild.getChildren().get(0));
                assertEquals("reorderable parent keeps direct child 1 order", grandAttachment, reorderableChild.getChildren().get(1));
                assertEquals("grandchild sortable node still sorted child 0", grandBoneA, nestedSortable.getChildren().get(0));
                assertEquals("grandchild sortable node still sorted child 1", grandBoneB, nestedSortable.getChildren().get(1));

                // Verify computeSlotDrawOrderIconState across animateMode & offsets.
                SlotModel upSlot = TestFixtures.allocate(SlotModel.class);
                SlotModel downSlot = TestFixtures.allocate(SlotModel.class);
                SlotModel unchangedSlot = TestFixtures.allocate(SlotModel.class);
                TreeSlotDrawOrderCache cache = new TreeSlotDrawOrderCache();
                SkeletonSlotLookup upLookup = new SkeletonSlotLookup();
                upLookup.slotModel = upSlot;
                upLookup.intValue = 3;
                SkeletonSlotLookup downLookup = new SkeletonSlotLookup();
                downLookup.slotModel = downSlot;
                downLookup.intValue = -2;
                cache.slotOffsets.add(upLookup);
                cache.slotOffsets.add(downLookup);

                assertEquals("setup mode always returns NORMAL", SlotIconState.NORMAL,
                        TreeNodeBuilder.computeSlotDrawOrderIconState(upSlot, cache, false));
                assertEquals("null cache in animate mode returns NORMAL", SlotIconState.NORMAL,
                        TreeNodeBuilder.computeSlotDrawOrderIconState(upSlot, null, true));
                assertEquals("absent slot returns NORMAL", SlotIconState.NORMAL,
                        TreeNodeBuilder.computeSlotDrawOrderIconState(unchangedSlot, cache, true));
                assertEquals("positive offset returns ORDER_UP", SlotIconState.ORDER_UP,
                        TreeNodeBuilder.computeSlotDrawOrderIconState(upSlot, cache, true));
                assertEquals("negative offset returns ORDER_DOWN", SlotIconState.ORDER_DOWN,
                        TreeNodeBuilder.computeSlotDrawOrderIconState(downSlot, cache, true));
                return null;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test(timeout = 120000)
    public void propertyRouterResolvesCommonSelectedType() throws Exception {
        assertNull("null selection returns null", TreePropertyRouter.resolveCommonSelectedType(null));
        assertNull("empty selection returns null", TreePropertyRouter.resolveCommonSelectedType(new Array<>()));

        Array<Object> singleNull = new Array<>();
        singleNull.add(null);
        assertNull("single null element returns null", TreePropertyRouter.resolveCommonSelectedType(singleNull));

        SlotModel slot = TestFixtures.allocate(SlotModel.class);
        DrawOrderEntryModel drawOrderEntry = createDrawOrderEntry(0);
        BoneModel bone1 = TestFixtures.allocate(BoneModel.class);
        BoneModel bone2 = TestFixtures.allocate(BoneModel.class);
        RegionAttachmentModel region = TestFixtures.allocate(RegionAttachmentModel.class);
        MeshAttachmentModel mesh = TestFixtures.allocate(MeshAttachmentModel.class);

        Array<Object> singleDrawOrder = new Array<>();
        singleDrawOrder.add(drawOrderEntry);
        assertEquals("DrawOrderEntryModel maps to SlotModel", SlotModel.class,
                TreePropertyRouter.resolveCommonSelectedType(singleDrawOrder));

        Array<Object> singleBone = new Array<>();
        singleBone.add(bone1);
        assertEquals("single bone resolves to BoneModel", BoneModel.class,
                TreePropertyRouter.resolveCommonSelectedType(singleBone));

        Array<Object> multiBone = new Array<>();
        multiBone.add(bone1);
        multiBone.add(bone2);
        assertEquals("multiple bones resolve to BoneModel", BoneModel.class,
                TreePropertyRouter.resolveCommonSelectedType(multiBone));

        Array<Object> slotAndDrawOrder = new Array<>();
        slotAndDrawOrder.add(drawOrderEntry);
        slotAndDrawOrder.add(slot);
        assertEquals("DrawOrderEntryModel + SlotModel resolve to SlotModel", SlotModel.class,
                TreePropertyRouter.resolveCommonSelectedType(slotAndDrawOrder));

        Array<Object> mixedAttachments = new Array<>();
        mixedAttachments.add(region);
        mixedAttachments.add(mesh);
        assertEquals("mixed attachment subclasses collapse to AttachmentModel", AttachmentModel.class,
                TreePropertyRouter.resolveCommonSelectedType(mixedAttachments));

        Array<Object> incompatible = new Array<>();
        incompatible.add(bone1);
        incompatible.add(slot);
        assertNull("heterogeneous non-attachment types return null", TreePropertyRouter.resolveCommonSelectedType(incompatible));

        Array<Object> withNullElement = new Array<>();
        withNullElement.add(bone1);
        withNullElement.add(null);
        assertNull("multi-selection with null returns null", TreePropertyRouter.resolveCommonSelectedType(withNullElement));
    }

    @Test(timeout = 120000)
    public void dropValidatorValidatesBonesSlotsFoldersAndHierarchyItems() throws Exception {
        TestFixtures.headless(() -> {
            try {
                Project project = ExportScenes.fixture();
                SkeletonModel skeleton = TestFixtures.skeleton(project);
                SlotModel slot = skeleton.slots.first();
                BoneModel currentParent = slot.bone;
                BoneModel differentBone = null;
                for (BoneModel candidate : skeleton.bones) {
                    if (candidate != currentParent) {
                        differentBone = candidate;
                        break;
                    }
                }
                assertNotNull("fixture contains another bone", differentBone);

                // Bone/Slot validation
                assertFalse("cannot drop item onto itself", TreeDropValidator.canDropBoneOrSlot(slot, slot, false));
                assertFalse("cannot drop slot onto current bone", TreeDropValidator.canDropBoneOrSlot(slot, currentParent, false));
                assertTrue("can drop slot onto different bone", TreeDropValidator.canDropBoneOrSlot(slot, differentBone, false));
                assertFalse("cannot drop slot onto non-bone", TreeDropValidator.canDropBoneOrSlot(slot, skeleton, false));

                BoneModel childBone = TestFixtures.allocate(BoneModel.class);
                childBone.skeleton = skeleton;
                childBone.parent = currentParent;
                assertFalse("cannot drop bone onto current parent", TreeDropValidator.canDropBoneOrSlot(childBone, currentParent, false));
                assertTrue("can drop bone onto different bone outside skins node",
                        TreeDropValidator.canDropBoneOrSlot(childBone, differentBone, false));
                assertFalse("cannot reparent bone onto bone inside skins node",
                        TreeDropValidator.canDropBoneOrSlot(childBone, differentBone, true));

                SkinModel sameSkeletonSkin = TestFixtures.allocate(SkinModel.class);
                sameSkeletonSkin.skeleton = skeleton;
                sameSkeletonSkin.bones = new Array<>();
                assertTrue("can add bone to skin on same skeleton",
                        TreeDropValidator.canDropBoneOrSlot(childBone, sameSkeletonSkin, false));
                sameSkeletonSkin.bones.add(childBone);
                assertFalse("cannot add bone already present in target skin",
                        TreeDropValidator.canDropBoneOrSlot(childBone, sameSkeletonSkin, false));

                SkeletonModel otherSkeleton = new SkeletonModel();
                SkinModel otherSkin = TestFixtures.allocate(SkinModel.class);
                otherSkin.skeleton = otherSkeleton;
                otherSkin.bones = new Array<>();
                assertFalse("cannot add bone to skin on different skeleton",
                        TreeDropValidator.canDropBoneOrSlot(childBone, otherSkin, false));

                // Folder validation
                TreeFolderModel rootA = new TreeFolderModel(null, skeleton, null);
                rootA.treeNodeModel = TestFixtures.allocate(TreeFolderNodeModel.class);
                TreeFolderModel folderA = new TreeFolderModel("folderA", skeleton, rootA);
                rootA.subfolders.add(folderA);
                TreeFolderModel childOfA = new TreeFolderModel("childA", skeleton, folderA);
                folderA.subfolders.add(childOfA);
                TreeFolderModel folderB = new TreeFolderModel("folderB", skeleton, rootA);
                rootA.subfolders.add(folderB);

                TreeFolderModel rootOther = new TreeFolderModel(null, otherSkeleton, null);
                rootOther.treeNodeModel = TestFixtures.allocate(TreeFolderNodeModel.class);
                TreeFolderModel folderOther = new TreeFolderModel("folderOther", otherSkeleton, rootOther);
                rootOther.subfolders.add(folderOther);

                Array<TreeFolderModel> draggedA = new Array<>();
                draggedA.add(folderA);
                assertFalse("cannot drop folder onto same parent when isSameParent is true",
                        TreeDropValidator.canDropFolder(folderA, rootA.treeNodeModel, draggedA, true));
                assertFalse("cannot drop folder into its own descendant",
                        TreeDropValidator.canDropFolder(folderA, childOfA, draggedA, true));
                assertTrue("can drop folderA into sibling folderB",
                        TreeDropValidator.canDropFolder(folderA, folderB, draggedA, true));
                assertFalse("cannot drop folder into folder belonging to another root",
                        TreeDropValidator.canDropFolder(folderA, folderOther, draggedA, true));

                TreeFolderModel duplicateInB = new TreeFolderModel("folderA", skeleton, folderB);
                folderB.subfolders.add(duplicateInB);
                assertFalse("cannot drop folder when target already contains same-named subfolder",
                        TreeDropValidator.canDropFolder(folderA, folderB, draggedA, true));

                // Hierarchy item validation
                AnimationModel rootAnim = createAnimation("idle", skeleton, rootA);
                AnimationModel nestedAnim = createAnimation("walk", skeleton, folderA);

                Array<HierarchyModel> draggedRootAnim = new Array<>();
                draggedRootAnim.add(rootAnim);
                assertFalse("cannot drop root item back onto root when isSameFolderParent is true",
                        TreeDropValidator.canDropHierarchyItem(rootAnim, rootA.treeNodeModel, draggedRootAnim, true));
                assertTrue("can drop root item into clean subfolder",
                        TreeDropValidator.canDropHierarchyItem(rootAnim, folderA, draggedRootAnim, true));
                assertFalse("cannot drop hierarchy item into folder from different root",
                        TreeDropValidator.canDropHierarchyItem(rootAnim, folderOther, draggedRootAnim, true));

                Array<HierarchyModel> draggedNestedAnim = new Array<>();
                draggedNestedAnim.add(nestedAnim);
                assertTrue("can drop nested item onto root tree node",
                        TreeDropValidator.canDropHierarchyItem(nestedAnim, rootA.treeNodeModel, draggedNestedAnim, true));

                createAnimation("idle", skeleton, folderA);
                assertFalse("cannot drop item into folder with colliding item name",
                        TreeDropValidator.canDropHierarchyItem(rootAnim, folderA, draggedRootAnim, true));
                return null;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test(timeout = 120000)
    public void dropValidatorAppliesReorderInsertion() {
        Object a = new Object();
        Object b = new Object();
        Object c = new Object();
        Object d = new Object();

        // Single-item forward move: move a after c (offset = 1).
        Array<Object> order = new Array<>(new Object[]{a, b, c, d});
        Array<Object> singleDragged = new Array<>(new Object[]{a});
        TreeDropValidator.applyReorderInsertion(order, a, c, 1, singleDragged);
        assertEquals("a removed and inserted after c -> [b, c, a, d]",
                new Array<>(new Object[]{b, c, a, d}), order);

        // Single-item backward move: move d before b (offset = 0).
        singleDragged.clear();
        singleDragged.add(d);
        TreeDropValidator.applyReorderInsertion(order, d, b, 0, singleDragged);
        assertEquals("d inserted before b -> [d, b, c, a]",
                new Array<>(new Object[]{d, b, c, a}), order);

        // Multi-item adjacent drag move: dragging [a, b] onto c with offset=0 should skip over already-dragged neighbor.
        Array<Object> multiOrder = new Array<>(new Object[]{a, b, c, d});
        Array<Object> multiDragged = new Array<>(new Object[]{a, b});
        TreeDropValidator.applyReorderInsertion(multiOrder, b, c, 0, multiDragged);
        TreeDropValidator.applyReorderInsertion(multiOrder, a, c, 0, multiDragged);
        assertEquals("multi-item drag preserves total item count",
                4, multiOrder.size);
        assertTrue("all 4 items still present",
                multiOrder.contains(a, true) && multiOrder.contains(b, true)
                        && multiOrder.contains(c, true) && multiOrder.contains(d, true));
        assertTrue("a and b both precede d after move onto c",
                multiOrder.indexOf(a, true) < multiOrder.indexOf(d, true)
                        && multiOrder.indexOf(b, true) < multiOrder.indexOf(d, true));
    }

    @Test(timeout = 120000)
    public void treePanelAndHelperPreserveReflectionAndPackageContracts() throws Exception {
        Field rebuildingField = TreePanel.class.getDeclaredField("rebuilding");
        assertEquals("TreePanel.rebuilding must remain primitive boolean for GUI test reflection",
                boolean.class, rebuildingField.getType());

        assertNotNull("TreePanel.nodeOrderComparator must remain present", TreePanel.nodeOrderComparator);
        assertEquals("TreePanel.nodeOrderComparator must match TreeNodeBuilder.nodeOrderComparator",
                TreeNodeBuilder.nodeOrderComparator, TreePanel.nodeOrderComparator);
        assertNotNull("TreePanel.dimmedTextColor must remain present", TreePanel.dimmedTextColor);

        // Inner FilterButton class remains defined on TreePanel.
        Class<?> filterButtonClass = Class.forName("com.ownProject.rigflow.editor.tree.TreePanel$FilterButton");
        assertNotNull("TreePanel.FilterButton remains nested in TreePanel", filterButtonClass);

        // Verify expected package/public fields and methods on TreeHierarchyEditHelper.
        Field selectionHistoryField = TreeHierarchyEditHelper.class.getDeclaredField("selectionHistory");
        assertEquals("TreeHierarchyEditHelper.selectionHistory field type",
                SelectionHistory.class, selectionHistoryField.getType());
        Field isDraggingField = TreeHierarchyEditHelper.class.getDeclaredField("isDragging");
        assertEquals("TreeHierarchyEditHelper.isDragging field type",
                boolean.class, isDraggingField.getType());

        assertNotNull("canDrop method preserved",
                TreeHierarchyEditHelper.class.getDeclaredMethod("canDrop",
                        com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload.class,
                        com.badlogic.gdx.scenes.scene2d.Actor.class,
                        ItemTreeNode.class, Object.class, Object.class, Array.class));
        assertNotNull("dropItem method preserved",
                TreeHierarchyEditHelper.class.getDeclaredMethod("dropItem",
                        ItemTreeNode.class, Object.class, Object.class, boolean.class));
        assertNotNull("finishDrop method preserved",
                TreeHierarchyEditHelper.class.getDeclaredMethod("finishDrop"));
        assertNotNull("restoreNodeColors method preserved",
                TreeHierarchyEditHelper.class.getDeclaredMethod("restoreNodeColors"));
    }
}
