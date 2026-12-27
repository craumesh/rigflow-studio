package org.rigflow.editor.project.io;

import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.PosedSlot;
import org.rigflow.test.Test;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertTrue;

/** Weighted meshes that were saved without the places of their vertices on the bones, as automatic weights once did. */
public final class MissingWeightPositionsTest {
    static final float TOLERANCE = 0.01f;

    /** A project with the mesh "part_mesh" on two turned bones, with automatic weights. */
    static AgentSession session(Path ws) throws Exception {
        BufferedImage image = new BufferedImage(48, 36, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillOval(3, 3, 42, 30);
        g.dispose();
        ImageIO.write(image, "PNG", ws.resolve("in.png").toFile());
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"made\"}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"low\",\"parent\":\"root\",\"x\":5,\"y\":10,\"rotation\":90,\"length\":20}");
        HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"high\",\"parent\":\"low\",\"x\":20,\"rotation\":-30,\"length\":20}");
        HeadTurnScenes.call(session, "slot.upsert", "{\"name\":\"part\",\"bone\":\"low\"}");
        HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"part\",\"imagePath\":\"in.png\"}");
        HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"part\"}");
        return session;
    }

    static MeshAttachmentModel mesh(SkeletonModel sk) {
        return (MeshAttachmentModel) sk.findSlot("part").activeAttachment;
    }

    static float[] vertices(SkeletonModel sk) {
        SlotModel slot = sk.findSlot("part");
        return new PosedSlot(sk).mesh(slot, mesh(sk));
    }

    static void removePositions(SkeletonModel sk) {
        MeshAttachmentModel mesh = mesh(sk);
        assertEquals("bones of the mesh", 2, mesh.weights.bones.size);
        for (WeightedVertexData data : mesh.weights.weights) data.boneLocalPositions.clear();
        assertFalse("the positions are gone", BoneWorldMatrix.hasBoundPositions(mesh.weights, mesh.vertices.size / 2));
    }

    static void assertSame(String what, float[] expected, float[] actual) {
        assertEquals(what + ": coordinates", expected.length, actual.length);
        float off = 0;
        for (int i = 0; i < expected.length; i++) off = Math.max(off, Math.abs(expected[i] - actual[i]));
        assertTrue(what + ": a vertex is off by " + off, off <= TOLERANCE);
    }

    @Test(timeout = 60000)
    public void theyAreFilledInWhenAProjectIsOpened() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = session(ws);
            SkeletonModel sk = session.ensureActiveSkeleton("made");
            float[] front = vertices(sk);
            sk.findBone("high").animateRotation += 50;
            float[] bent = vertices(sk);
            sk.findBone("high").animateRotation -= 50;
            removePositions(sk);
            HeadTurnScenes.call(session, "project.save", "{\"path\":\"made.rigflow\"}");

            AgentSession later = new AgentSession(ws);
            HeadTurnScenes.call(later, "project.open", "{\"path\":\"made.rigflow\"}");
            SkeletonModel opened = later.ensureActiveSkeleton("made");
            MeshAttachmentModel mesh = mesh(opened);
            assertTrue("the opened skeleton is another object", opened != sk);
            assertTrue("every vertex has a position on every bone", BoneWorldMatrix.hasBoundPositions(mesh.weights, mesh.vertices.size / 2));
            assertSame("setup pose", front, vertices(opened));
            // Without positions the mesh would hang on the bone of its slot alone.
            opened.findBone("high").animateRotation += 50;
            assertSame("a bone turned", bent, vertices(opened));
        });
    }
}
