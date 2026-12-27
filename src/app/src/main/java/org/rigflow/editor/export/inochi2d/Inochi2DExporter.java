package org.rigflow.editor.export.inochi2d;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PoseSnapshot;
import org.rigflow.editor.puppet.PosedSlot;
import org.rigflow.editor.puppet.PuppetParameter;
import org.rigflow.editor.puppet.PuppetRigManager;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Clean-room exporter for the open BSD-2-Clause Inochi2D puppet formats (.inx JSON and .inp container), written to
 * the Inochi2D 0.8 layout that Inochi Creator and Inochi Session load.
 *
 * <ul>
 *   <li>Bones become a {@code Node} tree. Each slot becomes a {@code Part} under its deformation frame: the warp chain's
 *       anchor bone for warped slots (so child-bone motion such as a blink is baked into the part's deformation and
 *       adds to the warp instead of scaling it), otherwise the slot's own bone. Inochi2D is y-down: y and rotations
 *       are mirrored, rotations are in radians.</li>
 *   <li>Parts carry real geometry: smart meshes as they are, warped regions as a grid mesh, other regions as a quad.
 *       Textures are premultiplied by alpha, as Inochi2D draws with {@code GL_ONE, GL_ONE_MINUS_SRC_ALPHA}.</li>
 *   <li>Parameters are exported by sampling the rig: at every axis point the puppet is evaluated and the bone offsets
 *       ({@code transform.*}), per-vertex deformation ({@code deform}), slot opacity ({@code opacity}) and draw-order
 *       shifts ({@code zSort}) are recorded on the matching nodes. Parameters joined by a 2D binding (e.g. head X/Y)
 *       become one vec2 parameter.</li>
 *   <li>Opacity: a slot's first varying parameter carries its absolute alpha (base opacity 1); other parameters that
 *       drive the same slot carry a multiplier sampled with the first one at its peak, since Inochi2D multiplies.</li>
 *   <li>Spring chains become {@code SimplePhysics} pendulums on the chain root's parent node, each driving its own vec2
 *       parameter whose x (swing angle / pi) rotates the chain bones, sampled like any other parameter. Art that
 *       follows the swing by deformation moves on straight lines between two axis points, so these are placed closely
 *       enough for {@link #SWING_TOLERANCE}.</li>
 *   <li>Inochi2D nodes only move, turn, and scale. Bone shear and other transform modes than normal have no counterpart;
 *       the vertices of the parts take them over.</li>
 * </ul>
 * Known limits: extended blend modes are written as Normal; bindings over three or more parameters are only sampled
 * along each axis; where two parameters move the same art and their effects do not simply add up, the result between
 * them is an approximation.
 */
public final class Inochi2DExporter {
    public static final byte[] MAGIC_TRNSRTS = "TRNSRTS\0".getBytes(StandardCharsets.US_ASCII);
    public static final byte[] MAGIC_TEX_SECT = "TEX_SECT".getBytes(StandardCharsets.US_ASCII);
    public static final byte TEX_FORMAT_PNG = 0;
    /** Inochi2D's "no texture" slot index ({@code uint.max}). */
    static final long NO_TEXTURE = 4294967295L;
    /** Region grid resolution used when a warp deformer bends the region. */
    static final int WARPED_REGION_SEGMENTS = 10;
    /** Puppet physics constants written to the file: Inochi2D gravity is driver gravity x 9.8 x pixelsPerMeter. */
    static final float PIXELS_PER_METER = 1000.0f;
    static final float GRAVITY = 9.8f;
    /** How far, in pixels of the art, a swinging part may be off between two axis points of its physics parameter. */
    static final float SWING_TOLERANCE = 0.25f;
    /**
     * How often the span between two axis points of a physics parameter is halved at most. Each halving leaves a quarter
     * of the distance between an arc and its chord: eight bring a full turn at a radius of 3000 pixels into the tolerance.
     */
    private static final int MAX_SWING_HALVINGS = 8;
    private static final float EPS_POS = 0.01f;
    private static final float EPS_VAL = 1.0e-4f;

    private Inochi2DExporter() {}

    public static String exportInxJson(SkeletonModel skeleton, String author) {
        return buildInxJson(skeleton, author, null);
    }

    public static byte[] exportInp(SkeletonModel skeleton, String author, List<byte[]> pngTextures) {
        byte[] jsonBytes = exportInxJson(skeleton, author).getBytes(StandardCharsets.UTF_8);
        List<byte[]> tex = new ArrayList<>();
        if (pngTextures != null) {
            for (byte[] png : pngTextures) tex.add(premultiplyPng(png));
        }
        return packInpContainer(jsonBytes, tex);
    }

    /** Gathers & deduplicates the slot PNGs, premultiplies them by alpha and writes them into TEX_SECT. */
    public static byte[] exportInpAutoTextures(SkeletonModel skeleton, String author, Map<String, byte[]> textureOverrides) {
        Map<String, byte[]> overrides = textureOverrides == null ? Map.of() : textureOverrides;
        Map<String, Integer> pathToTexIdx = new LinkedHashMap<>();
        List<byte[]> gathered = new ArrayList<>();
        if (skeleton != null && skeleton.slots != null) {
            for (SlotModel slot : skeleton.slots) {
                if (slot == null) continue;
                String imgPath = imagePathOf(attachmentOf(slot));
                if (imgPath == null || imgPath.isBlank() || pathToTexIdx.containsKey(imgPath)) continue;
                byte[] png = resolvePng(skeleton, imgPath, overrides);
                if (png != null && png.length > 0) {
                    pathToTexIdx.put(imgPath, gathered.size());
                    gathered.add(premultiplyPng(png));
                }
            }
        }
        String json = buildInxJson(skeleton, author, pathToTexIdx);
        return packInpContainer(json.getBytes(StandardCharsets.UTF_8), gathered);
    }

    /**
     * Returns the PNG with RGB multiplied by alpha (RGB = 0 where alpha = 0), re-encoded as 8-bit RGBA. Bytes that do
     * not decode as an image are returned unchanged.
     */
    static byte[] premultiplyPng(byte[] png) {
        if (png == null || png.length == 0) return png;
        BufferedImage src;
        try {
            src = ImageIO.read(new ByteArrayInputStream(png));
        } catch (IOException | RuntimeException e) {
            return png;
        }
        if (src == null) return png;
        int w = src.getWidth(), h = src.getHeight();
        int[] px = src.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = c >>> 24;
            if (a == 255) continue;
            if (a == 0) {
                px[i] = 0;
                continue;
            }
            int r = (((c >>> 16) & 0xFF) * a + 127) / 255;
            int g = (((c >>> 8) & 0xFF) * a + 127) / 255;
            int b = ((c & 0xFF) * a + 127) / 255;
            px[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, w, h, px, 0, w);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(png.length);
        try {
            if (!ImageIO.write(out, "png", bytes)) return png;
        } catch (IOException e) {
            return png;
        }
        return bytes.toByteArray();
    }

    // ------------------------------------------------------------------ geometry

    /** A Part's mesh, and the bone whose node it is placed under. */
    private static final class PartGeometry {
        final SlotModel slot;
        final BoneModel frame;     // node the part hangs under; vertices and deformation are in its local space
        final float[] uv01;        // 0..1, (0,0) top-left
        final short[] indices;
        final int segments;        // cells along each side of a region, 0 for other parts
        final float width, height; // rectangle around the bone for a slot without usable geometry

        PartGeometry(SlotModel slot, BoneModel frame, float[] uv01, short[] indices, int segments, float width, float height) {
            this.slot = slot;
            this.frame = frame;
            this.uv01 = uv01;
            this.indices = indices;
            this.segments = segments;
            this.width = width;
            this.height = height;
        }

        /** Vertices in the world, y up. */
        float[] world(PosedSlot posed) {
            AttachmentModel att = attachmentOf(this.slot);
            if (this.width > 0.0f) {
                float hw = this.width * 0.5f;
                float hh = this.height * 0.5f;
                float[] corners = { -hw, hh, hw, hh, -hw, -hh, hw, -hh };
                BoneWorldMatrix.transform(posed.bones().of(this.slot.bone), corners);
                return corners;
            }
            return att instanceof MeshAttachmentModel m ? posed.mesh(this.slot, m)
                    : posed.region(this.slot, (RegionAttachmentModel) att, this.segments);
        }
    }

    private static AttachmentModel attachmentOf(SlotModel slot) {
        return slot.activeAttachment != null ? slot.activeAttachment : slot.animateAttachment;
    }

    private static String imagePathOf(AttachmentModel att) {
        if (att instanceof RegionAttachmentModel r) return r.imagePath;
        if (att instanceof MeshAttachmentModel m) return m.imagePath;
        return null;
    }

    /** @param nodes the matrices of the bone nodes at rest */
    private static PartGeometry geometryOf(SlotModel slot, Map<BoneModel, float[]> nodes) {
        AttachmentModel att = attachmentOf(slot);
        BoneModel anchor = PosedSlot.anchorOf(slot);
        BoneModel frame = anchor != null ? anchor : slot.bone;
        // Nothing can be placed under a node that is scaled to nothing.
        while (frame != null && nodes.containsKey(frame) && BoneWorldMatrix.isFlat(nodes.get(frame))) frame = frame.parent;
        if (att instanceof MeshAttachmentModel m && m.vertices != null && m.vertices.size >= 6
                && m.triangles != null && m.triangles.size >= 3
                && m.regionUvs != null && m.regionUvs.size >= m.vertices.size) {
            float[] uv = new float[m.vertices.size];
            System.arraycopy(m.regionUvs.items, 0, uv, 0, uv.length);
            return new PartGeometry(slot, frame, uv, m.triangles.toArray(), 0, 0.0f, 0.0f);
        }
        if (att instanceof RegionAttachmentModel) {
            int segments = PosedSlot.isWarped(slot) ? WARPED_REGION_SEGMENTS : 1;
            return new PartGeometry(slot, frame, PosedSlot.gridUvs(segments), PosedSlot.gridTriangles(segments), segments, 0.0f, 0.0f);
        }
        // A mesh without triangles is a rectangle. Without anything to draw, a tiny one keeps the node, so that
        // bindings and masks can still refer to it.
        MeshAttachmentModel m = att instanceof MeshAttachmentModel mesh ? mesh : null;
        return new PartGeometry(slot, frame, PosedSlot.gridUvs(1), PosedSlot.gridTriangles(1), 0,
                m == null ? 1.0f : Math.max(1.0f, m.width), m == null ? 1.0f : Math.max(1.0f, m.height));
    }

    // ------------------------------------------------------------------ rig sampling

    /** Everything a parameter value changes, captured from one evaluation of the rig. */
    private static final class Sample {
        final Map<BoneModel, float[]> bone = new HashMap<>();    // x, y (y up), rotation in degrees, scaleX, scaleY
        final Map<String, float[]> partLocal = new HashMap<>();  // slot -> frame-local vertex positions (y up)
        final Map<String, float[]> partWorld = new HashMap<>();  // slot -> world vertex positions (y up)
        final Map<String, Float> alpha = new HashMap<>();
        final Map<String, Float> order = new HashMap<>();
    }

    /** Puts the rig in its setup pose and applies parameters, then bone rotations. */
    private static void poseRig(SkeletonModel sk, Map<String, Float> params, Map<String, Float> boneRotDeltaDeg) {
        for (BoneModel b : sk.bones) {
            b.animateX = b.setupX;
            b.animateY = b.setupY;
            b.animateRotation = b.setupRotation;
            b.animateScaleX = b.setupScaleX;
            b.animateScaleY = b.setupScaleY;
            b.animateShearX = b.setupShearX;
            b.animateShearY = b.setupShearY;
        }
        for (SlotModel s : sk.slots) {
            if (s != null && s.animateColor != null && s.setupColor != null) s.animateColor.a = s.setupColor.a;
        }
        // Warp deformers that no parameter bends were bent by hand, and stay so.
        for (ParameterBinding b : PuppetRigManager.allBindings()) {
            WarpDeformer w = b.targetKind == ParameterBinding.TargetKind.WARP_DEFORMER ? WarpDeformerManager.get(b.targetId) : null;
            if (w != null) w.resetToRest();
        }
        for (Map.Entry<String, Float> e : params.entrySet()) PuppetRigManager.setParameterValue(e.getKey(), e.getValue());
        PuppetRigManager.evaluateAndApply(sk);
        if (boneRotDeltaDeg != null) {
            for (Map.Entry<String, Float> e : boneRotDeltaDeg.entrySet()) {
                BoneModel b = sk.findBone(e.getKey());
                if (b != null) b.animateRotation += e.getValue();
            }
        }
    }

    private static float[] boneValues(BoneModel b) {
        return new float[] { b.animateX, b.animateY, b.animateRotation, b.animateScaleX, b.animateScaleY };
    }

    /**
     * World matrices (y up) of the bone nodes as Inochi2D computes them from {@link #boneValues}: every node moves,
     * turns, and scales in its parent's space.
     */
    private static Map<BoneModel, float[]> nodeMatrices(SkeletonModel sk, Map<BoneModel, float[]> values) {
        Map<BoneModel, float[]> out = new HashMap<>();
        for (BoneModel b : sk.bones) nodeMatrix(b, values, out, 0);
        return out;
    }

    private static float[] nodeMatrix(BoneModel bone, Map<BoneModel, float[]> values, Map<BoneModel, float[]> out, int depth) {
        float[] known = bone == null ? null : out.get(bone);
        if (known != null) return known;
        if (bone == null || depth > 256) return new float[] { 1.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f };
        float[] p = nodeMatrix(bone.parent, values, out, depth + 1);
        float[] v = values.get(bone);
        double rad = Math.toRadians(v[2]);
        float a = (float) Math.cos(rad) * v[3], b = (float) -Math.sin(rad) * v[4];
        float c = (float) Math.sin(rad) * v[3], d = (float) Math.cos(rad) * v[4];
        float[] m = { p[0] * a + p[1] * c, p[0] * b + p[1] * d, p[2] * a + p[3] * c, p[2] * b + p[3] * d,
                p[0] * v[0] + p[1] * v[1] + p[4], p[2] * v[0] + p[3] * v[1] + p[5] };
        out.put(bone, m);
        return m;
    }

    /** @param rest the sample of the rest pose, or null for that sample itself */
    private static Sample evaluate(SkeletonModel sk, Map<String, Float> params, Map<String, Float> boneRotDeltaDeg,
                                   List<PartGeometry> parts, Sample rest) {
        poseRig(sk, params, boneRotDeltaDeg);
        Sample s = new Sample();
        for (BoneModel b : sk.bones) {
            float[] v = boneValues(b);
            // Inochi2D multiplies scales, so nothing brings back a node that has none at rest.
            if (rest != null && rest.bone.get(b)[3] == 0.0f) v[3] = 0.0f;
            if (rest != null && rest.bone.get(b)[4] == 0.0f) v[4] = 0.0f;
            s.bone.put(b, v);
        }
        Map<BoneModel, float[]> nodes = nodeMatrices(sk, s.bone);
        PosedSlot posed = new PosedSlot(sk);
        for (PartGeometry g : parts) {
            float[] world = g.world(posed);
            s.partWorld.put(g.slot.name, world);
            s.partLocal.put(g.slot.name, localTo(nodes.get(g.frame), world, rest == null ? null : rest.partLocal.get(g.slot.name)));
            s.alpha.put(g.slot.name, g.slot.animateColor != null ? g.slot.animateColor.a : 1.0f);
            s.order.put(g.slot.name, PuppetRigManager.getSlotDrawOrderOffset(g.slot.name));
        }
        return s;
    }

    /** World points relative to a node; the points at rest under a node that is scaled to nothing just now. */
    private static float[] localTo(float[] node, float[] world, float[] rest) {
        if (node == null) return world;
        if (BoneWorldMatrix.isFlat(node)) return rest == null ? new float[world.length] : rest;
        float[] local = new float[world.length];
        for (int i = 0; i + 1 < world.length; i += 2) {
            float[] l = BoneWorldMatrix.toLocal(node, world[i], world[i + 1]);
            local[i] = l[0];
            local[i + 1] = l[1];
        }
        return local;
    }

    /**
     * Adds axis points to a physics parameter until the parts swing on their arcs and not on the chords between the
     * points. A bone may turn a part as a node or by deforming it, alone or after others, so the way to tell is to pose
     * the rig in the middle of each span and compare.
     */
    private static Sample[][] sampleSwing(SkeletonModel sk, ParamGroup g, Map<String, Float> defaults,
                                          List<PartGeometry> parts, Sample rest) {
        List<Float> knots = new ArrayList<>();
        List<Sample> samples = new ArrayList<>();
        knots.add(g.knotsX[0]);
        samples.add(evaluateSwing(sk, g, g.knotsX[0], defaults, parts, rest));
        boolean close = true;
        for (int i = 1; i < g.knotsX.length; i++) {
            Sample to = evaluateSwing(sk, g, g.knotsX[i], defaults, parts, rest);
            close &= addSwing(sk, g, knots.getLast(), samples.getLast(), g.knotsX[i], to, 0, knots, samples, defaults, parts, rest);
        }
        if (!close) {
            EditorGlobals.logWarning("Inochi2D export: the parts that '" + g.physics.name() + "' swings are more than "
                    + SWING_TOLERANCE + " pixels off their arc between two keys.");
        }
        g.knotsX = new float[knots.size()];
        Sample[][] grid = new Sample[knots.size()][g.knotsY.length];
        for (int i = 0; i < grid.length; i++) {
            g.knotsX[i] = knots.get(i);
            Arrays.fill(grid[i], samples.get(i)); // physics y (length) does not change the pose
        }
        return grid;
    }

    /** Adds the axis points after {@code from} up to and including {@code to}. Returns false when a span stays too long. */
    private static boolean addSwing(SkeletonModel sk, ParamGroup g, float from, Sample fromSample, float to, Sample toSample,
                                    int halvings, List<Float> knots, List<Sample> samples,
                                    Map<String, Float> defaults, List<PartGeometry> parts, Sample rest) {
        float middle = (from + to) * 0.5f;
        Sample sample = evaluateSwing(sk, g, middle, defaults, parts, rest);
        boolean close = playbackError(sk, parts, fromSample, toSample, sample) <= SWING_TOLERANCE;
        if (close || halvings == MAX_SWING_HALVINGS) {
            knots.add(to);
            samples.add(toSample);
            return close;
        }
        return addSwing(sk, g, from, fromSample, middle, sample, halvings + 1, knots, samples, defaults, parts, rest)
                & addSwing(sk, g, middle, sample, to, toSample, halvings + 1, knots, samples, defaults, parts, rest);
    }

    private static Sample evaluateSwing(SkeletonModel sk, ParamGroup g, float x, Map<String, Float> defaults,
                                        List<PartGeometry> parts, Sample rest) {
        Map<String, Float> rotations = new HashMap<>();
        g.swing(x, rotations);
        return evaluate(sk, defaults, rotations, parts, rest);
    }

    /** The largest distance between where a vertex is and where Inochi2D shows it halfway between two axis points. */
    private static float playbackError(SkeletonModel sk, List<PartGeometry> parts, Sample from, Sample to, Sample actual) {
        Map<BoneModel, float[]> values = new HashMap<>();
        for (BoneModel b : sk.bones) values.put(b, middle(from.bone.get(b), to.bone.get(b)));
        Map<BoneModel, float[]> nodes = nodeMatrices(sk, values);
        float worst = 0.0f;
        for (PartGeometry g : parts) {
            float[] shown = middle(from.partLocal.get(g.slot.name), to.partLocal.get(g.slot.name));
            if (nodes.containsKey(g.frame)) BoneWorldMatrix.transform(nodes.get(g.frame), shown);
            float[] wanted = actual.partWorld.get(g.slot.name);
            for (int i = 0; i + 1 < wanted.length; i += 2) {
                worst = Math.max(worst, (float) Math.hypot(shown[i] - wanted[i], shown[i + 1] - wanted[i + 1]));
            }
        }
        return worst;
    }

    private static float[] middle(float[] a, float[] b) {
        float[] out = new float[a.length];
        for (int i = 0; i < out.length; i++) out[i] = (a[i] + b[i]) * 0.5f;
        return out;
    }

    private static float evaluateAlpha(SkeletonModel sk, Map<String, Float> params, SlotModel slot) {
        poseRig(sk, params, null);
        return slot.animateColor != null ? slot.animateColor.a : 1.0f;
    }

    /** One exported Inochi2D parameter: a single RigFlow parameter, two joined by a 2D binding, or a spring chain. */
    private static final class ParamGroup {
        final PuppetParameter x;
        final PuppetParameter y;          // null for 1D
        final SpringPhysicsConfig physics; // non-null: driven by a SimplePhysics node
        float[] knotsX;
        float[] knotsY;
        int uuid;
        float physicsGain;

        ParamGroup(PuppetParameter x, PuppetParameter y, SpringPhysicsConfig physics) {
            this.x = x;
            this.y = y;
            this.physics = physics;
        }

        boolean vec2() {
            return y != null || physics != null;
        }

        String name() {
            if (physics != null) return "Physics_" + physics.id();
            if (y == null) return x.id();
            String a = x.id(), b = y.id();
            if (a.length() == b.length() && a.endsWith("X") && b.endsWith("Y")
                    && a.substring(0, a.length() - 1).equals(b.substring(0, b.length() - 1))) {
                return a.substring(0, a.length() - 1) + "XY";
            }
            return a + "+" + b;
        }

        float minX() { return physics != null ? -1.0f : x.min(); }
        float maxX() { return physics != null ? 1.0f : x.max(); }
        float defX() { return physics != null ? 0.0f : x.defaultValue(); }
        float minY() { return physics != null ? 0.0f : (y != null ? y.min() : 0.0f); }
        float maxY() { return physics != null ? 2.0f : (y != null ? y.max() : 1.0f); }
        float defY() { return physics != null ? 1.0f : (y != null ? y.defaultValue() : 0.0f); }

        boolean drives(ParameterBinding b) {
            return physics == null && (b.paramIds.contains(x.id()) || (y != null && b.paramIds.contains(y.id())));
        }

        /** Parameter values at grid point (ix, iy); others stay at their defaults. */
        void pointValues(int ix, int iy, Map<String, Float> params) {
            params.put(x.id(), knotsX[ix]);
            if (y != null) params.put(y.id(), knotsY[iy]);
        }

        /** Rotations of the chain bones at a pendulum angle, given as a fraction of pi. */
        void swing(float angle, Map<String, Float> boneRot) {
            List<String> chain = physics.boneNames();
            for (int i = 0; i < chain.size(); i++) {
                // The pendulum is y-down; RigFlow rotation is CCW in y-up, so mirrored.
                float deg = -swingGain(i) * angle * 180.0f;
                boneRot.put(chain.get(i), Math.max(-swingLimit(), Math.min(swingLimit(), deg)));
            }
        }

        float swingGain(int chainIndex) {
            return physicsGain * (chainIndex == 0 ? 1.0f : 0.35f);
        }

        float swingLimit() {
            return Math.max(1.0f, Math.max(Math.abs(physics.minAngleDeg()), Math.abs(physics.maxAngleDeg())));
        }
    }

    private static float[] unionKnots(PuppetParameter p, List<ParameterBinding> bindings) {
        TreeSet<Float> set = new TreeSet<>();
        set.add(p.min());
        set.add(p.max());
        set.add(p.defaultValue());
        for (ParameterBinding b : bindings) {
            int axis = b.paramIds.indexOf(p.id());
            if (axis < 0 || axis >= b.axisKnots.size()) continue;
            for (float k : b.axisKnots.get(axis)) {
                if (k >= p.min() - EPS_VAL && k <= p.max() + EPS_VAL) set.add(Math.max(p.min(), Math.min(p.max(), k)));
            }
        }
        List<Float> out = new ArrayList<>();
        for (float k : set) {
            if (out.isEmpty() || Math.abs(k - out.get(out.size() - 1)) > 1.0e-4f) out.add(k);
        }
        float[] arr = new float[out.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = out.get(i);
        return arr;
    }

    private static List<ParamGroup> buildGroups(List<PuppetParameter> params, List<ParameterBinding> bindings,
                                                List<SpringPhysicsConfig> physics) {
        Map<String, PuppetParameter> byId = new LinkedHashMap<>();
        for (PuppetParameter p : params) byId.put(p.id(), p);
        Map<String, String> partner = new HashMap<>();
        for (ParameterBinding b : bindings) {
            if (b.paramIds.size() != 2) continue;
            String a = b.paramIds.get(0), c = b.paramIds.get(1);
            if (!byId.containsKey(a) || !byId.containsKey(c) || a.equals(c)) continue;
            if (partner.containsKey(a) || partner.containsKey(c)) continue; // first pairing wins
            partner.put(a, c);
            partner.put(c, a);
        }
        List<ParamGroup> groups = new ArrayList<>();
        Set<String> done = new HashSet<>();
        for (PuppetParameter p : params) {
            if (!done.add(p.id())) continue;
            String other = partner.get(p.id());
            ParamGroup g = (other != null && done.add(other)) ? new ParamGroup(p, byId.get(other), null)
                    : new ParamGroup(p, null, null);
            g.knotsX = unionKnots(g.x, bindings);
            g.knotsY = g.y != null ? unionKnots(g.y, bindings) : new float[] { 0.0f };
            groups.add(g);
        }
        for (SpringPhysicsConfig cfg : physics) {
            if (cfg.boneNames() == null || cfg.boneNames().isEmpty()) continue;
            ParamGroup g = new ParamGroup(null, null, cfg);
            // Stiffer springs follow the head more and swing less.
            g.physicsGain = Math.max(0.2f, Math.min(0.9f, 1.0f - cfg.strength() / 30.0f));
            // The bones stop turning at the limit, the first one before the others.
            TreeSet<Float> knots = new TreeSet<>(List.of(-1.0f, 0.0f, 1.0f));
            for (int i = 0; i < Math.min(2, cfg.boneNames().size()); i++) {
                float stop = g.swingLimit() / (g.swingGain(i) * 180.0f);
                if (stop < 0.98f) knots.addAll(List.of(-stop, stop));
            }
            g.knotsX = new float[knots.size()];
            int k = 0;
            for (float knot : knots) g.knotsX[k++] = knot;
            g.knotsY = new float[] { 0.0f, 2.0f };
            groups.add(g);
        }
        return groups;
    }

    // ------------------------------------------------------------------ JSON

    private static String buildInxJson(SkeletonModel skeleton, String author, Map<String, Integer> pathToTexIdx) {
        String name = (skeleton != null && skeleton.name != null && !skeleton.name.isBlank())
                ? skeleton.name : "RigFlowPuppet";
        String safeAuthor = (author == null || author.isBlank()) ? "RigFlow" : author;

        StringBuilder sb = new StringBuilder(4096);
        sb.append("{\"meta\":{")
                .append("\"name\":\"").append(esc(name)).append('"')
                .append(",\"version\":\"1.0-alpha\"")
                .append(",\"rigger\":\"").append(esc(safeAuthor)).append('"')
                .append(",\"preservePixels\":false")
                .append("},\"physics\":{\"pixelsPerMeter\":").append(PIXELS_PER_METER)
                .append(",\"gravity\":").append(GRAVITY).append('}');

        // --- parameter groups
        List<PartGeometry> parts = new ArrayList<>();
        List<SpringPhysicsConfig> physics = new ArrayList<>();
        if (skeleton != null) {
            for (SpringPhysicsConfig cfg : SpringPhysicsManager.forSkeleton(skeleton.name)) {
                if (cfg.enabled() && cfg.boneNames() != null && !cfg.boneNames().isEmpty()
                        && skeleton.findBone(cfg.boneNames().get(0)) != null) {
                    physics.add(cfg);
                }
            }
        }
        List<ParameterBinding> allBindings = PuppetRigManager.allBindings();
        List<PuppetParameter> params = PuppetRigManager.allParameters();
        List<ParamGroup> groups = buildGroups(params, allBindings, physics);

        // --- sample the rig: rest, then every axis point of every bound parameter group
        Map<String, Float> defaults = new LinkedHashMap<>();
        for (PuppetParameter p : params) defaults.put(p.id(), p.defaultValue());
        Sample rest = null;
        Map<ParamGroup, Sample[][]> samples = new LinkedHashMap<>();
        Map<String, ParamGroup> opacityOwner = new HashMap<>();
        Map<String, Map<String, Float>> ownerPeak = new HashMap<>();
        Map<ParamGroup, Map<String, float[][]>> opacityMultipliers = new HashMap<>();
        if (skeleton != null) {
            try (PoseSnapshot before = PoseSnapshot.of(skeleton)) {
                poseRig(skeleton, defaults, null);
                Map<BoneModel, float[]> values = new HashMap<>();
                for (BoneModel b : skeleton.bones) values.put(b, boneValues(b));
                Map<BoneModel, float[]> nodes = nodeMatrices(skeleton, values);
                for (SlotModel slot : skeleton.slots) {
                    if (slot != null && slot.name != null) parts.add(geometryOf(slot, nodes));
                }
                rest = evaluate(skeleton, defaults, null, parts, null);
                for (ParamGroup g : groups) {
                    if (g.physics != null) {
                        samples.put(g, sampleSwing(skeleton, g, defaults, parts, rest));
                        continue;
                    }
                    if (allBindings.stream().noneMatch(g::drives)) continue;
                    Sample[][] grid = new Sample[g.knotsX.length][g.knotsY.length];
                    for (int ix = 0; ix < g.knotsX.length; ix++) {
                        for (int iy = 0; iy < g.knotsY.length; iy++) {
                            Map<String, Float> vals = new LinkedHashMap<>(defaults);
                            g.pointValues(ix, iy, vals);
                            grid[ix][iy] = evaluate(skeleton, vals, null, parts, rest);
                        }
                    }
                    samples.put(g, grid);
                }
                // opacity: the first group that changes a slot's alpha carries it; remember where it peaks
                for (Map.Entry<ParamGroup, Sample[][]> e : samples.entrySet()) {
                    ParamGroup g = e.getKey();
                    if (g.physics != null) continue; // turns bones only
                    for (PartGeometry pg : parts) {
                        String sn = pg.slot.name;
                        if (opacityOwner.containsKey(sn)) continue;
                        float restA = rest.alpha.get(sn);
                        float best = -1.0f;
                        int bx = 0, by = 0;
                        boolean varies = false;
                        Sample[][] grid = e.getValue();
                        for (int ix = 0; ix < grid.length; ix++) {
                            for (int iy = 0; iy < grid[ix].length; iy++) {
                                float a = grid[ix][iy].alpha.get(sn);
                                if (Math.abs(a - restA) > EPS_VAL) varies = true;
                                if (a > best + EPS_VAL) {
                                    best = a;
                                    bx = ix;
                                    by = iy;
                                }
                            }
                        }
                        if (!varies) continue;
                        opacityOwner.put(sn, g);
                        Map<String, Float> peak = new LinkedHashMap<>(defaults);
                        g.pointValues(bx, by, peak);
                        ownerPeak.put(sn, peak);
                    }
                }
                // other groups bound to a slot's opacity carry a multiplier, sampled with the owner at its peak
                for (ParamGroup g : samples.keySet()) {
                    if (g.physics != null) continue;
                    for (PartGeometry pg : parts) {
                        String sn = pg.slot.name;
                        ParamGroup owner = opacityOwner.get(sn);
                        if (owner == null || owner == g) continue;
                        boolean drivesSlot = false;
                        for (ParameterBinding b : allBindings) {
                            if (b.targetKind == ParameterBinding.TargetKind.SLOT_OPACITY && sn.equals(b.targetId) && g.drives(b)) {
                                drivesSlot = true;
                                break;
                            }
                        }
                        if (!drivesSlot) continue;
                        Map<String, Float> base = ownerPeak.get(sn);
                        float denom = evaluateAlpha(skeleton, base, pg.slot);
                        float[][] m = new float[g.knotsX.length][g.knotsY.length];
                        for (int ix = 0; ix < g.knotsX.length; ix++) {
                            for (int iy = 0; iy < g.knotsY.length; iy++) {
                                Map<String, Float> vals = new LinkedHashMap<>(base);
                                g.pointValues(ix, iy, vals);
                                float a = evaluateAlpha(skeleton, vals, pg.slot);
                                m[ix][iy] = Math.max(0.0f, denom > 1.0e-3f ? a / denom : a);
                            }
                        }
                        opacityMultipliers.computeIfAbsent(g, k -> new HashMap<>()).put(sn, m);
                    }
                }
            }
        }

        // --- uuids: Root = 1, bones, parts, physics nodes, parameters
        int uuid = 2;
        Map<BoneModel, Integer> boneUuid = new LinkedHashMap<>();
        Map<String, Integer> slotUuid = new LinkedHashMap<>();
        if (skeleton != null) {
            for (BoneModel b : skeleton.bones) boneUuid.put(b, uuid++);
        }
        for (PartGeometry g : parts) slotUuid.put(g.slot.name, uuid++);
        int physicsUuid0 = uuid;
        uuid += physics.size();
        for (ParamGroup g : groups) g.uuid = uuid++;

        // --- node tree
        sb.append(",\"nodes\":{\"uuid\":1,\"name\":\"Root\",\"type\":\"Node\",\"enabled\":true,\"zsort\":0.0")
                .append(",\"transform\":{\"trans\":[0.0,0.0,0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                .append(",\"lockToRoot\":false,\"children\":[");
        Set<BoneModel> withContent = new HashSet<>();
        if (skeleton != null) {
            Map<BoneModel, List<BoneModel>> childBones = new LinkedHashMap<>();
            Map<BoneModel, List<PartGeometry>> framedParts = new LinkedHashMap<>();
            Map<BoneModel, List<Integer>> physicsAt = new LinkedHashMap<>();
            List<BoneModel> roots = new ArrayList<>();
            for (BoneModel b : skeleton.bones) {
                if (b.parent == null || !boneUuid.containsKey(b.parent)) roots.add(b);
                else childBones.computeIfAbsent(b.parent, k -> new ArrayList<>()).add(b);
            }
            List<PartGeometry> loose = new ArrayList<>();
            for (PartGeometry g : parts) {
                if (g.frame != null && boneUuid.containsKey(g.frame)) {
                    framedParts.computeIfAbsent(g.frame, k -> new ArrayList<>()).add(g);
                    for (BoneModel b = g.frame; b != null; b = b.parent) withContent.add(b);
                } else {
                    loose.add(g);
                }
            }
            for (int i = 0; i < physics.size(); i++) {
                BoneModel chainRoot = skeleton.findBone(physics.get(i).boneNames().get(0));
                BoneModel host = chainRoot.parent != null ? chainRoot.parent : chainRoot;
                physicsAt.computeIfAbsent(host, k -> new ArrayList<>()).add(i);
                for (BoneModel b = host; b != null; b = b.parent) withContent.add(b);
            }
            boolean first = true;
            for (BoneModel b : roots) {
                if (!first) sb.append(',');
                first = false;
                appendBoneNode(sb, skeleton, b, boneUuid, slotUuid, childBones, framedParts, physicsAt, physics,
                        physicsUuid0, groups, pathToTexIdx, opacityOwner, rest);
            }
            for (PartGeometry g : loose) {
                if (!first) sb.append(',');
                first = false;
                appendPart(sb, skeleton, g, slotUuid, pathToTexIdx, opacityOwner, rest);
            }
        }
        sb.append("]}");

        // --- parameters
        sb.append(",\"param\":[");
        for (int gi = 0; gi < groups.size(); gi++) {
            ParamGroup g = groups.get(gi);
            if (gi > 0) sb.append(',');
            List<String> bindingJson = new ArrayList<>();
            Sample[][] grid = samples.get(g);
            if (grid != null && skeleton != null) {
                appendBindings(bindingJson, skeleton, g, grid, rest, parts, boneUuid, slotUuid, withContent,
                        opacityOwner, opacityMultipliers.getOrDefault(g, Map.of()));
            }
            boolean vec2 = g.vec2();
            sb.append("{\"uuid\":").append(g.uuid)
                    .append(",\"name\":\"").append(esc(g.name())).append('"')
                    .append(",\"is_vec2\":").append(vec2)
                    .append(",\"min\":[").append(g.minX()).append(',').append(g.minY()).append(']')
                    .append(",\"max\":[").append(g.maxX()).append(',').append(g.maxY()).append(']')
                    .append(",\"defaults\":[").append(g.defX()).append(',').append(g.defY()).append(']')
                    .append(",\"axis_points\":[[").append(joinFloats(normalized(g.minX(), g.maxX(), g.knotsX))).append("],[")
                    .append(vec2 ? joinFloats(normalized(g.minY(), g.maxY(), g.knotsY)) : "0.0").append("]]")
                    .append(",\"bindings\":[").append(String.join(",", bindingJson)).append("]}");
        }
        sb.append("],\"automation\":[]}");
        return sb.toString();
    }

    private static float[] normalized(float min, float max, float[] knots) {
        float span = max - min;
        float[] out = new float[knots.length];
        for (int i = 0; i < knots.length; i++) {
            out[i] = span > 1.0e-6f ? (knots[i] - min) / span : (i == 0 ? 0.0f : 1.0f);
        }
        out[0] = 0.0f;
        out[out.length - 1] = 1.0f;
        return out;
    }

    private static void appendBoneNode(StringBuilder sb, SkeletonModel sk, BoneModel b, Map<BoneModel, Integer> boneUuid,
                                       Map<String, Integer> slotUuid, Map<BoneModel, List<BoneModel>> childBones,
                                       Map<BoneModel, List<PartGeometry>> framedParts, Map<BoneModel, List<Integer>> physicsAt,
                                       List<SpringPhysicsConfig> physics, int physicsUuid0, List<ParamGroup> groups,
                                       Map<String, Integer> pathToTexIdx, Map<String, ParamGroup> opacityOwner, Sample rest) {
        float[] at = rest.bone.get(b);
        sb.append("{\"uuid\":").append(boneUuid.get(b))
                .append(",\"name\":\"").append(esc(b.name)).append('"')
                .append(",\"type\":\"Node\",\"enabled\":true,\"zsort\":0.0")
                .append(",\"transform\":{\"trans\":[").append(at[0]).append(',').append(-at[1]).append(",0.0]")
                .append(",\"rot\":[0.0,0.0,").append((float) -Math.toRadians(at[2])).append(']')
                .append(",\"scale\":[").append(at[3]).append(',').append(at[4]).append("]}")
                .append(",\"lockToRoot\":false,\"children\":[");
        boolean first = true;
        for (PartGeometry g : framedParts.getOrDefault(b, List.of())) {
            if (!first) sb.append(',');
            first = false;
            appendPart(sb, sk, g, slotUuid, pathToTexIdx, opacityOwner, rest);
        }
        for (int pi : physicsAt.getOrDefault(b, List.of())) {
            if (!first) sb.append(',');
            first = false;
            SpringPhysicsConfig cfg = physics.get(pi);
            BoneModel chainRoot = sk.findBone(cfg.boneNames().get(0));
            boolean onParent = chainRoot.parent == b;
            float[] chainAt = rest.bone.get(chainRoot);
            ParamGroup pg = null;
            for (ParamGroup g : groups) {
                if (g.physics == cfg) pg = g;
            }
            // Pendulum tuned to the spring: frequency ~ strength / (2 pi mass); length = g / omega^2 (pixels).
            float hz = Math.max(0.3f, Math.min(6.0f, cfg.strength() / (float) (2.0 * Math.PI * Math.max(0.2f, cfg.mass()))));
            double omega = 2.0 * Math.PI * hz;
            float length = (float) Math.max(5.0, GRAVITY * PIXELS_PER_METER / (omega * omega));
            float damping = Math.max(0.05f, Math.min(1.0f, cfg.damping() * 2.0f));
            sb.append("{\"uuid\":").append(physicsUuid0 + pi)
                    .append(",\"name\":\"").append(esc(cfg.id())).append('"')
                    .append(",\"type\":\"SimplePhysics\",\"enabled\":true,\"zsort\":0.0")
                    .append(",\"transform\":{\"trans\":[")
                    .append(onParent ? chainAt[0] : 0.0f).append(',').append(onParent ? -chainAt[1] : 0.0f)
                    .append(",0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                    .append(",\"lockToRoot\":false")
                    .append(",\"param\":").append(pg != null ? pg.uuid : NO_TEXTURE)
                    .append(",\"model_type\":\"Pendulum\",\"map_mode\":\"AngleLength\"")
                    .append(",\"gravity\":1.0")
                    .append(",\"length\":").append(length)
                    .append(",\"frequency\":").append(hz)
                    .append(",\"angle_damping\":").append(damping)
                    .append(",\"length_damping\":").append(damping)
                    .append(",\"output_scale\":[1.0,1.0]")
                    .append(",\"local_only\":false}");
        }
        for (BoneModel c : childBones.getOrDefault(b, List.of())) {
            if (!first) sb.append(',');
            first = false;
            appendBoneNode(sb, sk, c, boneUuid, slotUuid, childBones, framedParts, physicsAt, physics, physicsUuid0,
                    groups, pathToTexIdx, opacityOwner, rest);
        }
        sb.append("]}");
    }

    private static void appendPart(StringBuilder sb, SkeletonModel sk, PartGeometry g, Map<String, Integer> slotUuid,
                                   Map<String, Integer> pathToTexIdx, Map<String, ParamGroup> opacityOwner, Sample rest) {
        SlotModel slot = g.slot;
        int si = sk.slots.indexOf(slot, true);
        String imgPath = imagePathOf(attachmentOf(slot));
        long texIdx;
        if (pathToTexIdx == null) {
            texIdx = si; // .inx without a texture section: textures are matched by slot order
        } else {
            texIdx = (imgPath != null && pathToTexIdx.containsKey(imgPath)) ? pathToTexIdx.get(imgPath) : NO_TEXTURE;
        }
        float opacity = opacityOwner.containsKey(slot.name) ? 1.0f : rest.alpha.get(slot.name);
        float place = BoneWorldMatrix.slotsBackToFront(sk).indexOf(slot, true) + rest.order.get(slot.name);
        sb.append("{\"uuid\":").append(slotUuid.get(slot.name))
                .append(",\"name\":\"").append(esc(slot.name)).append('"')
                .append(",\"type\":\"Part\",\"enabled\":").append(slot.visible)
                .append(",\"zsort\":").append(-place * 0.01f)
                .append(",\"transform\":{\"trans\":[0.0,0.0,0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                .append(",\"lockToRoot\":false")
                .append(",\"mesh\":{\"verts\":[");
        float[] verts = rest.partLocal.get(slot.name);
        int n = verts.length / 2;
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(',');
            sb.append(verts[i * 2]).append(',').append(-verts[i * 2 + 1]);
        }
        sb.append("],\"uvs\":[").append(joinFloats(g.uv01)).append("],\"indices\":[");
        for (int i = 0; i < g.indices.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(g.indices[i] & 0xFFFF);
        }
        sb.append("],\"origin\":[0.0,0.0]}")
                .append(",\"textures\":[").append(texIdx).append(',').append(NO_TEXTURE).append(',').append(NO_TEXTURE).append(']')
                .append(",\"blend_mode\":\"Normal\",\"tint\":[1.0,1.0,1.0],\"screenTint\":[0.0,0.0,0.0],\"emissionStrength\":1.0")
                .append(",\"opacity\":").append(opacity)
                .append(",\"mask_threshold\":0.5");
        SlotCompositingProfile prof = SlotCompositingManager.getProfile(sk.name, slot.name);
        if (prof != null && prof.hasMask()) {
            String mode = prof.invertMask() ? "DodgeMask" : "Mask";
            List<String> masks = new ArrayList<>();
            for (String src : prof.maskSourceSlots()) {
                Integer u = slotUuid.get(src);
                if (u != null) masks.add("{\"source\":" + u + ",\"mode\":\"" + mode + "\"}");
            }
            if (!masks.isEmpty()) sb.append(",\"masks\":[").append(String.join(",", masks)).append(']');
        }
        sb.append('}');
    }

    private static void appendBindings(List<String> out, SkeletonModel sk, ParamGroup g, Sample[][] grid, Sample rest,
                                       List<PartGeometry> parts, Map<BoneModel, Integer> boneUuid,
                                       Map<String, Integer> slotUuid, Set<BoneModel> withContent,
                                       Map<String, ParamGroup> opacityOwner, Map<String, float[][]> multipliers) {
        int nx = grid.length, ny = grid[0].length;
        // bone transforms (only bones that carry parts or physics nodes below them)
        for (BoneModel b : sk.bones) {
            if (!withContent.contains(b)) continue;
            float[] at = rest.bone.get(b);
            Integer node = boneUuid.get(b);
            String[] props = { "transform.t.x", "transform.t.y", "transform.r.z", "transform.s.x", "transform.s.y" };
            float[] restV = { 0.0f, 0.0f, 0.0f, 1.0f, 1.0f };
            for (int p = 0; p < props.length; p++) {
                float[][] vals = new float[nx][ny];
                boolean any = false;
                for (int ix = 0; ix < nx; ix++) {
                    for (int iy = 0; iy < ny; iy++) {
                        float[] now = grid[ix][iy].bone.get(b);
                        float v = switch (p) {
                            case 0 -> now[0] - at[0];
                            case 1 -> at[1] - now[1];
                            case 2 -> (float) -Math.toRadians(now[2] - at[2]);
                            default -> at[p] == 0.0f ? 1.0f : now[p] / at[p];
                        };
                        vals[ix][iy] = v;
                        if (Math.abs(v - restV[p]) > (p < 2 ? EPS_POS : EPS_VAL)) any = true;
                    }
                }
                if (any) out.add(valueBinding(node, props[p], vals));
            }
        }
        for (PartGeometry part : parts) {
            String sn = part.slot.name;
            Integer node = slotUuid.get(sn);
            // per-vertex deformation in the part's frame space (y down)
            float[] restLocal = rest.partLocal.get(sn);
            float[][][] def = new float[nx][ny][];
            boolean anyDef = false;
            for (int ix = 0; ix < nx; ix++) {
                for (int iy = 0; iy < ny; iy++) {
                    float[] cur = grid[ix][iy].partLocal.get(sn);
                    float[] d = new float[cur.length];
                    for (int i = 0; i + 1 < cur.length; i += 2) {
                        d[i] = cur[i] - restLocal[i];
                        d[i + 1] = -(cur[i + 1] - restLocal[i + 1]);
                        if (Math.abs(d[i]) > EPS_POS || Math.abs(d[i + 1]) > EPS_POS) anyDef = true;
                    }
                    def[ix][iy] = d;
                }
            }
            if (anyDef) out.add(deformBinding(node, def));
            // opacity: the owner carries absolute alpha; other drivers carry a multiplier (Inochi2D multiplies)
            if (opacityOwner.get(sn) == g) {
                float[][] alpha = new float[nx][ny];
                for (int ix = 0; ix < nx; ix++) {
                    for (int iy = 0; iy < ny; iy++) alpha[ix][iy] = Math.max(0.0f, Math.min(1.0f, grid[ix][iy].alpha.get(sn)));
                }
                out.add(valueBinding(node, "opacity", alpha));
            } else if (multipliers.containsKey(sn)) {
                out.add(valueBinding(node, "opacity", multipliers.get(sn)));
            }
            // draw order shifts: a later RigFlow draw position means a lower Inochi2D zsort
            float[][] z = new float[nx][ny];
            boolean anyZ = false;
            for (int ix = 0; ix < nx; ix++) {
                for (int iy = 0; iy < ny; iy++) {
                    float o = grid[ix][iy].order.get(sn) - rest.order.get(sn);
                    z[ix][iy] = -o * 0.01f;
                    if (Math.abs(o) > EPS_VAL) anyZ = true;
                }
            }
            if (anyZ) out.add(valueBinding(node, "zSort", z));
        }
    }

    private static String valueBinding(int node, String paramName, float[][] vals) {
        StringBuilder sb = new StringBuilder(64 + vals.length * vals[0].length * 12);
        sb.append("{\"node\":").append(node).append(",\"param_name\":\"").append(paramName).append("\",\"values\":[");
        for (int ix = 0; ix < vals.length; ix++) {
            if (ix > 0) sb.append(',');
            sb.append('[').append(joinFloats(vals[ix])).append(']');
        }
        sb.append("],\"isSet\":").append(allSet(vals.length, vals[0].length)).append(",\"interpolate_mode\":\"Linear\"}");
        return sb.toString();
    }

    private static String deformBinding(int node, float[][][] def) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\"node\":").append(node).append(",\"param_name\":\"deform\",\"values\":[");
        for (int ix = 0; ix < def.length; ix++) {
            if (ix > 0) sb.append(',');
            sb.append('[');
            for (int iy = 0; iy < def[ix].length; iy++) {
                if (iy > 0) sb.append(',');
                float[] d = def[ix][iy];
                sb.append('[');
                for (int i = 0; i + 1 < d.length; i += 2) {
                    if (i > 0) sb.append(',');
                    sb.append('[').append(round3(d[i])).append(',').append(round3(d[i + 1])).append(']');
                }
                sb.append(']');
            }
            sb.append(']');
        }
        sb.append("],\"isSet\":").append(allSet(def.length, def[0].length)).append(",\"interpolate_mode\":\"Linear\"}");
        return sb.toString();
    }

    private static float round3(float v) {
        return Math.round(v * 1000.0f) / 1000.0f;
    }

    private static String allSet(int nx, int ny) {
        StringBuilder sb = new StringBuilder("[");
        for (int ix = 0; ix < nx; ix++) {
            if (ix > 0) sb.append(',');
            sb.append('[');
            for (int iy = 0; iy < ny; iy++) {
                if (iy > 0) sb.append(',');
                sb.append("true");
            }
            sb.append(']');
        }
        return sb.append(']').toString();
    }

    private static String joinFloats(float[] arr) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(arr[i]);
        }
        return sb.toString();
    }

    private static byte[] packInpContainer(byte[] jsonBytes, List<byte[]> pngTextures) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(jsonBytes.length + 64);
        out.writeBytes(MAGIC_TRNSRTS);
        out.writeBytes(uint32Be(jsonBytes.length));
        out.writeBytes(jsonBytes);
        out.writeBytes(MAGIC_TEX_SECT);
        out.writeBytes(uint32Be(pngTextures.size()));
        for (byte[] png : pngTextures) {
            byte[] safePng = png == null ? new byte[0] : png;
            out.writeBytes(uint32Be(safePng.length));
            out.write(TEX_FORMAT_PNG);
            out.writeBytes(safePng);
        }
        return out.toByteArray();
    }

    private static byte[] resolvePng(SkeletonModel sk, String imagePath, Map<String, byte[]> overrides) {
        if (overrides.containsKey(imagePath)) return overrides.get(imagePath);
        if (overrides.containsKey(imagePath + ".png")) return overrides.get(imagePath + ".png");
        // The pictures of the project come before files of the same name in the working folder, as in previews.
        Path folder = sk != null ? sk.imagesFolder() : null;
        for (String name : List.of(imagePath, imagePath + ".png")) {
            Path loose = Path.of(name);
            for (Path cand : folder != null ? List.of(folder.resolve(name), loose) : List.of(loose)) {
                try {
                    if (Files.isRegularFile(cand)) return Files.readAllBytes(cand);
                } catch (IOException ignored) {
                    // try next
                }
            }
        }
        return null;
    }

    private static byte[] uint32Be(int value) {
        return ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(value).array();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
