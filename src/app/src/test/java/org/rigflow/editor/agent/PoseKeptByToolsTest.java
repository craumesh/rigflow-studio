package org.rigflow.editor.agent;

import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.model.TimelineGroupModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.KeyformPose;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PoseSnapshot;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.test.Test;
import org.w3c.dom.Element;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/** Tools that only show or export the rig pose it on the way, and leave the pose as it was. */
public final class PoseKeptByToolsTest {
    private static final String PARAM = "ParamAngleX";

    private static void bind(ParameterBinding.TargetKind kind, String target, int cols, int rows, KeyformPose right) {
        ParameterBinding b = new ParameterBinding(kind + " " + target, kind, target, List.of(PARAM), List.of(new float[] { -30, 0, 30 }), cols, rows, false);
        b.setKeyform(right, 2);
        PuppetRigManager.addBinding(b);
    }

    private static float[] filled(int length, float value) {
        float[] out = new float[length];
        Arrays.fill(out, value);
        return out;
    }

    /** An arm of two bones that reaches for a target, a mesh on it, and a binding of every kind, turned halfway. */
    private static AgentSession session(Path ws) throws Exception {
        AgentAttachmentSaveTest.writeImage(ws.resolve("in.png"));
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"avatar\"}");
        HeadTurnScenes.call(session, "puppet.init_vtuber_params", "{}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"upper\",\"parent\":\"root\",\"y\":100,\"length\":100}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"lower\",\"parent\":\"upper\",\"x\":100,\"length\":100}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"free\",\"parent\":\"root\",\"x\":-50,\"y\":10}");
        HeadTurnScenes.call(session, "slot.upsert", "{\"name\":\"part\",\"bone\":\"lower\",\"opacity\":0.5}");
        HeadTurnScenes.call(session, "slot.upsert", "{\"name\":\"other\",\"bone\":\"free\"}");
        HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"part\",\"imagePath\":\"in.png\"}");
        HeadTurnScenes.call(session, "deform.create_warp", "{\"id\":\"lattice\",\"slot\":\"part\"}");
        HeadTurnScenes.call(session, "ik.create_fabrik", "{\"name\":\"reach\",\"startBone\":\"upper\",\"chainLength\":2,\"targetBone\":\"target\"}");
        SkeletonModel sk = skeleton(session);
        int coordinates = ((MeshAttachmentModel) sk.findSlot("part").activeAttachment).vertices.size;
        bind(ParameterBinding.TargetKind.BONE, "upper", 0, 0, new KeyformPose(4, 6, 20, 0.2f, 0.1f, 0, null));
        bind(ParameterBinding.TargetKind.SLOT_OPACITY, "part", 0, 0, new KeyformPose(0, 0, 0, 0, 0, 0.4f, null));
        bind(ParameterBinding.TargetKind.WARP_DEFORMER, "lattice", 3, 3, new KeyformPose(0, 0, 0, 0, 0, 0, filled(18, 12)));
        bind(ParameterBinding.TargetKind.MESH_VERTICES, "part", 0, 0, new KeyformPose(0, 0, 0, 0, 0, 0, filled(coordinates, 5)));
        bind(ParameterBinding.TargetKind.SLOT_DRAW_ORDER, "part", 0, 0, new KeyformPose(1, 0, 0, 0, 0, 0, null));
        turn(sk, 15);
        // Set by hand: no parameter brings these back.
        BoneModel target = sk.findBone("target");
        target.animateX = 120;
        target.animateY = 180;
        sk.findBone("lower").animateRotation = 10;
        BoneModel free = sk.findBone("free");
        free.animateX += 7;
        free.animateScaleY = 1.5f;
        free.animateShearX = 3;
        sk.findSlot("other").animateColor.a = 0.25f;
        return session;
    }

    private static SkeletonModel skeleton(AgentSession session) {
        return session.ensureActiveSkeleton("avatar");
    }

    private static void turn(SkeletonModel sk, float value) {
        PuppetRigManager.setParameterValue(PARAM, value);
        PuppetRigManager.evaluateAndApply(sk);
    }

    private static Map<String, String> state(SkeletonModel sk) {
        Map<String, String> out = new LinkedHashMap<>();
        for (BoneModel b : sk.bones) {
            out.put("bone " + b.name, b.animateX + ", " + b.animateY + ", " + b.animateRotation + ", " + b.animateScaleX + ", "
                    + b.animateScaleY + ", " + b.animateShearX + ", " + b.animateShearY);
        }
        for (SlotModel s : sk.slots) {
            out.put("opacity " + s.name, String.valueOf(s.animateColor.a));
            out.put("mesh offsets " + s.name, Arrays.toString(PuppetRigManager.getMeshVertexDeltas(s.name)));
            out.put("draw order " + s.name, String.valueOf(PuppetRigManager.getSlotDrawOrderOffset(s.name)));
        }
        for (WarpDeformer d : WarpDeformerManager.all()) out.put("warp " + d.id, Arrays.toString(d.controlPoints));
        out.put("parameters", PuppetRigManager.snapshotValues().toString());
        return out;
    }

    private static void assertChanged(String what, Map<String, String> before, Map<String, String> now, List<String> keys) {
        for (String key : keys) assertTrue(what + " changes " + key + ": " + now.get(key), !before.get(key).equals(now.get(key)));
    }

    @Test(timeout = 60000)
    public void aPreviewWithIkKeepsThePose() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            SkeletonModel sk = skeleton(session);
            Map<String, String> before = state(sk);
            try (PoseSnapshot pose = PoseSnapshot.of(sk)) {
                HeadlessRigPreviewRenderer.solveActiveIkConstraints(sk);
                assertChanged("solving the constraint", before, state(sk), List.of("bone upper", "bone lower"));
            }
            HeadTurnScenes.call(session, "render.preview_snapshot", "{\"outputPath\":\"preview.png\",\"width\":128,\"height\":128}");
            assertTrue("there is a picture", Files.size(ws.resolve("preview.png")) > 0);
            assertEquals("pose after the preview", before, state(sk));
        });
    }

    @Test(timeout = 60000)
    public void aGifOfAPuppetTrackKeepsThePose() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            SkeletonModel sk = skeleton(session);
            Map<String, String> before = state(sk);
            try (PoseSnapshot pose = PoseSnapshot.of(sk)) {
                turn(sk, 30);
                assertChanged("the track", before, state(sk), List.of("bone upper", "opacity part", "mesh offsets part",
                        "draw order part", "warp lattice", "parameters"));
            }
            HeadTurnScenes.call(session, "export.asset", "{\"format\":\"gif\",\"outputPath\":\"turn.gif\",\"width\":64,\"height\":64,"
                    + "\"frameCount\":4,\"puppetTrack\":[{\"t\":0,\"params\":{\"" + PARAM + "\":-30}},{\"t\":1,\"params\":{\"" + PARAM + "\":30}}]}");
            assertTrue("there is a gif", Files.size(ws.resolve("turn.gif")) > 0);
            assertEquals("pose after the gif", before, state(sk));
        });
    }

    // ------------------------------------------------------------------ the pose that a gif starts from

    private static final String VIEW = "\"width\":200,\"height\":200,\"viewBounds\":[-20,20,180,220]";

    /** Two flat pictures on bones, with a binding of every kind and the parameter moved, and a head without art. */
    private static AgentSession posed(Path ws) throws Exception {
        AgentAttachmentSaveTest.writeImage(ws.resolve("in.png"));
        BufferedImage flag = new BufferedImage(30, 20, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 30; x++) flag.setRGB(x, y, 0xFF0000FF);
        }
        ImageIO.write(flag, "PNG", ws.resolve("flag.png").toFile());
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"avatar\"}");
        HeadTurnScenes.call(session, "puppet.init_vtuber_params", "{}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"upper\",\"parent\":\"root\",\"x\":20,\"y\":100,\"length\":50}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"lower\",\"parent\":\"upper\",\"x\":60,\"length\":50}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"head\",\"parent\":\"root\",\"y\":150}");
        HeadTurnScenes.call(session, "slot.upsert", "{\"name\":\"part\",\"bone\":\"lower\"}");
        HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"part\",\"imagePath\":\"in.png\"}");
        HeadTurnScenes.call(session, "import.image_attachment",
                "{\"slot\":\"flag\",\"bone\":\"upper\",\"imagePath\":\"flag.png\",\"width\":30,\"height\":20}");
        // Less than half is not visible in a gif.
        HeadTurnScenes.call(session, "slot.upsert", "{\"name\":\"flag\",\"bone\":\"upper\",\"opacity\":0.2}");
        HeadTurnScenes.call(session, "deform.create_warp", "{\"id\":\"lattice\",\"slot\":\"part\"}");
        SkeletonModel sk = skeleton(session);
        int coordinates = ((MeshAttachmentModel) sk.findSlot("part").activeAttachment).vertices.size;
        bind(ParameterBinding.TargetKind.BONE, "upper", 0, 0, new KeyformPose(4, 16, 30, 0, 0, 0, null));
        bind(ParameterBinding.TargetKind.SLOT_OPACITY, "flag", 0, 0, new KeyformPose(0, 0, 0, 0, 0, 0.8f, null));
        bind(ParameterBinding.TargetKind.WARP_DEFORMER, "lattice", 3, 3, new KeyformPose(0, 0, 0, 0, 0, 0, filled(18, 12)));
        bind(ParameterBinding.TargetKind.MESH_VERTICES, "part", 0, 0, new KeyformPose(0, 0, 0, 0, 0, 0, filled(coordinates, 9)));
        Map<String, String> front = state(sk);
        turn(sk, 30);
        assertChanged("the parameter", front, state(sk), List.of("bone upper", "opacity flag", "warp lattice", "mesh offsets part"));
        return session;
    }

    /** Exports a gif, and expects each frame to show what a preview of the current pose shows. */
    private static void assertLikeThePreview(AgentSession session, Path ws, String animation) throws Exception {
        HeadTurnScenes.call(session, "render.preview_snapshot", "{\"outputPath\":\"preview.png\",\"transparent\":true,\"drawBones\":false,"
                + "\"showWarpGrid\":false," + VIEW + "}");
        BufferedImage preview = ImageIO.read(ws.resolve("preview.png").toFile());
        HeadTurnScenes.call(session, "export.asset", "{\"format\":\"gif\",\"outputPath\":\"out.gif\",\"frameCount\":4,\"dither\":0,"
                + animation + VIEW + "}");
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(ws.resolve("out.gif").toFile())) {
            reader.setInput(in);
            BufferedImage first = reader.read(0);
            assertEquals("width of the first frame", preview.getWidth(), first.getWidth());
            assertEquals("height of the first frame", preview.getHeight(), first.getHeight());
            Map<Integer, Integer> colors = new LinkedHashMap<>();
            int different = 0;
            for (int y = 0; y < first.getHeight(); y++) {
                for (int x = 0; x < first.getWidth(); x++) {
                    int wanted = preview.getRGB(x, y);
                    // A gif has no half transparent pixels.
                    wanted = wanted >>> 24 >= 128 ? wanted | 0xFF000000 : 0;
                    int shown = first.getRGB(x, y);
                    if (shown >>> 24 == 0) shown = 0;
                    if (wanted != shown) different++;
                    if (wanted != 0) colors.merge(wanted, 1, Integer::sum);
                }
            }
            assertTrue("the preview shows both pictures: " + colors, colors.getOrDefault(0xFFFF0000, 0) > 300 && colors.getOrDefault(0xFF0000FF, 0) > 300);
            assertEquals("pixels of the first frame that differ from the preview", 0, different);
            // Later frames hold what has changed.
            for (int i = 1; i < reader.getNumImages(true); i++) {
                Element place = (Element) ((Element) reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0"))
                        .getElementsByTagName("ImageDescriptor").item(0);
                int left = Integer.parseInt(place.getAttribute("imageLeftPosition"));
                int top = Integer.parseInt(place.getAttribute("imageTopPosition"));
                BufferedImage frame = reader.read(i);
                for (int y = 0; y < frame.getHeight(); y++) {
                    for (int x = 0; x < frame.getWidth(); x++) {
                        int shown = frame.getRGB(x, y);
                        if (shown >>> 24 != 0) assertEquals("pixel " + (left + x) + ", " + (top + y) + " of frame " + i,
                                Integer.toHexString(first.getRGB(left + x, top + y)), Integer.toHexString(shown));
                    }
                }
            }
        } finally {
            reader.dispose();
        }
    }

    @Test(timeout = 60000)
    public void anAnimationStartsFromThePoseOfTheParameters() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = posed(ws);
            HeadTurnScenes.call(session, "animation.set_keyframes",
                    "{\"animation\":\"still\",\"bone\":\"upper\",\"times\":[0,0.5,1],\"values\":[0,0,0]}");
            assertLikeThePreview(session, ws, "\"animation\":\"still\",");
        });
    }

    @Test(timeout = 60000)
    public void anExportWithoutAnAnimationKeepsTheWholePose() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = posed(ws);
            // Set by hand. Only the head sways, which has no art.
            skeleton(session).findBone("lower").animateRotation -= 40;
            assertLikeThePreview(session, ws, "");
        });
    }

    // ------------------------------------------------------------------ keys of a bone that is gone

    private static int groupsOf(AnimationModel animation, BoneModel bone) {
        int count = 0;
        for (TimelineGroupModel group : animation.timelineGroups) {
            if (group.bone == bone && group.timelines.notEmpty()) count++;
        }
        return count;
    }

    private static byte[] exported(AgentSession session, Path ws, String format) throws Exception {
        Path out = ws.resolve("wave." + format);
        Files.deleteIfExists(out);
        HeadTurnScenes.call(session, "export.asset", "{\"format\":\"" + format + "\",\"outputPath\":\"" + out.getFileName()
                + "\",\"animation\":\"wave\",\"frameCount\":8,\"width\":128,\"height\":128,\"viewBounds\":[-60,-80,100,80]}");
        assertTrue("there is a " + format, Files.size(out) > 0);
        return Files.readAllBytes(out);
    }

    /** A chain of the bones body, tail and tip, with a picture on each bone of {@code art} and keys on all three. */
    private static AgentSession waving(Path ws, List<String> art) throws Exception {
        AgentAttachmentSaveTest.writeImage(ws.resolve("in.png"));
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"avatar\"}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"body\",\"parent\":\"root\",\"length\":30}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"tail\",\"parent\":\"body\",\"x\":30,\"length\":30}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"tip\",\"parent\":\"tail\",\"x\":30,\"length\":30}");
        for (String bone : art) {
            HeadTurnScenes.call(session, "import.image_attachment", "{\"slot\":\"" + bone + "\",\"bone\":\"" + bone
                    + "\",\"imagePath\":\"in.png\",\"width\":50,\"height\":20}");
        }
        HeadTurnScenes.call(session, "animation.set_keyframes",
                "{\"animation\":\"wave\",\"bone\":\"body\",\"channel\":\"rotate\",\"times\":[0,0.5,1],\"values\":[0,30,0]}");
        HeadTurnScenes.call(session, "physics.add_spring_chain",
                "{\"id\":\"t\",\"preset\":\"TAIL_HEAVY\",\"bones\":[\"tail\",\"tip\"],\"boneNames\":[\"tail\",\"tip\"]}");
        HeadTurnScenes.call(session, "physics.bake_to_animation", "{\"animation\":\"wave\",\"durationSec\":1}");
        return session;
    }

    private static AnimationModel wave(SkeletonModel sk) {
        for (AnimationModel animation : sk.animations) {
            if (animation.name.equals("wave")) return animation;
        }
        throw new AssertionError("no animation wave");
    }

    /** Lets the baked keys of a bone hold still, except for the last one. */
    private static void setKeys(AnimationModel animation, BoneModel bone, float last) {
        assertTrue("the animation has keys of " + bone.name, groupsOf(animation, bone) > 0);
        for (TimelineGroupModel group : animation.timelineGroups) {
            if (group.bone != bone) continue;
            for (var key : group.timelines.first().keys) key.setAngle(0);
            group.timelines.first().keys.peek().setAngle(last);
        }
    }

    /** Deletes a bone with keys that the picture on the tip hangs on. */
    private static void deleteUnderArt(AgentSession session, String name) throws Exception {
        SkeletonModel sk = skeleton(session);
        BoneModel bone = sk.findBone(name);
        HeadTurnScenes.call(session, "bone.delete", "{\"name\":\"" + name + "\"}");
        assertTrue("the bone is gone", !sk.bones.contains(bone, true));
        assertTrue("the animation still has keys of the deleted bone", groupsOf(wave(sk), bone) > 0);
        boolean holds = false;
        for (BoneModel up = sk.findSlot("tip").bone; up != null; up = up.parent) holds |= up == bone;
        assertTrue("the picture still hangs on the deleted bone", holds);
    }

    private static void assertSameGifWithout(String name) throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = waving(ws, List.of("tip"));
            SkeletonModel sk = skeleton(session);
            BoneModel bone = sk.findBone(name);
            setKeys(wave(sk), bone, 0);
            byte[] still = exported(session, ws, "gif");
            setKeys(wave(sk), bone, 60);
            byte[] moving = exported(session, ws, "gif");
            assertTrue("the gif shows the keys of " + name, !Arrays.equals(still, moving));

            deleteUnderArt(session, name);
            assertTrue("the gif shows the same motion without " + name, Arrays.equals(moving, exported(session, ws, "gif")));
        });
    }

    @Test(timeout = 60000)
    public void keysOfADeletedBoneDoNotStopAnExport() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = waving(ws, List.of("body", "tail"));
            SkeletonModel sk = skeleton(session);
            AnimationModel wave = wave(sk);
            BoneModel tail = sk.findBone("tail");
            BoneModel tip = sk.findBone("tip");
            // Baking turns the tail by less than a pixel shows: let its last key turn it further.
            for (TimelineGroupModel group : wave.timelineGroups) {
                if (group.bone == tail) group.timelines.first().keys.peek().setAngle(40);
            }
            byte[] gif = exported(session, ws, "gif");
            byte[] webp = exported(session, ws, "webp_anim");

            HeadTurnScenes.call(session, "bone.delete", "{\"name\":\"tip\"}");
            assertTrue("the bone is gone", sk.findBone("tip") == null);
            assertTrue("the animation still has keys of the deleted bone", groupsOf(wave, tip) > 0);
            assertTrue("the animation has keys of the bone that is left", groupsOf(wave, tail) > 0);
            // The deleted bone has no art, so the other bones must look as before.
            assertTrue("the gif shows the same motion", Arrays.equals(gif, exported(session, ws, "gif")));
            assertTrue("the webp shows the same motion", Arrays.equals(webp, exported(session, ws, "webp_anim")));

            // The baked keys of the bone that is left are part of that motion.
            wave.timelineGroups.clear();
            assertTrue("the gif shows the baked keys", !Arrays.equals(gif, exported(session, ws, "gif")));
            assertTrue("the webp shows the baked keys", !Arrays.equals(webp, exported(session, ws, "webp_anim")));
        });
    }

    @Test(timeout = 60000)
    public void aDeletedBoneWithArtStillMovesInAGif() throws Exception {
        assertSameGifWithout("tip");
    }

    @Test(timeout = 60000)
    public void aDeletedBoneStillMovesTheArtOfItsChildInAGif() throws Exception {
        assertSameGifWithout("tail");
    }

    @Test(timeout = 60000)
    public void aGifKeepsThePoseOfADeletedBoneWithArt() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = waving(ws, List.of("tip"));
            SkeletonModel sk = skeleton(session);
            BoneModel tip = sk.findBone("tip");
            setKeys(wave(sk), tip, 60);
            deleteUnderArt(session, "tip");
            // Set by hand, unlike the setup pose.
            tip.animateRotation = 12;
            assertTrue("the setup pose is another one: " + tip.setupRotation, tip.setupRotation != 12);
            exported(session, ws, "gif");
            assertEquals("rotation of the deleted bone after the gif", "12.0", String.valueOf(tip.animateRotation));
        });
    }

    @Test(timeout = 60000)
    public void aDeletedBoneStillMovesTheMeshWeightedToItInAGif() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = waving(ws, List.of("body"));
            HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"body\",\"imagePath\":\"in.png\"}");
            HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"body\",\"bones\":[\"tip\"]}");
            SkeletonModel sk = skeleton(session);
            BoneModel tip = sk.findBone("tip");
            setKeys(wave(sk), tip, 0);
            byte[] still = exported(session, ws, "gif");
            setKeys(wave(sk), tip, 60);
            byte[] moving = exported(session, ws, "gif");
            assertTrue("the gif shows the keys of tip", !Arrays.equals(still, moving));

            HeadTurnScenes.call(session, "bone.delete", "{\"name\":\"tip\"}");
            assertTrue("the bone is gone", !sk.bones.contains(tip, true));
            assertTrue("the animation still has keys of the deleted bone", groupsOf(wave(sk), tip) > 0);
            // Only the weights of the mesh lead to the deleted bone.
            assertEquals("bone of the slot", "body", sk.findSlot("body").bone.name);
            assertTrue("the gif shows the same motion without tip", Arrays.equals(moving, exported(session, ws, "gif")));
        });
    }

    @Test(timeout = 60000)
    public void aGifShowsADeletedBoneAsAParameterTurnedIt() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = waving(ws, List.of("tip"));
            HeadTurnScenes.call(session, "puppet.init_vtuber_params", "{}");
            SkeletonModel sk = skeleton(session);
            BoneModel tip = sk.findBone("tip");
            // Leave only the keys of the body.
            wave(sk).timelineGroups.clear();
            HeadTurnScenes.call(session, "animation.set_keyframes",
                    "{\"animation\":\"wave\",\"bone\":\"body\",\"channel\":\"rotate\",\"times\":[0,0.5,1],\"values\":[0,30,0]}");
            assertEquals("keys of tip", 0, groupsOf(wave(sk), tip));
            HeadTurnScenes.call(session, "puppet.bind_keyforms",
                    "{\"param\":\"" + PARAM + "\",\"targetBone\":\"tip\",\"minRot\":-40,\"maxRot\":40}");
            HeadTurnScenes.call(session, "puppet.set_params_and_expression", "{\"param\":\"" + PARAM + "\",\"value\":30}");
            assertEquals("rotation that the parameter gives", "40.0", String.valueOf(tip.animateRotation));

            HeadTurnScenes.call(session, "bone.delete", "{\"name\":\"tip\"}");
            assertTrue("the bone is gone", !sk.bones.contains(tip, true));
            assertTrue("the picture still hangs on the deleted bone", sk.findSlot("tip").bone == tip);
            byte[] turned = exported(session, ws, "gif");
            assertEquals("rotation of the deleted bone after the gif", "40.0", String.valueOf(tip.animateRotation));
            tip.animateRotation = 0;
            assertTrue("the gif shows the picture turned", !Arrays.equals(turned, exported(session, ws, "gif")));
        });
    }
}
