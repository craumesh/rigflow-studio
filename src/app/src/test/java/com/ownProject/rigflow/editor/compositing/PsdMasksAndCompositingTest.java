package com.ownProject.rigflow.editor.compositing;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.images.AssetFolderWatcher;
import com.ownProject.rigflow.editor.images.BatchAssetRelinker;
import com.ownProject.rigflow.editor.importer.layered.KritaKraReader;
import com.ownProject.rigflow.editor.importer.layered.LayerNode;
import com.ownProject.rigflow.editor.importer.layered.LayeredDocument;
import com.ownProject.rigflow.editor.importer.layered.LayeredSkeletonBuilder;
import com.ownProject.rigflow.editor.importer.layered.PsdBinaryReader;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertNotNull;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for PSD/KRA layered import, masks, and compositing:
 * pure-Java PSD/Krita readers, PNG export + automatic mask wiring, live WatchService hot-reload,
 * deterministic batch relinking, extended blend modes, multi-source/inverted masks, and JSON round-trip.
 */
public final class PsdMasksAndCompositingTest {

    private static byte[] solidRgba(int w, int h, int r, int g, int b, int a) {
        byte[] out = new byte[w * h * 4];
        for (int i = 0; i < w * h; i++) {
            int o = i * 4;
            out[o] = (byte) r;
            out[o + 1] = (byte) g;
            out[o + 2] = (byte) b;
            out[o + 3] = (byte) a;
        }
        return out;
    }

    @Test(timeout = 120000)
    public void psdBinaryReaderParsesUncompressedAndPackBitsMultiLayerWithGroupsAndClipping() throws Exception {
        byte[] basePx = solidRgba(4, 4, 220, 120, 60, 255);
        byte[] shadePx = solidRgba(4, 4, 40, 20, 80, 180);
        // Include a varied pattern to exercise literal + repeat PackBits runs.
        for (int i = 0; i < 4; i++) {
            shadePx[i * 4] = (byte) (10 + i * 37);
        }
        List<LayerNode> inputLayers = List.of(
                new LayerNode("HeadGroup", "", 0, 0, 0, 0, 1.0f, true, "norm", false, true, null),
                new LayerNode("face_base", "HeadGroup", 10, 20, 4, 4, 1.0f, true, "norm", false, false, basePx),
                new LayerNode("blush_shade", "HeadGroup", 10, 20, 4, 4, 0.5f, true, "mul ", true, false, shadePx));

        for (boolean packBits : new boolean[] { false, true }) {
            byte[] psd = PsdBinaryReader.writeMinimalPsd(64, 64, inputLayers, packBits);
            LayeredDocument doc = PsdBinaryReader.read(new ByteArrayInputStream(psd), "avatar");
            assertEquals("canvas width", 64, doc.canvasWidth());
            assertEquals("canvas height", 64, doc.canvasHeight());
            assertEquals("source format", "PSD", doc.sourceFormat());
            assertEquals("layer count (group + 2 leaves)", 3, doc.layers().size());

            LayerNode base = doc.layers().stream().filter(l -> "face_base".equals(l.name())).findFirst().orElse(null);
            LayerNode shade = doc.layers().stream().filter(l -> "blush_shade".equals(l.name())).findFirst().orElse(null);
            assertNotNull("base layer found", base);
            assertNotNull("shade layer found", shade);
            assertEquals("base groupPath", "HeadGroup", base.groupPath());
            assertEquals("shade groupPath", "HeadGroup", shade.groupPath());
            assertEquals("base left", 10, base.left());
            assertEquals("base top", 20, base.top());
            assertFalse("base is not clipping mask", base.clippingMask());
            assertTrue("shade is clipping mask", shade.clippingMask());
            assertEquals("shade blend key", "mul ", shade.blendModeKey());
            assertTrue("shade opacity ~0.5", Math.abs(shade.opacity() - 0.5f) < 0.02f);
            assertEquals("base pixel R", 220, base.rgbaPixels()[0] & 0xFF);
            assertEquals("base pixel G", 120, base.rgbaPixels()[1] & 0xFF);
            assertEquals("base pixel B", 60, base.rgbaPixels()[2] & 0xFF);
            assertEquals("base pixel A", 255, base.rgbaPixels()[3] & 0xFF);
            for (int i = 0; i < shadePx.length; i++) {
                assertEquals("shade pixel byte " + i + " (packBits=" + packBits + ")",
                        shadePx[i] & 0xFF, shade.rgbaPixels()[i] & 0xFF);
            }
        }
    }

    @Test(timeout = 120000)
    public void kritaKraReaderParsesMaindocAndLayerHierarchy() throws Exception {
        Path tempDir = Files.createTempDirectory("rigflow-kra-test-");
        try {
            Path kraFile = tempDir.resolve("vtuber.kra");
            String maindoc = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <DOC>
                      <IMAGE name="vtuber" width="512" height="512">
                        <layers>
                          <layer name="Hair" nodetype="grouplayer" opacity="255" visible="1" compositeop="normal">
                            <layers>
                              <layer name="bangs" nodetype="paintlayer" x="100" y="50" opacity="204" visible="1" compositeop="overlay" filename="layer1" inherit_alpha="1"/>
                              <layer name="base" nodetype="paintlayer" x="90" y="40" opacity="255" visible="1" compositeop="normal" filename="layer2"/>
                            </layers>
                          </layer>
                        </layers>
                      </IMAGE>
                    </DOC>
                    """;
            BufferedImage bi = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
            bi.setRGB(0, 0, 0xFF336699);
            ByteArrayOutputStream pngBuf = new ByteArrayOutputStream();
            ImageIO.write(bi, "png", pngBuf);

            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(kraFile))) {
                zos.putNextEntry(new ZipEntry("maindoc.xml"));
                zos.write(maindoc.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
                zos.putNextEntry(new ZipEntry("vtuber/layers/layer2.png"));
                zos.write(pngBuf.toByteArray());
                zos.closeEntry();
            }

            LayeredDocument doc = KritaKraReader.read(kraFile);
            assertEquals("KRA format", "KRA", doc.sourceFormat());
            assertEquals("canvas width", 512, doc.canvasWidth());
            assertEquals("canvas height", 512, doc.canvasHeight());
            assertEquals("3 nodes parsed", 3, doc.layers().size());
            LayerNode base = doc.layers().stream().filter(l -> "base".equals(l.name())).findFirst().orElse(null);
            LayerNode bangs = doc.layers().stream().filter(l -> "bangs".equals(l.name())).findFirst().orElse(null);
            assertNotNull("base found", base);
            assertNotNull("bangs found", bangs);
            assertTrue("base pixels decoded", base.hasPixels());
            assertEquals("base R", 0x33, base.rgbaPixels()[0] & 0xFF);
            assertEquals("bangs group", "Hair", bangs.groupPath());
            assertEquals("bangs blend mapped to overlay", "over", bangs.blendModeKey());
            assertTrue("bangs inherit_alpha -> clippingMask", bangs.clippingMask());
        } finally {
            deleteRecursive(tempDir);
        }
    }

    @Test(timeout = 120000)
    public void layeredSkeletonBuilderExportsPngsAndWiresClippingMasks() throws Exception {
        SlotCompositingManager.clear();
        Path tempDir = Files.createTempDirectory("rigflow-layered-build-");
        try {
            LayeredDocument doc = new LayeredDocument("hero", 200, 300, List.of(
                    new LayerNode("Face", "", 0, 0, 0, 0, 1.0f, true, "norm", false, true, null),
                    new LayerNode("skin_base", "Face", 50, 40, 100, 120, 1.0f, true, "norm", false, false, solidRgba(100, 120, 250, 210, 190, 255)),
                    new LayerNode("cheek_glow", "Face", 60, 80, 40, 20, 0.8f, true, "over", true, false, solidRgba(40, 20, 255, 100, 120, 255))),
                    "PSD");

            SkeletonModel skel = TestFixtures.allocate(SkeletonModel.class);
            skel.name = "hero";
            skel.bones = new Array<>();
            skel.slots = new Array<>();
            skel.drawOrder = new Array<>();
            skel.attachments = new Array<>();
            BoneModel root = TestFixtures.allocate(BoneModel.class);
            root.name = "root";
            root.skeleton = skel;
            skel.bones.add(root);

            Path outImages = tempDir.resolve("images");
            LayeredSkeletonBuilder.ImportReport report =
                    LayeredSkeletonBuilder.importToProject(doc, outImages, skel, true);

            assertEquals("2 pixel layers imported", 2, report.layersImported());
            assertEquals("2 PNGs written", 2, report.pngsWritten());
            assertEquals("1 group bone created", 1, report.groupsCreated());
            assertEquals("1 mask link created", 1, report.maskLinksCreated());
            assertTrue("skin_base.png exists", Files.isRegularFile(outImages.resolve("skin_base.png")));
            assertTrue("cheek_glow.png exists", Files.isRegularFile(outImages.resolve("cheek_glow.png")));
            BufferedImage saved = ImageIO.read(outImages.resolve("cheek_glow.png").toFile());
            assertEquals("saved png width", 40, saved.getWidth());
            assertEquals("saved png height", 20, saved.getHeight());

            SlotCompositingProfile glowProfile = SlotCompositingManager.getProfile("hero", "cheek_glow");
            assertNotNull("cheek_glow compositing profile auto-created", glowProfile);
            assertEquals("extended blend OVERLAY", ExtendedBlendMode.OVERLAY, glowProfile.blendMode());
            assertEquals("mask linked to skin_base", List.of("skin_base"), glowProfile.maskSourceSlots());
        } finally {
            SlotCompositingManager.clear();
            deleteRecursive(tempDir);
        }
    }

    @Test(timeout = 120000)
    public void assetFolderWatcherDetectsFileChangeAndBatchRelinkerFixesMovedImages() throws Exception {
        Path tempDir = Files.createTempDirectory("rigflow-watch-relink-");
        try (AssetFolderWatcher watcher = new AssetFolderWatcher(40L)) {
            CountDownLatch latch = new CountDownLatch(1);
            List<Path> seen = new CopyOnWriteArrayList<>();
            watcher.addListener(batch -> {
                seen.addAll(batch);
                latch.countDown();
            });
            watcher.watchDirectory(tempDir);
            Path targetSub = tempDir.resolve("parts");
            Files.createDirectories(targetSub);
            Path imgFile = targetSub.resolve("arm_left.png");
            Files.write(imgFile, new byte[] { 1, 2, 3, 4 });
            assertTrue("AssetFolderWatcher should observe directory event", latch.await(5, TimeUnit.SECONDS));
            assertFalse("At least one changed path emitted", seen.isEmpty());

            // Batch relinker test: attachment points to old path "arm-left", file moved to "parts/arm_left.png".
            SkeletonModel skel = TestFixtures.allocate(SkeletonModel.class);
            skel.attachments = new Array<>();
            RegionAttachmentModel att = new RegionAttachmentModel();
            att.name = "arm_region";
            att.imagePath = "old/arm-left";
            skel.attachments.add(att);

            BatchAssetRelinker.RelinkReport rep = BatchAssetRelinker.relinkMissingAttachments(skel, tempDir, true);
            assertEquals("1 attachment scanned", 1, rep.scanned());
            assertEquals("1 attachment relinked", 1, rep.relinked());
            assertEquals("0 unresolved", 0, rep.unresolved());
            assertEquals("remapped to parts/arm_left", "parts/arm_left", att.imagePath);
        } finally {
            deleteRecursive(tempDir);
        }
    }

    @Test(timeout = 120000)
    public void slotCompositingManagerSupportsMultiSourceInvertedMasksExtendedBlendsAndJsonRoundTrip() {
        SlotCompositingManager.clear();
        try {
            assertEquals("mul key", ExtendedBlendMode.MULTIPLY, ExtendedBlendMode.fromPsdKey("mul "));
            assertEquals("over key", ExtendedBlendMode.OVERLAY, ExtendedBlendMode.fromPsdKey("over"));
            assertEquals("sLit key", ExtendedBlendMode.SOFT_LIGHT, ExtendedBlendMode.fromPsdKey("sLit"));
            assertEquals("lddg key", ExtendedBlendMode.GLOW, ExtendedBlendMode.fromPsdKey("lddg"));
            assertEquals("dstI key", ExtendedBlendMode.DESTINATION_IN, ExtendedBlendMode.fromPsdKey("dstI"));
            assertEquals("8 blend modes", 8, ExtendedBlendMode.values().length);

            SlotCompositingProfile profile = new SlotCompositingProfile(
                    "vtuber",
                    "pupil",
                    ExtendedBlendMode.GLOW,
                    List.of("eye_white_L", "eye_white_R"),
                    true,
                    "pupil_glow.png",
                    1.25f,
                    "pupil_nrm.png",
                    0.6f);
            SlotCompositingManager.setProfile(profile);

            String json = SlotCompositingManager.exportJson();
            SlotCompositingManager.clear();
            assertTrue("cleared registry is empty", SlotCompositingManager.isEmpty());
            assertEquals("imported 1 profile", 1, SlotCompositingManager.importJson(json));

            SlotCompositingProfile restored = SlotCompositingManager.getProfile("vtuber", "pupil");
            assertNotNull("restored profile exists", restored);
            assertEquals("blend restored", ExtendedBlendMode.GLOW, restored.blendMode());
            assertEquals("multi-source masks restored", List.of("eye_white_L", "eye_white_R"), restored.maskSourceSlots());
            assertTrue("invertMask preserved", restored.invertMask());
            assertEquals("emissive path", "pupil_glow.png", restored.emissiveTexturePath());
            assertEquals("normal path", "pupil_nrm.png", restored.normalMapPath());

            // Verify runtime mask slot resolution skips hidden/empty slots cleanly.
            SkeletonData sd = new SkeletonData();
            BoneData root = new BoneData(0, "root", null);
            sd.bones.add(root);
            SlotData s1 = new SlotData(0, "eye_white_L", root);
            SlotData s2 = new SlotData(1, "eye_white_R", root);
            sd.slots.add(s1);
            sd.slots.add(s2);
            Skeleton skel = new Skeleton(sd);
            Slot left = skel.findSlot("eye_white_L");
            Slot right = skel.findSlot("eye_white_R");
            left.attachment = new RegionAttachment("eye_white_L");
            left.color.a = 1.0f;
            right.attachment = new RegionAttachment("eye_white_R");
            right.color.a = 0.0f; // hidden -> excluded
            List<Slot> resolved = SlotCompositingManager.resolveMaskSlots(skel, restored);
            assertEquals("only visible mask slot resolved", 1, resolved.size());
            assertEquals("left eye resolved", "eye_white_L", resolved.get(0).slotData.name);
        } finally {
            SlotCompositingManager.clear();
        }
    }

    private static void deleteRecursive(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                }
            });
        } catch (Exception ignored) {
        }
    }
}
