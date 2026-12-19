package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.test.Test;

import java.lang.reflect.Field;

import static com.ownProject.rigflow.test.Assert.*;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;

/**
 * TreePanel.nodeOrderComparator sorts the draw order node's children. The recovered comparator cast an ItemTreeNode,
 * then an Integer, to DrawOrderEntryModel and threw ClassCastException as soon as the node had two children.
 */
public class DrawOrderComparatorTest {
    /** A draw order slot node without running the ItemTreeNode constructor (which needs a TreePanel and a skin). */
    private static ItemTreeNode slotNode(int drawOrderIndex) throws Exception {
        Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe)unsafeField.get(null);
        ItemTreeNode node = (ItemTreeNode)unsafe.allocateInstance(ItemTreeNode.class);
        DrawOrderEntryModel part = new DrawOrderEntryModel(null);
        part.drawOrderIndex = drawOrderIndex;
        node.setValue(part);
        return node;
    }

    private static int indexOf(ItemTreeNode node) {
        return ((DrawOrderEntryModel)node.getValue()).drawOrderIndex;
    }

    @Test
    public void comparesByDescendingDrawOrderIndex() throws Exception {
        ItemTreeNode first = slotNode(0), last = slotNode(5);
        assertTrue("slot drawn last sorts first", TreePanel.nodeOrderComparator.compare(last, first) < 0);
        assertTrue("slot drawn first sorts last", TreePanel.nodeOrderComparator.compare(first, last) > 0);
        assertEquals("same index", 0, TreePanel.nodeOrderComparator.compare(first, slotNode(0)));
    }

    @Test
    public void sortsChildrenInReverseDrawOrder() throws Exception {
        int[] indices = {3, 0, 7, 1, 5, 2, 6, 4};
        Array<ItemTreeNode> children = new Array<>();
        for (int index : indices) children.add(slotNode(index));
        children.sort(TreePanel.nodeOrderComparator);
        for (int i = 0; i < children.size; i++) {
            assertEquals("position " + i, indices.length - 1 - i, indexOf(children.get(i)));
        }
    }
}
