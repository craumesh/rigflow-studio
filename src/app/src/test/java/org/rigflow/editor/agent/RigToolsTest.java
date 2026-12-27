package org.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.PosedSlot;
import org.rigflow.test.Test;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNull;
import static org.rigflow.test.Assert.assertTrue;

/** Tools for warp deformers, slots, and meshes: which bone and picture they take, and where the art goes. */
public final class RigToolsTest {
    private static final double TOLERANCE = 0.01;

    /** root > body > head > hat, all turned, and the slot "face" on the head, which shows art/in.png. */
    private static AgentSession session(Path ws) throws Exception {
        AgentAttachmentSaveTest.writeImage(ws.resolve("art/in.png"));
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"avatar\"}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"body\",\"parent\":\"root\",\"x\":4,\"y\":50,\"rotation\":90,\"length\":40}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"head\",\"parent\":\"body\",\"x\":40,\"rotation\":20,\"length\":30}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"hat\",\"parent\":\"head\",\"x\":30,\"y\":5,\"rotation\":-35,\"length\":15}");
        HeadTurnScenes.call(session, "import.image_attachment",
                "{\"slot\":\"face\",\"bone\":\"head\",\"imagePath\":\"art/in.png\",\"width\":48,\"height\":36}");
        return session;
    }

    private static SkeletonModel skeleton(AgentSession session) {
        return session.ensureActiveSkeleton("avatar");
    }

    private static AgentToolResult invoke(AgentSession session, String tool, String arguments) {
        return AgentToolRegistry.invoke(session, tool, new JsonReader().parse(arguments));
    }

    private static JsonValue data(AgentToolResult result) {
        return new JsonReader().parse(result.dataJson());
    }

    private static double largestMove(float[] a, float[] b) {
        assertEquals("coordinates", a.length, b.length);
        double max = 0;
        for (int i = 0; i < a.length; i += 2) max = Math.max(max, Math.hypot(a[i] - b[i], a[i + 1] - b[i + 1]));
        return max;
    }

    // ------------------------------------------------------------------ deform.create_warp

    private static void assertAnchor(AgentSession session, String arguments, String id, String bone) {
        assertEquals("anchorBone in the answer for " + id, bone,
                data(HeadTurnScenes.call(session, "deform.create_warp", arguments)).getString("anchorBone", null));
        assertEquals("anchor of " + id, bone, WarpDeformerManager.get(id).anchorBone);
    }

    @Test(timeout = 60000)
    public void aWarpGoesAlongWithItsSlotOrItsParent() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            assertAnchor(session, "{\"id\":\"own\",\"slot\":\"face\"}", "own", "head");
            assertAnchor(session, "{\"id\":\"outer\",\"anchorBone\":\"hat\"}", "outer", "hat");
            assertAnchor(session, "{\"id\":\"inner\",\"slot\":\"face\",\"parentDeformer\":\"outer\"}", "inner", "hat");
        });
    }

    @Test(timeout = 60000)
    public void aWarpOnABoneThatDoesNotExistIsNotMade() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            AgentToolResult result = invoke(session, "deform.create_warp", "{\"id\":\"lost\",\"slot\":\"face\",\"anchorBone\":\"tail\"}");
            assertFalse("the call fails", result.ok());
            assertTrue("the error names the bone: " + result.error(), result.error().contains("tail"));
            assertNull("the warp", WarpDeformerManager.get("lost"));
            assertNull("the bone", skeleton(session).findBone("tail"));
        });
    }

    // ------------------------------------------------------------------ slot.upsert

    private static float[] corners(SkeletonModel sk) {
        SlotModel slot = sk.findSlot("face");
        return new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).regionCorners(slot, (RegionAttachmentModel) slot.activeAttachment);
    }

    @Test(timeout = 60000)
    public void movingASlotKeepsItsArtInPlaceAndWarnsAboutItsWarp() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            HeadTurnScenes.call(session, "deform.create_warp", "{\"id\":\"lattice\",\"slot\":\"face\"}");
            SkeletonModel sk = skeleton(session);
            float[] before = corners(sk);
            // The head carries the hat, so the warp still moves with the slot there. It does not carry the body.
            for (String bone : List.of("hat", "body")) {
                AgentToolResult result = HeadTurnScenes.call(session, "slot.upsert", "{\"name\":\"face\",\"bone\":\"" + bone + "\"}");
                assertEquals("bone of the slot", bone, sk.findSlot("face").bone.name);
                double moved = largestMove(before, corners(sk));
                assertTrue("the art moved by " + moved + " on " + bone, moved <= TOLERANCE);
                assertEquals("warnings on " + bone + ": " + result.warnings(), bone.equals("body") ? 1 : 0, result.warnings().size());
            }
            assertEquals("the warp keeps its anchor", "head", WarpDeformerManager.get("lattice").anchorBone);
        });
    }

    // ------------------------------------------------------------------ mesh.generate_smart_mesh

    private static void fill(BufferedImage image, int x, int y, int width, int height) {
        for (int j = y; j < y + height; j++) {
            for (int i = x; i < x + width; i++) image.setRGB(i, j, 0xFFFF0000);
        }
    }

    @Test(timeout = 60000)
    public void aMeshIsMadeFromThePictureThatTheSlotShows() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            SkeletonModel sk = skeleton(session);
            assertFalse("there is no picture with the name of the slot", Files.exists(ws.resolve("art/face.png")));
            float[] corners = corners(sk);
            AgentToolResult result = HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"face\"}");
            JsonValue data = data(result);
            assertEquals("bone in the answer", "head", data.getString("bone", null));
            assertEquals("picture in the answer", "in.png", data.getString("imagePath", null));
            assertEquals("warnings", List.of(), result.warnings());
            MeshAttachmentModel mesh = (MeshAttachmentModel) sk.findSlot("face").activeAttachment;
            assertEquals("picture of the mesh", "in.png", mesh.imagePath);
            // The oval of the picture is 42 x 30 pixels in the middle of 48 x 36.
            float minU = 1, maxU = 0, minV = 1, maxV = 0;
            for (int i = 0; i < mesh.regionUvs.size; i += 2) {
                minU = Math.min(minU, mesh.regionUvs.get(i));
                maxU = Math.max(maxU, mesh.regionUvs.get(i));
                minV = Math.min(minV, mesh.regionUvs.get(i + 1));
                maxV = Math.max(maxV, mesh.regionUvs.get(i + 1));
            }
            float width = (maxU - minU) * 47, height = (maxV - minV) * 35;
            assertTrue("the mesh is as wide as the oval: " + width, width >= 41 && width <= 44);
            assertTrue("the mesh is as high as the oval: " + height, height >= 29 && height <= 32);
            float[] vertices = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).meshVertices(mesh.slot, mesh);
            float x = 0, y = 0;
            for (int i = 0; i < 8; i += 2) {
                x += corners[i] / 4;
                y += corners[i + 1] / 4;
            }
            for (int i = 0; i < vertices.length; i += 2) {
                double off = Math.hypot(vertices[i] - x, vertices[i + 1] - y);
                assertTrue("a vertex is " + off + " from the middle of the old image", off <= 30);
            }
        });
    }

    @Test(timeout = 60000)
    public void aMeshWarnsAboutSpecksAndNeedsMoreThanALine() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            BufferedImage image = new BufferedImage(48, 36, BufferedImage.TYPE_INT_ARGB);
            fill(image, 2, 2, 24, 30);
            fill(image, 32, 4, 3, 4); // 12 pixels are not a speck
            ImageIO.write(image, "PNG", ws.resolve("art/in.png").toFile());
            assertEquals("warnings without specks", List.of(),
                    HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"face\"}").warnings());
            fill(image, 40, 20, 5, 2);
            fill(image, 40, 30, 1, 1);
            ImageIO.write(image, "PNG", ws.resolve("art/in.png").toFile());
            List<String> warnings = HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"face\"}").warnings();
            assertEquals("warnings about specks: " + warnings, 1, warnings.size());
            assertTrue("the warning has their number: " + warnings, warnings.getFirst().startsWith("2 specks"));

            Object shown = skeleton(session).findSlot("face").activeAttachment;
            BufferedImage line = new BufferedImage(48, 36, BufferedImage.TYPE_INT_ARGB);
            fill(line, 20, 3, 1, 30);
            ImageIO.write(line, "PNG", ws.resolve("art/in.png").toFile());
            assertFalse("a line of one pixel fails", invoke(session, "mesh.generate_smart_mesh", "{\"slot\":\"face\"}").ok());
            assertTrue("the slot shows what it did", shown == skeleton(session).findSlot("face").activeAttachment);
        });
    }

    @Test(timeout = 60000)
    public void aFileThatIsNoPictureMakesNoMesh() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            SkeletonModel sk = skeleton(session);
            Object shown = sk.findSlot("face").activeAttachment;
            Files.writeString(ws.resolve("art/text.png"), "This is not a picture.");
            for (String slot : List.of("extra", "face")) {
                AgentToolResult result = invoke(session, "mesh.generate_smart_mesh", "{\"slot\":\"" + slot + "\",\"imagePath\":\"art/text.png\"}");
                assertFalse("the call fails for " + slot, result.ok());
                assertTrue("the error names the file: " + result.error(), result.error().contains("art/text.png"));
                assertEquals("slots after " + slot, 1, sk.slots.size);
                assertEquals("attachments after " + slot, 1, sk.attachments.size);
                assertTrue("the face shows what it did", shown == sk.findSlot("face").activeAttachment);
            }
        });
    }

    // ------------------------------------------------------------------ deform.sculpt_and_glue

    /** Where a mesh is shown, after checking that its vertices, which are relative to the slot's bone, are there too. */
    private static float[] shown(String what, SkeletonModel sk, String name) {
        SlotModel slot = sk.findSlot(name);
        MeshAttachmentModel mesh = (MeshAttachmentModel) slot.activeAttachment;
        assertTrue(what + ": " + name + " has more than one bone", mesh.weights.bones.size > 1);
        float[] shown = new PosedSlot(sk).mesh(slot, mesh);
        float[] vertices = mesh.vertices.toArray();
        BoneWorldMatrix.transform(new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(slot.bone), vertices);
        double off = largestMove(vertices, shown);
        assertTrue(what + ": " + name + " is shown " + off + " off its vertices", off <= TOLERANCE);
        return shown;
    }

    @Test(timeout = 60000)
    public void aSculptedMeshIsShownSculpted() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            SkeletonModel sk = skeleton(session);
            HeadTurnScenes.call(session, "import.image_attachment",
                    "{\"slot\":\"mask\",\"bone\":\"head\",\"imagePath\":\"art/in.png\",\"width\":48,\"height\":36}");
            for (String slot : List.of("face", "mask")) {
                HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"" + slot + "\"}");
                HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"" + slot + "\"}");
            }
            float[] face = shown("before", sk, "face");
            float[] mask = shown("before", sk, "mask");
            MeshAttachmentModel mesh = (MeshAttachmentModel) sk.findSlot("face").activeAttachment;
            String at = "\"cx\":" + mesh.vertices.get(0) + ",\"cy\":" + mesh.vertices.get(1);
            HeadTurnScenes.call(session, "deform.sculpt_and_glue",
                    "{\"slot\":\"face\",\"mode\":\"GRAB\"," + at + ",\"dx\":6,\"dy\":-4,\"radius\":15,\"strength\":1}");
            double moved = largestMove(face, shown("sculpted", sk, "face"));
            assertTrue("the brush moved the face by " + moved, moved > 3);
            assertTrue("the brush leaves the mask alone", largestMove(mask, shown("sculpted", sk, "mask")) == 0);

            float[] sculpted = shown("sculpted", sk, "face");
            HeadTurnScenes.call(session, "deform.sculpt_and_glue",
                    "{\"slot\":\"face\",\"mode\":\"GRAB\"," + at + ",\"strength\":0,\"glueTargetSlot\":\"mask\",\"glueMaxDist\":10}");
            assertTrue("the seam pulls the face", largestMove(sculpted, shown("glued", sk, "face")) > 1);
            assertTrue("the seam pulls the mask", largestMove(mask, shown("glued", sk, "mask")) > 1);
        });
    }

    // ------------------------------------------------------------------ weights.auto_bind

    private static List<String> boundTo(AgentSession session, String bones, String... unknown) {
        AgentToolResult result = HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"face\"" + bones + "}");
        assertEquals("warnings for " + bones + ": " + result.warnings(), unknown.length, result.warnings().size());
        for (int i = 0; i < unknown.length; i++) {
            assertTrue("the warning names " + unknown[i] + ": " + result.warnings(), result.warnings().get(i).contains(unknown[i]));
        }
        List<String> names = new ArrayList<>();
        for (BoneModel bone : ((MeshAttachmentModel) skeleton(session).findSlot("face").activeAttachment).weights.bones) names.add(bone.name);
        return names;
    }

    @Test(timeout = 60000)
    public void aMeshIsBoundToTheBonesThatAreNamed() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"face\"}");
            assertEquals("length of the root", 0.0f, skeleton(session).findBone("root").length);
            assertEquals("no bones named", List.of("body", "head", "hat"), boundTo(session, ""));
            assertEquals("with the root", List.of("root", "head"), boundTo(session, ",\"bones\":[\"root\",\"head\"]"));
            assertEquals("with a bone that is missing", List.of("head"), boundTo(session, ",\"bones\":[\"nowhere\",\"head\"]", "nowhere"));
        });
    }

    // ------------------------------------------------------------------ small pictures

    @Test(timeout = 60000)
    public void aWarpLiesInTheMiddleOfASmallPicture() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            HeadTurnScenes.call(session, "import.image_attachment",
                    "{\"slot\":\"dot\",\"bone\":\"head\",\"imagePath\":\"art/in.png\",\"width\":10,\"height\":10}");
            HeadTurnScenes.call(session, "deform.create_warp", "{\"id\":\"small\",\"slot\":\"dot\"}");
            SlotModel slot = skeleton(session).findSlot("dot");
            float[] corners = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).regionCorners(slot, (RegionAttachmentModel) slot.activeAttachment);
            WarpDeformer warp = WarpDeformerManager.get("small");
            assertTrue("the lattice is larger than the picture", warp.restWidth >= 16 && warp.restHeight >= 16);
            double x = (corners[0] + corners[4]) / 2 - (warp.restX + warp.restWidth / 2);
            double y = (corners[1] + corners[5]) / 2 - (warp.restY + warp.restHeight / 2);
            assertTrue("the lattice is off the middle by " + x + ", " + y, Math.hypot(x, y) <= TOLERANCE);
        });
    }
}
