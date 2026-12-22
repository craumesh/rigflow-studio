package org.rigflow.editor.puppet;

import com.badlogic.gdx.utils.ShortArray;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.HeadTurnScenes.Layer;
import org.rigflow.editor.puppet.HeadTurnScenes.Picture;
import org.rigflow.test.Test;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/**
 * How well the baked head turn looks like a turning head, measured on the mesh vertices with the real managers.
 * Every measurement is taken and the ones out of bounds are reported together.
 */
public final class HeadTurnMetricsTest {
    /**
     * Where the eyes are, in world units.
     *
     * @param eyeX    distance of the middle of an eye from the middle of the face
     * @param radiusX half the width of the eye white
     */
    private record Eyes(String left, String right, String browLeft, String browRight,
            double eyeX, double eyeY, double radiusX, double radiusY, double browY) {}

    private static final Eyes FIRST = new Eyes("eye_L", "eye_R", "brow_L", "brow_R", 78, 569, 42, 37, 641);
    private static final Eyes SECOND = new Eyes("왼쪽_흰자", "오른쪽_흰자", "왼쪽_눈썹", "오른쪽_눈썹", 112, 964, 58, 56, 1048);
    private static final Eyes THIRD = new Eyes("eye_L", "eye_R", "brow_L", "brow_R", 70, 676, 36, 36, 744);

    @Test(timeout = 60000)
    public void firstPictureAt30Degrees() throws Exception {
        HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, HeadTurnScenes.FIRST), HeadTurnScenes.FIRST, FIRST, 30).assertGoodTurn());
    }

    @Test(timeout = 60000)
    public void secondPictureAt30Degrees() throws Exception {
        HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, HeadTurnScenes.SECOND), HeadTurnScenes.SECOND, SECOND, 30).assertGoodTurn());
    }

    @Test(timeout = 60000)
    public void thirdPictureWithAHeadbandAt30Degrees() throws Exception {
        HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, HeadTurnScenes.THIRD_BAND), HeadTurnScenes.THIRD_BAND, THIRD, 30).assertGoodTurn());
    }

    @Test(timeout = 60000)
    public void thirdPictureWithAHatAt30Degrees() throws Exception {
        HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, HeadTurnScenes.THIRD_HAT), HeadTurnScenes.THIRD_HAT, THIRD, 30).assertGoodTurn());
    }

    @Test(timeout = 60000)
    public void thirdPictureWithHeadphonesAt30Degrees() throws Exception {
        HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, HeadTurnScenes.THIRD_PHONES), HeadTurnScenes.THIRD_PHONES, THIRD, 30).assertGoodTurn());
    }

    @Test(timeout = 60000)
    public void nothingFoldsAt45Degrees() throws Exception {
        HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, HeadTurnScenes.FIRST), HeadTurnScenes.FIRST, FIRST, 45).assertNoFoldAndTheNeckHolds());
        HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, HeadTurnScenes.SECOND), HeadTurnScenes.SECOND, SECOND, 45).assertNoFoldAndTheNeckHolds());
        for (Picture third : List.of(HeadTurnScenes.THIRD_BAND, HeadTurnScenes.THIRD_HAT, HeadTurnScenes.THIRD_PHONES)) {
            HeadTurnScenes.isolated(ws -> new Rig(HeadTurnScenes.load(ws, third), third, THIRD, 45).assertNoFoldAndTheNeckHolds());
        }
    }

    private static final class Rig {
        private final SkeletonModel sk;
        private final Picture picture;
        private final Eyes eyes;
        private final HeadTurnRigBuilder.Settings settings;
        private final HeadParts parts;
        private final HeadParts.Box face;
        private final double halfWidth;
        private final HeadDepthModel depth;
        private final String headBone;
        private final BoneWorldMatrix setup;
        /** World vertices of the head's meshes in the setup pose. */
        private final Map<SlotModel, float[]> rest = new LinkedHashMap<>();
        private final Map<SlotModel, boolean[]> opaque = new HashMap<>();
        private final List<String> failures = new ArrayList<>();

        Rig(SkeletonModel sk, Picture picture, Eyes eyes, float degrees) {
            this.sk = sk;
            this.picture = picture;
            this.eyes = eyes;
            this.settings = new HeadTurnRigBuilder.Settings(degrees, 1.0f, 0.12f);
            this.parts = HeadParts.find(sk);
            this.face = this.parts.faceBox();
            this.halfWidth = this.face.width() / 2;
            this.depth = new HeadDepthModel(this.face.centerX(), this.face.centerY(), this.halfWidth, this.face.height() / 2, 1, 0.12);
            HeadTurnRigBuilder.Report report = HeadTurnRigBuilder.build(sk, this.settings, Map.of());
            assertTrue("head turn succeeds: " + report.error(), report.ok());
            this.headBone = report.headBone();
            this.setup = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
            for (HeadParts.Group g : this.parts.groups()) {
                for (SlotModel slot : g.slots()) {
                    this.rest.put(slot, HeadTurnScenes.art(slot, this.setup));
                    this.opaque.put(slot, this.opaqueVertices(slot));
                }
            }
        }

        void assertNoFoldAndTheNeckHolds() {
            this.checkFolding();
            this.checkTheNeck();
            this.checkEyeWhite(30, 0);
            this.checkEyeWhite(-30, 0);
            this.report();
        }

        void assertGoodTurn() {
            this.checkFolding();
            this.checkAgainstTheRotation();
            this.checkTheEyes();
            this.checkParallax();
            this.checkTurnAndTilt();
            this.checkTheNeck();
            this.checkVertexKeyforms();
            this.checkStillArt();
            this.report();
        }

        private void report() {
            assertTrue(this.picture.layers().size() + " layers at " + this.settings.maxVisualDeg() + " degrees: "
                    + String.join("; ", this.failures), this.failures.isEmpty());
        }

        private void check(String what, double value, boolean good) {
            if (!good) this.failures.add(String.format(Locale.ROOT, "%s is %.4f", what, value));
        }

        private BoneWorldMatrix pose(double x, double y, double z) {
            HeadTurnScenes.pose(this.sk, (float) x, (float) y, (float) z);
            return new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
        }

        private float[] bend(SlotModel slot, float[] points, BoneWorldMatrix world) {
            return HeadTurnScenes.bend(this.sk, slot.name, points, world);
        }

        /** Where a point of a slot's art is in the current pose. */
        private float[] at(String slot, double x, double y) {
            return HeadTurnScenes.bend(this.sk, slot, new float[] { (float) x, (float) y }, new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE));
        }

        private void checkFolding() {
            double smallest = Double.MAX_VALUE;
            String where = "";
            for (int x = -30; x <= 30; x += 5) {
                for (int y = -30; y <= 30; y += 5) {
                    BoneWorldMatrix world = this.pose(x, y, 0);
                    for (Map.Entry<SlotModel, float[]> e : this.rest.entrySet()) {
                        float[] before = e.getValue();
                        float[] after = this.bend(e.getKey(), before, world);
                        ShortArray t = ((MeshAttachmentModel) e.getKey().activeAttachment).triangles;
                        for (int i = 0; i < t.size; i += 3) {
                            double ratio = area(after, t.get(i), t.get(i + 1), t.get(i + 2)) / area(before, t.get(i), t.get(i + 1), t.get(i + 2));
                            if (ratio < smallest) {
                                smallest = ratio;
                                where = e.getKey().name + " at " + x + ", " + y;
                            }
                        }
                    }
                }
            }
            this.check("smallest triangle ratio (" + where + ")", smallest, smallest > 0);
        }

        /** The baked, interpolated warp against {@link HeadDepthModel} itself, where the art is opaque. */
        private void checkAgainstTheRotation() {
            double sum = 0, max = 0, diagonal = 0;
            long count = 0;
            String where = "";
            double[] ideal = new double[2];
            for (int x = -30; x <= 30; x += 5) {
                for (int y = -30; y <= 30; y += 5) {
                    BoneWorldMatrix world = this.pose(x, y, 0);
                    double[] turn = this.settings.visualAngles(x, y);
                    for (HeadParts.Group g : this.parts.groups()) {
                        for (SlotModel slot : g.slots()) {
                            float[] p = this.rest.get(slot);
                            float[] q = this.bend(slot, p, world);
                            boolean[] visible = this.opaque.get(slot);
                            for (int i = 0; i < p.length; i += 2) {
                                if (!visible[i / 2]) continue;
                                this.depth.project(g.part(), p[i], p[i + 1], turn[0], turn[1], ideal);
                                double d = Math.hypot(q[i] - ideal[0], q[i + 1] - ideal[1]);
                                sum += d;
                                count++;
                                if (d > max) {
                                    max = d;
                                    where = slot.name + " at " + x + ", " + y;
                                }
                                if (Math.abs(x) == 30 && Math.abs(y) == 30) diagonal = Math.max(diagonal, d);
                            }
                        }
                    }
                }
            }
            assertTrue("opaque vertices were measured", count > 0);
            double mean = 100 * sum / count / this.halfWidth;
            max = 100 * max / this.halfWidth;
            diagonal = 100 * diagonal / this.halfWidth;
            this.check("mean difference from the rotation in %", mean, mean <= 1);
            this.check("largest difference from the rotation in % (" + where + ")", max, max <= 5);
            this.check("largest difference from the rotation in % on the diagonal", diagonal, diagonal <= 5);
        }

        private void checkTheEyes() {
            Eyes e = this.eyes;
            double cx = this.face.centerX();
            String faceSlot = this.parts.face().name;
            double eyeLine = 0, axis = 0;
            for (int x : new int[] { -30, 30 }) {
                for (int y : new int[] { -30, 30 }) {
                    this.pose(x, y, 0);
                    eyeLine = Math.max(eyeLine, slope(this.at(e.left(), cx - e.eyeX(), e.eyeY()), this.at(e.right(), cx + e.eyeX(), e.eyeY())));
                    float[] chin = this.at(faceSlot, cx, this.face.minY() + 2);
                    float[] l = this.at(e.browLeft(), cx - e.eyeX(), e.browY());
                    float[] r = this.at(e.browRight(), cx + e.eyeX(), e.browY());
                    axis = Math.max(axis, Math.abs(Math.toDegrees(Math.atan2((l[0] + r[0]) / 2 - chin[0], (l[1] + r[1]) / 2 - chin[1]))));
                }
            }
            this.check("slope of the line through the eyes in degrees", eyeLine, eyeLine <= 12);
            this.check("slope of the axis from chin to brows in degrees", axis, axis <= 12);

            double slant = 0;
            for (int y : new int[] { -30, 30 }) {
                this.pose(0, y, 0);
                slant = Math.max(slant, slope(this.at(e.right(), cx + e.eyeX() - e.radiusX(), e.eyeY()),
                        this.at(e.right(), cx + e.eyeX() + e.radiusX(), e.eyeY())));
            }
            this.check("slant of an eye in degrees", slant, slant <= 10);

            this.pose(30, 0, 0);
            double far = 100 * this.eyeWidth(e.right(), cx + e.eyeX());
            double near = 100 * this.eyeWidth(e.left(), cx - e.eyeX());
            this.check("width of the far eye in %", far, far >= 60);
            this.check("width of the near eye in %", near, near <= 120);

            for (int[] p : new int[][] { { 30, 0 }, { 30, 30 }, { 30, -30 }, { 0, 30 }, { 0, -30 } }) this.checkEyeWhite(p[0], p[1]);
        }

        /** The white of the eye on the far side, the right one without a turn, stays on the face. */
        private void checkEyeWhite(int x, int y) {
            Eyes e = this.eyes;
            String slot = x < 0 ? e.left() : e.right();
            double middle = this.face.centerX() + (x < 0 ? -e.eyeX() : e.eyeX());
            BoneWorldMatrix world = this.pose(x, y, 0);
            float[] turned = HeadTurnScenes.bend(this.sk, this.parts.face().name, this.outlineOfTheFace(), world);
            double out = 0;
            for (int i = 0; i < 72; i++) {
                double angle = i * Math.PI / 36;
                float[] q = this.at(slot, middle + e.radiusX() * Math.cos(angle), e.eyeY() + e.radiusY() * Math.sin(angle));
                out = Math.max(out, outside(q[0], q[1], turned));
            }
            this.check("eye white outside the face at " + x + ", " + y, out, out <= 2);
        }

        private double eyeWidth(String slot, double centerX) {
            Eyes e = this.eyes;
            return (this.at(slot, centerX + e.radiusX(), e.eyeY())[0] - this.at(slot, centerX - e.radiusX(), e.eyeY())[0]) / (2 * e.radiusX());
        }

        private void checkParallax() {
            this.pose(30, 0, 0);
            Map<HeadDepthModel.Role, Double> shift = new HashMap<>();
            double ears = Double.NEGATIVE_INFINITY;
            for (HeadParts.Group g : this.parts.groups()) {
                double x = g.box().centerX();
                double y = g.role() == HeadDepthModel.Role.HAIR_BACK ? this.face.centerY() : g.box().centerY();
                double dx = this.at(g.slots().getFirst().name, x, y)[0] - x;
                if (g.role() == HeadDepthModel.Role.EAR) ears = Math.max(ears, dx);
                else shift.put(g.role(), dx);
            }
            double nose = shift.get(HeadDepthModel.Role.NOSE);
            double skin = shift.get(HeadDepthModel.Role.FACE);
            double back = shift.get(HeadDepthModel.Role.HAIR_BACK);
            this.check("nose ahead of the face", nose - skin, nose > skin);
            this.check("face ahead of the ears", skin - ears, skin > ears && ears > Double.NEGATIVE_INFINITY);
            this.check("face shift to the right", skin, skin > 0);
            this.check("shift of the back hair", back, back < 0);
        }

        /** Turning and tilting at once is the turned art, tilted about the head bone. The neck only follows with its top. */
        private void checkTurnAndTilt() {
            double max = 0, low = 0;
            float[] pivot = this.setup.of(this.sk.findBone(this.headBone));
            double cos = Math.cos(Math.toRadians(20)), sin = Math.sin(Math.toRadians(20));
            for (HeadParts.Group g : this.parts.groups()) {
                boolean neck = g.role() == HeadDepthModel.Role.NECK;
                for (SlotModel slot : g.slots()) {
                    float[] front = this.rest.get(slot);
                    float top = Float.NEGATIVE_INFINITY, bottom = Float.POSITIVE_INFINITY;
                    for (int i = 1; i < front.length; i += 2) {
                        top = Math.max(top, front[i]);
                        bottom = Math.min(bottom, front[i]);
                    }
                    float[] turned = this.bend(slot, this.rest.get(slot), this.pose(30, 0, 0));
                    BoneWorldMatrix world = this.pose(30, 0, 30);
                    float[] both = this.bend(slot, HeadTurnScenes.art(slot, world), world);
                    for (int i = 0; i < turned.length; i += 2) {
                        if (neck && front[i + 1] <= bottom + 0.01f) low = Math.max(low, Math.hypot(both[i] - front[i], both[i + 1] - front[i + 1]));
                        if (neck && front[i + 1] < top - 0.01f) continue;
                        double dx = turned[i] - pivot[4], dy = turned[i + 1] - pivot[5];
                        max = Math.max(max, Math.hypot(pivot[4] + dx * cos - dy * sin - both[i], pivot[5] + dx * sin + dy * cos - both[i + 1]));
                    }
                }
            }
            this.check("error of turn and tilt together", max, max <= 0.1);
            this.check("movement of the lower edge of the neck", low, low <= 1);
        }

        /** The top of the neck stays behind the face: tilting the head must not bring out more of it than turning does. */
        private void checkTheNeck() {
            SlotModel neck = this.parts.groups().stream().filter(g -> g.role() == HeadDepthModel.Role.NECK).findFirst().orElseThrow().slots().getFirst();
            Skin top = new Skin(neck, this.topOfTheNeck(neck));
            Skin outline = new Skin(this.parts.face(), this.outlineOfTheFace());
            double level = 0, tilted = 0;
            for (int z : new int[] { -30, 0, 30 }) {
                for (int x = -30; x <= 30; x += 15) {
                    for (int y = -30; y <= 30; y += 15) {
                        BoneWorldMatrix world = this.pose(x, y, z);
                        float[] points = top.at(world);
                        float[] face = outline.at(world);
                        double out = 0;
                        for (int i = 0; i < points.length; i += 2) out = Math.max(out, outside(points[i], points[i + 1], face));
                        if (z == 0) level = Math.max(level, out);
                        else tilted = Math.max(tilted, out);
                    }
                }
            }
            this.check("top of the neck outside the tilted face (" + level + " without the tilt)", tilted, tilted - level <= 0.01 * this.face.width());
            // The neck of the third picture is drawn too short to stay hidden.
            if (this.eyes != THIRD && this.settings.maxVisualDeg() == 30) {
                this.check("top of the neck outside the face", Math.max(level, tilted), Math.max(level, tilted) <= 1);
            }
        }

        /** World points of the highest opaque pixel in each column of the neck, as far as they are near the top of the image. */
        private float[] topOfTheNeck(SlotModel neck) {
            Layer layer = this.picture.layer(neck.name);
            BufferedImage image = layer.image();
            HeadParts.Box b = HeadParts.artBox(this.setup, neck);
            List<Float> points = new ArrayList<>();
            for (int x = 0; x < layer.width(); x++) {
                for (int y = 0; y < 0.12 * layer.height(); y++) {
                    if (image.getRGB(x, y) >>> 24 <= 127) continue;
                    points.add(b.minX() + (x + 0.5f) * b.width() / layer.width());
                    points.add(b.maxY() - (y + 0.5f) * b.height() / layer.height());
                    break;
                }
            }
            assertTrue("the neck has a top", !points.isEmpty());
            float[] out = new float[points.size()];
            for (int i = 0; i < out.length; i++) out[i] = points.get(i);
            return out;
        }

        /** Points on a slot's art that move with the triangles of its mesh, and then with its warps. */
        private final class Skin {
            private final SlotModel slot;
            /** For each point three vertices and their shares. */
            private final int[] corners;
            private final double[] shares;

            Skin(SlotModel slot, float[] points) {
                this.slot = slot;
                int count = points.length / 2;
                this.corners = new int[count * 3];
                this.shares = new double[count * 3];
                float[] v = Rig.this.rest.get(slot);
                ShortArray t = ((MeshAttachmentModel) slot.activeAttachment).triangles;
                for (int p = 0; p < count; p++) {
                    double x = points[p * 2], y = points[p * 2 + 1], best = Double.NEGATIVE_INFINITY;
                    for (int i = 0; i < t.size; i += 3) {
                        int a = t.get(i), b = t.get(i + 1), c = t.get(i + 2);
                        double whole = area(v, a, b, c);
                        double sb = ((x - v[2 * a]) * (v[2 * c + 1] - v[2 * a + 1]) - (y - v[2 * a + 1]) * (v[2 * c] - v[2 * a])) / whole;
                        double sc = ((v[2 * b] - v[2 * a]) * (y - v[2 * a + 1]) - (v[2 * b + 1] - v[2 * a + 1]) * (x - v[2 * a])) / whole;
                        double inside = Math.min(1 - sb - sc, Math.min(sb, sc));
                        if (inside <= best) continue;
                        best = inside;
                        this.corners[p * 3] = a;
                        this.corners[p * 3 + 1] = b;
                        this.corners[p * 3 + 2] = c;
                        this.shares[p * 3] = 1 - sb - sc;
                        this.shares[p * 3 + 1] = sb;
                        this.shares[p * 3 + 2] = sc;
                    }
                    assertTrue("a point of " + slot.name + " lies on its mesh: " + best, best > -1.0E-3);
                }
            }

            float[] at(BoneWorldMatrix world) {
                float[] v = HeadTurnScenes.art(this.slot, world);
                float[] out = new float[this.corners.length / 3 * 2];
                for (int p = 0; p < out.length / 2; p++) {
                    for (int axis = 0; axis < 2; axis++) {
                        double sum = 0;
                        for (int k = p * 3; k < p * 3 + 3; k++) sum += this.shares[k] * v[this.corners[k] * 2 + axis];
                        out[p * 2 + axis] = (float) sum;
                    }
                }
                return Rig.this.bend(this.slot, out, world);
            }
        }

        /** Runtimes that blend vertex positions between keyforms show the same as the warp. */
        private void checkVertexKeyforms() {
            double max = 0, tx = 1 / 3.0, ty = 2 / 3.0;
            for (Map.Entry<SlotModel, float[]> e : this.rest.entrySet()) {
                float[] k00 = this.bend(e.getKey(), e.getValue(), this.pose(15, 0, 0));
                float[] k10 = this.bend(e.getKey(), e.getValue(), this.pose(30, 0, 0));
                float[] k01 = this.bend(e.getKey(), e.getValue(), this.pose(15, 15, 0));
                float[] k11 = this.bend(e.getKey(), e.getValue(), this.pose(30, 15, 0));
                float[] v = this.bend(e.getKey(), e.getValue(), this.pose(20, 10, 0));
                for (int i = 0; i < v.length; i++) {
                    double blended = (k00[i] * (1 - tx) + k10[i] * tx) * (1 - ty) + (k01[i] * (1 - tx) + k11[i] * tx) * ty;
                    max = Math.max(max, Math.abs(v[i] - blended));
                }
            }
            this.check("difference from blended vertex keyforms", max, max <= 0.01);
        }

        private void checkStillArt() {
            BoneWorldMatrix world = this.pose(30, 30, 30);
            double max = 0;
            int count = 0;
            for (SlotModel slot : this.sk.slots) {
                if (this.rest.containsKey(slot)) continue;
                count++;
                max = Math.max(max, HeadTurnScenes.difference(HeadTurnScenes.art(slot, this.setup),
                        this.bend(slot, HeadTurnScenes.art(slot, world), world)));
            }
            assertEquals("slots that are not part of the head", this.picture == HeadTurnScenes.SECOND ? 4 : 1, count);
            this.check("movement of art that is not part of the head", max, max <= 0.05);
        }

        private boolean[] opaqueVertices(SlotModel slot) {
            BufferedImage image = this.picture.layer(slot.name).image();
            var uvs = ((MeshAttachmentModel) slot.activeAttachment).regionUvs;
            boolean[] out = new boolean[uvs.size / 2];
            for (int i = 0; i < out.length; i++) {
                int x = Math.min(image.getWidth() - 1, (int) (uvs.get(i * 2) * image.getWidth()));
                int y = Math.min(image.getHeight() - 1, (int) (uvs.get(i * 2 + 1) * image.getHeight()));
                out[i] = image.getRGB(x, y) >>> 24 > 32;
            }
            return out;
        }

        /** World polygon around the opaque pixels of the face: up the right side of the rows and down the left. */
        private float[] outlineOfTheFace() {
            Layer layer = this.picture.layer(this.parts.face().name);
            BufferedImage image = layer.image();
            HeadParts.Box b = this.face;
            List<float[]> left = new ArrayList<>(), right = new ArrayList<>();
            for (int y = 0; y < layer.height(); y++) {
                int first = -1, last = -1;
                for (int x = 0; x < layer.width(); x++) {
                    if (image.getRGB(x, y) >>> 24 <= 128) continue;
                    if (first < 0) first = x;
                    last = x;
                }
                if (first < 0) continue;
                float worldY = b.maxY() - (y + 0.5f) * b.height() / layer.height();
                left.add(new float[] { b.minX() + first * b.width() / layer.width(), worldY });
                right.add(new float[] { b.minX() + (last + 1) * b.width() / layer.width(), worldY });
            }
            Collections.reverse(right);
            left.addAll(right);
            float[] out = new float[left.size() * 2];
            for (int i = 0; i < left.size(); i++) {
                out[i * 2] = left.get(i)[0];
                out[i * 2 + 1] = left.get(i)[1];
            }
            return out;
        }
    }

    private static double area(float[] v, int a, int b, int c) {
        return (v[2 * b] - v[2 * a]) * (double) (v[2 * c + 1] - v[2 * a + 1]) - (v[2 * b + 1] - v[2 * a + 1]) * (double) (v[2 * c] - v[2 * a]);
    }

    private static double slope(float[] from, float[] to) {
        return Math.abs(Math.toDegrees(Math.atan2(to[1] - from[1], to[0] - from[0])));
    }

    /** Distance of a point from the polygon, 0 inside. */
    private static double outside(double x, double y, float[] polygon) {
        int n = polygon.length / 2;
        boolean inside = false;
        double best = Double.MAX_VALUE;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double xi = polygon[2 * i], yi = polygon[2 * i + 1], xj = polygon[2 * j], yj = polygon[2 * j + 1];
            if (yi > y != yj > y && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside;
            double dx = xj - xi, dy = yj - yi, l = dx * dx + dy * dy;
            double t = l == 0 ? 0 : Math.max(0, Math.min(1, ((x - xi) * dx + (y - yi) * dy) / l));
            best = Math.min(best, Math.hypot(x - xi - t * dx, y - yi - t * dy));
        }
        return inside ? 0 : best;
    }
}
