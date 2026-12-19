package com.ownProject.rigflow.editor.autorig;

import com.ownProject.rigflow.editor.deform.WarpDeformer;
import com.ownProject.rigflow.editor.live.StagePostProcessConfig;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.physics.SpringPhysicsManager;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.editor.viewport.StagePostProcessPass;
import com.ownProject.rigflow.editor.viewport.WarpCanvasOverlay;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertNotNull;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for live loop, auto-rig templates, and driven keys:
 * SmartMeshRemesher alpha-to-Delaunay mesh, AutoRigTemplateEngine (5 templates + KO/EN auto-binding),
 * AutoWeightEngine top-4 normalized capsule weights, DrivenKeyEngine curve evaluation & JSON,
 * and WarpCanvasOverlay / StagePostProcessPass zero-cost defaults & hit-testing.
 */
public final class LiveLoopAutoRigAndDrivenKeysTest {

    @Test(timeout = 120000)
    public void smartMeshRemesherExtractsAlphaHullAndDelaunayTriangles() {
        int w = 40, h = 40;
        int[] argb = new int[w * h];
        // Draw opaque circle in the middle
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double dist = Math.hypot(x - 19.5, y - 19.5);
                if (dist <= 15.0) {
                    argb[y * w + x] = 0xFF38BDF8;
                }
            }
        }
        SmartMeshRemesher.MeshGeometry geom = SmartMeshRemesher.generateFromArgb(argb, w, h, 128, 1.5f, 8);
        assertTrue("contour hull has >= 6 vertices", geom.hullVertexCount() >= 6);
        assertTrue("interior vertices seeded", geom.verticesXY().length / 2 > geom.hullVertexCount());
        assertTrue("valid Delaunay triangles generated", geom.triangles().length >= 12 && geom.triangles().length % 3 == 0);
        assertEquals("UV count matches vertex count", geom.verticesXY().length, geom.regionUvs().length);
    }

    @Test(timeout = 120000)
    public void autoRigTemplateEngineSupportsKoreanAndEnglishSlotBindingAndVtuberInit() throws Exception {
        TestFixtures.headless(() -> {
            SpringPhysicsManager.clear();
            PuppetRigManager.clear();
            Project p = new Project();
            SkeletonModel sk = new SkeletonModel();
            sk.project = p;
            sk.name = "VtuberModel";

            String[] layerNames = { "앞머리", "머리", "왼쪽눈", "입", "뒷머리", "torso_base" };
            for (String n : layerNames) {
                SlotModel s = new SlotModel();
                s.skeleton = sk;
                s.name = n;
                sk.slots.add(s);
            }

            AutoRigTemplateEngine.RigReport rep = AutoRigTemplateEngine.applyTemplate(
                    sk, AutoRigTemplateEngine.Template.VTUBER_BUST_25D, 500.0f, true, true);
            assertTrue("created VTuber bones", rep.bonesCreated() >= 10);
            assertEquals("all 6 KO/EN slots bound", 6, rep.slotsBound());
            assertTrue("attached hair physics chains", rep.physicsChainsAdded() >= 2);
            assertTrue("initialized 16 VTuber params", rep.vtuberParamsInitialized());
            assertEquals("앞머리 bound to hair_front", "hair_front", sk.slots.get(0).bone.name);
            assertEquals("왼쪽눈 bound to eye_L", "eye_L", sk.slots.get(2).bone.name);
            assertEquals("입 bound to mouth", "mouth", sk.slots.get(3).bone.name);
            assertEquals("torso_base bound to torso", "torso", sk.slots.get(5).bone.name);
            SpringPhysicsManager.clear();
            PuppetRigManager.clear();
            return null;
        });
    }

    @Test(timeout = 120000)
    public void autoWeightEngineComputesNormalizedTop4CapsuleWeights() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = new SkeletonModel();
            BoneModel b1 = new BoneModel(); b1.skeleton = sk; b1.name = "lower"; b1.setupX = 0; b1.setupY = 0; b1.length = 50;
            BoneModel b2 = new BoneModel(); b2.skeleton = sk; b2.name = "upper"; b2.setupX = 50; b2.setupY = 0; b2.length = 50;
            BoneModel b3 = new BoneModel(); b3.skeleton = sk; b3.name = "tip"; b3.setupX = 100; b3.setupY = 0; b3.length = 50;

            MeshAttachmentModel mesh = new MeshAttachmentModel();
            mesh.vertices.addAll(10, 0, 50, 5, 130, 0);
            int bound = AutoWeightEngine.bindAutomaticWeights(mesh, List.of(b1, b2, b3), 2.5f, 4);
            assertEquals("weighted all 3 vertices", 3, bound);
            assertTrue("mesh marked weighted", mesh.weighted && mesh.weights != null);
            for (int v = 0; v < 3; v++) {
                float sum = 0.0f;
                var fi = mesh.weights.weights.get(v).floatItems;
                for (int b = 0; b < fi.size; b++) sum += fi.get(b);
                assertTrue("vertex " + v + " weights sum to 1.0", Math.abs(sum - 1.0f) < 1.0E-4f);
            }
            assertTrue("vertex near bone 0 favors lower",
                    mesh.weights.weights.get(0).floatItems.get(0) > mesh.weights.weights.get(0).floatItems.get(2));
            assertTrue("vertex near bone 2 favors tip",
                    mesh.weights.weights.get(2).floatItems.get(2) > mesh.weights.weights.get(2).floatItems.get(0));
            return null;
        });
    }

    @Test(timeout = 120000)
    public void drivenKeyEngineEvaluatesAppliesAndRoundTripsJson() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel sk = new SkeletonModel();
            BoneModel arm = new BoneModel(); arm.skeleton = sk; arm.name = "arm"; arm.animateRotation = 45.0f;
            BoneModel pad = new BoneModel(); pad.skeleton = sk; pad.name = "shoulder_pad"; pad.setupY = 10.0f;
            sk.bones.addAll(arm, pad);

            DrivenKeyEngine engine = new DrivenKeyEngine();
            engine.addOrUpdate(new DrivenKeyEngine.DrivenKeyRule(
                    "pad_lift", "arm", DrivenKeyEngine.Property.ROTATION, false,
                    "shoulder_pad", DrivenKeyEngine.Property.TRANSLATE_Y, true, true,
                    List.of(new DrivenKeyEngine.CurvePoint(0.0f, 0.0f), new DrivenKeyEngine.CurvePoint(90.0f, 20.0f))));
            int applied = engine.applyToSkeleton(sk);
            assertEquals("1 driven rule applied", 1, applied);
            assertTrue("smoothstep midpoint at 45 deg -> +10 -> y=20", Math.abs(pad.animateY - 20.0f) < 1.0E-3f);

            DrivenKeyEngine restored = DrivenKeyEngine.fromJson(engine.toJson());
            assertEquals("JSON round-trip rule count", 1, restored.all().size());
            assertTrue("restored curve evaluates accurately", Math.abs(restored.all().get(0).evaluate(90.0f) - 20.0f) < 1.0E-3f);
            return null;
        });
    }

    @Test(timeout = 120000)
    public void warpCanvasOverlayAndPostProcessPassMaintainDefaultsAndHitTest() {
        WarpDeformer d = WarpDeformer.createUniform("w1", "Face", "sk", 3, 3, 0, 0, 100, 100, List.of("face"));
        WarpCanvasOverlay.setActiveDeformer(d);
        assertNotNull("active deformer stored", WarpCanvasOverlay.activeDeformer());
        int hit = WarpCanvasOverlay.hitTestControlPoint(d, 50.0f, 50.0f, 10.0f);
        assertEquals("center control point index is 4", 4, hit);
        assertTrue("drag control point updates coordinates", WarpCanvasOverlay.dragControlPoint(d, hit, 60.0f, 55.0f));
        assertEquals("updated x stored", 60.0f, d.controlPoints[hit * 2]);
        WarpCanvasOverlay.clearSelection();

        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        cfg.resetDefaults();
        assertFalse("post-process inactive by default", StagePostProcessPass.isActive());
        assertFalse("bloom inactive by default", StagePostProcessPass.isBloomActive());
        assertFalse("outline inactive by default", StagePostProcessPass.isOutlineActive());
        assertTrue("GLSL shader sources contain main()",
                StagePostProcessPass.VERT_PASSTHROUGH.contains("void main()")
                        && StagePostProcessPass.FRAG_BLOOM_EXTRACT_AND_BLUR.contains("void main()")
                        && StagePostProcessPass.FRAG_SILHOUETTE_OUTLINE.contains("void main()"));
        cfg.enabled = true;
        cfg.bloomEnabled = true;
        assertTrue("bloom activates when explicitly enabled", StagePostProcessPass.isBloomActive());
        cfg.resetDefaults();
    }
}
