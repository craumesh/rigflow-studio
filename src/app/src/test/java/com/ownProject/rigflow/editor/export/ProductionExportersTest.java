package com.ownProject.rigflow.editor.export;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.export.gltf.Gltf2DExporter;
import com.ownProject.rigflow.editor.export.inochi2d.Inochi2DExporter;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.pipeline.ModernMediaExportBridge;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.puppet.KeyformPose;
import com.ownProject.rigflow.editor.puppet.ParameterBinding;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for glTF/GLB, Inochi2D, and production exporters:
 * glTF 2.0 embedded PNG textures/KHR_materials_unlit, 4-bone normalized WeightVertex skinning,
 * morph target DeformTimeline export, Inochi2D param[].bindings & deduplicated TEX_SECT,
 * and RFC/Google VP8L lossless WebP bitstream header validation.
 */
public final class ProductionExportersTest {
    private static final byte[] TINY_PNG = {
        (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D, 'I', 'H', 'D', 'R'
    };

    private static SkeletonModel buildWeightedSkeleton() {
        Project proj = new Project();
        SkeletonModel sk = new SkeletonModel();
        sk.project = proj;
        sk.name = "PuppetRig";
        BoneModel root = new BoneModel(); root.skeleton = sk; root.name = "root"; sk.bones.add(root);
        BoneModel torso = new BoneModel(); torso.skeleton = sk; torso.name = "torso"; torso.parent = root; sk.bones.add(torso);
        BoneModel head = new BoneModel(); head.skeleton = sk; head.name = "head"; head.parent = torso; sk.bones.add(head);
        BoneModel hat = new BoneModel(); hat.skeleton = sk; hat.name = "hat"; hat.parent = head; sk.bones.add(hat);
        BoneModel hair = new BoneModel(); hair.skeleton = sk; hair.name = "hair"; hair.parent = head; sk.bones.add(hair);

        MeshAttachmentModel mesh = new MeshAttachmentModel();
        mesh.name = "face";
        mesh.imagePath = "face.png";
        mesh.vertices.addAll(0, 0, 10, 0, 10, 10);
        mesh.regionUvs.addAll(0, 0, 1, 0, 1, 1);
        mesh.triangles.addAll((short) 0, (short) 1, (short) 2);
        mesh.width = 10; mesh.height = 10;

        WeightVertex wv = new WeightVertex();
        wv.vertexAttachmentModel = mesh;
        wv.bones.addAll(root, torso, head, hat, hair); // 5 influences -> top 4 kept & normalized
        for (int v = 0; v < 3; v++) {
            WeightedVertexData d = new WeightedVertexData();
            d.floatItems.addAll(0.1f, 0.2f, 0.4f, 0.5f, 0.8f); // sum 2.0, smallest 0.1 dropped -> 0.2+0.4+0.5+0.8 = 1.9
            wv.weights.add(d);
        }
        mesh.weights = wv;

        SlotModel slot = new SlotModel();
        slot.skeleton = sk; slot.name = "face_slot"; slot.bone = head; slot.activeAttachment = mesh;
        sk.slots.add(slot);
        sk.drawOrder.add(slot);

        RegionAttachmentModel reg = new RegionAttachmentModel();
        reg.name = "face_copy"; reg.imagePath = "face.png"; reg.width = 16; reg.height = 16;
        SlotModel slot2 = new SlotModel();
        slot2.skeleton = sk; slot2.name = "face_slot_2"; slot2.bone = head; slot2.activeAttachment = reg;
        sk.slots.add(slot2);
        sk.drawOrder.add(slot2);

        AnimationModel anim = new AnimationModel();
        anim.skeleton = sk; anim.name = "smile";
        DeformTimeline dt = new DeformTimeline(2);
        dt.slotIndex = 0;
        dt.setFrame(0, 0.0f, new float[] { 0, 0, 0, 0, 0, 0 });
        dt.setFrame(1, 0.5f, new float[] { 2, 1, 0, 0, -1, 2 });
        anim.animation.timelines.add(dt);
        sk.animations.add(anim);
        proj.skeletons.add(sk);
        return sk;
    }

    @Test(timeout = 120000)
    public void gltf2dEmbedsDeduplicatedPngTexturesAndKhrMaterialsUnlit() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildWeightedSkeleton();
            Gltf2DExporter.ExportOptions opts = new Gltf2DExporter.ExportOptions(0.01f, 1.0f, true, Map.of("face.png", TINY_PNG));
            String json = Gltf2DExporter.exportGltfJson(sk, opts);
            JsonValue root = new JsonReader().parse(json);
            assertTrue("KHR_materials_unlit declared", json.contains("KHR_materials_unlit"));
            assertEquals("duplicate face.png deduplicated to 1 image", 1, root.get("images").size);
            assertEquals("1 texture", 1, root.get("textures").size);
            assertEquals("1 unlit BLEND material", 1, root.get("materials").size);
            assertEquals("material alphaMode BLEND", "BLEND", root.get("materials").get(0).getString("alphaMode", ""));
            assertTrue("primitive bound to material 0", root.get("meshes").get(0).get("primitives").get(0).has("material"));
            assertTrue("GLTF image data URI embedded", root.get("images").get(0).getString("uri", "").startsWith("data:image/png;base64,"));
            return null;
        });
    }

    @Test(timeout = 120000)
    public void gltf2dExportsTop4NormalizedBoneWeightsFromWeightVertex() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildWeightedSkeleton();
            byte[] glb = Gltf2DExporter.exportGlb(sk, new Gltf2DExporter.ExportOptions(0.01f, 1.0f, false, Map.of("face.png", TINY_PNG)));
            ByteBuffer bb = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
            bb.position(12);
            int jsonLen = bb.getInt();
            bb.getInt(); // JSON type
            String json = new String(glb, 20, jsonLen, StandardCharsets.UTF_8).trim();
            int binStart = 20 + jsonLen + 8;
            JsonValue root = new JsonReader().parse(json);
            int wAccIdx = root.get("meshes").get(0).get("primitives").get(0).get("attributes").getInt("WEIGHTS_0");
            JsonValue wAcc = root.get("accessors").get(wAccIdx);
            JsonValue wBv = root.get("bufferViews").get(wAcc.getInt("bufferView"));
            int off = binStart + wBv.getInt("byteOffset");
            float w0 = bb.getFloat(off);
            float w1 = bb.getFloat(off + 4);
            float w2 = bb.getFloat(off + 8);
            float w3 = bb.getFloat(off + 12);
            float sum = w0 + w1 + w2 + w3;
            assertTrue("top-4 weights normalized to 1.0 (was " + sum + ")", Math.abs(sum - 1.0f) < 1.0E-4f);
            assertTrue("weights sorted descending", w0 >= w1 && w1 >= w2 && w2 >= w3);
            assertTrue("largest weight (0.8 / 1.9)", Math.abs(w0 - (0.8f / 1.9f)) < 1.0E-4f);
            return null;
        });
    }

    @Test(timeout = 120000)
    public void gltf2dExportsMorphTargetsAndWeightsAnimationChannel() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildWeightedSkeleton();
            String json = Gltf2DExporter.exportGltfJson(sk, Gltf2DExporter.ExportOptions.defaults());
            JsonValue root = new JsonReader().parse(json);
            JsonValue prim = root.get("meshes").get(0).get("primitives").get(0);
            assertTrue("primitive has morph targets", prim.has("targets") && prim.get("targets").size == 1);
            assertTrue("animation exports weights channel", json.contains("\"path\":\"weights\""));
            return null;
        });
    }

    @Test(timeout = 120000)
    public void inochi2dExportsRealParameterBindingsAndDeduplicatedTextures() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildWeightedSkeleton();
            PuppetRigManager.clear();
            PuppetRigManager.initializeStandardVtuberRig();
            ParameterBinding headTurn = new ParameterBinding(
                    "head_turn", ParameterBinding.TargetKind.BONE, "head",
                    List.of("ParamAngleX"), List.of(new float[] { -30.0f, 0.0f, 30.0f }), 0, 0, false);
            headTurn.setKeyform(new KeyformPose(-12.0f, 0, -10.0f, 0, 0, 0, null), 0);
            headTurn.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, null), 1);
            headTurn.setKeyform(new KeyformPose(12.0f, 0, 10.0f, 0, 0, 0, null), 2);
            PuppetRigManager.addBinding(headTurn);

            byte[] inp = Inochi2DExporter.exportInpAutoTextures(sk, "RigFlow", Map.of("face.png", TINY_PNG));
            ByteBuffer bb = ByteBuffer.wrap(inp).order(ByteOrder.BIG_ENDIAN);
            bb.position(8);
            int jsonLen = bb.getInt();
            String json = new String(inp, 12, jsonLen, StandardCharsets.UTF_8);
            assertTrue("exports transform.t.x binding", json.contains("\"transform.t.x\""));
            assertTrue("exports transform.r.z binding", json.contains("\"transform.r.z\""));

            int texOff = 12 + jsonLen;
            assertTrue("TEX_SECT magic valid", Arrays.equals(
                    Inochi2DExporter.MAGIC_TEX_SECT, Arrays.copyOfRange(inp, texOff, texOff + 8)));
            bb.position(texOff + 8);
            assertEquals("duplicate face.png deduplicated to 1 texture", 1, bb.getInt());
            PuppetRigManager.clear();
            return null;
        });
    }

    @Test(timeout = 120000)
    public void modernMediaBridgeWritesValidVp8lBitstreamAndHeaderDecodes() throws Exception {
        int[] solid = { 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000 };
        byte[] solidWebp = ModernMediaExportBridge.encodeWebpVp8lContainer(2, 2, solid, true);
        ModernMediaExportBridge.Vp8lHeader h1 = ModernMediaExportBridge.decodeWebpVp8lHeader(solidWebp);
        assertEquals("solid width 2", 2, h1.width());
        assertEquals("solid height 2", 2, h1.height());
        assertTrue("solid alpha flag true", h1.hasAlpha());
        assertEquals("solid version 0", 0, h1.version());

        int[] gradient = { 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0x80FFFFFF };
        byte[] gradWebp = ModernMediaExportBridge.encodeWebpVp8lContainer(2, 2, gradient, true);
        ModernMediaExportBridge.Vp8lHeader h2 = ModernMediaExportBridge.decodeWebpVp8lHeader(gradWebp);
        assertEquals("gradient width 2", 2, h2.width());
        assertTrue("gradient bitstream larger than single-symbol fast-path", gradWebp.length > solidWebp.length);

        var res = ModernMediaExportBridge.runExternalEncoder(
                List.of("java", "-version"), null, 5000L);
        assertEquals("bounded process runner executes cleanly", 0, res.exitCode());
    }
}
