package org.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.live.StagePostProcessConfig;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.nla.MotionStudioPanel;
import org.rigflow.editor.pose.PoseLibraryManager;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.*;

public class AgentToolsAndPreviewRendererTest {

    @Test
    public void simplifyCurvesOperatesOnRealAnimationTimelinesAndCustomJsonArrays() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-wb2-simp");
            try {
                AgentSession session = new AgentSession(ws);
                SkeletonModel sk = session.ensureActiveSkeleton("Hero");
                AnimationModel am = session.ensureAnimation(sk, "wave");
                RotateTimeline rt = new RotateTimeline(5);
                rt.boneIndex = 0;
                rt.setFrame(0, 0.0f, 0.0f);
                rt.setFrame(1, 0.25f, 2.5f);
                rt.setFrame(2, 0.50f, 5.0f);
                rt.setFrame(3, 0.75f, 7.5f);
                rt.setFrame(4, 1.00f, 10.0f);
                am.animation.timelines.add(rt);

                AgentToolResult arrRes = AgentToolRegistry.invoke(session, "animation.simplify_curves",
                        new JsonReader().parse("{\"times\":[0,0.5,1],\"values\":[0,5,10],\"epsilon\":0.1}"));
                assertTrue("array mode ok", arrRes.ok());
                assertTrue("array mode reported", arrRes.dataJson().contains("\"mode\":\"array\""));
                assertTrue("collinear middle removed", arrRes.dataJson().contains("\"keptKeys\":2"));

                AgentToolResult animRes = AgentToolRegistry.invoke(session, "animation.simplify_curves",
                        new JsonReader().parse("{\"animation\":\"wave\",\"epsilon\":0.1}"));
                assertTrue("animation mode ok: " + animRes.error(), animRes.ok());
                assertTrue("real animation mode reported", animRes.dataJson().contains("\"mode\":\"animation\""));
                assertTrue("removed collinear keys", animRes.dataJson().contains("\"removedKeys\":3"));
            } finally {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test
    public void lipsyncToolParsesRealPcm16WavAndDetectsVisemesAndBeats() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-wb2-wav");
            try {
                int sampleRate = 16000;
                int totalSamples = sampleRate; // 1.0s
                short[] pcm = new short[totalSamples];
                // Silence [0..0.2s], loud speech pulse [0.2..0.7s], silence [0.7..1.0s]
                for (int i = (int) (0.2 * sampleRate); i < (int) (0.7 * sampleRate); i++) {
                    pcm[i] = (short) (Math.sin(2.0 * Math.PI * 220.0 * i / sampleRate) * 18000);
                }
                Path wav = ws.resolve("voice.wav");
                Files.write(wav, buildPcm16Wav(sampleRate, pcm));

                PuppetRigManager.clear();
                PuppetRigManager.initializeStandardVtuberRig();
                AgentSession session = new AgentSession(ws);
                AgentToolResult res = AgentToolRegistry.invoke(session, "lipsync.import_or_analyze",
                        new JsonReader().parse("{\"wavPath\":\"voice.wav\",\"playheadSec\":0.45}"));
                assertTrue("wav lipsync ok: " + res.error(), res.ok());
                assertTrue("source is wav", res.dataJson().contains("\"source\":\"wav\""));
                assertTrue("detected mouth cues", MotionStudioPanel.mouthCues().size() >= 2);
                assertTrue("open mouth viseme at 0.45s", !"X".equals(MotionStudioPanel.currentMouthCue().viseme()));
            } finally {
                MotionStudioPanel.clearAll();
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test
    public void sculptAndGlueToolAppliesDeltaStrokeAndStitchesAdjacentMeshSeam() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-wb2-glue");
            try {
                AgentSession session = new AgentSession(ws);
                SkeletonModel sk = session.ensureActiveSkeleton("Hero");
                BoneModel root = sk.bones.first();

                SlotModel slA = new SlotModel();
                slA.skeleton = sk; slA.name = "upper"; slA.bone = root;
                MeshAttachmentModel mA = new MeshAttachmentModel();
                mA.name = "mA"; mA.vertices.addAll(0f, 0f, 20f, 0f, 10f, 20f);
                mA.triangles.addAll((short) 0, (short) 1, (short) 2);
                slA.activeAttachment = mA;
                sk.slots.add(slA);

                SlotModel slB = new SlotModel();
                slB.skeleton = sk; slB.name = "lower"; slB.bone = root;
                MeshAttachmentModel mB = new MeshAttachmentModel();
                mB.name = "mB"; mB.vertices.addAll(2f, 1f, 20f, 1f, 10f, -20f);
                mB.triangles.addAll((short) 0, (short) 1, (short) 2);
                slB.activeAttachment = mB;
                sk.slots.add(slB);

                AgentToolResult res = AgentToolRegistry.invoke(session, "deform.sculpt_and_glue",
                        new JsonReader().parse("{\"slot\":\"upper\",\"mode\":\"GRAB\",\"cx\":0,\"cy\":0,\"dx\":4,\"dy\":0,\"radius\":10,\"strength\":1.0,\"glueTargetSlot\":\"lower\",\"glueMaxDist\":10}"));
                assertTrue("sculpt+glue ok: " + res.error(), res.ok());
                assertTrue("affected > 0", res.dataJson().contains("\"affected\":1") || !res.dataJson().contains("\"affected\":0"));
                assertTrue("glued vertices > 0: " + res.dataJson(), !res.dataJson().contains("\"gluedVertices\":0"));
                // Seam vertex 0 of mA and mB converged together
                assertTrue("seam X converged", Math.abs(mA.vertices.get(0) - mB.vertices.get(0)) < 1e-3f);
            } finally {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test
    public void poseToolSavesBlendAppliesAndMirrorAppliesPoses() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-wb2-pose");
            PoseLibraryManager.clear();
            try {
                AgentSession session = new AgentSession(ws);
                SkeletonModel sk = session.ensureActiveSkeleton("Hero");
                BoneModel root = sk.bones.first();
                BoneModel armL = new BoneModel();
                armL.skeleton = sk; armL.name = "arm_L"; armL.parent = root; armL.setupX = -20f; armL.setupRotation = 40f;
                armL.transformMode = org.rigflow.editor.runtime.constraint.TransformMode.normal;
                BoneModel armR = new BoneModel();
                armR.skeleton = sk; armR.name = "arm_R"; armR.parent = root; armR.setupX = 20f; armR.setupRotation = 0f;
                armR.transformMode = org.rigflow.editor.runtime.constraint.TransformMode.normal;
                sk.bones.add(armL, armR);

                AgentToolResult saveRes = AgentToolRegistry.invoke(session, "pose.save_or_apply",
                        new JsonReader().parse("{\"action\":\"save\",\"name\":\"wave_L\"}"));
                assertTrue("save pose ok: " + saveRes.error(), saveRes.ok());

                armL.setupRotation = 0f;
                AgentToolResult applyRes = AgentToolRegistry.invoke(session, "pose.save_or_apply",
                        new JsonReader().parse("{\"action\":\"apply\",\"name\":\"wave_L\",\"blend\":0.5}"));
                assertTrue("blend apply ok: " + applyRes.error(), applyRes.ok());
                assertTrue("arm_L blended to 20 deg: " + armL.getActiveRotation(), Math.abs(armL.getActiveRotation() - 20f) < 1f);

                AgentToolResult mirrorRes = AgentToolRegistry.invoke(session, "pose.save_or_apply",
                        new JsonReader().parse("{\"action\":\"mirror_apply\",\"name\":\"wave_L\",\"blend\":1.0,\"mirrorX\":true}"));
                assertTrue("mirror apply ok: " + mirrorRes.error(), mirrorRes.ok());
                assertTrue("arm_R mirrored to -40 deg: " + armR.getActiveRotation(), Math.abs(armR.getActiveRotation() + 40f) < 1f);
            } finally {
                PoseLibraryManager.clear();
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test
    public void richPreviewRendererDrawsRealSlotPngTexturesWarpGridAndChromaBackground() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-wb2-prev");
            WarpDeformerManager.clear();
            try {
                // Create a bright red 32x32 PNG sprite
                BufferedImage sprite = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < 32; y++) {
                    for (int x = 0; x < 32; x++) {
                        sprite.setRGB(x, y, 0xFFFF2222);
                    }
                }
                Path texDir = ws.resolve("tex");
                Files.createDirectories(texDir);
                ImageIO.write(sprite, "PNG", texDir.resolve("badge.png").toFile());

                SkeletonModel sk = new SkeletonModel();
                sk.name = "PreviewSkel";
                BoneModel root = new BoneModel();
                root.skeleton = sk; root.name = "root";
                sk.bones.add(root);

                SlotModel slot = new SlotModel();
                slot.skeleton = sk; slot.name = "badge"; slot.bone = root; slot.visible = true;
                RegionAttachmentModel reg = new RegionAttachmentModel();
                reg.name = "badge"; reg.imagePath = "badge"; reg.width = 64f; reg.height = 64f;
                slot.activeAttachment = reg;
                sk.slots.add(slot);

                WarpDeformer d = WarpDeformer.createUniform("w_prev", "W", sk.name, 3, 3, -40f, -40f, 80f, 80f, List.of("badge"));
                WarpDeformerManager.addOrUpdate(d);

                Path outPng = ws.resolve("out.png");
                var opts = new HeadlessRigPreviewRenderer.RichRenderOptions(
                        new HeadlessRigPreviewRenderer.RenderOptions(256, 256, false, true, true, true, 1.0f),
                        texDir, true, true, false, StagePostProcessConfig.OutputMode.CHROMA_GREEN);
                HeadlessRigPreviewRenderer.renderRichToPng(sk, outPng, opts);

                BufferedImage rendered = ImageIO.read(outPng.toFile());
                assertNotNull("rendered PNG readable", rendered);
                int corner = rendered.getRGB(4, 4);
                assertEquals("chroma green corner G=255", 255, (corner >> 8) & 0xFF);
                assertEquals("chroma green corner R=0", 0, (corner >> 16) & 0xFF);

                boolean sawRedSprite = false;
                for (int y = 0; y < rendered.getHeight() && !sawRedSprite; y++) {
                    for (int x = 0; x < rendered.getWidth(); x++) {
                        int c = rendered.getRGB(x, y);
                        if (((c >> 16) & 0xFF) > 200 && ((c >> 8) & 0xFF) < 80) {
                            sawRedSprite = true;
                            break;
                        }
                    }
                }
                assertTrue("real red PNG texture drawn into preview", sawRedSprite);
            } finally {
                WarpDeformerManager.clear();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    private static byte[] buildPcm16Wav(int sampleRate, short[] samples) {
        int dataBytes = samples.length * 2;
        ByteBuffer buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN);
        buf.put(new byte[] { 'R', 'I', 'F', 'F' });
        buf.putInt(36 + dataBytes);
        buf.put(new byte[] { 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' });
        buf.putInt(16);
        buf.putShort((short) 1); // PCM
        buf.putShort((short) 1); // mono
        buf.putInt(sampleRate);
        buf.putInt(sampleRate * 2);
        buf.putShort((short) 2);
        buf.putShort((short) 16);
        buf.put(new byte[] { 'd', 'a', 't', 'a' });
        buf.putInt(dataBytes);
        for (short s : samples) buf.putShort(s);
        return buf.array();
    }

    /** What the program uses after a garbage collection, in bytes. */
    private static long usedMemory() {
        System.gc();
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    @Test(timeout = 120000)
    public void previewsOfALargePictureDoNotFillTheMemory() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            int size = 2048;
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            for (int y = 64; y < size - 64; y++) {
                for (int x = 64; x < size - 64; x++) image.setRGB(x, y, 0xFFFF0000);
            }
            ImageIO.write(image, "PNG", ws.resolve("large.png").toFile());
            AgentSession session = new AgentSession(ws);
            HeadTurnScenes.call(session, "project.create", "{\"name\":\"large\"}");
            HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"large\",\"imagePath\":\"large.png\",\"interiorStep\":256}");
            String preview = "{\"outputPath\":\"small.png\",\"width\":256,\"height\":256,\"viewBounds\":[-1024,-1024,1024,1024]}";
            HeadTurnScenes.call(session, "render.preview_snapshot", preview);
            assertEquals("the preview shows the picture", 0xFFFF0000L,
                    ImageIO.read(ws.resolve("small.png").toFile()).getRGB(140, 100) & 0xFFFFFFFFL);
            long before = usedMemory();
            for (int i = 0; i < 8; i++) HeadTurnScenes.call(session, "render.preview_snapshot", preview);
            long grown = usedMemory() - before;
            System.out.println("  eight more previews: " + grown / 1024 + " KB more in use");
            assertTrue("eight more previews keep " + grown + " bytes", grown < 4L * size * size);
        });
    }
}
