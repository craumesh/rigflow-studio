package org.rigflow.editor.deform;

import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.util.Arrays;
import java.util.List;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertNull;
import static org.rigflow.test.Assert.assertTrue;

/** The anchors of warp deformers from files that have the key {@code anchorBoneName}. */
public final class WarpAnchorsTest {
    private static final String OLD_KEY = "anchorBoneName";

    /** root > body > (head > hat, arm_L > hand_L, arm_R), and a slot of the name of each with "_art". */
    private static SkeletonModel skeleton() {
        SkeletonModel sk = new SkeletonModel();
        sk.name = "sk";
        BoneModel root = bone(sk, "root", null, 0, 0, 0);
        BoneModel body = bone(sk, "body", root, 10, 50, 90);
        BoneModel head = bone(sk, "head", body, 60, 5, -20);
        bone(sk, "hat", head, 30, 0, 15);
        BoneModel armL = bone(sk, "arm_L", body, 40, 30, 70);
        bone(sk, "hand_L", armL, 45, 0, 10);
        bone(sk, "arm_R", body, 40, -30, -70);
        return sk;
    }

    private static BoneModel bone(SkeletonModel sk, String name, BoneModel parent, float x, float y, float rotation) {
        BoneModel b = new BoneModel();
        b.skeleton = sk;
        b.name = name;
        b.parent = parent;
        b.setupX = x;
        b.setupY = y;
        b.setupRotation = rotation;
        // Not the setup pose, so that the rest matrix shows which of the two it is.
        b.animateX = x + 7;
        b.animateY = y;
        b.animateRotation = rotation + 25;
        sk.bones.add(b);
        SlotModel slot = new SlotModel();
        slot.skeleton = sk;
        slot.name = name + "_art";
        slot.bone = b;
        sk.slots.add(slot);
        return b;
    }

    /** A warp deformer as a file has it. {@code oldAnchor} is the value of the old key, null for a file without it. */
    private static String warp(String id, String parent, String oldAnchor, String... slots) {
        WarpDeformer d = WarpDeformer.createUniform(id, id, "sk", 2, 2, 0, 0, 100, 100, List.of(slots));
        d.parentDeformerId = parent;
        String json = d.toJson();
        assertFalse("a warp without an anchor has no key", json.contains("anchor"));
        return oldAnchor == null ? json : json.substring(0, json.length() - 1) + ",\"" + OLD_KEY + "\":\"" + oldAnchor + "\"}";
    }

    /** Reads the warp deformers and gives them the anchors for {@link #skeleton()}. */
    private static SkeletonModel resolve(String... warps) {
        WarpDeformerManager.clear();
        SkeletonModel sk = skeleton();
        assertEquals("warps read", warps.length, WarpDeformerManager.importJson("[" + String.join(",", warps) + "]"));
        WarpAnchors.resolve(List.of(sk));
        return sk;
    }

    private static void assertAnchor(SkeletonModel sk, String id, String bone) {
        WarpDeformer d = WarpDeformerManager.get(id);
        assertEquals("anchor of " + id, bone, d.anchorBone);
        float[] rest = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(sk.findBone(bone));
        assertNotNull("rest matrix of " + id, d.anchorRest);
        assertTrue("rest matrix of " + id + " is that of the setup pose: " + Arrays.toString(d.anchorRest), Arrays.equals(rest, d.anchorRest));
        String saved = d.toJson();
        assertTrue(id + " is saved with the new keys", saved.contains("\"anchorBone\":\"" + bone + "\"") && saved.contains("\"anchorRest\":["));
        assertFalse(id + " is saved without the old key", saved.contains(OLD_KEY));
    }

    private static void assertNoAnchor(String id) {
        WarpDeformer d = WarpDeformerManager.get(id);
        assertNull("anchor of " + id, d.anchorBone);
        assertNull("rest matrix of " + id, d.anchorRest);
    }

    private interface Body {
        void run() throws Exception;
    }

    private static void isolated(Body body) throws Exception {
        TestFixtures.headless(() -> {
            WarpDeformerManager.clear();
            try {
                body.run();
            } finally {
                WarpDeformerManager.clear();
            }
            return null;
        });
    }

    @Test(timeout = 20000)
    public void aNamedBoneBecomesTheAnchor() throws Exception {
        isolated(() -> assertAnchor(resolve(warp("w", null, "head", "arm_L_art")), "w", "head"));
    }

    @Test(timeout = 20000)
    public void withoutANameTheBoneOfTheOnlySlotIsTheAnchor() throws Exception {
        isolated(() -> assertAnchor(resolve(warp("w", null, "", "head_art")), "w", "head"));
    }

    @Test(timeout = 20000)
    public void withoutANameTheAnchorOfTheParentIsTaken() throws Exception {
        isolated(() -> {
            SkeletonModel sk = resolve(warp("inner", "middle", "", "head_art"), warp("middle", "outer", null), warp("outer", null, "arm_L"));
            assertAnchor(sk, "outer", "arm_L");
            assertAnchor(sk, "inner", "arm_L");
            assertNoAnchor("middle");
        });
    }

    @Test(timeout = 20000)
    public void withoutANameTheAnchorOfAChildIsTakenNext() throws Exception {
        isolated(() -> {
            SkeletonModel sk = resolve(warp("outer", null, "", "head_art"), warp("inner", "outer", "arm_R", "hat_art"));
            assertAnchor(sk, "outer", "arm_R");
            assertAnchor(sk, "inner", "arm_R");
        });
    }

    @Test(timeout = 20000)
    public void theBonesOfTwoSlotsGiveTheirClosestCommonAncestor() throws Exception {
        isolated(() -> {
            assertAnchor(resolve(warp("w", null, "", "hand_L_art", "arm_R_art")), "w", "body");
            assertAnchor(resolve(warp("w", null, "", "hat_art", "head_art")), "w", "head");
        });
    }

    @Test(timeout = 20000)
    public void withoutANameAndSlotsThereIsNoAnchor() throws Exception {
        isolated(() -> {
            resolve(warp("w", null, ""));
            assertNoAnchor("w");
        });
    }

    @Test(timeout = 20000)
    public void theNameOfAMissingBoneIsKept() throws Exception {
        isolated(() -> {
            resolve(warp("w", null, "tail", "head_art"));
            assertNoAnchor("w");
            String saved = WarpDeformerManager.exportJson();
            assertTrue("the old key is saved as it was: " + saved, saved.contains("\"" + OLD_KEY + "\":\"tail\""));
            assertFalse("no new key is saved", saved.contains("\"anchorBone\"") || saved.contains("anchorRest"));
        });
    }

    @Test(timeout = 20000)
    public void aFileWithoutTheKeyStaysWithoutAnAnchor() throws Exception {
        isolated(() -> {
            resolve(warp("w", null, null, "head_art"));
            assertNoAnchor("w");
            assertFalse("no key is saved", WarpDeformerManager.exportJson().contains("anchor"));
        });
    }
}
