package org.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.RenamableItem;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.HeadTurnScenes.Layer;
import org.rigflow.editor.puppet.HeadTurnScenes.Picture;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.test.Test;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertTrue;

/** Images and meshes made by tools are still there after the project is saved and opened again. */
public final class AgentAttachmentSaveTest {
    private static final String IMAGE = "import.image_attachment";
    private static final String MESH = "mesh.generate_smart_mesh";
    private static final Picture PICTURE = new Picture(120, 160, List.of(
            Layer.of("body", "", 20, 80, 80, 70), Layer.of("neck", "", 45, 65, 30, 30), Layer.of("face", "", 30, 20, 60, 60)));
    private static final double TOLERANCE = 0.01;

    /** An ellipse with an empty margin. */
    static void writeImage(Path file) throws Exception {
        BufferedImage image = new BufferedImage(48, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillOval(3, 3, 42, 30);
        g.dispose();
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "PNG", file.toFile());
    }

    /** A session with a new project, and with the layers of {@link #PICTURE} when asked for. */
    private static AgentSession session(Path ws, boolean layers) throws Exception {
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"avatar\"}");
        if (layers) HeadTurnScenes.load(session, ws, PICTURE);
        return session;
    }

    private static SkeletonModel skeleton(AgentSession session) {
        return session.ensureActiveSkeleton("avatar");
    }

    private static SkeletonModel saveAndOpen(AgentSession session, Path ws) {
        HeadTurnScenes.call(session, "project.save", "{\"path\":\"saved.rigflow\"}");
        AgentSession later = new AgentSession(ws);
        HeadTurnScenes.call(later, "project.open", "{\"path\":\"saved.rigflow\"}");
        SkeletonModel opened = skeleton(later);
        assertTrue("the opened skeleton is another object", opened != skeleton(session));
        return opened;
    }

    /** What is saved of an attachment. An empty path stands for the name, and the size of a mesh comes from its picture. */
    private static String describe(AttachmentModel attachment) {
        if (attachment instanceof RegionAttachmentModel r) {
            return "image " + r.name + " of " + r.getResolvedImagePath() + ", " + r.width + " x " + r.height;
        }
        if (attachment instanceof MeshAttachmentModel m) {
            List<String> bones = new ArrayList<>();
            if (m.weights != null) for (BoneModel bone : m.weights.bones) bones.add(bone.name);
            return "mesh " + m.name + " of " + m.getResolvedImagePath() + ", vertices " + m.vertices
                    + ", uvs " + m.regionUvs + ", triangles " + m.triangles + ", hull " + m.hullLength + ", edges " + m.edges + ", bones " + bones;
        }
        return String.valueOf(attachment);
    }

    /** What each slot shows. */
    private static Map<String, String> shown(SkeletonModel sk) {
        Map<String, String> out = new LinkedHashMap<>();
        for (SlotModel slot : sk.slots) out.put(slot.name, describe(slot.activeAttachment));
        return out;
    }

    private static List<String> names(SkeletonModel sk, String slot) {
        List<String> out = new ArrayList<>();
        for (AttachmentModel a : sk.attachments) {
            if (a.slot.name.equals(slot)) out.add(a.name);
        }
        out.sort(null);
        return out;
    }

    /** World coordinates of an attachment in the setup pose: region corners or mesh vertices. */
    private static float[] place(AttachmentModel a) {
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        return a instanceof RegionAttachmentModel region ? world.regionCorners(a.slot, region)
                : world.meshVertices(a.slot, (MeshAttachmentModel) a);
    }

    /** The place of every attachment of the skeleton, by slot and name. */
    private static Map<String, float[]> places(SkeletonModel sk) {
        Map<String, float[]> out = new LinkedHashMap<>();
        for (AttachmentModel a : sk.attachments) out.put(a.slot.name + "/" + a.name, place(a));
        return out;
    }

    /** Every attachment there was is still there and in its place. There may be new ones. */
    private static void assertInPlace(String what, Map<String, float[]> expected, SkeletonModel sk) {
        Map<String, float[]> actual = places(sk);
        for (Map.Entry<String, float[]> e : expected.entrySet()) {
            float[] now = actual.get(e.getKey());
            assertNotNull(what + ": " + e.getKey(), now);
            assertEquals(what + ": coordinates of " + e.getKey(), e.getValue().length, now.length);
            double moved = 0;
            for (int i = 0; i < now.length; i++) {
                assertTrue(what + ": " + e.getKey() + " has a coordinate " + now[i], Float.isFinite(now[i]));
                moved = Math.max(moved, Math.abs(now[i] - e.getValue()[i]));
            }
            assertTrue(what + ": " + e.getKey() + " moved " + moved, moved <= TOLERANCE);
        }
    }

    private static String attachmentOf(AgentToolResult result) {
        return new JsonReader().parse(result.dataJson()).getString("attachment", null);
    }

    /** Calls a tool one or more times for a slot, and compares the skeleton before saving to the one opened again. */
    private static void checkKept(boolean layers, String tool, String slot, int times, List<String> names) throws Exception {
        HeadTurnScenes.isolated(ws -> {
            String what = tool + " on " + slot + ", " + times + " times";
            writeImage(ws.resolve("art/in.png"));
            AgentSession session = session(ws, layers);
            Map<String, float[]> old = places(skeleton(session));
            AgentToolResult last = null;
            for (int i = 0; i < times; i++) {
                last = HeadTurnScenes.call(session, tool, "{\"slot\":\"" + slot + "\",\"imagePath\":\"art/in.png\",\"width\":48,\"height\":36}");
            }
            SkeletonModel sk = skeleton(session);
            AttachmentModel made = sk.findSlot(slot).activeAttachment;
            assertNotNull(what + ": attachment", made);
            Map<String, String> before = shown(sk);
            assertInPlace(what, old, sk);
            Map<String, float[]> all = places(sk);

            SkeletonModel opened = saveAndOpen(session, ws);
            assertEquals(what + ": shown after opening", before, shown(opened));
            assertInPlace(what + ", opened again", all, opened);
            assertEquals(what + ": attachments of the slot", names, names(sk, slot));
            assertEquals(what + ": attachments of the slot after opening", names, names(opened, slot));
            assertEquals(what + ": name in the answer", made.name, attachmentOf(last));
            if (made instanceof MeshAttachmentModel mesh) {
                assertTrue(what + ": the mesh has triangles", mesh.triangles.size > 0 && mesh.hullLength >= 6);
                assertEquals(what + ": bones of the mesh", 1, mesh.weights.bones.size);
                assertEquals(what + ": outline edges", mesh.hullLength, mesh.edges.size);
            }
        });
    }

    @Test(timeout = 60000)
    public void imagesAreKept() throws Exception {
        checkKept(false, IMAGE, "extra", 1, List.of("extra"));
        checkKept(true, IMAGE, "face", 1, List.of("face", "face2"));
        checkKept(false, IMAGE, "extra", 2, List.of("extra", "extra2"));
    }

    @Test(timeout = 60000)
    public void smartMeshesAreKept() throws Exception {
        checkKept(false, MESH, "extra", 1, List.of("extra_mesh"));
        checkKept(true, MESH, "face", 1, List.of("face", "face_mesh"));
        checkKept(true, MESH, "face", 2, List.of("face", "face_mesh", "face_mesh2"));
    }

    @Test(timeout = 60000)
    public void automaticWeightsKeepThePlaceOfTheMesh() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            writeImage(ws.resolve("in.png"));
            AgentSession session = session(ws, true);
            HeadTurnScenes.call(session, "rig.apply_template", "{\"template\":\"VTUBER_BUST_25D\"}");
            HeadTurnScenes.call(session, MESH, "{\"slot\":\"face\",\"imagePath\":\"in.png\"}");
            SkeletonModel sk = skeleton(session);
            SlotModel slot = sk.findSlot("face");
            boolean turned = false;
            for (BoneModel bone : sk.bones) turned |= Math.abs(bone.setupRotation) > 1.0f;
            assertTrue("a bone is turned", turned);
            // The vertices are relative to the slot's bone.
            float[] place = ((MeshAttachmentModel) slot.activeAttachment).vertices.toArray();
            BoneWorldMatrix.transform(new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(slot.bone), place);

            HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"face\"}");
            assertBound("bound", sk, place);
            assertBound("opened again", saveAndOpen(session, ws), place);
        });
    }

    private static void assertBound(String what, SkeletonModel sk, float[] place) {
        MeshAttachmentModel mesh = (MeshAttachmentModel) sk.findSlot("face").activeAttachment;
        assertNotNull(what + ": mesh", mesh);
        assertEquals(what + ": coordinates", place.length, mesh.vertices.size);
        assertTrue(what + ": more than one bone", mesh.weights.bones.size > 1);
        assertTrue(what + ": every vertex has a place and a weight for every bone", BoneWorldMatrix.hasBoundPositions(mesh.weights, place.length / 2));
        BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
        double off = 0;
        for (int v = 0; v < place.length / 2; v++) {
            WeightedVertexData data = mesh.weights.weights.get(v);
            double x = 0, y = 0;
            for (int b = 0; b < mesh.weights.bones.size; b++) {
                float[] m = world.of(mesh.weights.bones.get(b));
                float px = data.boneLocalPositions.get(b * 2), py = data.boneLocalPositions.get(b * 2 + 1), weight = data.floatItems.get(b);
                x += (m[0] * px + m[1] * py + m[4]) * weight;
                y += (m[2] * px + m[3] * py + m[5]) * weight;
            }
            off = Math.max(off, Math.hypot(x - place[v * 2], y - place[v * 2 + 1]));
        }
        assertTrue(what + ": a vertex moved " + off, off <= TOLERANCE);
    }

    @Test(timeout = 60000)
    public void svgShapesAreKept() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            Files.writeString(ws.resolve("shapes.svg"), "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\">"
                    + "<path id=\"tri\" d=\"M10 10 L60 10 L35 60 Z\" fill=\"#f00\"/>"
                    + "<rect id=\"box\" x=\"10\" y=\"70\" width=\"50\" height=\"20\" fill=\"#0f0\"/></svg>");
            AgentSession session = session(ws, false);
            HeadTurnScenes.call(session, "import.svg", "{\"path\":\"shapes.svg\"}");
            Map<String, String> before = shown(skeleton(session));
            Map<String, float[]> all = places(skeleton(session));
            SkeletonModel opened = saveAndOpen(session, ws);
            assertEquals("shown after opening", before, shown(opened));
            assertInPlace("opened again", all, opened);
            for (String shape : List.of("tri", "box")) {
                assertNotNull("slot of " + shape, opened.findSlot("svg_" + shape));
                assertTrue(shape + " is a mesh", opened.findSlot("svg_" + shape).activeAttachment instanceof MeshAttachmentModel);
                assertEquals("attachments of " + shape, List.of(shape), names(opened, "svg_" + shape));
            }
        });
    }

    @Test(timeout = 60000)
    public void bindingAgainKeepsThePlace() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = templated(ws);
            HeadTurnScenes.call(session, MESH, "{\"slot\":\"face\",\"imagePath\":\"" + layerImage(session, ws, "face") + "\"}");
            Map<String, float[]> before = places(skeleton(session));
            for (int i = 1; i <= 2; i++) {
                HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"face\"}");
                assertInPlace("bound " + i + " times", before, skeleton(session));
            }
            assertInPlace("bound twice, opened again", before, saveAndOpen(session, ws));
        });
        // The mesh follows its bones, and is bound again where it is then.
        for (String slot : List.of("face", "neck")) {
            HeadTurnScenes.isolated(ws -> {
                AgentSession session = templated(ws);
                if (slot.equals("neck")) {
                    HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
                } else {
                    HeadTurnScenes.call(session, MESH, "{\"slot\":\"face\",\"imagePath\":\"" + layerImage(session, ws, "face") + "\"}");
                    HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"face\"}");
                }
                float[] bound = place(skeleton(session).findSlot(slot).activeAttachment);
                float turned = skeleton(session).findBone("head").setupRotation + 25;
                HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"head\",\"rotation\":" + turned + "}");
                Map<String, float[]> before = places(skeleton(session));
                float moved = HeadTurnScenes.largestMove(Map.of(slot, bound), Map.of(slot, place(skeleton(session).findSlot(slot).activeAttachment)));
                assertTrue(slot + " follows the bone: " + moved, moved > 1);
                HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"" + slot + "\"}");
                assertInPlace(slot + " bound after a bone has turned", before, skeleton(session));
                assertInPlace(slot + " bound after a bone has turned, opened again", before, saveAndOpen(session, ws));
            });
        }
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = templated(ws);
            HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
            assertTrue("the neck has weights", ((MeshAttachmentModel) skeleton(session).findSlot("neck").activeAttachment).weighted);
            Map<String, float[]> before = places(skeleton(session));
            HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"neck\"}");
            assertInPlace("neck", before, skeleton(session));
            assertInPlace("neck, opened again", before, saveAndOpen(session, ws));
        });
    }

    @Test(timeout = 60000)
    public void aLinkedMeshIsBoundWithItsParent() throws Exception {
        for (boolean inheritDeform : new boolean[] { true, false }) {
            for (String shown : List.of("part_mesh", "link")) {
                HeadTurnScenes.isolated(ws -> {
                    String what = shown + " shown, inheritDeform " + inheritDeform;
                    writeImage(ws.resolve("in.png"));
                    AgentSession session = session(ws, false);
                    HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"arm\",\"parent\":\"root\",\"x\":40,\"y\":25,\"rotation\":35,\"length\":20}");
                    HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"hand\",\"parent\":\"arm\",\"x\":20,\"rotation\":-10,\"length\":15}");
                    HeadTurnScenes.call(session, "slot.upsert", "{\"name\":\"part\",\"bone\":\"arm\"}");
                    HeadTurnScenes.call(session, MESH, "{\"slot\":\"part\",\"imagePath\":\"in.png\"}");
                    SkeletonModel sk = skeleton(session);
                    SlotModel slot = sk.findSlot("part");
                    MeshAttachmentModel parent = (MeshAttachmentModel) slot.activeAttachment;
                    MeshAttachmentModel link = new MeshAttachmentModel();
                    link.slot = slot;
                    link.name = "link";
                    link.width = parent.width;
                    link.height = parent.height;
                    link.inheritDeform = inheritDeform;
                    link.setImagePath("in.png");
                    link.setParentMesh(parent);
                    sk.attachments.add(link);
                    if (shown.equals("link")) {
                        slot.activeAttachment = link;
                        slot.animateAttachment = link;
                    }
                    Map<String, float[]> before = places(sk);
                    assertEquals(what + ": attachments", List.of("link", "part_mesh"), names(sk, "part"));

                    HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"part\"}");
                    assertBoundTogether(what, before, sk, shown);
                    assertBoundTogether(what + ", opened again", before, saveAndOpen(session, ws), shown);
                });
            }
        }
    }

    private static void assertBoundTogether(String what, Map<String, float[]> before, SkeletonModel sk, String shown) {
        assertInPlace(what, before, sk);
        // Automatic weights leave out a root without a length when there are bones with one.
        int bones = 0;
        for (BoneModel bone : sk.bones) {
            if (bone.parent != null || bone.length > 0) bones++;
        }
        assertEquals(what + ": shown", shown, sk.findSlot("part").activeAttachment.name);
        for (AttachmentModel a : sk.attachments) {
            MeshAttachmentModel mesh = (MeshAttachmentModel) a;
            assertTrue(what + ": " + a.name + " is weighted", mesh.weighted);
            assertEquals(what + ": bones of " + a.name, bones, mesh.weights.bones.size);
            assertEquals(what + ": " + a.name + " is linked", a.name.equals("link"), mesh.isLinkedMesh());
        }
        assertTrue(what + ": more than one bone", bones > 1);
    }

    @Test(timeout = 60000)
    public void aBoneWithoutASizeIsNotBound() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = templated(ws);
            HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"flat\",\"parent\":\"head\"}");
            BoneModel flat = skeleton(session).findBone("flat");
            flat.setupScaleX = flat.setupScaleY = flat.animateScaleX = flat.animateScaleY = 0.0f;
            HeadTurnScenes.call(session, MESH, "{\"slot\":\"face\",\"imagePath\":\"" + layerImage(session, ws, "face") + "\"}");
            Map<String, float[]> before = places(skeleton(session));
            HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"face\"}");
            assertInPlace("bound", before, skeleton(session));
            assertFinite("bound", skeleton(session));
            SkeletonModel opened = saveAndOpen(session, ws);
            assertInPlace("opened again", before, opened);
            assertFinite("opened again", opened);
        });
    }

    private static void assertFinite(String what, SkeletonModel sk) {
        MeshAttachmentModel mesh = (MeshAttachmentModel) sk.findSlot("face").activeAttachment;
        assertTrue(what + ": more than one bone", mesh.weights.bones.size > 1);
        for (BoneModel bone : mesh.weights.bones) assertTrue(what + ": bound to flat", !bone.name.equals("flat"));
        for (WeightedVertexData data : mesh.weights.weights) {
            for (float f : data.floatItems.toArray()) assertTrue(what + ": weight " + f, Float.isFinite(f));
            for (float f : data.boneLocalPositions.toArray()) assertTrue(what + ": place on a bone " + f, Float.isFinite(f));
        }
    }

    // ------------------------------------------------------------------ slots that have art

    /** The layers on the turned bones of a template. */
    private static AgentSession templated(Path ws) throws Exception {
        AgentSession session = session(ws, true);
        HeadTurnScenes.call(session, "rig.apply_template", "{\"template\":\"VTUBER_BUST_25D\"}");
        SlotModel face = skeleton(session).findSlot("face");
        assertEquals("bone of the face", "head", face.bone.name);
        float[] m = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(face.bone);
        assertTrue("the head bone is turned", Math.abs(Math.toDegrees(Math.atan2(m[2], m[0]))) > 45);
        return session;
    }

    /** The picture of a layer, as a path of the workspace. */
    private static String layerImage(AgentSession session, Path ws, String slot) {
        Path file = Path.of(skeleton(session).imagesPath).resolve(slot + ".png");
        assertTrue("picture of the layer " + slot, Files.isRegularFile(file));
        return ws.relativize(file).toString().replace('\\', '/');
    }

    private static double[] middle(float[] corners) {
        double x = 0, y = 0;
        for (int i = 0; i < corners.length; i += 2) {
            x += corners[i];
            y += corners[i + 1];
        }
        return new double[] { x * 2 / corners.length, y * 2 / corners.length };
    }

    /** Direction of the lower edge in degrees. */
    private static double direction(float[] corners) {
        return Math.toDegrees(Math.atan2(corners[3] - corners[1], corners[2] - corners[0]));
    }

    private static void assertMiddle(String what, double x, double y, float[] corners) {
        double[] actual = middle(corners);
        double off = Math.hypot(actual[0] - x, actual[1] - y);
        assertTrue(what + ": the middle is off by " + off, off <= TOLERANCE);
    }

    private static void assertDirection(String what, double expected, float[] corners) {
        double off = Math.abs(Math.IEEEremainder(direction(corners) - expected, 360));
        assertTrue(what + ": turned by " + off + " degrees", off <= TOLERANCE);
    }

    @Test(timeout = 60000)
    public void aNewImageTakesThePlaceOfTheOldOne() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = templated(ws);
            Map<String, float[]> before = places(skeleton(session));
            float[] old = before.get("face/face");
            HeadTurnScenes.call(session, IMAGE, "{\"slot\":\"face\",\"imagePath\":\"" + layerImage(session, ws, "face") + "\",\"width\":30,\"height\":20}");
            for (SkeletonModel sk : List.of(skeleton(session), saveAndOpen(session, ws))) {
                String what = sk == skeleton(session) ? "made" : "opened again";
                assertEquals(what + ": bone of the slot", "head", sk.findSlot("face").bone.name);
                assertInPlace(what, before, sk);
                float[] made = place(sk.findSlot("face").activeAttachment);
                assertEquals(what + ": shown", "face2", sk.findSlot("face").activeAttachment.name);
                assertMiddle(what, middle(old)[0], middle(old)[1], made);
                assertDirection(what, direction(old), made);
            }
        });
    }

    @Test(timeout = 60000)
    public void aNewMeshLiesOnTheOldImage() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = templated(ws);
            Map<String, float[]> before = places(skeleton(session));
            float[] old = before.get("face/face");
            HeadTurnScenes.call(session, MESH, "{\"slot\":\"face\",\"imagePath\":\"" + layerImage(session, ws, "face") + "\"}");
            for (SkeletonModel sk : List.of(skeleton(session), saveAndOpen(session, ws))) {
                String what = sk == skeleton(session) ? "made" : "opened again";
                assertEquals(what + ": bone of the slot", "head", sk.findSlot("face").bone.name);
                assertInPlace(what, before, sk);
                MeshAttachmentModel mesh = (MeshAttachmentModel) sk.findSlot("face").activeAttachment;
                assertOnImage(what, old, place(mesh), mesh.regionUvs.toArray());
            }
        });
    }

    /** The image has one pixel per world unit. Its corners are bottom left, bottom right, top right, top left. */
    private static void assertOnImage(String what, float[] corners, float[] vertices, float[] uvs) {
        double ux = corners[2] - corners[0], uy = corners[3] - corners[1], width = Math.hypot(ux, uy);
        double vx = corners[6] - corners[0], vy = corners[7] - corners[1], height = Math.hypot(vx, vy);
        assertTrue(what + ": the image is 60 x 60, not " + width + " x " + height, Math.abs(width - 60) <= TOLERANCE && Math.abs(height - 60) <= TOLERANCE);
        double off = 0, out = 0;
        for (int i = 0; i < vertices.length; i += 2) {
            double u = uvs[i], up = 1 - uvs[i + 1];
            off = Math.max(off, Math.hypot(corners[0] + u * ux + up * vx - vertices[i], corners[1] + u * uy + up * vy - vertices[i + 1]));
            double dx = vertices[i] - corners[0], dy = vertices[i + 1] - corners[1];
            double x = (dx * ux + dy * uy) / width, y = (dx * vx + dy * vy) / height;
            out = Math.max(out, Math.max(Math.max(-x, x - width), Math.max(-y, y - height)));
        }
        assertTrue(what + ": a vertex is outside the image by " + out, out <= TOLERANCE);
        // The generator divides pixel numbers by the size less one, so texture coordinates are up to a pixel off.
        assertTrue(what + ": a vertex is off its texture coordinate by " + off, off <= 1);
    }

    @Test(timeout = 60000)
    public void theOldArtStaysWhenTheSlotGoesToAnotherBone() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = templated(ws);
            Map<String, float[]> before = places(skeleton(session));
            HeadTurnScenes.call(session, IMAGE, "{\"slot\":\"face\",\"bone\":\"torso\",\"imagePath\":\"" + layerImage(session, ws, "face") + "\"}");
            for (SkeletonModel sk : List.of(skeleton(session), saveAndOpen(session, ws))) {
                String what = sk == skeleton(session) ? "moved" : "opened again";
                assertEquals(what + ": bone of the slot", "torso", sk.findSlot("face").bone.name);
                assertInPlace(what, before, sk);
            }
        });
    }

    /** The animate values of every bone. */
    private static Map<String, String> pose(SkeletonModel sk) {
        Map<String, String> out = new LinkedHashMap<>();
        for (BoneModel b : sk.bones) {
            out.put(b.name, b.animateX + ", " + b.animateY + ", " + b.animateRotation + ", " + b.animateScaleX + ", " + b.animateScaleY);
        }
        return out;
    }

    @Test(timeout = 60000)
    public void movingASlotKeepsThePose() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws, true);
            HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"other\",\"parent\":\"root\",\"x\":15,\"y\":5,\"rotation\":20}");
            HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
            HeadTurnScenes.call(session, "puppet.set_params_and_expression", "{\"param\":\"ParamAngleZ\",\"value\":30}");
            SkeletonModel sk = skeleton(session);
            BoneModel head = sk.findSlot("face").bone;
            float tilt = head.animateRotation;
            assertTrue("the head is tilted: " + tilt, Math.abs(tilt) > 1);
            sk.findBone("other").animateX += 7; // no parameter sets this one
            Map<String, String> pose = pose(sk);
            Map<String, float[]> before = places(sk);

            HeadTurnScenes.call(session, IMAGE, "{\"slot\":\"body\",\"bone\":\"other\",\"imagePath\":\"" + layerImage(session, ws, "body") + "\"}");

            assertEquals("bone of the slot", "other", sk.findSlot("body").bone.name);
            assertEquals("tilt of the head", tilt, head.animateRotation);
            assertEquals("pose", pose, pose(sk));
            assertInPlace("moved", before, sk);
        });
    }

    @Test(timeout = 60000)
    public void movingASlotInAnimateModeKeepsThePose() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = templated(ws);
            SkeletonModel sk = skeleton(session);
            Map<String, float[]> before = places(sk);
            boolean previous = EditorGlobals.editor.animateMode;
            EditorGlobals.editor.animateMode = true;
            try {
                BoneModel head = sk.findBone("head");
                head.animateRotation = head.setupRotation + 30;
                Map<String, String> pose = pose(sk);
                HeadTurnScenes.call(session, IMAGE, "{\"slot\":\"face\",\"bone\":\"torso\",\"imagePath\":\"" + layerImage(session, ws, "face") + "\"}");
                assertEquals("bone of the slot", "torso", sk.findSlot("face").bone.name);
                assertInPlace("moved", before, sk);
                assertEquals("pose", pose, pose(sk));
                assertTrue("still in Animate mode", EditorGlobals.editor.animateMode);
            } finally {
                EditorGlobals.editor.animateMode = previous;
            }
        });
    }

    @Test(timeout = 60000)
    public void theMeshesOfAHeadTurnStayInPlace() throws Exception {
        for (String tool : List.of(IMAGE, MESH)) {
            for (String slot : List.of("face", "neck")) {
                HeadTurnScenes.isolated(ws -> {
                    AgentSession session = session(ws, true);
                    HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
                    String what = tool + " on " + slot;
                    String bone = skeleton(session).findSlot(slot).bone.name;
                    assertEquals(what + ": attachments before", 1, names(skeleton(session), slot).size());
                    assertTrue(what + ": it is a mesh", skeleton(session).findSlot(slot).activeAttachment instanceof MeshAttachmentModel);
                    Map<String, float[]> before = places(skeleton(session));
                    float[] old = place(skeleton(session).findSlot(slot).activeAttachment);
                    HeadTurnScenes.call(session, tool, "{\"slot\":\"" + slot + "\",\"imagePath\":\"" + layerImage(session, ws, slot) + "\"}");
                    Map<String, float[]> all = places(skeleton(session));
                    assertEquals(what + ": bone of the slot", bone, skeleton(session).findSlot(slot).bone.name);
                    assertInPlace(what, before, skeleton(session));
                    if (tool.equals(IMAGE)) {
                        float[] made = place(skeleton(session).findSlot(slot).activeAttachment);
                        float minX = old[0], maxX = old[0], minY = old[1], maxY = old[1];
                        for (int i = 2; i < old.length; i += 2) {
                            minX = Math.min(minX, old[i]);
                            maxX = Math.max(maxX, old[i]);
                            minY = Math.min(minY, old[i + 1]);
                            maxY = Math.max(maxY, old[i + 1]);
                        }
                        assertMiddle(what, (minX + maxX) / 2, (minY + maxY) / 2, made);
                        assertDirection(what, 0, made);
                    }
                    SkeletonModel opened = saveAndOpen(session, ws);
                    assertEquals(what + ", opened again: bone of the slot", bone, opened.findSlot(slot).bone.name);
                    assertInPlace(what + ", opened again", all, opened);
                });
            }
        }
    }

    @Test(timeout = 60000)
    public void aPictureOfOneLineMakesNoMesh() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws, false);
            for (int[] line : new int[][] { { 40, 1, 40, 1 }, { 1, 40, 1, 40 }, { 20, 20, 16, 1 }, { 20, 20, 1, 16 } }) {
                BufferedImage image = new BufferedImage(line[0], line[1], BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < line[3]; y++) {
                    for (int x = 0; x < line[2]; x++) image.setRGB((line[0] - line[2]) / 2 + x, (line[1] - line[3]) / 2 + y, 0xFFFF0000);
                }
                ImageIO.write(image, "PNG", ws.resolve("line.png").toFile());
                AgentToolResult result = AgentToolRegistry.invoke(session, MESH,
                        new JsonReader().parse("{\"slot\":\"extra\",\"imagePath\":\"line.png\"}"));
                String what = line[2] + " x " + line[3] + " pixels";
                assertTrue(what + " fail", !result.ok());
                assertTrue(what + ": the error says why: " + result.error(), result.error().contains("No mesh"));
                assertEquals(what + ": slots", 0, skeleton(session).slots.size);
                assertEquals(what + ": attachments", 0, skeleton(session).attachments.size);
            }
        });
    }

    @Test(timeout = 60000)
    public void aBundleWarnsAboutTheAttachmentsItLeavesOut() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession empty = session(ws, false);
            for (String path : List.of("{\"format\":\"bundle\"}", "{\"path\":\"empty.rigflow-proj\"}", "{\"path\":\"empty.rigflow\"}")) {
                assertEquals("warnings without attachments, " + path, List.of(), HeadTurnScenes.call(empty, "project.save", path).warnings());
            }
            AgentSession session = session(ws, true);
            int count = skeleton(session).attachments.size;
            assertEquals("attachments", PICTURE.layers().size(), count);
            for (String path : List.of("{\"format\":\"bundle\"}", "{\"path\":\"full.rigflow-proj\"}")) {
                List<String> warnings = HeadTurnScenes.call(session, "project.save", path).warnings();
                assertEquals("warnings of a bundle, " + path, 1, warnings.size());
                assertTrue("the number of attachments: " + warnings, warnings.getFirst().contains(" " + count + " attachments"));
            }
            assertEquals("warnings of a .rigflow file", List.of(),
                    HeadTurnScenes.call(session, "project.save", "{\"path\":\"full.rigflow\"}").warnings());
        });
    }

    @Test(timeout = 60000)
    public void savingWithoutAPathKeepsTheAttachments() throws Exception {
        for (String arguments : List.of("{}", "{\"path\":null}", "{\"format\":\"rigflow\"}")) {
            HeadTurnScenes.isolated(ws -> {
                writeImage(ws.resolve("in.png"));
                AgentSession session = session(ws, true);
                // The second time there is a file already, and one more attachment.
                for (String slot : List.of("first", "second")) {
                    String what = arguments + " after " + slot;
                    HeadTurnScenes.call(session, MESH, "{\"slot\":\"" + slot + "\",\"imagePath\":\"in.png\"}");
                    Map<String, float[]> before = places(skeleton(session));
                    AgentToolResult result = HeadTurnScenes.call(session, "project.save", arguments);
                    assertEquals(what + ": number of files", 1, result.artifacts().size());
                    Path saved = Path.of(result.artifacts().getFirst());
                    assertEquals(what + ": file", "project.rigflow", saved.getFileName().toString());
                    assertEquals(what + ": folder", ws.toRealPath(), saved.getParent().toRealPath());
                    assertEquals(what + ": warnings", List.of(), result.warnings());
                    assertTrue(what + ": there is no bundle", Files.notExists(ws.resolve("project.rigflow-proj")));

                    AgentSession later = new AgentSession(ws);
                    HeadTurnScenes.call(later, "project.open", "{\"path\":\"project.rigflow\"}");
                    assertEquals(what + ": attachments", before.keySet(), places(skeleton(later)).keySet());
                    assertInPlace(what, before, skeleton(later));
                }
            });
        }
    }

    @Test(timeout = 60000)
    public void aFileThatCannotBeWrittenIsAFailure() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws, true);
            for (String name : List.of("named.rigflow", "project.rigflow")) {
                Path inside = Files.createDirectories(ws.resolve(name)).resolve("inside.txt");
                Files.writeString(inside, "kept");
                String arguments = name.startsWith("project") ? "{}" : "{\"path\":\"" + name + "\"}";
                AgentToolResult result = AgentToolRegistry.invoke(session, "project.save", new JsonReader().parse(arguments));
                assertTrue("saving over the folder " + name + " fails", !result.ok());
                assertTrue("the error says why: " + result.error(), !result.error().isBlank());
                assertEquals("the file in the folder", "kept", Files.readString(inside));
            }
        });
    }

    /** How many warps and bindings a new session has after opening project.rigflow. */
    private static List<Integer> openedRig(Path ws) {
        HeadTurnScenes.call(new AgentSession(ws), "project.open", "{\"path\":\"project.rigflow\"}");
        return rig();
    }

    private static List<Integer> rig() {
        return List.of(WarpDeformerManager.all().size(), PuppetRigManager.allBindings().size());
    }

    @Test(timeout = 60000)
    public void aNewProjectDoesNotGetTheRigOfTheFileItReplaces() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession turned = session(ws, true);
            HeadTurnScenes.call(turned, "puppet.build_head_turn", "{}");
            List<Integer> made = rig();
            assertTrue("warps and bindings are made: " + made, made.stream().allMatch(n -> n > 0));
            assertEquals("warnings of the first project", List.of(), HeadTurnScenes.call(turned, "project.save", "{}").warnings());
            byte[] old = Files.readAllBytes(ws.resolve(SIDECAR));

            AgentToolResult replaced = HeadTurnScenes.call(session(ws, false), "project.save", "{}");
            assertEquals("warps and bindings of the new project", List.of(0, 0), openedRig(ws));
            assertSetAside("new project", ws, old, replaced);

            assertEquals("warnings of the first project, saved again", List.of(), HeadTurnScenes.call(turned, "project.save", "{}").warnings());
            assertEquals("warps and bindings of the first project, saved again", made, openedRig(ws));
        });
    }

    private static final String SIDECAR = "project.rigflow.sidecar.json";

    private static void assertSetAside(String what, Path ws, byte[] old, AgentToolResult result) throws Exception {
        assertEquals(what + ": warnings " + result.warnings(), 1, result.warnings().size());
        assertTrue(what + ": the warning names the file: " + result.warnings(), result.warnings().getFirst().contains(SIDECAR + ".bak"));
        assertTrue(what + ": no sidecar", Files.notExists(ws.resolve(SIDECAR)));
        assertTrue(what + ": the old sidecar has another name", Arrays.equals(old, Files.readAllBytes(ws.resolve(SIDECAR + ".bak"))));
    }

    @Test(timeout = 60000)
    public void aSidecarThatCannotBeReadIsSetAside() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession turned = session(ws, true);
            HeadTurnScenes.call(turned, "puppet.build_head_turn", "{}");
            HeadTurnScenes.call(turned, "project.save", "{}");
            byte[] whole = Files.readAllBytes(ws.resolve(SIDECAR));
            byte[] half = Arrays.copyOf(whole, whole.length / 2);
            Files.write(ws.resolve(SIDECAR), half);

            AgentSession later = new AgentSession(ws);
            HeadTurnScenes.call(later, "project.open", "{\"path\":\"project.rigflow\"}");
            assertEquals("warps and bindings of the broken sidecar", List.of(0, 0), rig());
            assertSetAside("saved unchanged", ws, half, HeadTurnScenes.call(later, "project.save", "{}"));
        });
    }

    @Test(timeout = 60000)
    public void aSidecarThatCannotBeWrittenIsAFailure() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws, true);
            HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
            Path sidecar = ws.resolve(SIDECAR);
            Path inside = Files.createDirectories(sidecar).resolve("inside.txt");
            Files.writeString(inside, "kept");
            AgentToolResult result = AgentToolRegistry.invoke(session, "project.save", new JsonReader().parse("{}"));
            assertTrue("saving without the sidecar fails", !result.ok());
            assertTrue("the error says why: " + result.error(), !result.error().isBlank());
            assertEquals("the file in the folder", "kept", Files.readString(inside));

            Files.delete(inside);
            Files.delete(sidecar);
            HeadTurnScenes.call(session, "project.save", "{}");
            assertTrue("the sidecar is written", Files.isRegularFile(sidecar));
        });
    }

    // ------------------------------------------------------------------ paths

    @Test(timeout = 60000)
    public void pathsOutsideTheWorkspaceGiveAWarning() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            Path work = Files.createDirectories(ws.resolve("work"));
            writeImage(ws.resolve("o.png"));
            for (String given : List.of("http://x/y.png", "../o.png")) {
                AgentSession session = session(work, false);
                checkPath(session, work, IMAGE, given, given, 1);
                assertEquals("images folder after " + given, "", skeleton(session).imagesPath);
            }
        });
    }

    private static String imagePath(SkeletonModel sk) {
        return ((RenamableItem) sk.findSlot("extra").activeAttachment).getImagePath();
    }

    private static void checkPath(AgentSession session, Path ws, String tool, String given, String kept, int warnings) {
        String what = tool + " with " + given;
        AgentToolResult result = HeadTurnScenes.call(session, tool, "{\"slot\":\"extra\",\"imagePath\":\"" + given + "\"}");
        assertEquals(what + ": path", kept, imagePath(skeleton(session)));
        assertEquals(what + ": warnings " + result.warnings(), warnings, result.warnings().size());
        assertEquals(what + ": path after opening", kept, imagePath(saveAndOpen(session, ws)));
    }

    @Test(timeout = 60000)
    public void pathsAreRelativeToTheImagesFolder() throws Exception {
        for (String tool : List.of(IMAGE, MESH)) {
            HeadTurnScenes.isolated(ws -> {
                AgentSession session = session(ws, true);
                Path images = Path.of(skeleton(session).imagesPath);
                writeImage(images.resolve("in.png"));
                checkPath(session, ws, tool, ws.relativize(images) + "/in.png", "in.png", 0);
            });
            HeadTurnScenes.isolated(ws -> {
                writeImage(ws.resolve("out.png"));
                checkPath(session(ws, true), ws, tool, "out.png", "out.png", 1);
            });
            HeadTurnScenes.isolated(ws -> {
                writeImage(ws.resolve("art/pic.png"));
                AgentSession session = session(ws, false);
                assertEquals("images folder of a new project", "", skeleton(session).imagesPath);
                HeadTurnScenes.call(session, tool, "{\"slot\":\"first\",\"imagePath\":\"art/pic.png\"}");
                assertEquals("images folder", ws.resolve("art").toRealPath(), Path.of(skeleton(session).imagesPath).toRealPath());
                checkPath(session, ws, tool, "art/pic.png", "pic.png", 0);
            });
        }
        // The mesh tool reads the picture, so it takes paths of the workspace only.
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws, true);
            writeImage(Path.of(skeleton(session).imagesPath).resolve("in.png"));
            checkPath(session, ws, IMAGE, "in.png", "in.png", 0);
        });
    }
}
