package org.rigflow.editor.puppet;

import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.puppet.HeadTurnScenes.Picture;
import org.rigflow.test.Test;
import java.util.List;
import java.util.Locale;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/** How far ornaments slide on what they touch, at the ends of the turn, and which group they are in. */
public final class HeadTurnOrnamentTest {
    private static final int[][] ENDS = { { 30, 0 }, { -30, 0 }, { 0, 30 }, { 0, -30 }, { 30, 30 }, { -30, 30 }, { 30, -30 }, { -30, -30 } };

    /** A point of the picture, in canvas coordinates, where an ornament touches the art under it. */
    private record Contact(String ornament, String host, double x, double y) {}

    /**
     * @param group  the group all ornaments are in, or null when they have groups of their own
     * @param limit  largest slip in percent of half the width of the face
     */
    private static void assertStaysOn(Picture picture, String group, double limit, Contact... contacts) throws Exception {
        HeadTurnScenes.isolated(ws -> {
            SkeletonModel sk = HeadTurnScenes.load(ws, picture);
            HeadParts parts = HeadParts.find(sk);
            for (Contact c : contacts) {
                HeadParts.Group g = parts.groups().stream().filter(p -> p.slots().stream().anyMatch(s -> s.name.equals(c.ornament())))
                        .findFirst().orElseThrow(() -> new AssertionError(c.ornament() + " is in no group"));
                assertEquals(c.ornament() + " keeps its own shape (" + g.key() + ")", group == null, g.ornament());
                if (group != null) assertTrue(c.ornament() + " is in " + g.key(), g.key().startsWith(group));
                if (group != null && group.equals("ear")) assertEquals("group of " + c.ornament(), c.host(), g.key());
            }
            HeadTurnScenes.build(sk, 30);
            double worst = 0;
            String where = "";
            for (int[] end : ENDS) {
                HeadTurnScenes.pose(sk, end[0], end[1], 0);
                BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
                for (Contact c : contacts) {
                    float[] point = { (float) (c.x() - picture.width() * 0.5), (float) (picture.height() - c.y()) };
                    float[] ornament = HeadTurnScenes.bend(sk, c.ornament(), point, world);
                    float[] host = HeadTurnScenes.bend(sk, c.host(), point, world);
                    double slip = Math.hypot(ornament[0] - host[0], ornament[1] - host[1]);
                    if (slip >= worst) {
                        worst = slip;
                        where = c.ornament() + " on " + c.host() + " at " + end[0] + ", " + end[1];
                    }
                }
            }
            double percent = 100 * worst / (parts.faceBox().width() / 2);
            assertTrue(String.format(Locale.ROOT, "%s slips %.3f%%, more than %.1f%%", where, percent, limit), percent <= limit);
        });
    }

    @Test(timeout = 60000)
    public void aHeadbandMovesWithTheBangs() throws Exception {
        assertStaysOn(HeadTurnScenes.THIRD_BAND, "hair_front", 0.1,
                new Contact("headband", "hair_front", 500, 322), new Contact("headband", "hair_front", 420, 342),
                new Contact("headband", "hair_front", 580, 342), new Contact("headband", "hair_front", 360, 400),
                new Contact("headband", "hair_front", 640, 400));
    }

    @Test(timeout = 60000)
    public void aCapMovesWithTheBangs() throws Exception {
        assertStaysOn(HeadTurnScenes.THIRD_CAP, "hair_front", 0.1,
                new Contact("cap", "hair_front", 500, 395), new Contact("cap", "hair_front", 390, 390),
                new Contact("cap", "hair_front", 610, 390), new Contact("cap", "hair_front", 500, 310));
    }

    /** Only the top of the band: that the cups slip on the ears is a known limit. */
    @Test(timeout = 60000)
    public void theBandOfHeadphonesMovesWithTheBangs() throws Exception {
        assertStaysOn(HeadTurnScenes.THIRD_PHONES, "hair_front", 0.1, new Contact("headphones", "hair_front", 500, 300));
    }

    @Test(timeout = 60000)
    public void earringsMoveWithTheEarOnTheirSide() throws Exception {
        assertStaysOn(HeadTurnScenes.THIRD_EARRINGS, "ear", 0.1,
                new Contact("earring_L", "ear_L", 346, 556), new Contact("earring_R", "ear_R", 654, 556));
    }

    @Test(timeout = 60000)
    public void catEarsStayNearTheHair() throws Exception {
        assertStaysOn(HeadTurnScenes.THIRD_CAT_EARS, null, 5,
                new Contact("cat_ear_L", "hair_front", 420, 318), new Contact("cat_ear_R", "hair_front", 580, 318));
    }

    @Test(timeout = 60000)
    public void hornsStayNearTheHair() throws Exception {
        assertStaysOn(HeadTurnScenes.THIRD_HORNS, null, 8,
                new Contact("horn_L", "hair_front", 430, 318), new Contact("horn_R", "hair_front", 570, 318));
    }

    @Test(timeout = 60000)
    public void aTallHatStaysNearTheHair() throws Exception {
        assertStaysOn(HeadTurnScenes.THIRD_HAT, null, 12,
                new Contact("hat", "hair_front", 500, 385), new Contact("hat", "hair_front", 400, 380), new Contact("hat", "hair_front", 600, 380));
    }

    @Test(timeout = 60000)
    public void earringsWithKoreanNamesGoToTheEarOnTheirSide() throws Exception {
        for (String name : List.of("귀걸이", "귀고리")) {
            HeadTurnScenes.isolated(ws -> {
                HeadParts parts = HeadParts.find(HeadTurnScenes.load(ws, HeadTurnScenes.third(
                        HeadTurnScenes.Layer.of(name + " 1", "", 331, 548, 30, 60), HeadTurnScenes.Layer.of(name + " 2", "", 639, 548, 30, 60))));
                for (HeadParts.Group g : parts.groups()) {
                    List<String> slots = g.slots().stream().map(s -> s.name).toList();
                    if (g.key().equals("ear_L")) assertEquals("ear_L", List.of("ear_L", name + "_1"), slots);
                    else if (g.key().equals("ear_R")) assertEquals("ear_R", List.of("ear_R", name + "_2"), slots);
                    else assertTrue(g.key() + " has no earring: " + slots, slots.stream().noneMatch(s -> s.startsWith(name)));
                }
            });
        }
    }
}
