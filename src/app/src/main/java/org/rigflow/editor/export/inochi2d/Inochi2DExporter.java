package org.rigflow.editor.export.inochi2d;

import org.rigflow.editor.agent.HeadlessRigPreviewRenderer;
import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PuppetParameter;
import org.rigflow.editor.puppet.PuppetRigManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Clean-room exporter for the open BSD-2-Clause Inochi2D puppet formats (.inx JSON and .inp container), written to
 * the Inochi2D 0.8 layout that Inochi Creator and Inochi Session load.
 *
 * <ul>
 *   <li>Bones become a {@code Node} tree and every slot a {@code Part} under its bone, so bone parameters move every
 *       part on that bone. Inochi2D is y-down: y and rotations are mirrored, rotations are in radians.</li>
 *   <li>Parts carry real geometry: smart meshes as they are, warped regions as a grid mesh, other regions as a quad.</li>
 *   <li>Parameters are exported by sampling the rig: at every axis point the puppet is evaluated and the bone offsets
 *       ({@code transform.*}), per-vertex deformation ({@code deform}, warps and mesh keyforms), slot opacity
 *       ({@code opacity}) and draw-order shifts ({@code zSort}) are recorded on the matching nodes. Parameters joined by
 *       a 2D binding (e.g. head X/Y) become one vec2 parameter.</li>
 *   <li>Slot alpha and visibility give each Part's rest opacity; clip masks become Part masks; spring chains become
 *       {@code SimplePhysics} nodes.</li>
 * </ul>
 * Known limits: weighted meshes are sampled relative to the slot's bone only through parameters (no skinning in
 * Inochi2D 0.8); bone shear is dropped; when several parameters drive one slot's opacity their effects multiply in
 * Inochi2D (RigFlow adds them), which is exact for the usual one-parameter swaps.
 */
public final class Inochi2DExporter {
    public static final byte[] MAGIC_TRNSRTS = "TRNSRTS\0".getBytes(StandardCharsets.US_ASCII);
    public static final byte[] MAGIC_TEX_SECT = "TEX_SECT".getBytes(StandardCharsets.US_ASCII);
    public static final byte TEX_FORMAT_PNG = 0;
    /** Inochi2D's "no texture" slot index ({@code uint.max}). */
    static final long NO_TEXTURE = 4294967295L;
    /** Region grid resolution used when a warp deformer bends the region. */
    static final int WARPED_REGION_SEGMENTS = 8;
    private static final float EPS_POS = 0.01f;
    private static final float EPS_VAL = 1.0e-4f;

    private Inochi2DExporter() {}

    public static String exportInxJson(SkeletonModel skeleton, String author) {
        return buildInxJson(skeleton, author, new LinkedHashMap<>());
    }

    public static byte[] exportInp(SkeletonModel skeleton, String author, List<byte[]> pngTextures) {
        byte[] jsonBytes = exportInxJson(skeleton, author).getBytes(StandardCharsets.UTF_8);
        return packInpContainer(jsonBytes, pngTextures == null ? List.of() : pngTextures);
    }

    /** Automatically gathers & deduplicates PNG textures from slot attachments and writes them into TEX_SECT. */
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
                    gathered.add(png);
                }
            }
        }
        String json = buildInxJson(skeleton, author, pathToTexIdx);
        return packInpContainer(json.getBytes(StandardCharsets.UTF_8), gathered);
    }

    // ------------------------------------------------------------------ geometry

    /** A Part's mesh in its bone's local space (RigFlow y-up), plus how to find its deformed position. */
    private static final class PartGeometry {
        final SlotModel slot;
        final float[] localXY;   // bone-local, y up
        final float[] uv01;      // 0..1, (0,0) top-left
        final short[] indices;
        final MeshAttachmentModel mesh; // non-null: deformed via the mesh pipeline

        PartGeometry(SlotModel slot, float[] localXY, float[] uv01, short[] indices, MeshAttachmentModel mesh) {
            this.slot = slot;
            this.localXY = localXY;
            this.uv01 = uv01;
            this.indices = indices;
            this.mesh = mesh;
        }

        int vertexCount() {
            return localXY.length / 2;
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

    private static PartGeometry geometryOf(SkeletonModel sk, SlotModel slot) {
        AttachmentModel att = attachmentOf(slot);
        if (att instanceof MeshAttachmentModel m && m.vertices != null && m.vertices.size >= 6
                && m.triangles != null && m.triangles.size >= 3
                && m.regionUvs != null && m.regionUvs.size >= m.vertices.size) {
            int n = m.vertices.size / 2;
            float[] xy = new float[n * 2];
            float[] uv = new float[n * 2];
            for (int i = 0; i < n * 2; i++) {
                xy[i] = m.vertices.get(i);
                uv[i] = m.regionUvs.get(i);
            }
            short[] idx = new short[m.triangles.size];
            for (int i = 0; i < idx.length; i++) idx[i] = m.triangles.get(i);
            return new PartGeometry(slot, xy, uv, idx, m);
        }
        if (att instanceof RegionAttachmentModel r) {
            int segs = HeadlessRigPreviewRenderer.isSlotWarped(sk, slot) ? WARPED_REGION_SEGMENTS : 1;
            int cols = segs + 1;
            float[] xy = new float[cols * cols * 2];
            float[] uv = new float[cols * cols * 2];
            HeadlessRigPreviewRenderer.regionGrid(r, segs, xy, uv);
            return new PartGeometry(slot, xy, uv, gridIndices(segs), null);
        }
        // No drawable attachment: an empty 1x1 quad keeps the node so bindings and masks can still refer to it.
        return new PartGeometry(slot, new float[] { -0.5f, 0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f },
                new float[] { 0, 0, 1, 0, 0, 1, 1, 1 }, gridIndices(1), null);
    }

    private static short[] gridIndices(int segs) {
        int cols = segs + 1;
        short[] idx = new short[segs * segs * 6];
        int k = 0;
        for (int r = 0; r < segs; r++) {
            for (int c = 0; c < segs; c++) {
                short i00 = (short) (r * cols + c), i10 = (short) (r * cols + c + 1);
                short i01 = (short) ((r + 1) * cols + c), i11 = (short) ((r + 1) * cols + c + 1);
                idx[k++] = i00; idx[k++] = i10; idx[k++] = i11;
                idx[k++] = i00; idx[k++] = i11; idx[k++] = i01;
            }
        }
        return idx;
    }

    /** Current (deformed) vertex positions in the slot bone's current local space, y up. */
    private static float[] sampleLocal(SkeletonModel sk, PartGeometry g) {
        float[] world;
        if (g.mesh != null) {
            world = HeadlessRigPreviewRenderer.computeDeformedMeshWorldVertices(
                    g.slot, g.mesh, WarpDeformerManager.forSkeleton(sk.name));
        } else {
            world = HeadlessRigPreviewRenderer.deformSlotLocalPoints(sk, g.slot, g.localXY);
        }
        AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(g.slot.bone, true);
        float[] local = new float[world.length];
        for (int i = 0; i + 1 < world.length; i += 2) {
            float[] l = tf.worldToLocal(world[i], world[i + 1]);
            local[i] = l[0];
            local[i + 1] = l[1];
        }
        return local;
    }

    // ------------------------------------------------------------------ rig sampling

    /** Everything a parameter value changes, captured from one evaluation of the rig. */
    private static final class Sample {
        final Map<String, float[]> bone = new HashMap<>();       // bone -> dx, dy(y-up), dRotDeg, scaleRatioX, scaleRatioY
        final Map<String, float[]> partLocal = new HashMap<>();  // slot -> local vertex positions (y up)
        final Map<String, Float> alpha = new HashMap<>();
        final Map<String, Float> order = new HashMap<>();
    }

    private static Sample evaluate(SkeletonModel sk, Map<String, Float> params, List<PartGeometry> parts) {
        for (BoneModel b : sk.bones) {
            b.animateX = b.setupX;
            b.animateY = b.setupY;
            b.animateRotation = b.setupRotation;
            b.animateScaleX = b.setupScaleX;
            b.animateScaleY = b.setupScaleY;
        }
        for (SlotModel s : sk.slots) {
            if (s != null && s.animateColor != null && s.setupColor != null) s.animateColor.a = s.setupColor.a;
        }
        for (WarpDeformer w : WarpDeformerManager.forSkeleton(sk.name)) w.resetToRest();
        for (Map.Entry<String, Float> e : params.entrySet()) PuppetRigManager.setParameterValue(e.getKey(), e.getValue());
        PuppetRigManager.evaluateAndApply(sk);
        Sample s = new Sample();
        for (BoneModel b : sk.bones) {
            float rx = b.setupScaleX != 0.0f ? b.animateScaleX / b.setupScaleX : 1.0f + b.animateScaleX;
            float ry = b.setupScaleY != 0.0f ? b.animateScaleY / b.setupScaleY : 1.0f + b.animateScaleY;
            s.bone.put(b.name, new float[] { b.animateX - b.setupX, b.animateY - b.setupY,
                    b.animateRotation - b.setupRotation, rx, ry });
        }
        for (PartGeometry g : parts) {
            s.partLocal.put(g.slot.name, sampleLocal(sk, g));
            s.alpha.put(g.slot.name, g.slot.animateColor != null ? g.slot.animateColor.a : 1.0f);
            s.order.put(g.slot.name, PuppetRigManager.getSlotDrawOrderOffset(g.slot.name));
        }
        return s;
    }

    /** One exported Inochi2D parameter: a single RigFlow parameter, or two joined by a 2D binding. */
    private static final class ParamGroup {
        final PuppetParameter x;
        final PuppetParameter y; // null for 1D
        float[] knotsX;
        float[] knotsY;

        ParamGroup(PuppetParameter x, PuppetParameter y) {
            this.x = x;
            this.y = y;
        }

        String name() {
            if (y == null) return x.id();
            String a = x.id(), b = y.id();
            if (a.length() == b.length() && a.endsWith("X") && b.endsWith("Y")
                    && a.substring(0, a.length() - 1).equals(b.substring(0, b.length() - 1))) {
                return a.substring(0, a.length() - 1) + "XY";
            }
            return a + "+" + b;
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
        // drop near-duplicates
        List<Float> out = new ArrayList<>();
        for (float k : set) {
            if (out.isEmpty() || Math.abs(k - out.get(out.size() - 1)) > 1.0e-4f) out.add(k);
        }
        float[] arr = new float[out.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = out.get(i);
        return arr;
    }

    private static List<ParamGroup> buildGroups(List<PuppetParameter> params, List<ParameterBinding> bindings) {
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
        java.util.Set<String> done = new java.util.HashSet<>();
        for (PuppetParameter p : params) {
            if (!done.add(p.id())) continue;
            String other = partner.get(p.id());
            ParamGroup g;
            if (other != null && done.add(other)) {
                g = new ParamGroup(p, byId.get(other));
            } else {
                g = new ParamGroup(p, null);
            }
            g.knotsX = unionKnots(g.x, bindings);
            g.knotsY = g.y != null ? unionKnots(g.y, bindings) : new float[] { 0.0f };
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
                .append(",\"author\":\"").append(esc(safeAuthor)).append('"')
                .append(",\"preservePixels\":false")
                .append("},\"physics\":{\"pixelsPerMeter\":1000.0,\"gravity\":9.8}");

        // --- uuids: Root = 1, then bones, then parts
        int uuid = 2;
        Map<BoneModel, Integer> boneUuid = new LinkedHashMap<>();
        Map<String, Integer> slotUuid = new LinkedHashMap<>();
        List<PartGeometry> parts = new ArrayList<>();
        if (skeleton != null) {
            for (BoneModel b : skeleton.bones) boneUuid.put(b, uuid++);
            for (int si = 0; si < skeleton.slots.size; si++) {
                SlotModel slot = skeleton.slots.get(si);
                if (slot == null || slot.name == null) continue;
                slotUuid.put(slot.name, uuid++);
                parts.add(geometryOf(skeleton, slot));
            }
        }

        // --- sample the rig: rest, then every axis point of every parameter group
        List<ParameterBinding> allBindings = PuppetRigManager.allBindings();
        List<PuppetParameter> params = PuppetRigManager.allParameters();
        List<ParamGroup> groups = buildGroups(params, allBindings);
        Map<String, Float> defaults = new LinkedHashMap<>();
        for (PuppetParameter p : params) defaults.put(p.id(), p.defaultValue());
        Sample rest = null;
        Map<ParamGroup, Sample[][]> samples = new LinkedHashMap<>();
        if (skeleton != null) {
            Map<String, Float> savedParams = PuppetRigManager.snapshotValues();
            int nb = skeleton.bones.size, ns = skeleton.slots.size;
            float[][] savedBones = new float[nb][];
            for (int i = 0; i < nb; i++) {
                BoneModel b = skeleton.bones.get(i);
                savedBones[i] = new float[] { b.animateX, b.animateY, b.animateRotation, b.animateScaleX, b.animateScaleY };
            }
            float[] savedAlpha = new float[ns];
            for (int i = 0; i < ns; i++) {
                SlotModel s = skeleton.slots.get(i);
                savedAlpha[i] = (s != null && s.animateColor != null) ? s.animateColor.a : 1.0f;
            }
            try {
                rest = evaluate(skeleton, defaults, parts);
                for (ParamGroup g : groups) {
                    boolean bound = false;
                    for (ParameterBinding b : allBindings) {
                        if (b.paramIds.contains(g.x.id()) || (g.y != null && b.paramIds.contains(g.y.id()))) {
                            bound = true;
                            break;
                        }
                    }
                    if (!bound) continue;
                    Sample[][] grid = new Sample[g.knotsX.length][g.knotsY.length];
                    for (int ix = 0; ix < g.knotsX.length; ix++) {
                        for (int iy = 0; iy < g.knotsY.length; iy++) {
                            Map<String, Float> vals = new LinkedHashMap<>(defaults);
                            vals.put(g.x.id(), g.knotsX[ix]);
                            if (g.y != null) vals.put(g.y.id(), g.knotsY[iy]);
                            grid[ix][iy] = evaluate(skeleton, vals, parts);
                        }
                    }
                    samples.put(g, grid);
                }
            } finally {
                for (Map.Entry<String, Float> e : savedParams.entrySet()) {
                    PuppetRigManager.setParameterValue(e.getKey(), e.getValue());
                }
                PuppetRigManager.evaluateAndApply(skeleton);
                for (int i = 0; i < nb; i++) {
                    BoneModel b = skeleton.bones.get(i);
                    float[] v = savedBones[i];
                    b.animateX = v[0]; b.animateY = v[1]; b.animateRotation = v[2]; b.animateScaleX = v[3]; b.animateScaleY = v[4];
                }
                for (int i = 0; i < ns; i++) {
                    SlotModel s = skeleton.slots.get(i);
                    if (s != null && s.animateColor != null) s.animateColor.a = savedAlpha[i];
                }
            }
        }

        // Which slots get an opacity binding (their base opacity becomes 1 and the binding carries the absolute alpha)
        Map<String, ParamGroup> firstOpacityGroup = new HashMap<>();
        for (Map.Entry<ParamGroup, Sample[][]> e : samples.entrySet()) {
            for (PartGeometry g : parts) {
                String sn = g.slot.name;
                if (firstOpacityGroup.containsKey(sn)) continue;
                if (varies(e.getValue(), s -> s.alpha.get(sn), rest.alpha.get(sn))) firstOpacityGroup.put(sn, e.getKey());
            }
        }

        // --- node tree
        sb.append(",\"nodes\":{\"uuid\":1,\"name\":\"Root\",\"type\":\"Node\",\"enabled\":true,\"zsort\":0.0")
                .append(",\"transform\":{\"trans\":[0.0,0.0,0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                .append(",\"lockToRoot\":false,\"children\":[");
        boolean first = true;
        if (skeleton != null) {
            Map<BoneModel, List<BoneModel>> childBones = new LinkedHashMap<>();
            Map<BoneModel, List<PartGeometry>> bonesParts = new LinkedHashMap<>();
            List<BoneModel> roots = new ArrayList<>();
            for (BoneModel b : skeleton.bones) {
                if (b.parent == null || !boneUuid.containsKey(b.parent)) roots.add(b);
                else childBones.computeIfAbsent(b.parent, k -> new ArrayList<>()).add(b);
            }
            List<PartGeometry> loose = new ArrayList<>();
            for (PartGeometry g : parts) {
                if (g.slot.bone != null && boneUuid.containsKey(g.slot.bone)) {
                    bonesParts.computeIfAbsent(g.slot.bone, k -> new ArrayList<>()).add(g);
                } else {
                    loose.add(g);
                }
            }
            for (BoneModel b : roots) {
                if (!first) sb.append(',');
                first = false;
                appendBoneNode(sb, skeleton, b, boneUuid, slotUuid, childBones, bonesParts, pathToTexIdx, firstOpacityGroup);
            }
            for (PartGeometry g : loose) {
                if (!first) sb.append(',');
                first = false;
                appendPart(sb, skeleton, g, slotUuid, pathToTexIdx, firstOpacityGroup);
            }
            List<SpringPhysicsConfig> configs = SpringPhysicsManager.forSkeleton(skeleton.name);
            for (SpringPhysicsConfig cfg : configs) {
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"uuid\":").append(uuid++)
                        .append(",\"name\":\"").append(esc(cfg.id()))
                        .append("\",\"type\":\"SimplePhysics\",\"enabled\":").append(cfg.enabled()).append(",\"zsort\":0.0")
                        .append(",\"transform\":{\"trans\":[0.0,0.0,0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                        .append(",\"lockToRoot\":false,\"model_type\":\"Pendulum\"")
                        .append(",\"gravity\":").append(cfg.gravityY())
                        .append(",\"length\":").append(Math.max(10.0f, cfg.strength()))
                        .append(",\"frequency\":").append(Math.max(0.1f, cfg.windFrequency()))
                        .append(",\"angle_damping\":").append(cfg.damping())
                        .append(",\"length_damping\":").append(cfg.damping())
                        .append('}');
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
                appendBindings(bindingJson, skeleton, g, grid, rest, parts, boneUuid, slotUuid, firstOpacityGroup);
            }
            boolean vec2 = g.y != null;
            sb.append("{\"uuid\":").append(uuid++)
                    .append(",\"name\":\"").append(esc(g.name())).append('"')
                    .append(",\"is_vec2\":").append(vec2)
                    .append(",\"min\":[").append(g.x.min()).append(',').append(vec2 ? g.y.min() : 0.0f).append(']')
                    .append(",\"max\":[").append(g.x.max()).append(',').append(vec2 ? g.y.max() : 1.0f).append(']')
                    .append(",\"defaults\":[").append(g.x.defaultValue()).append(',')
                    .append(vec2 ? g.y.defaultValue() : 0.0f).append(']')
                    .append(",\"axis_points\":[[").append(joinFloats(normalized(g.x, g.knotsX))).append("],[")
                    .append(vec2 ? joinFloats(normalized(g.y, g.knotsY)) : "0.0").append("]]")
                    .append(",\"bindings\":[").append(String.join(",", bindingJson)).append("]}");
        }
        sb.append("],\"automation\":[]}");
        return sb.toString();
    }

    private interface SampleValue {
        Float of(Sample s);
    }

    private static boolean varies(Sample[][] grid, SampleValue f, Float restValue) {
        float r = restValue == null ? 0.0f : restValue;
        for (Sample[] row : grid) {
            for (Sample s : row) {
                Float v = f.of(s);
                if (v != null && Math.abs(v - r) > EPS_VAL) return true;
            }
        }
        return false;
    }

    private static float[] normalized(PuppetParameter p, float[] knots) {
        float span = p.max() - p.min();
        float[] out = new float[knots.length];
        for (int i = 0; i < knots.length; i++) {
            out[i] = span > 1.0e-6f ? (knots[i] - p.min()) / span : (i == 0 ? 0.0f : 1.0f);
        }
        out[0] = 0.0f;
        out[out.length - 1] = 1.0f;
        return out;
    }

    private static void appendBoneNode(StringBuilder sb, SkeletonModel sk, BoneModel b, Map<BoneModel, Integer> boneUuid,
                                       Map<String, Integer> slotUuid, Map<BoneModel, List<BoneModel>> childBones,
                                       Map<BoneModel, List<PartGeometry>> bonesParts, Map<String, Integer> pathToTexIdx,
                                       Map<String, ParamGroup> opacityBound) {
        sb.append("{\"uuid\":").append(boneUuid.get(b))
                .append(",\"name\":\"").append(esc(b.name)).append('"')
                .append(",\"type\":\"Node\",\"enabled\":true,\"zsort\":0.0")
                .append(",\"transform\":{\"trans\":[").append(b.setupX).append(',').append(-b.setupY).append(",0.0]")
                .append(",\"rot\":[0.0,0.0,").append((float) -Math.toRadians(b.setupRotation)).append(']')
                .append(",\"scale\":[").append(b.setupScaleX).append(',').append(b.setupScaleY).append("]}")
                .append(",\"lockToRoot\":false,\"children\":[");
        boolean first = true;
        for (PartGeometry g : bonesParts.getOrDefault(b, List.of())) {
            if (!first) sb.append(',');
            first = false;
            appendPart(sb, sk, g, slotUuid, pathToTexIdx, opacityBound);
        }
        for (BoneModel c : childBones.getOrDefault(b, List.of())) {
            if (!first) sb.append(',');
            first = false;
            appendBoneNode(sb, sk, c, boneUuid, slotUuid, childBones, bonesParts, pathToTexIdx, opacityBound);
        }
        sb.append("]}");
    }

    private static void appendPart(StringBuilder sb, SkeletonModel sk, PartGeometry g, Map<String, Integer> slotUuid,
                                   Map<String, Integer> pathToTexIdx, Map<String, ParamGroup> opacityBound) {
        SlotModel slot = g.slot;
        int si = sk.slots.indexOf(slot, true);
        String imgPath = imagePathOf(attachmentOf(slot));
        long texIdx = (imgPath != null && pathToTexIdx.containsKey(imgPath)) ? pathToTexIdx.get(imgPath) : si;
        float setupAlpha = slot.setupColor != null ? slot.setupColor.a : 1.0f;
        float opacity = opacityBound.containsKey(slot.name) ? 1.0f : setupAlpha;
        sb.append("{\"uuid\":").append(slotUuid.get(slot.name))
                .append(",\"name\":\"").append(esc(slot.name)).append('"')
                .append(",\"type\":\"Part\",\"enabled\":").append(slot.visible)
                .append(",\"zsort\":").append(-si * 0.01f)
                .append(",\"transform\":{\"trans\":[0.0,0.0,0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                .append(",\"lockToRoot\":false")
                .append(",\"mesh\":{\"verts\":[");
        int n = g.vertexCount();
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(',');
            sb.append(g.localXY[i * 2]).append(',').append(-g.localXY[i * 2 + 1]);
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
            List<String> masks = new ArrayList<>();
            for (String src : prof.maskSourceSlots()) {
                Integer u = slotUuid.get(src);
                if (u != null) masks.add("{\"source\":" + u + ",\"mode\":\"Mask\"}");
            }
            if (!masks.isEmpty()) sb.append(",\"masks\":[").append(String.join(",", masks)).append(']');
        }
        sb.append('}');
    }

    private static void appendBindings(List<String> out, SkeletonModel sk, ParamGroup g, Sample[][] grid, Sample rest,
                                       List<PartGeometry> parts, Map<BoneModel, Integer> boneUuid,
                                       Map<String, Integer> slotUuid, Map<String, ParamGroup> firstOpacityGroup) {
        int nx = grid.length, ny = grid[0].length;
        // bone transforms
        for (BoneModel b : sk.bones) {
            String bn = b.name;
            Integer node = boneUuid.get(b);
            String[] props = { "transform.t.x", "transform.t.y", "transform.r.z", "transform.s.x", "transform.s.y" };
            float[] restV = { 0.0f, 0.0f, 0.0f, 1.0f, 1.0f };
            for (int p = 0; p < props.length; p++) {
                float[][] vals = new float[nx][ny];
                boolean any = false;
                for (int ix = 0; ix < nx; ix++) {
                    for (int iy = 0; iy < ny; iy++) {
                        float[] d = grid[ix][iy].bone.get(bn);
                        float v = switch (p) {
                            case 0 -> d[0];
                            case 1 -> -d[1];
                            case 2 -> (float) -Math.toRadians(d[2]);
                            case 3 -> d[3];
                            default -> d[4];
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
            // per-vertex deformation in the part's local space (y down)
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
            // opacity: Inochi2D multiplies the part opacity by the bound value
            ParamGroup owner = firstOpacityGroup.get(sn);
            float setupAlpha = rest.alpha.get(sn);
            float[][] alpha = new float[nx][ny];
            boolean anyAlpha = false;
            for (int ix = 0; ix < nx; ix++) {
                for (int iy = 0; iy < ny; iy++) {
                    float a = grid[ix][iy].alpha.get(sn);
                    if (Math.abs(a - setupAlpha) > EPS_VAL) anyAlpha = true;
                    float v = (owner == g) ? a : (setupAlpha > 1.0e-4f ? a / setupAlpha : a);
                    alpha[ix][iy] = Math.max(0.0f, Math.min(1.0f, v));
                }
            }
            if (anyAlpha || owner == g) out.add(valueBinding(node, "opacity", alpha));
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
        String base = sk != null && sk.imagesPath != null ? sk.imagesPath : "";
        for (Path cand : List.of(
                Path.of(imagePath),
                base.isBlank() ? Path.of(imagePath + ".png") : Path.of(base, imagePath),
                base.isBlank() ? Path.of(imagePath + ".png") : Path.of(base, imagePath + ".png"))) {
            try {
                if (Files.isRegularFile(cand)) return Files.readAllBytes(cand);
            } catch (IOException ignored) {
                // try next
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
