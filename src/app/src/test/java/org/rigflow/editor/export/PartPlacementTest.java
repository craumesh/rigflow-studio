package org.rigflow.editor.export;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.agent.AgentToolRegistry;
import org.rigflow.editor.agent.AgentToolResult;
import org.rigflow.editor.agent.HeadlessRigPreviewRenderer;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.export.gltf.Gltf2DExporter;
import org.rigflow.editor.export.inochi2d.Inochi2DExporter;
import org.rigflow.editor.live.StagePostProcessConfig;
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
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.editor.puppet.KeyformPose;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.runtime.animation.DeformTimeline;
import org.rigflow.editor.runtime.constraint.TransformMode;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertTrue;

/**
 * Checks that the Inochi2D and glTF exporters and the headless preview put the art where the editor does.
 * Expected positions are worked out here from the bone values, not with {@link BoneWorldMatrix}.
 * Matrices are {@code {a, b, c, d, x, y}} with {@code x' = a*x + b*y + x} and {@code y' = c*x + d*y + y}.
 */
public final class PartPlacementTest {
    private static final String SKELETON = "PlacementRig";
    private static final double MATRIX_TOLERANCE = 0.001;
    private static final double PIXEL_TOLERANCE = 0.05;
    private static final double PREVIEW_TOLERANCE = 1.0;

    private static final int PREVIEW_SIZE = 512;
    private static final float PREVIEW_SCALE = 1.5f;

    private static final double[] ROOT = local(0, 0, 0, 1, 1);
    private static final double[] TORSO = mul(ROOT, local(12, 180, 90, 1, 1));
    private static final double[] HEAD = mul(TORSO, local(230, -15, -65, 1.3, 1.3));

    /** Texture coordinates of the image corners: top left, top right, bottom right, bottom left. */
    private static final float[] CORNER_UVS = { 0, 0, 1, 0, 1, 1, 0, 1 };

    private static final float[] MESH_VERTICES = { -30, -20, 30, -20, 35, 25, -25, 20, 4, 3 };
    private static final float[] MESH_UVS = { 0, 1, 1, 1, 1, 0, 0, 0, 0.5f, 0.45f };
    private static final short[] MESH_TRIANGLES = { 0, 1, 4, 1, 2, 4, 2, 3, 4, 3, 0, 4 };

    // ------------------------------------------------------------------ bone matrices

    @Test(timeout = 20000)
    public void boneWorldMatrixMatchesTheProductOfTheLocalTransforms() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = chain();
            BoneModel torso = sk.bones.get(1);
            BoneModel head = sk.bones.get(2);
            BoneWorldMatrix setup = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
            assertClose("setup root", ROOT, setup.of(sk.bones.first()), MATRIX_TOLERANCE);
            assertClose("setup torso", TORSO, setup.of(torso), MATRIX_TOLERANCE);
            assertClose("setup head", HEAD, setup.of(head), MATRIX_TOLERANCE);

            // The animate values are absolute: the setup values must not be added to them.
            setAnimate(torso, 40, 150, 30, 1, 1);
            setAnimate(head, 100, 20, 45, 0.5f, 2);
            double[] animatedTorso = mul(ROOT, local(40, 150, 30, 1, 1));
            double[] animatedHead = mul(animatedTorso, local(100, 20, 45, 0.5, 2));
            BoneWorldMatrix animate = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
            assertClose("animate torso", animatedTorso, animate.of(torso), MATRIX_TOLERANCE);
            assertClose("animate head", animatedHead, animate.of(head), MATRIX_TOLERANCE);

            for (BoneModel b : sk.bones) b.transformMode = null;
            BoneWorldMatrix withoutMode = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
            assertClose("a null transform mode is normal", HEAD, withoutMode.of(head), MATRIX_TOLERANCE);

            // Bones that are each other's parent: the test's timeout reports an endless loop.
            BoneModel a = bone(sk, "loopA", null, 1, 2, 3, 1, 1);
            BoneModel b = bone(sk, "loopB", a, 4, 5, 6, 1, 1);
            a.parent = b;
            BoneWorldMatrix loop = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
            assertNotNull("matrix of a bone in a parent loop", loop.of(a));
            assertNotNull("matrix of the other bone in the loop", loop.of(b));
        });
    }

    // ------------------------------------------------------------------ Inochi2D

    @Test(timeout = 120000)
    public void inochi2dPutsRegionCornersWhereTheBonesPutThem() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = chain();
            slot(sk, "face", sk.bones.get(2), rotatedRegion());
            JsonValue node = inochiNode(exportInochi(sk), "face");
            float[] corners = byUv(inochiWorldVertices(node), floats(node.get("mesh").get("uvs")));
            assertClose("region corners", expectedRegionCorners(), corners, PIXEL_TOLERANCE);
        });
    }

    @Test(timeout = 120000)
    public void inochi2dPutsTheHeadAboveTheBody() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = skeleton();
            BoneModel root = bone(sk, "root", null, 0, 0, 0, 1, 1);
            slot(sk, "head_art", root, region(0, 700, 0, 1, 1, 100, 100));
            slot(sk, "body_art", root, region(0, 200, 0, 1, 1, 100, 300));
            JsonValue json = exportInochi(sk);
            float headY = translation(inochiNode(json, "head_art"))[1];
            float bodyY = translation(inochiNode(json, "body_art"))[1];
            assertTrue("y points down, so the head (" + headY + ") is less than the body (" + bodyY + ")", headY < bodyY);
        });
    }

    @Test(timeout = 120000)
    public void inochi2dKeepsMeshTopologyAndPlacement() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = chain();
            slot(sk, "face", sk.bones.get(2), mesh());
            JsonValue node = inochiNode(exportInochi(sk), "face");
            JsonValue exported = node.get("mesh");
            assertEquals("vertex count", MESH_VERTICES.length / 2, exported.get("verts").size / 2);
            assertTrue("uvs unchanged", Arrays.equals(MESH_UVS, floats(exported.get("uvs"))));
            assertTrue("indices unchanged", Arrays.equals(MESH_TRIANGLES, exported.get("indices").asShortArray()));
            assertClose("mesh vertices", apply(HEAD, MESH_VERTICES), inochiWorldVertices(node), PIXEL_TOLERANCE);
        });
    }

    @Test(timeout = 120000)
    public void inochi2dFlipsBoneBindingsAndSkipsWarpsWithoutANode() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = chain();
            slot(sk, "face", sk.bones.get(2), rotatedRegion());
            PuppetRigManager.initializeStandardVtuberRig();
            List<float[]> knots = List.of(new float[] { -30, 0, 30 });
            ParameterBinding turn = new ParameterBinding("turn", ParameterBinding.TargetKind.BONE, "head",
                    List.of("ParamAngleX"), knots, 0, 0, false);
            turn.setKeyform(new KeyformPose(0, 5, 10, 0, 0, 0, null), 2);
            PuppetRigManager.addBinding(turn);
            ParameterBinding warp = new ParameterBinding("warp", ParameterBinding.TargetKind.WARP_DEFORMER, "warp_without_node",
                    List.of("ParamAngleX"), knots, 2, 2, false);
            warp.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, new float[] { 1, 1, 1, 1, 1, 1, 1, 1 }), 2);
            PuppetRigManager.addBinding(warp);

            JsonValue json = exportInochi(sk);
            int headNode = inochiNode(json, "face").getInt("uuid");
            JsonValue moveY = null;
            JsonValue rotate = null;
            for (JsonValue param = json.get("param").child; param != null; param = param.next) {
                for (JsonValue b = param.get("bindings").child; b != null; b = b.next) {
                    String name = b.getString("param_name");
                    assertTrue("no deform entry for a warp without a node", !"deform".equals(name));
                    if ("transform.t.y".equals(name)) moveY = b;
                    if ("transform.r.z".equals(name)) rotate = b;
                }
            }
            assertNotNull("transform.t.y binding", moveY);
            assertNotNull("transform.r.z binding", rotate);
            assertEquals("transform.t.y node", headNode, moveY.getInt("node"));
            assertEquals("transform.r.z node", headNode, rotate.getInt("node"));
            assertClose("transform.t.y values", new double[] { 0, 0, -5 }, floats(moveY.get("values").get(0)), 1.0E-5);
            assertClose("transform.r.z values", new double[] { 0, 0, -Math.toRadians(10) },
                    floats(rotate.get("values").get(0)), 1.0E-5);
        });
    }

    @Test(timeout = 120000)
    public void inochi2dLeavesTheHeadTurnOut() throws Exception {
        for (boolean template : new boolean[] { false, true }) {
            String what = template ? "with the template: " : "without a template: ";
            HeadTurnScenes.isolated(ws -> {
                AgentSession session = new AgentSession(ws);
                SkeletonModel sk = HeadTurnScenes.load(session, ws, HeadTurnScenes.SECOND);
                if (template) HeadTurnScenes.call(session, "rig.apply_template", "{\"template\":\"VTUBER_BUST_25D\"}");
                HeadTurnScenes.build(sk, 30);

                String bone = sk.findSlot("넥타이").bone.name;
                ParameterBinding sway = new ParameterBinding("tie_sway", ParameterBinding.TargetKind.BONE, bone,
                        List.of("ParamAngleZ"), List.of(new float[] { -30, 0, 30 }), 0, 0, false);
                sway.setKeyform(new KeyformPose(0, 0, -5, 0, 0, 0, null), 0);
                sway.setKeyform(new KeyformPose(0, 0, 5, 0, 0, 0, null), 2);
                PuppetRigManager.addBinding(sway);
                int before = PuppetRigManager.allBindings().size();
                assertTrue(what + "the head turn has bindings of its own", before > 1);

                JsonValue json = exportInochi(sk);
                List<JsonValue> bindings = new ArrayList<>();
                for (JsonValue param = json.get("param").child; param != null; param = param.next) {
                    for (JsonValue b = param.get("bindings").child; b != null; b = b.next) {
                        assertTrue(what + b.getString("param_name") + " of " + param.getString("name") + " is not on the root node",
                                b.getInt("node") != 1);
                        bindings.add(b);
                    }
                }
                assertEquals(what + "exported bindings", 1, bindings.size());
                JsonValue rotate = bindings.getFirst();
                assertEquals(what + "exported binding", "transform.r.z", rotate.getString("param_name"));
                assertClose(what + "transform.r.z values", new double[] { Math.toRadians(5), 0, -Math.toRadians(5) },
                        floats(rotate.get("values").get(0)), 1.0E-5);
                assertEquals(what + "bindings after the export", before, PuppetRigManager.allBindings().size());
            });
        }
    }

    // ------------------------------------------------------------------ glTF

    @Test(timeout = 120000)
    public void gltfSkinningGivesTheSetupPose() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = chain();
            slot(sk, "face", sk.bones.get(2), rotatedRegion());
            slot(sk, "hair", sk.bones.get(2), mesh());
            assertGltfPlacement(sk, 1.0f, PIXEL_TOLERANCE);
            assertGltfPlacement(sk, 0.01f, 0.001);
        });
    }

    @Test(timeout = 120000)
    public void gltfMorphTargetTurnsWithTheBone() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = skeleton();
            BoneModel turned = bone(sk, "turned", null, 0, 0, 90, 1, 1);
            MeshAttachmentModel mesh = mesh();
            bindTo(mesh, turned);
            slot(sk, "face", turned, mesh);

            int vertexCount = MESH_VERTICES.length / 2;
            float[] last = new float[vertexCount * 2];
            double[] expected = new double[vertexCount * 2];
            for (int v = 0; v < vertexCount; v++) {
                last[v * 2] = 10;
                expected[v * 2 + 1] = 10;
            }
            DeformTimeline timeline = new DeformTimeline(2);
            timeline.slotIndex = 0;
            timeline.setFrame(0, 0.0f, new float[vertexCount * 2]);
            timeline.setFrame(1, 0.5f, last);
            AnimationModel animation = new AnimationModel();
            animation.skeleton = sk;
            animation.name = "push";
            animation.animation.timelines.add(timeline);
            sk.animations.add(animation);

            Gltf gltf = new Gltf(sk, 1.0f);
            JsonValue targets = gltf.primitive(0).get("targets");
            assertNotNull("morph targets", targets);
            assertEquals("morph target count", 1, targets.size);
            float[] offsets = gltf.vec3AsXy(targets.get(0).getInt("POSITION"));
            assertClose("morph target offsets", expected, offsets, PIXEL_TOLERANCE);
        });
    }

    // ------------------------------------------------------------------ headless preview

    @Test(timeout = 120000)
    public void previewDrawsARegionWhereTheBonePutsIt() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = redSquareUnderTorso(ws);
            assertClose("red centroid", toScreen(TORSO, 30, -20), redCentroid(render(sk, ws)), PREVIEW_TOLERANCE);
        });
    }

    @Test(timeout = 120000)
    public void previewUsesTheAnimatePoseAsAbsoluteValues() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = redSquareUnderTorso(ws);
            double[] rest = redCentroid(render(sk, ws));
            sk.bones.get(1).animateX += 30;
            double[] moved = redCentroid(render(sk, ws));
            double[] difference = { moved[0] - rest[0], moved[1] - rest[1] };
            assertClose("centroid movement", new double[] { 30 * PREVIEW_SCALE, 0 }, difference, PREVIEW_TOLERANCE);
        });
    }

    @Test(timeout = 120000)
    public void previewBendsArtWithItsWarpDeformer() throws Exception {
        isolated(ws -> {
            SkeletonModel sk = redSquareUnderTorso(ws);
            double[] rest = redCentroid(render(sk, ws));
            // The square covers x 12..52 and y 190..230 in the world.
            WarpDeformer warp = WarpDeformer.createUniform("warp", "warp", SKELETON, 3, 3,
                    -20, 150, 120, 120, List.of("square"));
            for (int i = 0; i < warp.controlPoints.length; i += 2) {
                warp.controlPoints[i] += 25;
            }
            WarpDeformerManager.addOrUpdate(warp);
            double[] moved = redCentroid(render(sk, ws));
            double[] difference = { moved[0] - rest[0], moved[1] - rest[1] };
            assertClose("centroid movement", new double[] { 25 * PREVIEW_SCALE, 0 }, difference, PREVIEW_TOLERANCE);
        });
    }

    @Test(timeout = 120000)
    public void previewTexturesMeshes() throws Exception {
        isolated(ws -> {
            BufferedImage halves = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 40; y++) {
                for (int x = 0; x < 40; x++) {
                    halves.setRGB(x, y, x < 20 ? 0xFFFF0000 : 0xFF0000FF);
                }
            }
            ImageIO.write(halves, "PNG", ws.resolve("placement-halves.png").toFile());

            SkeletonModel sk = skeleton();
            BoneModel root = bone(sk, "root", null, 0, 0, 0, 1, 1);
            MeshAttachmentModel mesh = new MeshAttachmentModel();
            mesh.name = "halves";
            mesh.imagePath = "placement-halves.png";
            mesh.width = 80;
            mesh.height = 80;
            mesh.vertices.addAll(-40, 140, 40, 140, 40, 60, -40, 60);
            mesh.regionUvs.addAll(CORNER_UVS);
            mesh.triangles.addAll(new short[] { 0, 1, 2, 2, 3, 0 });
            slot(sk, "halves", root, mesh);

            BufferedImage image = render(sk, ws);
            for (int y : new int[] { 70, 100, 130 }) {
                assertPixel("left at y " + y, image, toScreen(ROOT, -20, y), 0xFFFF0000);
                assertPixel("right at y " + y, image, toScreen(ROOT, 20, y), 0xFF0000FF);
            }
        });
    }

    // ------------------------------------------------------------------ agent tools

    @Test(timeout = 120000)
    public void toolsKeepTheAnimatePoseInStepWithTheSetupPose() throws Exception {
        isolated(ws -> {
            AgentSession session = new AgentSession(ws);
            SkeletonModel sk = session.ensureActiveSkeleton(SKELETON);
            invoke(session, "bone.upsert", "{\"name\":\"spine\",\"parent\":\"root\",\"x\":20,\"y\":300,\"rotation\":90}");
            BoneModel spine = sk.findBone("spine");
            assertNotNull("spine created", spine);
            assertClose("spine setup pose", new double[] { 20, 300, 90 },
                    new float[] { spine.setupX, spine.setupY, spine.setupRotation }, 0);
            assertClose("spine animate pose", new double[] { 20, 300, 90 },
                    new float[] { spine.animateX, spine.animateY, spine.animateRotation }, 0);

            BoneModel first = sk.bones.first();
            first.setupRotation = 15;
            first.animateRotation = 15;
            invoke(session, "export.asset", "{\"format\":\"webp_anim\",\"outputPath\":\"sway.webp\"}");
            assertTrue("animation written", Files.size(ws.resolve("sway.webp")) > 0);
            assertClose("first bone rotation after webp_anim", new double[] { 15 },
                    new float[] { first.animateRotation }, 0);
        });
    }

    // ------------------------------------------------------------------ rigs

    private interface Body {
        void run(Path workspace) throws Exception;
    }

    /** Runs the body headless with a temporary folder and empty static managers, and cleans up both afterwards. */
    private static void isolated(Body body) throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-placement");
            try {
                ProjectSidecarStore.clearAllManagers();
                body.run(ws);
            } finally {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                WarpDeformerManager.clear();
                PuppetRigManager.clear();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    private static SkeletonModel skeleton() {
        Project project = new Project();
        SkeletonModel sk = new SkeletonModel();
        sk.project = project;
        sk.name = SKELETON;
        project.skeletons.add(sk);
        return sk;
    }

    /** The bones behind {@link #ROOT}, {@link #TORSO}, and {@link #HEAD}. */
    private static SkeletonModel chain() {
        SkeletonModel sk = skeleton();
        BoneModel root = bone(sk, "root", null, 0, 0, 0, 1, 1);
        BoneModel torso = bone(sk, "torso", root, 12, 180, 90, 1, 1);
        bone(sk, "head", torso, 230, -15, -65, 1.3f, 1.3f);
        return sk;
    }

    private static BoneModel bone(SkeletonModel sk, String name, BoneModel parent,
            float x, float y, float rotation, float scaleX, float scaleY) {
        BoneModel b = new BoneModel();
        b.skeleton = sk;
        b.name = name;
        b.parent = parent;
        b.transformMode = TransformMode.normal;
        b.setupX = x;
        b.setupY = y;
        b.setupRotation = rotation;
        b.setupScaleX = scaleX;
        b.setupScaleY = scaleY;
        setAnimate(b, x, y, rotation, scaleX, scaleY);
        sk.bones.add(b);
        return b;
    }

    private static void setAnimate(BoneModel b, float x, float y, float rotation, float scaleX, float scaleY) {
        b.animateX = x;
        b.animateY = y;
        b.animateRotation = rotation;
        b.animateScaleX = scaleX;
        b.animateScaleY = scaleY;
    }

    private static void slot(SkeletonModel sk, String name, BoneModel bone, AttachmentModel attachment) {
        SlotModel slot = new SlotModel();
        slot.skeleton = sk;
        slot.name = name;
        slot.bone = bone;
        slot.activeAttachment = attachment;
        sk.slots.add(slot);
        sk.drawOrder.add(slot);
    }

    private static RegionAttachmentModel region(float x, float y, float rotation, float scaleX, float scaleY,
            float width, float height) {
        RegionAttachmentModel r = new RegionAttachmentModel();
        r.name = "region";
        r.x = x;
        r.y = y;
        r.rotation = rotation;
        r.scaleX = scaleX;
        r.scaleY = scaleY;
        r.width = width;
        r.height = height;
        return r;
    }

    private static RegionAttachmentModel rotatedRegion() {
        return region(10, -5, 25, 1.2f, 0.8f, 100, 60);
    }

    /** World corners of {@link #rotatedRegion} on the head bone, in {@link #CORNER_UVS} order. */
    private static double[] expectedRegionCorners() {
        double[] matrix = mul(HEAD, local(10, -5, 25, 1.2, 0.8));
        return apply(matrix, new float[] { -50, 30, 50, 30, 50, -30, -50, -30 });
    }

    private static MeshAttachmentModel mesh() {
        MeshAttachmentModel m = new MeshAttachmentModel();
        m.name = "mesh";
        m.width = 70;
        m.height = 45;
        m.vertices.addAll(MESH_VERTICES);
        m.regionUvs.addAll(MESH_UVS);
        m.triangles.addAll(MESH_TRIANGLES);
        return m;
    }

    private static void bindTo(MeshAttachmentModel mesh, BoneModel bone) {
        WeightVertex weights = new WeightVertex();
        weights.vertexAttachmentModel = mesh;
        weights.bones.add(bone);
        for (int i = 0; i < mesh.vertices.size; i += 2) {
            WeightedVertexData data = new WeightedVertexData();
            data.floatItems.add(1.0f);
            data.boneLocalPositions.addAll(mesh.vertices.get(i), mesh.vertices.get(i + 1));
            weights.weights.add(data);
        }
        mesh.weights = weights;
        mesh.weighted = true;
    }

    /** A red 40x40 image at (30, -20) on the torso bone, which is turned by 90 degrees. */
    private static SkeletonModel redSquareUnderTorso(Path ws) throws Exception {
        BufferedImage red = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 40; y++) {
            for (int x = 0; x < 40; x++) {
                red.setRGB(x, y, 0xFFFF0000);
            }
        }
        ImageIO.write(red, "PNG", ws.resolve("placement-red.png").toFile());
        SkeletonModel sk = skeleton();
        BoneModel root = bone(sk, "root", null, 0, 0, 0, 1, 1);
        BoneModel torso = bone(sk, "torso", root, 12, 180, 90, 1, 1);
        RegionAttachmentModel square = region(30, -20, 0, 1, 1, 40, 40);
        square.imagePath = "placement-red.png";
        slot(sk, "square", torso, square);
        return sk;
    }

    // ------------------------------------------------------------------ matrices

    /** Rotation times scale, then translation. */
    private static double[] local(double x, double y, double degrees, double scaleX, double scaleY) {
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        return new double[] { cos * scaleX, -sin * scaleY, sin * scaleX, cos * scaleY, x, y };
    }

    private static double[] mul(double[] p, double[] q) {
        return new double[] {
            p[0] * q[0] + p[1] * q[2], p[0] * q[1] + p[1] * q[3],
            p[2] * q[0] + p[3] * q[2], p[2] * q[1] + p[3] * q[3],
            p[0] * q[4] + p[1] * q[5] + p[4], p[2] * q[4] + p[3] * q[5] + p[5]
        };
    }

    private static double[] apply(double[] m, float[] points) {
        double[] out = new double[points.length];
        for (int i = 0; i < points.length; i += 2) {
            out[i] = m[0] * points[i] + m[1] * points[i + 1] + m[4];
            out[i + 1] = m[2] * points[i] + m[3] * points[i + 1] + m[5];
        }
        return out;
    }

    private static double[] scaled(double[] values, double factor) {
        return Arrays.stream(values).map(v -> v * factor).toArray();
    }

    private static void assertClose(String what, double[] expected, float[] actual, double tolerance) {
        double[] values = new double[actual.length];
        for (int i = 0; i < values.length; i++) values[i] = actual[i];
        assertClose(what, expected, values, tolerance);
    }

    private static void assertClose(String what, double[] expected, double[] actual, double tolerance) {
        boolean close = expected.length == actual.length;
        for (int i = 0; close && i < expected.length; i++) {
            close = Math.abs(expected[i] - actual[i]) <= tolerance;
        }
        assertTrue(what + ": expected " + Arrays.toString(expected) + " within " + tolerance
                + " but was " + Arrays.toString(actual), close);
    }

    // ------------------------------------------------------------------ reading Inochi2D

    private static JsonValue exportInochi(SkeletonModel sk) {
        return new JsonReader().parse(Inochi2DExporter.exportInxJson(sk, "test"));
    }

    private static JsonValue inochiNode(JsonValue json, String name) {
        for (JsonValue n = json.get("nodes").get("children").child; n != null; n = n.next) {
            if (name.equals(n.getString("name"))) return n;
        }
        throw new AssertionError("no Inochi2D node named " + name);
    }

    private static float[] translation(JsonValue node) {
        return floats(node.get("transform").get("trans"));
    }

    /** Vertices of a part in world space with y up again. */
    private static float[] inochiWorldVertices(JsonValue node) {
        float[] t = translation(node);
        float[] verts = floats(node.get("mesh").get("verts"));
        for (int i = 0; i < verts.length; i += 2) {
            verts[i] += t[0];
            verts[i + 1] = -(verts[i + 1] + t[1]);
        }
        return verts;
    }

    private static float[] floats(JsonValue array) {
        return array.asFloatArray();
    }

    /** The vertices at the image corners, in {@link #CORNER_UVS} order. */
    private static float[] byUv(float[] vertices, float[] uvs) {
        float[] out = new float[CORNER_UVS.length];
        for (int corner = 0; corner < out.length; corner += 2) {
            boolean found = false;
            for (int i = 0; i < uvs.length && !found; i += 2) {
                if (uvs[i] == CORNER_UVS[corner] && uvs[i + 1] == CORNER_UVS[corner + 1]) {
                    out[corner] = vertices[i];
                    out[corner + 1] = vertices[i + 1];
                    found = true;
                }
            }
            assertTrue("vertex with uv " + CORNER_UVS[corner] + ", " + CORNER_UVS[corner + 1], found);
        }
        return out;
    }

    // ------------------------------------------------------------------ reading glTF

    /** Expects the region in the first slot and the mesh in the second, both on the head bone. */
    private static void assertGltfPlacement(SkeletonModel sk, float scale, double tolerance) {
        Gltf gltf = new Gltf(sk, scale);
        float[] uvs = gltf.vec2(gltf.primitive(0).get("attributes").getInt("TEXCOORD_0"));
        assertClose("region corners at scale " + scale, scaled(expectedRegionCorners(), scale),
                byUv(gltf.skinnedVertices(0), uvs), tolerance);
        assertClose("mesh vertices at scale " + scale, scaled(apply(HEAD, MESH_VERTICES), scale),
                gltf.skinnedVertices(1), tolerance);
    }

    /** An exported glTF, skinned in its bind pose as a viewer does it. */
    private static final class Gltf {
        private final JsonValue json;
        private final ByteBuffer buffer;

        Gltf(SkeletonModel sk, float scale) {
            this.json = new JsonReader().parse(
                    Gltf2DExporter.exportGltfJson(sk, new Gltf2DExporter.ExportOptions(0.01f, scale, true)));
            String uri = this.json.get("buffers").get(0).getString("uri");
            byte[] bytes = Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1));
            this.buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        }

        JsonValue primitive(int index) {
            return this.json.get("meshes").get(0).get("primitives").get(index);
        }

        private int offset(int accessor) {
            int view = this.json.get("accessors").get(accessor).getInt("bufferView");
            return this.json.get("bufferViews").get(view).getInt("byteOffset");
        }

        private float[] pairs(int accessor, int stride) {
            int count = this.json.get("accessors").get(accessor).getInt("count");
            int start = this.offset(accessor);
            float[] out = new float[count * 2];
            for (int i = 0; i < count; i++) {
                out[i * 2] = this.buffer.getFloat(start + i * stride);
                out[i * 2 + 1] = this.buffer.getFloat(start + i * stride + 4);
            }
            return out;
        }

        float[] vec2(int accessor) {
            return this.pairs(accessor, 8);
        }

        float[] vec3AsXy(int accessor) {
            return this.pairs(accessor, 12);
        }

        private int parentOf(int node) {
            JsonValue nodes = this.json.get("nodes");
            for (int i = 0; i < nodes.size; i++) {
                JsonValue children = nodes.get(i).get("children");
                if (children == null) continue;
                for (int child : children.asIntArray()) {
                    if (child == node) return i;
                }
            }
            return -1;
        }

        private double[] nodeMatrix(int node) {
            double[] world = local(0, 0, 0, 1, 1);
            for (int i = node; i >= 0; i = this.parentOf(i)) {
                JsonValue n = this.json.get("nodes").get(i);
                float[] t = floats(n.get("translation"));
                float[] q = floats(n.get("rotation"));
                float[] s = floats(n.get("scale"));
                double degrees = Math.toDegrees(2 * Math.atan2(q[2], q[3]));
                world = mul(local(t[0], t[1], degrees, s[0], s[1]), world);
            }
            return world;
        }

        private double[] inverseBindMatrix(int joint) {
            int at = this.offset(this.json.get("skins").get(0).getInt("inverseBindMatrices")) + joint * 64;
            return new double[] {
                this.buffer.getFloat(at), this.buffer.getFloat(at + 16),
                this.buffer.getFloat(at + 4), this.buffer.getFloat(at + 20),
                this.buffer.getFloat(at + 48), this.buffer.getFloat(at + 52)
            };
        }

        /** Sum over the joints of weight x node chain x inverse bind matrix x POSITION. */
        double[] skinnedVertices(int primitive) {
            JsonValue attributes = this.primitive(primitive).get("attributes");
            float[] positions = this.vec3AsXy(attributes.getInt("POSITION"));
            int joints = this.offset(attributes.getInt("JOINTS_0"));
            int weights = this.offset(attributes.getInt("WEIGHTS_0"));
            int[] jointNodes = this.json.get("skins").get(0).get("joints").asIntArray();
            double[] out = new double[positions.length];
            for (int v = 0; v < positions.length / 2; v++) {
                float[] position = { positions[v * 2], positions[v * 2 + 1] };
                for (int k = 0; k < 4; k++) {
                    float weight = this.buffer.getFloat(weights + v * 16 + k * 4);
                    if (weight == 0) continue;
                    int joint = this.buffer.getShort(joints + v * 8 + k * 2) & 0xFFFF;
                    double[] skin = mul(this.nodeMatrix(jointNodes[joint]), this.inverseBindMatrix(joint));
                    double[] moved = apply(skin, position);
                    out[v * 2] += weight * moved[0];
                    out[v * 2 + 1] += weight * moved[1];
                }
            }
            return out;
        }

    }

    private static float[] byUv(double[] vertices, float[] uvs) {
        float[] values = new float[vertices.length];
        for (int i = 0; i < values.length; i++) values[i] = (float) vertices[i];
        return byUv(values, uvs);
    }

    // ------------------------------------------------------------------ preview

    /** Renders only the art: no grid, bones, labels, or warp lattice, on a transparent background. */
    private static BufferedImage render(SkeletonModel sk, Path imagesRoot) {
        var base = new HeadlessRigPreviewRenderer.RenderOptions(
                PREVIEW_SIZE, PREVIEW_SIZE, true, false, false, false, PREVIEW_SCALE);
        var options = new HeadlessRigPreviewRenderer.RichRenderOptions(
                base, imagesRoot, true, false, false, StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA);
        return HeadlessRigPreviewRenderer.renderRichToImage(sk, options);
    }

    private static double[] toScreen(double[] bone, float x, float y) {
        double[] world = apply(bone, new float[] { x, y });
        return new double[] {
            PREVIEW_SIZE * 0.5 + world[0] * PREVIEW_SCALE,
            PREVIEW_SIZE * 0.72 - world[1] * PREVIEW_SCALE
        };
    }

    /** The mean of the red pixels' centers. */
    private static double[] redCentroid(BufferedImage image) {
        double sumX = 0;
        double sumY = 0;
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                boolean opaque = (argb >>> 24) > 127;
                boolean red = (argb >> 16 & 255) > 200 && (argb >> 8 & 255) < 60 && (argb & 255) < 60;
                if (opaque && red) {
                    sumX += x + 0.5;
                    sumY += y + 0.5;
                    count++;
                }
            }
        }
        assertTrue("the preview has red pixels", count > 0);
        return new double[] { sumX / count, sumY / count };
    }

    private static void assertPixel(String what, BufferedImage image, double[] at, int expected) {
        int actual = image.getRGB((int) at[0], (int) at[1]);
        assertEquals(what, Integer.toHexString(expected), Integer.toHexString(actual));
    }

    private static void invoke(AgentSession session, String tool, String arguments) {
        AgentToolResult result = AgentToolRegistry.invoke(session, tool, new JsonReader().parse(arguments));
        assertTrue(tool + " ok: " + result.error(), result.ok());
    }
}
