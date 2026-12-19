package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiJsonImport;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that deleting or moving a slot recomputes the offsets of every draw order key, and
 * a key whose new offsets are empty is removed. An empty key is a valid key: it means "the setup order", and the animation plays it
 * (the draw order goes back to the setup order at that time). Removing it changes the animation without a word, and the project is saved so.
 * <p>
 * Slots in setup order A, X, B, C (imported through Import Data, with the draw order keys of the animation "anim"):
 * <ul>
 * <li>k0: A moved to the back, the order X, B, C, A (offsets: A +3)</li>
 * <li>k1: the setup order (no offsets)</li>
 * <li>k2: only X moved, to the back: A, B, C, X (offsets: X +2)</li>
 * <li>k3: A moved past X: X, A, B, C (offsets: A +1)</li>
 * </ul>
 * X is deleted the way the tree's Delete does it (DeleteSlotsConfirmDialog). Without X the keys read: k0 B, C, A (A +2), k1, k2 and k3 the
 * setup order A, B, C. Expected: all four keys are still there, k1, k2, k3 with empty offsets and k0 with A +2. (k2 keeps its key today: the
 * offsets that name the deleted slot are dropped and the empty list equals the recomputed one, so it is a control; k3 is the key that goes.)
 * <p>
 * The move: the slots A, B, C and the keys m0 (the order B, A, C, offsets A +1) and m1 (the setup order). Slot A is moved after B in the
 * setup order (the order of the slots list, as a drop in the tree's draw order does it in setup mode), then SkeletonModel.updateDrawOrderKeys
 * runs with the order before and the moved slot, as TreeHierarchyEditHelper.performDrop calls it. The setup order is now B, A, C, so m0
 * reads like the setup order: its offsets are empty, and the key stays.
 */
public class DrawOrderKeysGuiTest {
    private static final String HEAD = "{\n"
            + "\"skeleton\": { \"hash\": \"draw_order\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" } ],\n";
    private static final String DELETE_JSON = HEAD
            + "\"slots\": [ { \"name\": \"A\", \"bone\": \"root\" }, { \"name\": \"X\", \"bone\": \"root\" }, { \"name\": \"B\", \"bone\": \"root\" }, { \"name\": \"C\", \"bone\": \"root\" } ],\n"
            + "\"animations\": { \"anim\": { \"drawOrder\": [\n"
            + "  { \"time\": 0, \"offsets\": [ { \"slot\": \"A\", \"offset\": 3 } ] },\n"
            + "  { \"time\": 0.5 },\n"
            + "  { \"time\": 1, \"offsets\": [ { \"slot\": \"X\", \"offset\": 2 } ] },\n"
            + "  { \"time\": 1.5, \"offsets\": [ { \"slot\": \"A\", \"offset\": 1 } ] }\n"
            + "] } }\n"
            + "}\n";
    private static final String MOVE_JSON = HEAD
            + "\"slots\": [ { \"name\": \"A\", \"bone\": \"root\" }, { \"name\": \"B\", \"bone\": \"root\" }, { \"name\": \"C\", \"bone\": \"root\" } ],\n"
            + "\"animations\": { \"anim\": { \"drawOrder\": [\n"
            + "  { \"time\": 0, \"offsets\": [ { \"slot\": \"A\", \"offset\": 1 } ] },\n"
            + "  { \"time\": 1 }\n"
            + "] } }\n"
            + "}\n";

    private static SlotModel slot(SkeletonModel skeleton, String name) {
        for (SlotModel slot : skeleton.slots) if (slot.name.equals(name)) return slot;
        return null;
    }

    private static TimelineModel drawOrderTimeline(SkeletonModel skeleton) {
        AnimationModel animation = null;
        for (AnimationModel candidate : skeleton.animations) if (candidate.name.equals("anim")) animation = candidate;
        if (animation == null) return null;
        TimelineGroupModel group = animation.getDrawOrderTimelineGroup();
        return group == null ? null : group.timelines.first();
    }

    /** The draw order the key reads against the skeleton's current setup order, as slot names. */
    private static String order(SkeletonModel skeleton, AnimationKey key) {
        Array<SlotModel> slots = SkeletonSlotLookup.applyOffsets(key.drawOrderOffsets, skeleton.slots);
        StringBuilder names = new StringBuilder();
        for (SlotModel slot : slots) names.append(names.length() > 0 ? "," : "").append(slot.name);
        return names.toString();
    }

    @Test(timeout = 300000)
    public void deletingASlotKeepsTheDrawOrderKeysThatBecomeTheSetupOrder() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        SkeletonModel skeleton = GuiJsonImport.intoNewProject(DELETE_JSON, "draw_order_del");
        SlotModel x = GuiApp.ui(() -> slot(skeleton, "X"));
        assertNotNull("slot X", x);
        TimelineModel timeline = GuiApp.ui(() -> drawOrderTimeline(skeleton));
        assertNotNull("the draw order timeline of the animation", timeline);
        Array<AnimationKey> keys = GuiApp.ui(() -> new Array<>(timeline.keys));
        assertEquals("the imported draw order keys", 4L, (long)keys.size);
        String[] before = GuiApp.ui(() -> {
            String[] orders = new String[4];
            for (int i = 0; i < 4; i++) orders[i] = order(skeleton, keys.get(i));
            return orders;
        });
        assertEquals("k0 before", "X,B,C,A", before[0]);
        assertEquals("k1 before", "A,X,B,C", before[1]);
        assertEquals("k2 before", "A,B,C,X", before[2]);
        assertEquals("k3 before", "X,A,B,C", before[3]);

        // The tree's Delete for slots (DeleteSlotsConfirmDialog.onResult).
        GuiApp.ui(() -> {
            UndoManager.beginGroup();
            x.delete();
            EditorGlobals.tree.rebuildAllTrees(true);
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.dopesheet.dopesheet.refresh();
            EditorGlobals.editor.updateAllSkeletons();
            return null;
        });
        GuiApp.settle();
        GuiApp.checkErrors();

        assertFalse("slot X is gone", GuiApp.ui(() -> skeleton.slots.contains(x, true)));
        TimelineModel after = GuiApp.ui(() -> drawOrderTimeline(skeleton));
        assertNotNull("the draw order timeline is still there", after);
        String remaining = GuiApp.ui(() -> {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < 4; i++) text.append(after.keys.contains(keys.get(i), true) ? "k" + i + " " : "");
            return text.toString().trim();
        });
        assertEquals("the draw order keys that are left after deleting X", "k0 k1 k2 k3", remaining);
        assertEquals("the number of draw order keys", 4L, (long)(int)GuiApp.ui(() -> after.keys.size));
        assertEquals("k0 reads", "B,C,A", GuiApp.ui(() -> order(skeleton, keys.get(0))));
        assertEquals("k1 reads", "A,B,C", GuiApp.ui(() -> order(skeleton, keys.get(1))));
        assertEquals("k2 reads", "A,B,C", GuiApp.ui(() -> order(skeleton, keys.get(2))));
        assertEquals("k3 reads", "A,B,C", GuiApp.ui(() -> order(skeleton, keys.get(3))));
        assertEquals("k3 has empty offsets (the setup order)", 0L, (long)(int)GuiApp.ui(() -> keys.get(3).drawOrderOffsets.size));
        assertEquals("k2 has empty offsets (the setup order)", 0L, (long)(int)GuiApp.ui(() -> keys.get(2).drawOrderOffsets.size));
    }

    @Test(timeout = 300000)
    public void movingASlotKeepsTheDrawOrderKeyThatBecomesTheSetupOrder() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        SkeletonModel skeleton = GuiJsonImport.intoNewProject(MOVE_JSON, "draw_order_move");
        SlotModel a = GuiApp.ui(() -> slot(skeleton, "A"));
        assertNotNull("slot A", a);
        TimelineModel timeline = GuiApp.ui(() -> drawOrderTimeline(skeleton));
        assertNotNull("the draw order timeline of the animation", timeline);
        Array<AnimationKey> keys = GuiApp.ui(() -> new Array<>(timeline.keys));
        assertEquals("the imported draw order keys", 2L, (long)keys.size);
        assertEquals("m0 before", "B,A,C", GuiApp.ui(() -> order(skeleton, keys.get(0))));
        assertEquals("m1 before", "A,B,C", GuiApp.ui(() -> order(skeleton, keys.get(1))));
        assertFalse("setup mode", GuiApp.ui(() -> EditorGlobals.editor.animateMode));

        GuiApp.ui(() -> {
            UndoManager.beginGroup();
            Array<SlotModel> previous = new Array<>(skeleton.slots);
            UndoManager.record(skeleton.slots);
            skeleton.slots.removeValue(a, true);
            skeleton.slots.insert(1, a);
            Array<SlotModel> moved = new Array<>();
            moved.add(a);
            skeleton.updateDrawOrderKeys(previous, moved);
            return null;
        });
        GuiApp.settle();
        GuiApp.checkErrors();

        assertEquals("the setup order after the move", "B,A,C", GuiApp.ui(() -> {
            StringBuilder names = new StringBuilder();
            for (SlotModel slot : skeleton.slots) names.append(names.length() > 0 ? "," : "").append(slot.name);
            return names.toString();
        }));
        TimelineModel after = GuiApp.ui(() -> drawOrderTimeline(skeleton));
        assertNotNull("the draw order timeline is still there", after);
        assertTrue("m0 (now the setup order) is still a key", GuiApp.ui(() -> after.keys.contains(keys.get(0), true)));
        assertTrue("m1 is still a key", GuiApp.ui(() -> after.keys.contains(keys.get(1), true)));
        assertEquals("the number of draw order keys", 2L, (long)(int)GuiApp.ui(() -> after.keys.size));
        assertEquals("m0 has empty offsets (the setup order)", 0L, (long)(int)GuiApp.ui(() -> keys.get(0).drawOrderOffsets.size));
        assertEquals("m0 reads", "B,A,C", GuiApp.ui(() -> order(skeleton, keys.get(0))));
    }
}
