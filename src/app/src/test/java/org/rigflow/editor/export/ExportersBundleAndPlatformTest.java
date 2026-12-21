package org.rigflow.editor.export;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.export.gltf.Gltf2DExporter;
import org.rigflow.editor.export.inochi2d.Inochi2DExporter;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.pipeline.ModernMediaExportBridge;
import org.rigflow.editor.pipeline.PolygonTightPacker;
import org.rigflow.editor.pipeline.SvgVectorImporter;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.SplitProjectBundleIO;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for exporters, split bundles, and platform flags:
 * glTF 2.0/GLB exporter, Inochi2D .inx/.inp exporter, Git-friendly .rigflow-proj split JSON bundle,
 * polygon tight packer / SVG vector importer / WebP & WebM VP9 alpha media bridge,
 * and JDK 25 compact object headers + optional AOT cache wiring in build.sh.
 */
public final class ExportersBundleAndPlatformTest {

    private static SkeletonModel buildSampleSkeleton() {
        Project project = new Project();
        project.fps = 60.0f;
        SkeletonModel sk = new SkeletonModel();
        sk.project = project;
        sk.name = "HeroRig";

        BoneModel root = new BoneModel();
        root.skeleton = sk;
        root.name = "root";
        sk.bones.add(root);

        BoneModel head = new BoneModel();
        head.skeleton = sk;
        head.name = "head";
        head.parent = root;
        head.setupY = 100.0f;
        head.setupRotation = 15.0f;
        sk.bones.add(head);

        RegionAttachmentModel reg = new RegionAttachmentModel();
        reg.name = "head_sprite";
        reg.width = 64.0f;
        reg.height = 64.0f;

        SlotModel slot = new SlotModel();
        slot.skeleton = sk;
        slot.name = "head_slot";
        slot.bone = head;
        slot.activeAttachment = reg;
        sk.slots.add(slot);
        sk.drawOrder.add(slot);

        AnimationModel anim = new AnimationModel();
        anim.skeleton = sk;
        anim.name = "nod";
        RotateTimeline rt = new RotateTimeline(2);
        rt.boneIndex = 1;
        rt.setFrame(0, 0.0f, 0.0f);
        rt.setFrame(1, 0.5f, 25.0f);
        anim.animation.timelines.add(rt);
        sk.animations.add(anim);

        project.skeletons.add(sk);
        return sk;
    }

    @Test(timeout = 120000)
    public void gltf2dExporterProducesValidJsonAndBinaryGlbContainer() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildSampleSkeleton();
            String json = Gltf2DExporter.exportGltfJson(sk, Gltf2DExporter.ExportOptions.defaults());
            JsonValue root = new JsonReader().parse(json);
            assertEquals("glTF version 2.0", "2.0", root.get("asset").getString("version", ""));
            assertEquals("2 bone nodes + 1 mesh node", 3, root.get("nodes").size);
            assertEquals("1 skin with 2 joints", 2, root.get("skins").get(0).get("joints").size);
            assertEquals("1 mesh primitive", 1, root.get("meshes").get(0).get("primitives").size);
            assertEquals("1 animation exported", 1, root.get("animations").size);
            assertTrue("embedded data URI buffer", root.get("buffers").get(0).getString("uri", "").startsWith("data:application/octet-stream;base64,"));

            byte[] glb = Gltf2DExporter.exportGlb(sk, Gltf2DExporter.ExportOptions.defaults());
            ByteBuffer bb = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN);
            assertEquals("GLB magic", Gltf2DExporter.GLB_MAGIC, bb.getInt());
            assertEquals("GLB version 2", 2, bb.getInt());
            assertEquals("GLB total length matches", glb.length, bb.getInt());
            int jsonChunkLen = bb.getInt();
            assertEquals("first chunk is JSON", Gltf2DExporter.CHUNK_JSON, bb.getInt());
            assertEquals("JSON chunk 4-byte aligned", 0, jsonChunkLen & 3);
            bb.position(20 + jsonChunkLen);
            int binChunkLen = bb.getInt();
            assertEquals("second chunk is BIN", Gltf2DExporter.CHUNK_BIN, bb.getInt());
            assertTrue("BIN chunk non-empty and 4-byte aligned", binChunkLen > 0 && (binChunkLen & 3) == 0);
            return null;
        });
    }

    @Test(timeout = 120000)
    public void inochi2dExporterEmitsValidInxJsonAndInpBinaryContainer() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildSampleSkeleton();
            SpringPhysicsManager.clear();
            SpringPhysicsConfig pCfg = SpringPhysicsConfig.fromPreset("hair_l", "Hair L", sk.name, List.of("head"), SpringPhysicsConfig.Preset.HAIR_SILKY);
            SpringPhysicsManager.addOrUpdate(pCfg);
            PuppetRigManager.initializeStandardVtuberRig();

            String inx = Inochi2DExporter.exportInxJson(sk, "RigFlowArtist");
            JsonValue root = new JsonReader().parse(inx);
            assertEquals("meta name matches skeleton", "HeroRig", root.get("meta").getString("name", ""));
            assertTrue("includes SimplePhysics node", inx.contains("\"SimplePhysics\""));
            int puppetParams = 0, physicsParams = 0;
            for (JsonValue p = root.get("param").child; p != null; p = p.next) {
                if (p.getString("name", "").startsWith("Physics_")) physicsParams++;
                else puppetParams++;
            }
            assertEquals("16 puppet params exported", 16, puppetParams);
            assertEquals("the spring chain drives its own physics parameter", 1, physicsParams);

            byte[] fakePng = new byte[] { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A };
            byte[] inp = Inochi2DExporter.exportInp(sk, "RigFlowArtist", List.of(fakePng));
            assertTrue("starts with TRNSRTS\\0 magic", Arrays.equals(
                    Inochi2DExporter.MAGIC_TRNSRTS, Arrays.copyOfRange(inp, 0, 8)));
            ByteBuffer bb = ByteBuffer.wrap(inp).order(ByteOrder.BIG_ENDIAN);
            bb.position(8);
            int jsonLen = bb.getInt();
            String embeddedJson = new String(inp, 12, jsonLen, StandardCharsets.UTF_8);
            assertTrue("embedded JSON valid", embeddedJson.contains("\"HeroRig\""));
            int texMagicOffset = 12 + jsonLen;
            assertTrue("has TEX_SECT magic", Arrays.equals(
                    Inochi2DExporter.MAGIC_TEX_SECT, Arrays.copyOfRange(inp, texMagicOffset, texMagicOffset + 8)));
            bb.position(texMagicOffset + 8);
            assertEquals("1 embedded texture", 1, bb.getInt());
            assertEquals("texture length matches", fakePng.length, bb.getInt());
            assertEquals("PNG format tag 0", Inochi2DExporter.TEX_FORMAT_PNG, bb.get());
            SpringPhysicsManager.clear();
            return null;
        });
    }

    @Test(timeout = 120000)
    public void splitProjectBundleRoundTripsSkeletonAnimationsSidecarsAndManifest() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = buildSampleSkeleton();
            PuppetRigManager.initializeStandardVtuberRig();
            Path tmp = Files.createTempDirectory("rigflow-bundle-test");
            try {
                SplitProjectBundleIO.BundleSummary sum = SplitProjectBundleIO.saveBundle(sk.project, tmp, false);
                assertEquals("1 skeleton saved", 1, sum.skeletonCount());
                assertEquals("1 animation json saved", 1, sum.animationFileCount());
                assertTrue("manifest checksums verify", SplitProjectBundleIO.verifyManifest(tmp));

                SplitProjectBundleIO.LoadedBundle loaded = SplitProjectBundleIO.loadBundle(tmp, false);
                assertNotNull("loaded project", loaded.project());
                assertTrue("fps preserved", Math.abs(60.0f - loaded.project().fps) < 1.0E-3f);
                assertEquals("1 skeleton restored", 1, loaded.project().skeletons.size);
                SkeletonModel rSk = loaded.project().skeletons.first();
                assertEquals("2 bones restored", 2, rSk.bones.size);
                assertEquals("parent link restored", "root", rSk.bones.get(1).parent.name);
                assertEquals("1 animation restored", 1, rSk.animations.size);
                assertEquals("all 5 sidecars stored", 5, loaded.sidecars().size());

                // Tampering any file breaks manifest verification
                Files.writeString(tmp.resolve("project.json"), "{}", StandardCharsets.UTF_8);
                assertFalse("tampered bundle fails manifest verification", SplitProjectBundleIO.verifyManifest(tmp));
            } finally {
                try (var walk = Files.walk(tmp)) {
                    for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                        Files.deleteIfExists(p);
                    }
                }
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void polygonTightPackerSvgImporterAndModernMediaBridgeWorkCleanly() {
        // 45-degree rotated narrow strip saves substantial area via oriented bounding box
        List<PolygonTightPacker.Point2D> diagStrip = List.of(
                new PolygonTightPacker.Point2D(0, 10),
                new PolygonTightPacker.Point2D(10, 0),
                new PolygonTightPacker.Point2D(110, 100),
                new PolygonTightPacker.Point2D(100, 110));
        PolygonTightPacker.PackResult packed = PolygonTightPacker.pack(
                List.of(new PolygonTightPacker.PackItem("sword", diagStrip, 2)), 256, true);
        assertEquals("1 item placed", 1, packed.placements().size());
        assertTrue("OBB tight packing saves >50% area vs AABB", packed.areaSavingsRatio() > 0.5f);

        // SVG vector parsing + Bézier flattening + ear-clipping triangulation
        String svg = """
                <svg viewBox="0 0 100 100">
                  <rect id="box" x="10" y="10" width="40" height="20"/>
                  <path id="curve" d="M 0 0 C 10 20 30 20 40 0 L 40 30 L 0 30 Z"/>
                  <circle id="dot" cx="50" cy="50" r="12"/>
                </svg>
                """;
        List<SvgVectorImporter.SvgShape> shapes = SvgVectorImporter.parseSvg(svg, 6);
        assertEquals("parsed 3 SVG shapes", 3, shapes.size());
        assertEquals("rect has 2 triangles (6 indices)", 6, shapes.get(0).triangles().length);
        assertTrue("flattened cubic path produced > 6 contour vertices", shapes.get(1).contourVertexCount() > 6);
        assertTrue("circle triangulated cleanly", shapes.get(2).triangles().length >= 18);

        // WebP RIFF/VP8L container header & ffmpeg/cwebp command builders
        byte[] webp = ModernMediaExportBridge.encodeWebpVp8lContainer(2, 2, new int[] { 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0x80FFFFFF }, true);
        assertEquals("RIFF magic", "RIFF", new String(webp, 0, 4, StandardCharsets.US_ASCII));
        assertEquals("WEBP magic", "WEBP", new String(webp, 8, 4, StandardCharsets.US_ASCII));
        assertEquals("VP8L chunk", "VP8L", new String(webp, 12, 4, StandardCharsets.US_ASCII));
        assertEquals("VP8L signature 0x2F", 0x2F, webp[20] & 0xFF);

        List<String> webmCmd = ModernMediaExportBridge.buildWebmVp9AlphaCommand("ffmpeg", "frame_%04d.png", 30, "out.webm", 24);
        assertTrue("ffmpeg command selects libvpx-vp9 + yuva420p",
                webmCmd.contains("libvpx-vp9") && webmCmd.contains("yuva420p"));
        List<String> cwebpCmd = ModernMediaExportBridge.buildCwebpCommand("cwebp", "in.png", "out.webp", true, 90);
        assertTrue("cwebp command includes -lossless", cwebpCmd.contains("-lossless"));
    }

    @Test(timeout = 120000)
    public void buildScriptEnablesJdk25CompactObjectHeadersAndOptionalAotCache() throws Exception {
        Path buildSh = Path.of("build.sh");
        assertTrue("build.sh exists", Files.exists(buildSh));
        String content = Files.readString(buildSh, StandardCharsets.UTF_8);
        assertTrue("JVM_FLAGS enables -XX:+UseCompactObjectHeaders", content.contains("-XX:+UseCompactObjectHeaders"));
        assertTrue("RigFlow.bat checks optional rigflow.aot", content.contains("-XX:AOTCache="));
        assertTrue("build.sh defines train-aot target", content.contains("train-aot"));
        assertTrue("build.sh retains strict DIST_MODULES check", content.contains("DIST_MODULES="));
    }
}
