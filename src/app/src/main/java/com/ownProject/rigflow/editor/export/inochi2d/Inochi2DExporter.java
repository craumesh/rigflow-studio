package com.ownProject.rigflow.editor.export.inochi2d;

import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.physics.SpringPhysicsConfig;
import com.ownProject.rigflow.editor.physics.SpringPhysicsManager;
import com.ownProject.rigflow.editor.puppet.KeyformPose;
import com.ownProject.rigflow.editor.puppet.ParameterBinding;
import com.ownProject.rigflow.editor.puppet.PuppetParameter;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Clean-room exporter for the open BSD-2-Clause Inochi2D puppet formats (.inx JSON and .inp container).
 * Maps RigFlow skeletons into Inochi2D Node/Part trees, spring physics configs into SimplePhysics nodes,
 * puppet parameters & keyform bindings into param[].bindings, and deduplicated slot PNGs into TEX_SECT.
 */
public final class Inochi2DExporter {
    public static final byte[] MAGIC_TRNSRTS = "TRNSRTS\0".getBytes(StandardCharsets.US_ASCII);
    public static final byte[] MAGIC_TEX_SECT = "TEX_SECT".getBytes(StandardCharsets.US_ASCII);
    public static final byte TEX_FORMAT_PNG = 0;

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
                AttachmentModel att = slot.activeAttachment != null ? slot.activeAttachment : slot.animateAttachment;
                String imgPath = null;
                if (att instanceof RegionAttachmentModel r) imgPath = r.imagePath;
                else if (att instanceof MeshAttachmentModel m) imgPath = m.imagePath;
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

    private static String buildInxJson(SkeletonModel skeleton, String author, Map<String, Integer> pathToTexIdx) {
        String name = (skeleton != null && skeleton.name != null && !skeleton.name.isBlank())
                ? skeleton.name : "RigFlowPuppet";
        String safeAuthor = (author == null || author.isBlank()) ? "RigFlow" : author;

        Map<String, Integer> targetNameToUuid = new LinkedHashMap<>();
        StringBuilder sb = new StringBuilder(1536);
        sb.append("{\"meta\":{")
                .append("\"name\":\"").append(esc(name)).append('"')
                .append(",\"version\":\"1.0-alpha\"")
                .append(",\"author\":\"").append(esc(safeAuthor)).append('"')
                .append(",\"preservePixels\":false")
                .append("},\"physics\":{\"pixelsPerMeter\":1000.0,\"gravity\":9.8}");

        sb.append(",\"nodes\":{\"uuid\":1,\"name\":\"Root\",\"type\":\"Node\",\"enabled\":true,\"zsort\":0.0")
                .append(",\"transform\":{\"trans\":[0.0,0.0,0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                .append(",\"lockToRoot\":false,\"children\":[");

        int uuid = 2;
        boolean firstChild = true;
        if (skeleton != null && skeleton.slots != null) {
            for (int si = 0; si < skeleton.slots.size; si++) {
                SlotModel slot = skeleton.slots.get(si);
                if (slot == null) continue;
                if (!firstChild) sb.append(',');
                firstChild = false;
                int nodeUuid = uuid++;
                if (slot.name != null) targetNameToUuid.putIfAbsent(slot.name, nodeUuid);
                if (slot.bone != null && slot.bone.name != null) targetNameToUuid.putIfAbsent(slot.bone.name, nodeUuid);

                AttachmentModel att = slot.activeAttachment != null ? slot.activeAttachment : slot.animateAttachment;
                float tx = slot.bone != null ? slot.bone.setupX : 0.0f;
                float ty = slot.bone != null ? slot.bone.setupY : 0.0f;
                float hw = 50.0f;
                float hh = 50.0f;
                String imgPath = null;
                if (att instanceof RegionAttachmentModel r) {
                    hw = Math.max(1.0f, r.width) * 0.5f;
                    hh = Math.max(1.0f, r.height) * 0.5f;
                    tx += r.x;
                    ty += r.y;
                    imgPath = r.imagePath;
                } else if (att instanceof MeshAttachmentModel m) {
                    hw = Math.max(1.0f, m.width) * 0.5f;
                    hh = Math.max(1.0f, m.height) * 0.5f;
                    imgPath = m.imagePath;
                }
                int texIdx = (imgPath != null && pathToTexIdx.containsKey(imgPath))
                        ? pathToTexIdx.get(imgPath)
                        : si;
                sb.append("{\"uuid\":").append(nodeUuid)
                        .append(",\"name\":\"").append(esc(slot.name == null ? "part_" + si : slot.name))
                        .append("\",\"type\":\"Part\",\"enabled\":").append(slot.visible)
                        .append(",\"zsort\":").append(-si * 0.01f)
                        .append(",\"transform\":{\"trans\":[").append(tx).append(',').append(ty)
                        .append(",0.0],\"rot\":[0.0,0.0,0.0],\"scale\":[1.0,1.0]}")
                        .append(",\"lockToRoot\":false,\"textures\":[").append(texIdx).append(",-1,-1]")
                        .append(",\"blend_mode\":\"Normal\",\"opacity\":1.0")
                        .append(",\"mesh\":{\"verts\":[").append(-hw).append(',').append(-hh).append(',')
                        .append(hw).append(',').append(-hh).append(',').append(hw).append(',').append(hh).append(',')
                        .append(-hw).append(',').append(hh)
                        .append("],\"uvs\":[0,0,1,0,1,1,0,1],\"indices\":[0,1,2,2,3,0],\"origin\":[0,0]}}");
            }
        }

        if (skeleton != null) {
            List<SpringPhysicsConfig> configs = SpringPhysicsManager.forSkeleton(skeleton.name);
            for (SpringPhysicsConfig cfg : configs) {
                if (!firstChild) sb.append(',');
                firstChild = false;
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

        // Parameters with real Inochi2D bindings translated from PuppetRigManager.allBindings()
        List<ParameterBinding> allBindings = PuppetRigManager.allBindings();
        sb.append(",\"param\":[");
        List<PuppetParameter> params = PuppetRigManager.allParameters();
        for (int i = 0; i < params.size(); i++) {
            if (i > 0) sb.append(',');
            PuppetParameter p = params.get(i);
            List<String> bindingJson = new ArrayList<>();
            for (ParameterBinding b : allBindings) {
                if (b.paramIds.contains(p.id())) {
                    int nodeUuid = targetNameToUuid.getOrDefault(b.targetId, 1);
                    serializeBindingsForParam(b, nodeUuid, bindingJson);
                }
            }
            sb.append("{\"uuid\":").append(uuid++)
                    .append(",\"name\":\"").append(esc(p.id()))
                    .append("\",\"is_vec2\":false")
                    .append(",\"min\":[").append(p.min()).append(",0.0]")
                    .append(",\"max\":[").append(p.max()).append(",1.0]")
                    .append(",\"defaults\":[").append(p.defaultValue()).append(",0.0]")
                    .append(",\"axis_points\":[[0.0,1.0],[0.0]]")
                    .append(",\"bindings\":[").append(String.join(",", bindingJson)).append("]}");
        }
        sb.append("],\"automation\":[]}");
        return sb.toString();
    }

    private static void serializeBindingsForParam(ParameterBinding b, int nodeUuid, List<String> out) {
        int knotCount = b.axisKnots.get(0).length;
        float[] tx = new float[knotCount];
        float[] ty = new float[knotCount];
        float[] rz = new float[knotCount];
        float[] sx = new float[knotCount];
        float[] sy = new float[knotCount];
        boolean[] set = new boolean[knotCount];
        boolean hasTx = false, hasTy = false, hasRz = false, hasSx = false, hasSy = false;

        for (int k = 0; k < knotCount; k++) {
            int[] idx = new int[b.paramIds.size()];
            idx[0] = k;
            KeyformPose pose = b.getKeyform(idx);
            tx[k] = pose.dx();
            ty[k] = pose.dy();
            rz[k] = (float) Math.toRadians(pose.dRotation());
            sx[k] = pose.dScaleX();
            sy[k] = pose.dScaleY();
            set[k] = true;
            if (Math.abs(tx[k]) > 1.0E-5f) hasTx = true;
            if (Math.abs(ty[k]) > 1.0E-5f) hasTy = true;
            if (Math.abs(rz[k]) > 1.0E-5f) hasRz = true;
            if (Math.abs(sx[k]) > 1.0E-5f) hasSx = true;
            if (Math.abs(sy[k]) > 1.0E-5f) hasSy = true;
        }
        if (b.targetKind == ParameterBinding.TargetKind.WARP_DEFORMER) {
            // Emit a representative deform binding referencing the target node
            out.add("{\"node\":" + nodeUuid + ",\"param_name\":\"deform\",\"interpolate_mode\":\"Linear\""
                    + ",\"isSet\":[[" + joinBools(set) + "]],\"values\":[[[]]]}");
            return;
        }
        if (hasTx) out.add(scalarBinding(nodeUuid, "transform.t.x", set, tx));
        if (hasTy) out.add(scalarBinding(nodeUuid, "transform.t.y", set, ty));
        if (hasRz) out.add(scalarBinding(nodeUuid, "transform.r.z", set, rz));
        if (hasSx) out.add(scalarBinding(nodeUuid, "transform.s.x", set, sx));
        if (hasSy) out.add(scalarBinding(nodeUuid, "transform.s.y", set, sy));
    }

    private static String scalarBinding(int nodeUuid, String paramName, boolean[] set, float[] vals) {
        return "{\"node\":" + nodeUuid
                + ",\"param_name\":\"" + paramName
                + "\",\"interpolate_mode\":\"Linear\""
                + ",\"isSet\":[[" + joinBools(set) + "]]"
                + ",\"values\":[[" + joinFloats(vals) + "]]}";
    }

    private static String joinBools(boolean[] arr) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(arr[i]);
        }
        return sb.toString();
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
