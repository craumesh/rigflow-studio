package org.rigflow.editor.puppet;

import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.puppet.HeadTurnScenes.Layer;
import org.rigflow.editor.puppet.HeadTurnScenes.Picture;
import org.rigflow.test.Test;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertNull;
import static org.rigflow.test.Assert.assertThrows;
import static org.rigflow.test.Assert.assertTrue;

/** {@link HeadParts}: which slot belongs to which part of the head. */
public final class HeadTurnPartsTest {
    private static final Layer FACE = Layer.of("face", "", 300, 300, 400, 400);

    private static HeadParts find(Path ws, Layer... layers) throws Exception {
        return HeadParts.find(HeadTurnScenes.load(ws, HeadTurnScenes.picture(layers)));
    }

    private static HeadParts.Group groupOf(HeadParts parts, String slot) {
        for (HeadParts.Group g : parts.groups()) {
            if (g.slots().stream().anyMatch(s -> s.name.equals(slot))) return g;
        }
        return null;
    }

    private static String keyOf(HeadParts parts, String slot) {
        HeadParts.Group g = groupOf(parts, slot);
        return g == null ? null : g.key();
    }

    private static void assertOrnament(HeadParts parts, String slot) {
        HeadParts.Group g = groupOf(parts, slot);
        assertNotNull(slot + " has a group", g);
        assertTrue(slot + " is an ornament", g.ornament());
    }

    @Test(timeout = 60000)
    public void groupsOfTheSecondPictureWithAndWithoutFolders() throws Exception {
        Map<String, Set<String>> expected = new HashMap<>();
        expected.put("face", Set.of("얼굴", "볼"));
        expected.put("hair_back", Set.of("뒷머리"));
        expected.put("neck", Set.of("목"));
        expected.put("ear_L", Set.of("왼쪽_귀"));
        expected.put("ear_R", Set.of("오른쪽_귀"));
        expected.put("nose", Set.of("코"));
        expected.put("mouth", Set.of("입", "이"));
        expected.put("eye_L", Set.of("왼쪽_흰자", "왼쪽_눈동자", "왼쪽_속눈썹"));
        expected.put("eye_R", Set.of("오른쪽_흰자", "오른쪽_눈동자", "오른쪽_속눈썹", "하이라이트"));
        expected.put("eye", Set.of("프레임"));
        expected.put("brow_L", Set.of("왼쪽_눈썹"));
        expected.put("brow_R", Set.of("오른쪽_눈썹"));
        expected.put("hair_side_L", Set.of("왼쪽_옆머리"));
        expected.put("hair_side_R", Set.of("오른쪽_옆머리"));
        expected.put("hair_front", Set.of("앞머리", "음영_복사"));
        expected.put("ornament_1", Set.of("리본", "리본_끈"));
        expected.put("ornament_2", Set.of("레이어_12"));
        for (Picture picture : List.of(HeadTurnScenes.SECOND, HeadTurnScenes.SECOND_FLAT)) {
            HeadTurnScenes.isolated(ws -> {
                HeadParts parts = HeadParts.find(HeadTurnScenes.load(ws, picture));
                String what = picture == HeadTurnScenes.SECOND ? "with folders" : "without folders";
                assertEquals(what + ": face", "얼굴", parts.face().name);
                Map<String, Set<String>> actual = new HashMap<>();
                for (HeadParts.Group g : parts.groups()) {
                    actual.put(g.key(), new TreeSet<>(g.slots().stream().map(s -> s.name).toList()));
                    assertEquals(what + ": " + g.key() + " is an ornament", g.key().startsWith("ornament_"), g.ornament());
                }
                assertEquals(what + ": groups", expected, actual);
                for (String still : List.of("배경", "코트", "재킷", "넥타이")) {
                    assertNull(what + ": group of " + still, groupOf(parts, still));
                }
            });
        }
    }

    @Test(timeout = 60000)
    public void sidesComeFromThePositionNotTheName() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            HeadParts parts = find(ws, FACE, Layer.of("왼쪽 눈", "", 540, 450, 100, 60), Layer.of("오른쪽 눈", "", 360, 450, 100, 60));
            assertEquals("오른쪽 눈 on the left of the picture", "eye_L", keyOf(parts, "오른쪽_눈"));
            assertEquals("왼쪽 눈 on the right of the picture", "eye_R", keyOf(parts, "왼쪽_눈"));
        });
    }

    @Test(timeout = 60000)
    public void namesThatContainOtherNames() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            HeadParts parts = find(ws, FACE, Layer.of("hair_brown", "", 280, 250, 440, 200), Layer.of("hair_ribbon", "", 600, 240, 80, 60));
            HeadParts.Group hair = groupOf(parts, "hair_brown");
            assertNotNull("hair_brown has a group", hair);
            assertEquals("hair_brown over the face", HeadDepthModel.Role.HAIR_FRONT, hair.role());
            assertOrnament(parts, "hair_ribbon");
        });
    }

    @Test(timeout = 60000)
    public void aChairIsNotHair() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            HeadParts parts = find(ws, Layer.of("chair", "", 200, 200, 600, 700), Layer.of("의자", "", 220, 220, 560, 680), FACE,
                    Layer.of("앞머리", "", 280, 240, 440, 200), Layer.of("c_hair", "", 290, 250, 420, 180));
            assertNull("group of chair", groupOf(parts, "chair"));
            assertNull("group of 의자", groupOf(parts, "의자"));
            assertEquals("group of c_hair", "hair_front", keyOf(parts, "c_hair"));
        });
    }

    @Test(timeout = 60000)
    public void aRibbonInTheBodyFolderStaysStill() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            // Over the face, so that only the folder can say that it does not belong to the head.
            HeadParts parts = find(ws, FACE, Layer.of("리본", "body", 450, 500, 100, 60));
            assertNull("group of 리본", groupOf(parts, "리본"));
            assertTrue("리본 is known to stay still", parts.still().stream().anyMatch(s -> s.name.equals("리본")));
        });
    }

    @Test(timeout = 60000)
    public void earsAboveTheFaceAreAnOrnament() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            HeadParts parts = find(ws, FACE, Layer.of("앞머리", "", 280, 240, 440, 200), Layer.of("귀", "", 320, 160, 90, 110));
            assertOrnament(parts, "귀");
        });
    }

    @Test(timeout = 60000)
    public void theLargeHeadIsTheFaceNotItsShadow() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            HeadParts parts = find(ws, Layer.of("head", "", 300, 300, 400, 400), Layer.of("face_shadow", "", 320, 560, 360, 120));
            assertEquals("face", "head", parts.face().name);
        });
    }

    @Test(timeout = 60000)
    public void hairWithHeadInItsNameIsNotTheFace() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            HeadParts parts = find(ws, Layer.of("head_hair_back", "", 200, 200, 600, 700), FACE);
            assertEquals("face", "face", parts.face().name);
            assertEquals("group of head_hair_back", "hair_back", keyOf(parts, "head_hair_back"));
        });
    }

    @Test(timeout = 60000)
    public void aFolderNamedFaceFindsTheFace() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            HeadParts parts = find(ws, Layer.of("피부", "얼굴", 300, 300, 400, 400), Layer.of("배경", "", 0, 0, 1000, 1000));
            assertNotNull("a face is found", parts);
            assertEquals("face", "피부", parts.face().name);
        });
    }

    @Test(timeout = 60000)
    public void noFaceGivesNull() throws Exception {
        HeadTurnScenes.isolated(ws -> assertNull("parts without a face",
                find(ws, Layer.of("상자", "", 300, 300, 400, 400), Layer.of("배경", "", 0, 0, 1000, 1000))));
    }

    @Test(timeout = 60000)
    public void rolesFromTheCaller() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, HeadTurnScenes.SECOND);
            HeadParts parts = HeadParts.find(sk, Map.of("리본", "none", "레이어_12", "hair_back", "음영_복사", "face"));
            assertNull("리본 as none", groupOf(parts, "리본"));
            assertEquals("레이어_12 as hair_back", "hair_back", keyOf(parts, "레이어_12"));
            assertEquals("음영_복사 as face", "face", keyOf(parts, "음영_복사"));
            assertThrows("a slot that does not exist", IllegalArgumentException.class,
                    () -> HeadParts.find(sk, Map.of("없는 슬롯", "face")));
            assertThrows("a role that does not exist", IllegalArgumentException.class,
                    () -> HeadParts.find(sk, Map.of("리본", "elbow")));
        });
    }
}
