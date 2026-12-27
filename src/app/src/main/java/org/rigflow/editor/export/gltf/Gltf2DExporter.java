package org.rigflow.editor.export.gltf;

import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.model.WeightVertex;
import org.rigflow.editor.runtime.animation.DeformTimeline;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.editor.runtime.animation.ScaleTimeline;
import org.rigflow.editor.runtime.animation.Timeline;
import org.rigflow.editor.runtime.animation.TranslateTimeline;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Clean-room glTF 2.0 JSON and binary GLB 2.0 exporter for 2D skeletal rigs.
 * Emits standard glTF node hierarchies, skin joints & inverse bind matrices, Z-offset
 * region/mesh primitives with top-4 normalized JOINTS_0/WEIGHTS_0, embedded PNG textures
 * with KHR_materials_unlit alpha-blended double-sided materials, morph targets from
 * DeformTimeline keyframes, and bone transform animation channels.
 *
 * <p>Vertex positions are the setup pose in skin space. Each inverse bind matrix undoes its joint's node
 * transform, so the skinned mesh looks like the setup pose until an animation moves the joints.
 */
public final class Gltf2DExporter {
    public static final int GLB_MAGIC = 0x46546C67; // "glTF"
    public static final int GLB_VERSION = 2;
    public static final int CHUNK_JSON = 0x4E4F534A; // "JSON"
    public static final int CHUNK_BIN = 0x004E4942; // "BIN\0"

    private static final float DEFAULT_Z_LAYER_STEP = 0.01f;

    public record ExportOptions(
            float zLayerStep,
            float scale,
            boolean embedBufferAsDataUri,
            Map<String, byte[]> textureOverrides) {
        public ExportOptions(float zLayerStep, float scale, boolean embedBufferAsDataUri) {
            this(zLayerStep, scale, embedBufferAsDataUri, Map.of());
        }

        public ExportOptions {
            textureOverrides = textureOverrides == null ? Map.of() : Map.copyOf(textureOverrides);
        }

        public static ExportOptions defaults() {
            return new ExportOptions(DEFAULT_Z_LAYER_STEP, 1.0f, true, Map.of());
        }
    }

    private record BufferViewSpec(int buffer, int byteOffset, int byteLength, int target) {}

    private record AccessorSpec(
            int bufferView,
            int componentType,
            int count,
            String type,
            float[] min,
            float[] max) {}

    private record ImageSpec(int bufferView, String dataUri, String mimeType, String name) {}

    private record PrimitiveSpec(
            int posAccessor,
            int uvAccessor,
            int jointsAccessor,
            int weightsAccessor,
            int indicesAccessor,
            int materialIndex,
            List<Integer> morphTargetPosAccessors,
            String name) {}

    private Gltf2DExporter() {}

    public static String exportGltfJson(SkeletonModel skeleton, ExportOptions options) {
        ExportOptions opts = options == null ? ExportOptions.defaults() : options;
        return build(skeleton, opts, opts.embedBufferAsDataUri()).json;
    }

    public static byte[] exportGlb(SkeletonModel skeleton, ExportOptions options) {
        ExportOptions opts = options == null ? ExportOptions.defaults() : options;
        BuiltAsset asset = build(skeleton, opts, false);

        byte[] jsonRaw = asset.json.getBytes(StandardCharsets.UTF_8);
        int jsonPad = pad4(jsonRaw.length);
        byte[] binRaw = asset.bin;
        int binPad = pad4(binRaw.length);

        int totalLen = 12 + (8 + jsonPad) + (binRaw.length > 0 ? (8 + binPad) : 0);
        ByteBuffer out = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(GLB_MAGIC);
        out.putInt(GLB_VERSION);
        out.putInt(totalLen);

        out.putInt(jsonPad);
        out.putInt(CHUNK_JSON);
        out.put(jsonRaw);
        for (int i = jsonRaw.length; i < jsonPad; i++) {
            out.put((byte) 0x20);
        }

        if (binRaw.length > 0) {
            out.putInt(binPad);
            out.putInt(CHUNK_BIN);
            out.put(binRaw);
            for (int i = binRaw.length; i < binPad; i++) {
                out.put((byte) 0x00);
            }
        }
        return out.array();
    }

    private record BuiltAsset(String json, byte[] bin) {}

    private static final class BinaryBuilder {
        final ByteArrayOutputStream stream = new ByteArrayOutputStream(2048);
        final List<BufferViewSpec> views = new ArrayList<>();
        final List<AccessorSpec> accessors = new ArrayList<>();

        private void align4() {
            int rem = this.stream.size() & 3;
            if (rem != 0) {
                for (int i = 0; i < 4 - rem; i++) {
                    this.stream.write(0);
                }
            }
        }

        int writeBytes(byte[] data, int target) {
            align4();
            int offset = this.stream.size();
            this.stream.write(data, 0, data.length);
            int viewIdx = this.views.size();
            this.views.add(new BufferViewSpec(0, offset, data.length, target));
            return viewIdx;
        }

        int addVec3Floats(float[] vals, int target) {
            ByteBuffer bb = ByteBuffer.allocate(vals.length * 4).order(ByteOrder.LITTLE_ENDIAN);
            float[] min = { Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY };
            float[] max = { Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY };
            for (int i = 0; i < vals.length; i += 3) {
                for (int c = 0; c < 3; c++) {
                    float v = vals[i + c];
                    bb.putFloat(v);
                    if (v < min[c]) min[c] = v;
                    if (v > max[c]) max[c] = v;
                }
            }
            int bv = writeBytes(bb.array(), target);
            int idx = this.accessors.size();
            this.accessors.add(new AccessorSpec(bv, 5126, vals.length / 3, "VEC3", min, max));
            return idx;
        }

        int addVec2Floats(float[] vals, int target) {
            ByteBuffer bb = ByteBuffer.allocate(vals.length * 4).order(ByteOrder.LITTLE_ENDIAN);
            for (float v : vals) bb.putFloat(v);
            int bv = writeBytes(bb.array(), target);
            int idx = this.accessors.size();
            this.accessors.add(new AccessorSpec(bv, 5126, vals.length / 2, "VEC2", null, null));
            return idx;
        }

        int addVec4Floats(float[] vals, int target) {
            ByteBuffer bb = ByteBuffer.allocate(vals.length * 4).order(ByteOrder.LITTLE_ENDIAN);
            for (float v : vals) bb.putFloat(v);
            int bv = writeBytes(bb.array(), target);
            int idx = this.accessors.size();
            this.accessors.add(new AccessorSpec(bv, 5126, vals.length / 4, "VEC4", null, null));
            return idx;
        }

        int addVec4UShorts(short[] vals, int target) {
            ByteBuffer bb = ByteBuffer.allocate(vals.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (short v : vals) bb.putShort(v);
            int bv = writeBytes(bb.array(), target);
            int idx = this.accessors.size();
            this.accessors.add(new AccessorSpec(bv, 5123, vals.length / 4, "VEC4", null, null));
            return idx;
        }

        int addScalarUShorts(short[] vals, int target) {
            ByteBuffer bb = ByteBuffer.allocate(vals.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (short v : vals) bb.putShort(v);
            int bv = writeBytes(bb.array(), target);
            int idx = this.accessors.size();
            this.accessors.add(new AccessorSpec(bv, 5123, vals.length, "SCALAR", null, null));
            return idx;
        }

        int addScalarFloats(float[] vals) {
            ByteBuffer bb = ByteBuffer.allocate(vals.length * 4).order(ByteOrder.LITTLE_ENDIAN);
            float min = Float.POSITIVE_INFINITY;
            float max = Float.NEGATIVE_INFINITY;
            for (float v : vals) {
                bb.putFloat(v);
                if (v < min) min = v;
                if (v > max) max = v;
            }
            int bv = writeBytes(bb.array(), 0);
            int idx = this.accessors.size();
            this.accessors.add(new AccessorSpec(bv, 5126, vals.length, "SCALAR",
                    new float[] { min }, new float[] { max }));
            return idx;
        }

        int addMat4Floats(float[] vals) {
            ByteBuffer bb = ByteBuffer.allocate(vals.length * 4).order(ByteOrder.LITTLE_ENDIAN);
            for (float v : vals) bb.putFloat(v);
            int bv = writeBytes(bb.array(), 0);
            int idx = this.accessors.size();
            this.accessors.add(new AccessorSpec(bv, 5126, vals.length / 16, "MAT4", null, null));
            return idx;
        }
    }

    private static BuiltAsset build(SkeletonModel skeleton, ExportOptions opts, boolean embedDataUri) {
        BinaryBuilder bin = new BinaryBuilder();
        float scale = Math.max(1.0E-4f, opts.scale());
        float zStep = opts.zLayerStep();

        List<BoneModel> bones = new ArrayList<>();
        Map<BoneModel, Integer> boneToJointIdx = new LinkedHashMap<>();
        if (skeleton != null && skeleton.bones != null) {
            for (BoneModel b : skeleton.bones) {
                if (b == null) continue;
                int idx = bones.size();
                bones.add(b);
                boneToJointIdx.put(b, idx);
            }
        }

        List<List<Integer>> children = new ArrayList<>(bones.size());
        List<Integer> rootNodes = new ArrayList<>();
        for (int i = 0; i < bones.size(); i++) children.add(new ArrayList<>());
        for (int i = 0; i < bones.size(); i++) {
            BoneModel b = bones.get(i);
            Integer parentIdx = b.parent != null ? boneToJointIdx.get(b.parent) : null;
            if (parentIdx != null) {
                children.get(parentIdx).add(i);
            } else {
                rootNodes.add(i);
            }
        }

        float[] ibmData = new float[Math.max(1, bones.size()) * 16];
        for (int i = 0; i < Math.max(1, bones.size()); i++) {
            int base = i * 16;
            double[] inv = invert(nodeWorldMatrix(i < bones.size() ? bones.get(i) : null, scale));
            ibmData[base] = (float) inv[0];
            ibmData[base + 1] = (float) inv[2];
            ibmData[base + 4] = (float) inv[1];
            ibmData[base + 5] = (float) inv[3];
            ibmData[base + 10] = 1.0f;
            ibmData[base + 12] = (float) inv[4];
            ibmData[base + 13] = (float) inv[5];
            ibmData[base + 15] = 1.0f;
        }
        int ibmAccessor = bin.addMat4Floats(ibmData);

        // Deduplicated textures & materials
        Map<String, Integer> pathToMaterialIdx = new LinkedHashMap<>();
        List<ImageSpec> images = new ArrayList<>();
        List<Integer> materialTextureIdx = new ArrayList<>();
        List<float[]> materialBaseColors = new ArrayList<>();

        // Collect DeformTimelines indexed by slotIndex
        Map<Integer, List<DeformTimeline>> deformBySlot = new HashMap<>();
        if (skeleton != null && skeleton.animations != null) {
            for (AnimationModel am : skeleton.animations) {
                if (am == null || am.animation == null || am.animation.timelines == null) continue;
                for (Timeline tl : am.animation.timelines) {
                    if (tl instanceof DeformTimeline dt && dt.frames.length > 0 && dt.frameVertices.length > 0) {
                        deformBySlot.computeIfAbsent(dt.slotIndex, k -> new ArrayList<>()).add(dt);
                    }
                }
            }
        }

        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        List<PrimitiveSpec> primitives = new ArrayList<>();
        List<SlotModel> slots = new ArrayList<>();
        if (skeleton != null) {
            if (skeleton.drawOrder != null && skeleton.drawOrder.notEmpty()) {
                for (SlotModel s : skeleton.drawOrder) slots.add(s);
            } else if (skeleton.slots != null) {
                for (SlotModel s : skeleton.slots) slots.add(s);
            }
        }
        for (int si = 0; si < slots.size(); si++) {
            SlotModel slot = slots.get(si);
            if (slot == null) continue;
            AttachmentModel att = slot.activeAttachment != null ? slot.activeAttachment : slot.animateAttachment;
            if (att == null) continue;
            int jointIdx = slot.bone != null ? boneToJointIdx.getOrDefault(slot.bone, 0) : 0;
            float z = si * zStep;

            String imgPath = null;
            float[] baseColor = { 1.0f, 1.0f, 1.0f, 1.0f };
            if (slot.setupColor != null) {
                baseColor = new float[] { slot.setupColor.r, slot.setupColor.g, slot.setupColor.b, slot.setupColor.a };
            }
            if (att instanceof RegionAttachmentModel reg) imgPath = reg.imagePath;
            else if (att instanceof MeshAttachmentModel mesh) imgPath = mesh.imagePath;

            int matIdx = -1;
            byte[] pngBytes = resolveTexturePng(skeleton, imgPath, opts.textureOverrides());
            if (pngBytes != null && pngBytes.length > 0) {
                String key = imgPath == null ? ("slot_" + si) : imgPath;
                if (pathToMaterialIdx.containsKey(key)) {
                    matIdx = pathToMaterialIdx.get(key);
                } else {
                    int imgIdx = images.size();
                    if (embedDataUri) {
                        images.add(new ImageSpec(-1,
                                "data:image/png;base64," + Base64.getEncoder().encodeToString(pngBytes),
                                "image/png", key));
                    } else {
                        int bv = bin.writeBytes(pngBytes, 0);
                        images.add(new ImageSpec(bv, null, "image/png", key));
                    }
                    matIdx = materialTextureIdx.size();
                    materialTextureIdx.add(imgIdx);
                    materialBaseColors.add(baseColor);
                    pathToMaterialIdx.put(key, matIdx);
                }
            }

            if (att instanceof RegionAttachmentModel reg) {
                float[] c = world.regionCorners(slot, reg);
                float[] pos = {
                    c[0] * scale, c[1] * scale, z,
                    c[2] * scale, c[3] * scale, z,
                    c[4] * scale, c[5] * scale, z,
                    c[6] * scale, c[7] * scale, z
                };
                float[] uvs = { 0, 1, 1, 1, 1, 0, 0, 0 };
                short[] joints = {
                    (short) jointIdx, 0, 0, 0,
                    (short) jointIdx, 0, 0, 0,
                    (short) jointIdx, 0, 0, 0,
                    (short) jointIdx, 0, 0, 0
                };
                float[] weights = {
                    1, 0, 0, 0,
                    1, 0, 0, 0,
                    1, 0, 0, 0,
                    1, 0, 0, 0
                };
                short[] indices = { 0, 1, 2, 2, 3, 0 };
                primitives.add(new PrimitiveSpec(
                        bin.addVec3Floats(pos, 34962),
                        bin.addVec2Floats(uvs, 34962),
                        bin.addVec4UShorts(joints, 34962),
                        bin.addVec4Floats(weights, 34962),
                        bin.addScalarUShorts(indices, 34963),
                        matIdx,
                        List.of(),
                        slot.name));
            } else if (att instanceof MeshAttachmentModel mesh && mesh.vertices != null && mesh.vertices.size >= 6) {
                int vCount = mesh.vertices.size / 2;
                float[] worldVerts = world.meshVertices(slot, mesh);
                float[] pos = new float[vCount * 3];
                float[] uvs = new float[vCount * 2];
                short[] joints = new short[vCount * 4];
                float[] weights = new float[vCount * 4];
                for (int v = 0; v < vCount; v++) {
                    pos[v * 3] = worldVerts[v * 2] * scale;
                    pos[v * 3 + 1] = worldVerts[v * 2 + 1] * scale;
                    pos[v * 3 + 2] = z;
                    if (mesh.regionUvs != null && mesh.regionUvs.size >= v * 2 + 2) {
                        uvs[v * 2] = mesh.regionUvs.get(v * 2);
                        uvs[v * 2 + 1] = mesh.regionUvs.get(v * 2 + 1);
                    }
                    fillTop4Weights(mesh.weights, v, jointIdx, boneToJointIdx, joints, weights);
                }
                short[] indices;
                if (mesh.triangles != null && mesh.triangles.size >= 3) {
                    indices = new short[mesh.triangles.size];
                    for (int t = 0; t < indices.length; t++) indices[t] = mesh.triangles.get(t);
                } else {
                    indices = new short[] { 0, 1, 2 };
                }

                // Morph targets from any DeformTimeline targeting this slot
                List<Integer> morphAccs = new ArrayList<>();
                List<DeformTimeline> slotDeforms = deformBySlot.get(si);
                if (slotDeforms != null) {
                    for (DeformTimeline dt : slotDeforms) {
                        float[] first = dt.frameVertices[dt.frameVertices.length - 1];
                        if (first != null && first.length >= vCount * 2) {
                            float[] offsets = world.deformOffsets(slot, mesh, first);
                            float[] delta = new float[vCount * 3];
                            for (int v = 0; v < vCount; v++) {
                                delta[v * 3] = offsets[v * 2] * scale;
                                delta[v * 3 + 1] = offsets[v * 2 + 1] * scale;
                            }
                            morphAccs.add(bin.addVec3Floats(delta, 34962));
                        }
                    }
                }

                primitives.add(new PrimitiveSpec(
                        bin.addVec3Floats(pos, 34962),
                        bin.addVec2Floats(uvs, 34962),
                        bin.addVec4UShorts(joints, 34962),
                        bin.addVec4Floats(weights, 34962),
                        bin.addScalarUShorts(indices, 34963),
                        matIdx,
                        morphAccs,
                        slot.name));
            }
        }

        // Export animation samplers/channels (Rotate, Translate, Scale, Morph Weights)
        List<String> animJsonList = new ArrayList<>();
        int meshNodeIdx = bones.size();
        if (skeleton != null && skeleton.animations != null) {
            for (AnimationModel am : skeleton.animations) {
                if (am == null || am.animation == null || am.animation.timelines == null) continue;
                List<String> samplers = new ArrayList<>();
                List<String> channels = new ArrayList<>();
                for (Timeline tl : am.animation.timelines) {
                    if (tl instanceof RotateTimeline rt && rt.boneIndex >= 0 && rt.boneIndex < bones.size()) {
                        float[] frames = rt.frames;
                        int keyCount = rt.getFrameCount();
                        if (keyCount <= 0) continue;
                        float[] times = new float[keyCount];
                        float[] quats = new float[keyCount * 4];
                        float baseRot = bones.get(rt.boneIndex).setupRotation;
                        for (int k = 0; k < keyCount; k++) {
                            times[k] = frames[k * 2];
                            double rad = Math.toRadians(baseRot + frames[k * 2 + 1]) * 0.5;
                            quats[k * 4 + 2] = (float) Math.sin(rad);
                            quats[k * 4 + 3] = (float) Math.cos(rad);
                        }
                        int sIdx = samplers.size();
                        samplers.add("{\"input\":" + bin.addScalarFloats(times)
                                + ",\"interpolation\":\"LINEAR\",\"output\":" + bin.addVec4Floats(quats, 0) + "}");
                        channels.add("{\"sampler\":" + sIdx + ",\"target\":{\"node\":" + rt.boneIndex + ",\"path\":\"rotation\"}}");
                    } else if (tl instanceof TranslateTimeline tt && tt.boneIndex >= 0 && tt.boneIndex < bones.size()) {
                        float[] frames = tt.frames;
                        int keyCount = tt.getFrameCount();
                        if (keyCount <= 0) continue;
                        float[] times = new float[keyCount];
                        float[] vecs = new float[keyCount * 3];
                        BoneModel bm = bones.get(tt.boneIndex);
                        for (int k = 0; k < keyCount; k++) {
                            times[k] = frames[k * 3];
                            vecs[k * 3] = (bm.setupX + frames[k * 3 + 1]) * scale;
                            vecs[k * 3 + 1] = (bm.setupY + frames[k * 3 + 2]) * scale;
                        }
                        int sIdx = samplers.size();
                        samplers.add("{\"input\":" + bin.addScalarFloats(times)
                                + ",\"interpolation\":\"LINEAR\",\"output\":" + bin.addVec3Floats(vecs, 0) + "}");
                        channels.add("{\"sampler\":" + sIdx + ",\"target\":{\"node\":" + tt.boneIndex + ",\"path\":\"translation\"}}");
                    } else if (tl instanceof ScaleTimeline st && st.boneIndex >= 0 && st.boneIndex < bones.size()) {
                        float[] frames = st.frames;
                        int keyCount = st.getFrameCount();
                        if (keyCount <= 0) continue;
                        float[] times = new float[keyCount];
                        float[] vecs = new float[keyCount * 3];
                        BoneModel bm = bones.get(st.boneIndex);
                        for (int k = 0; k < keyCount; k++) {
                            times[k] = frames[k * 3];
                            vecs[k * 3] = bm.setupScaleX * frames[k * 3 + 1];
                            vecs[k * 3 + 1] = bm.setupScaleY * frames[k * 3 + 2];
                            vecs[k * 3 + 2] = 1.0f;
                        }
                        int sIdx = samplers.size();
                        samplers.add("{\"input\":" + bin.addScalarFloats(times)
                                + ",\"interpolation\":\"LINEAR\",\"output\":" + bin.addVec3Floats(vecs, 0) + "}");
                        channels.add("{\"sampler\":" + sIdx + ",\"target\":{\"node\":" + st.boneIndex + ",\"path\":\"scale\"}}");
                    } else if (tl instanceof DeformTimeline dt && dt.frames.length > 0 && !primitives.isEmpty()) {
                        int keyCount = dt.frames.length;
                        float[] times = Arrays.copyOf(dt.frames, keyCount);
                        float[] weights = new float[keyCount];
                        for (int k = 0; k < keyCount; k++) {
                            weights[k] = (k == keyCount - 1) ? 1.0f : (float) k / Math.max(1, keyCount - 1);
                        }
                        int sIdx = samplers.size();
                        samplers.add("{\"input\":" + bin.addScalarFloats(times)
                                + ",\"interpolation\":\"LINEAR\",\"output\":" + bin.addScalarFloats(weights) + "}");
                        channels.add("{\"sampler\":" + sIdx + ",\"target\":{\"node\":" + meshNodeIdx + ",\"path\":\"weights\"}}");
                    }
                }
                if (!channels.isEmpty()) {
                    animJsonList.add("{\"name\":\"" + esc(am.name == null ? "animation" : am.name)
                            + "\",\"samplers\":[" + String.join(",", samplers)
                            + "],\"channels\":[" + String.join(",", channels) + "]}");
                }
            }
        }

        byte[] binBytes = bin.stream.toByteArray();
        if (!primitives.isEmpty()) {
            rootNodes.add(meshNodeIdx);
        }

        StringBuilder sb = new StringBuilder(1536);
        sb.append("{\"asset\":{\"version\":\"2.0\",\"generator\":\"RigFlow\"}");
        if (!images.isEmpty()) {
            sb.append(",\"extensionsUsed\":[\"KHR_materials_unlit\"]");
        }
        sb.append(",\"scene\":0,\"scenes\":[{\"name\":\"")
                .append(esc(skeleton != null && skeleton.name != null ? skeleton.name : "rig"))
                .append("\",\"nodes\":[");
        for (int i = 0; i < rootNodes.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(rootNodes.get(i));
        }
        sb.append("]}],\"nodes\":[");
        for (int i = 0; i < bones.size(); i++) {
            if (i > 0) sb.append(',');
            BoneModel b = bones.get(i);
            double rad = Math.toRadians(b.setupRotation) * 0.5;
            sb.append("{\"name\":\"").append(esc(b.name == null ? "bone_" + i : b.name))
                    .append("\",\"translation\":[").append(b.setupX * scale).append(',').append(b.setupY * scale).append(",0]")
                    .append(",\"rotation\":[0,0,").append((float) Math.sin(rad)).append(',').append((float) Math.cos(rad)).append(']')
                    .append(",\"scale\":[").append(b.setupScaleX).append(',').append(b.setupScaleY).append(",1]");
            if (!children.get(i).isEmpty()) {
                sb.append(",\"children\":[");
                for (int ci = 0; ci < children.get(i).size(); ci++) {
                    if (ci > 0) sb.append(',');
                    sb.append(children.get(i).get(ci));
                }
                sb.append(']');
            }
            sb.append('}');
        }
        if (!primitives.isEmpty()) {
            if (!bones.isEmpty()) sb.append(',');
            sb.append("{\"name\":\"rig_mesh\",\"mesh\":0");
            if (!bones.isEmpty()) sb.append(",\"skin\":0");
            sb.append('}');
        }
        sb.append(']');

        if (!bones.isEmpty()) {
            sb.append(",\"skins\":[{\"inverseBindMatrices\":").append(ibmAccessor).append(",\"joints\":[");
            for (int i = 0; i < bones.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(i);
            }
            sb.append("]}]");
        }

        if (!images.isEmpty()) {
            sb.append(",\"samplers\":[{\"magFilter\":9729,\"minFilter\":9729,\"wrapS\":33071,\"wrapT\":33071}]");
            sb.append(",\"images\":[");
            for (int i = 0; i < images.size(); i++) {
                if (i > 0) sb.append(',');
                ImageSpec im = images.get(i);
                sb.append("{\"mimeType\":\"").append(im.mimeType()).append("\",\"name\":\"").append(esc(im.name())).append('"');
                if (im.bufferView() >= 0) sb.append(",\"bufferView\":").append(im.bufferView());
                if (im.dataUri() != null) sb.append(",\"uri\":\"").append(im.dataUri()).append('"');
                sb.append('}');
            }
            sb.append("],\"textures\":[");
            for (int i = 0; i < images.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append("{\"sampler\":0,\"source\":").append(i).append('}');
            }
            sb.append("],\"materials\":[");
            for (int i = 0; i < materialTextureIdx.size(); i++) {
                if (i > 0) sb.append(',');
                float[] c = materialBaseColors.get(i);
                sb.append("{\"alphaMode\":\"BLEND\",\"doubleSided\":true")
                        .append(",\"extensions\":{\"KHR_materials_unlit\":{}}")
                        .append(",\"pbrMetallicRoughness\":{\"baseColorFactor\":[")
                        .append(c[0]).append(',').append(c[1]).append(',').append(c[2]).append(',').append(c[3])
                        .append("],\"baseColorTexture\":{\"index\":").append(materialTextureIdx.get(i))
                        .append("},\"metallicFactor\":0.0,\"roughnessFactor\":1.0}}");
            }
            sb.append(']');
        }

        if (!primitives.isEmpty()) {
            sb.append(",\"meshes\":[{\"name\":\"rig_mesh\",\"primitives\":[");
            for (int i = 0; i < primitives.size(); i++) {
                if (i > 0) sb.append(',');
                PrimitiveSpec p = primitives.get(i);
                sb.append("{\"attributes\":{\"POSITION\":").append(p.posAccessor())
                        .append(",\"TEXCOORD_0\":").append(p.uvAccessor())
                        .append(",\"JOINTS_0\":").append(p.jointsAccessor())
                        .append(",\"WEIGHTS_0\":").append(p.weightsAccessor())
                        .append("},\"indices\":").append(p.indicesAccessor());
                if (p.materialIndex() >= 0) {
                    sb.append(",\"material\":").append(p.materialIndex());
                }
                if (!p.morphTargetPosAccessors().isEmpty()) {
                    sb.append(",\"targets\":[");
                    for (int ti = 0; ti < p.morphTargetPosAccessors().size(); ti++) {
                        if (ti > 0) sb.append(',');
                        sb.append("{\"POSITION\":").append(p.morphTargetPosAccessors().get(ti)).append('}');
                    }
                    sb.append(']');
                }
                sb.append('}');
            }
            sb.append("]}]");
        }

        sb.append(",\"buffers\":[{\"byteLength\":").append(binBytes.length);
        if (embedDataUri && binBytes.length > 0) {
            sb.append(",\"uri\":\"data:application/octet-stream;base64,")
                    .append(Base64.getEncoder().encodeToString(binBytes)).append('"');
        }
        sb.append("}],\"bufferViews\":[");
        for (int i = 0; i < bin.views.size(); i++) {
            if (i > 0) sb.append(',');
            BufferViewSpec bv = bin.views.get(i);
            sb.append("{\"buffer\":").append(bv.buffer())
                    .append(",\"byteOffset\":").append(bv.byteOffset())
                    .append(",\"byteLength\":").append(bv.byteLength());
            if (bv.target() != 0) sb.append(",\"target\":").append(bv.target());
            sb.append('}');
        }
        sb.append("],\"accessors\":[");
        for (int i = 0; i < bin.accessors.size(); i++) {
            if (i > 0) sb.append(',');
            AccessorSpec a = bin.accessors.get(i);
            sb.append("{\"bufferView\":").append(a.bufferView())
                    .append(",\"componentType\":").append(a.componentType())
                    .append(",\"count\":").append(a.count())
                    .append(",\"type\":\"").append(a.type()).append('"');
            if (a.min() != null && a.max() != null) {
                sb.append(",\"min\":[");
                for (int k = 0; k < a.min().length; k++) {
                    if (k > 0) sb.append(',');
                    sb.append(a.min()[k]);
                }
                sb.append("],\"max\":[");
                for (int k = 0; k < a.max().length; k++) {
                    if (k > 0) sb.append(',');
                    sb.append(a.max()[k]);
                }
                sb.append(']');
            }
            sb.append('}');
        }
        sb.append(']');
        if (!animJsonList.isEmpty()) {
            sb.append(",\"animations\":[").append(String.join(",", animJsonList)).append(']');
        }
        sb.append('}');
        return new BuiltAsset(sb.toString(), binBytes);
    }

    /**
     * {@code {a, b, c, d, x, y}} of a joint as a glTF viewer composes it: the product of the exported node
     * translation, rotation, and scale up to the root. glTF nodes have no shear or transform modes, so this can
     * differ from {@link BoneWorldMatrix}.
     */
    private static double[] nodeWorldMatrix(BoneModel bone, float scale) {
        double[] m = { 1.0, 0.0, 0.0, 1.0, 0.0, 0.0 };
        int guard = 0;
        for (BoneModel cur = bone; cur != null && guard++ < 256; cur = cur.parent) {
            double rad = Math.toRadians(cur.setupRotation);
            double a = Math.cos(rad) * cur.setupScaleX;
            double b = -Math.sin(rad) * cur.setupScaleY;
            double c = Math.sin(rad) * cur.setupScaleX;
            double d = Math.cos(rad) * cur.setupScaleY;
            m = new double[] {
                a * m[0] + b * m[2], a * m[1] + b * m[3],
                c * m[0] + d * m[2], c * m[1] + d * m[3],
                a * m[4] + b * m[5] + (double) cur.setupX * scale,
                c * m[4] + d * m[5] + (double) cur.setupY * scale
            };
        }
        return m;
    }

    /** A joint scaled to zero has no inverse; everything bound to it collapses onto its origin either way. */
    private static double[] invert(double[] m) {
        double det = m[0] * m[3] - m[1] * m[2];
        if (Math.abs(det) < 1.0E-12) {
            return new double[] { 1.0, 0.0, 0.0, 1.0, -m[4], -m[5] };
        }
        double a = m[3] / det;
        double b = -m[1] / det;
        double c = -m[2] / det;
        double d = m[0] / det;
        return new double[] { a, b, c, d, -(a * m[4] + b * m[5]), -(c * m[4] + d * m[5]) };
    }

    private static void fillTop4Weights(
            WeightVertex wv,
            int vertexIdx,
            int fallbackJointIdx,
            Map<BoneModel, Integer> boneToJointIdx,
            short[] outJoints,
            float[] outWeights) {
        int base = vertexIdx * 4;
        if (wv == null || wv.bones == null || wv.bones.isEmpty()
                || wv.weights == null || vertexIdx >= wv.weights.size) {
            outJoints[base] = (short) fallbackJointIdx;
            outWeights[base] = 1.0f;
            return;
        }
        WeightedVertexData vd = wv.weights.get(vertexIdx);
        int count = Math.min(wv.bones.size, vd.floatItems.size);
        List<int[]> influences = new ArrayList<>();
        List<Float> vals = new ArrayList<>();
        for (int b = 0; b < count; b++) {
            float w = vd.floatItems.get(b);
            if (w <= 1.0E-5f) continue;
            BoneModel bm = wv.bones.get(b);
            Integer jIdx = boneToJointIdx.get(bm);
            if (jIdx == null) continue;
            influences.add(new int[] { jIdx, vals.size() });
            vals.add(w);
        }
        if (influences.isEmpty()) {
            outJoints[base] = (short) fallbackJointIdx;
            outWeights[base] = 1.0f;
            return;
        }
        influences.sort((a, b) -> Float.compare(vals.get(b[1]), vals.get(a[1])));
        int keep = Math.min(4, influences.size());
        float sum = 0.0f;
        for (int k = 0; k < keep; k++) {
            sum += vals.get(influences.get(k)[1]);
        }
        if (sum <= 1.0E-5f) {
            outJoints[base] = (short) fallbackJointIdx;
            outWeights[base] = 1.0f;
            return;
        }
        for (int k = 0; k < keep; k++) {
            outJoints[base + k] = (short) influences.get(k)[0];
            outWeights[base + k] = vals.get(influences.get(k)[1]) / sum;
        }
    }

    private static byte[] resolveTexturePng(SkeletonModel sk, String imagePath, Map<String, byte[]> overrides) {
        if (imagePath != null && !imagePath.isBlank()) {
            if (overrides.containsKey(imagePath)) return overrides.get(imagePath);
            if (overrides.containsKey(imagePath + ".png")) return overrides.get(imagePath + ".png");
            // The pictures of the project come before files of the same name in the working folder, as in previews.
            Path folder = sk != null ? sk.imagesFolder() : null;
            for (String name : List.of(imagePath, imagePath + ".png")) {
                Path loose = Path.of(name);
                for (Path candidate : folder != null ? List.of(folder.resolve(name), loose) : List.of(loose)) {
                    try {
                        if (Files.isRegularFile(candidate)) {
                            return Files.readAllBytes(candidate);
                        }
                    } catch (IOException ignored) {
                        // Continue searching
                    }
                }
            }
        }
        return null;
    }

    private static int pad4(int len) {
        return (len + 3) & ~3;
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
