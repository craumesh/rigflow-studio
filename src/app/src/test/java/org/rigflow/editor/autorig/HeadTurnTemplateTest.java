package org.rigflow.editor.autorig;

import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.HeadTurnScenes.Picture;
import org.rigflow.test.Test;
import java.util.Map;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertTrue;

/** VTUBER_BUST_25D on layered art: the art stays where it is and the bones go to the art. */
public final class HeadTurnTemplateTest {
    private static final float MOVE_TOLERANCE = 0.05f;

    private static void apply(SkeletonModel sk) {
        AutoRigTemplateEngine.applyTemplate(sk, AutoRigTemplateEngine.Template.VTUBER_BUST_25D, 450.0f, true, true);
    }

    @Test(timeout = 60000)
    public void templateLeavesTheArtInPlaceAlsoTheSecondTime() throws Exception {
        for (Map.Entry<String, Picture> e : HeadTurnScenes.PICTURES.entrySet()) {
            HeadTurnScenes.isolated(ws -> {
                SkeletonModel sk = HeadTurnScenes.load(new AgentSession(ws), ws, e.getValue());
                Map<String, float[]> before = HeadTurnScenes.corners(sk);
                apply(sk);
                float moved = HeadTurnScenes.largestMove(before, HeadTurnScenes.corners(sk));
                assertTrue(e.getKey() + ": art moved " + moved, moved <= MOVE_TOLERANCE);
                int bones = sk.bones.size;
                apply(sk);
                moved = HeadTurnScenes.largestMove(before, HeadTurnScenes.corners(sk));
                assertTrue(e.getKey() + ": art moved " + moved + " after the second call", moved <= MOVE_TOLERANCE);
                assertEquals(e.getKey() + ": bones after the second call", bones, sk.bones.size);
            });
        }
    }

    @Test(timeout = 60000)
    public void newBonesSitAtTheirArt() throws Exception {
        for (Map.Entry<String, Picture> e : HeadTurnScenes.PICTURES.entrySet()) {
            HeadTurnScenes.isolated(ws -> {
                Picture picture = e.getValue();
                boolean first = picture == HeadTurnScenes.FIRST;
                String face = first ? "face" : "얼굴";
                String bangs = first ? "hair_front" : "앞머리";
                SkeletonModel sk = HeadTurnScenes.load(new AgentSession(ws), ws, picture);
                apply(sk);
                assertBoneAt(e.getKey(), sk, "head", picture.centerX(face), picture.bottomY(face));
                assertBoneAt(e.getKey(), sk, "hair_front", picture.centerX(bangs), picture.topY(bangs));
            });
        }
    }

    private static void assertBoneAt(String what, SkeletonModel sk, String name, float x, float y) {
        BoneModel bone = sk.findBone(name);
        assertNotNull(what + ": bone " + name, bone);
        float[] m = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(bone);
        assertTrue(what + ": " + name + " at " + m[4] + ", " + m[5] + " instead of " + x + ", " + y,
                Math.abs(m[4] - x) <= 1.0f && Math.abs(m[5] - y) <= 1.0f);
    }

    @Test(timeout = 60000)
    public void browsWithKoreanNamesGoToTheirOwnBones() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            Picture picture = HeadTurnScenes.SECOND_FLAT;
            SkeletonModel sk = HeadTurnScenes.load(new AgentSession(ws), ws, picture);
            apply(sk);
            assertEquals("bone of 왼쪽_눈썹", "brow_L", sk.findSlot("왼쪽_눈썹").bone.name);
            assertEquals("bone of 오른쪽_눈썹", "brow_R", sk.findSlot("오른쪽_눈썹").bone.name);
            float eyeX = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(sk.findBone("eye_R"))[4];
            assertTrue("eye_R at x " + eyeX + " is right of the middle of the face at " + picture.centerX("얼굴"), eyeX > picture.centerX("얼굴"));
        });
    }

    @Test
    public void layerNamesAskForTheRightBone() {
        for (String name : new String[] { "코트", "코르셋", "볼레로", "귀걸이", "beard" }) {
            assertTrue(name + " is not part of the head", !"head".equals(AutoRigTemplateEngine.matchSemanticBoneName(name)));
        }
        for (String name : new String[] { "귀", "왼쪽귀", "ear_L", "nose", "코", "볼" }) assertBone("head", name);
        assertBone("eye_L", "눈동자_L");
        assertBone("eye_L", "왼쪽 속눈썹");
        assertBone("eye_R", "흰자_R");
        // The importer turns spaces into underscores.
        assertBone("brow_L", "왼쪽 눈썹");
        assertBone("brow_L", "왼쪽_눈썹");
        assertBone("brow_R", "오른쪽 눈썹");
        assertBone("eye_L", "왼쪽 눈");
        assertBone("eye_R", "오른쪽_눈");
        assertBone("hair_side_L", "왼쪽_옆머리");
        assertBone("head", "ear_main"); // not "arm_..."
        // As before the head turn.
        assertBone("hair_front", "앞머리");
        assertBone("eye_L", "왼쪽눈");
        assertBone("mouth", "입");
        assertBone("torso", "torso_base");
    }

    private static void assertBone(String expected, String layer) {
        assertEquals("bone for " + layer, expected, AutoRigTemplateEngine.matchSemanticBoneName(layer));
    }

    @Test(timeout = 60000)
    public void slotsWithoutABoneAreMovedFromTheRoot() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(new AgentSession(ws), ws, HeadTurnScenes.SECOND_FLAT);
            Map<String, float[]> before = HeadTurnScenes.corners(sk);
            sk.findSlot("입").bone = null;
            sk.findSlot("배경").bone = null;
            apply(sk);
            assertEquals("bone of 입", "mouth", sk.findSlot("입").bone.name);
            assertEquals("bone of 배경", "root", sk.findSlot("배경").bone.name);
            float moved = HeadTurnScenes.largestMove(before, HeadTurnScenes.corners(sk));
            assertTrue("art moved " + moved, moved <= MOVE_TOLERANCE);
        });
    }
}
