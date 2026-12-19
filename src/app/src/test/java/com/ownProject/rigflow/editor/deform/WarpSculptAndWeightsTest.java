package com.ownProject.rigflow.editor.deform;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertNotNull;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for warp deformers, sculpt brushes, vertex glue, and weights:
 * hierarchical M×N Bilinear/Bicubic Warp Deformers, sculpt brushes, Vertex Glue seam stitching,
 * weight smoothing/sharpening/pruning/mirroring, and perceptual weight heatmap ramp.
 */
public final class WarpSculptAndWeightsTest {

    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected <" + expected + "> +/- " + eps + " but was <" + actual + ">",
                Math.abs(expected - actual) <= eps);
    }

    @Test(timeout = 120000)
    public void warpDeformerIdentityBicubicSubdivisionAndHierarchicalStacking() {
        WarpDeformerManager.clear();
        try {
            WarpDeformer child = WarpDeformer.createUniform(
                    "child", "face_warp", "avatar", 3, 3, 0.0f, 0.0f, 100.0f, 100.0f, List.of("face"));
            float[] pts = { 0.0f, 0.0f, 50.0f, 50.0f, 100.0f, 100.0f, 125.0f, 50.0f };
            float[] orig = pts.clone();

            // Identity at rest for both BILINEAR and CATMULL_ROM_BICUBIC
            child.mode = WarpDeformer.InterpolationMode.BILINEAR;
            child.deformVertices(pts, 0, 4, 2);
            for (int i = 0; i < pts.length; i++) {
                assertNear("bilinear rest identity " + i, orig[i], pts[i], 1.0E-3f);
            }
            child.mode = WarpDeformer.InterpolationMode.CATMULL_ROM_BICUBIC;
            child.deformVertices(pts, 0, 4, 2);
            for (int i = 0; i < pts.length; i++) {
                assertNear("bicubic rest identity " + i, orig[i], pts[i], 1.0E-3f);
            }

            // Bend center knot upward by +20; verify exact knot hit and smooth subdivision preservation.
            child.setControlPoint(1, 1, 50.0f, 70.0f);
            Vector2 out = new Vector2();
            child.evaluate(0.5f, 0.5f, out);
            assertNear("center knot exact X", 50.0f, out.x, 1.0E-3f);
            assertNear("center knot exact Y", 70.0f, out.y, 1.0E-3f);
            child.subdivide(5, 5);
            child.evaluate(0.5f, 0.5f, out);
            assertNear("subdivided center X preserved", 50.0f, out.x, 0.1f);
            assertNear("subdivided center Y preserved", 70.0f, out.y, 0.1f);

            // Hierarchical stacking & cycle rejection
            WarpDeformer parent = WarpDeformer.createUniform(
                    "parent", "head_turn", "avatar", 2, 2, 0.0f, 0.0f, 100.0f, 100.0f, List.of());
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 2; c++) {
                    parent.setControlPoint(c, r, parent.getControlPointX(c, r) + 15.0f, parent.getControlPointY(c, r));
                }
            }
            WarpDeformerManager.addOrUpdate(child);
            WarpDeformerManager.addOrUpdate(parent);
            assertTrue("setParent succeeds", WarpDeformerManager.setParent("child", "parent"));
            assertFalse("cycle parent->child rejected", WarpDeformerManager.setParent("parent", "child"));
            assertEquals("chain has child + parent", 2, WarpDeformerManager.resolveChainForSlot("avatar", "face").size());

            float[] stacked = { 50.0f, 50.0f };
            WarpDeformerManager.applyToSlotVertices("avatar", "face", stacked, 0, 1, 2);
            assertNear("stacked X shifts by parent +15", 65.0f, stacked[0], 0.1f);
            assertNear("stacked Y shifts by child +20", 70.0f, stacked[1], 0.1f);

            String json = WarpDeformerManager.exportJson();
            WarpDeformerManager.clear();
            assertEquals("JSON import count", 2, WarpDeformerManager.importJson(json));
            assertNotNull("restored child", WarpDeformerManager.get("child"));
            assertEquals("restored parent link", "parent", WarpDeformerManager.get("child").parentDeformerId);
        } finally {
            WarpDeformerManager.clear();
        }
    }

    @Test(timeout = 120000)
    public void sculptBrushesGrabInflatePinchSmoothAndSymmetryWork() {
        // 3x3 grid centered at X=0 spanning [-50, 50] x [-50, 50]
        float[] base = {
                -50, -50,  0, -50,  50, -50,
                -50,   0,  0,   0,  50,   0,
                -50,  50,  0,  50,  50,  50
        };
        short[] tris = {
                0, 1, 4, 0, 4, 3, 1, 2, 5, 1, 5, 4,
                3, 4, 7, 3, 7, 6, 4, 5, 8, 4, 8, 7
        };

        // Grab + X symmetry: dragging (-50, 0) right by +10 pulls (+50, 0) left by -10.
        float[] grab = base.clone();
        int hit = SculptBrushEngine.applyStroke(grab, 2, tris, -50.0f, 0.0f, 10.0f, 0.0f,
                new SculptBrushEngine.BrushSettings(SculptBrushEngine.BrushType.GRAB, SculptBrushEngine.FalloffCurve.SMOOTHSTEP, 25.0f, 1.0f, true, 0.0f));
        assertTrue("grab symmetry hits both sides", hit >= 2);
        assertNear("left moved +10", -40.0f, grab[6], 0.01f);
        assertNear("right mirrored -10", 40.0f, grab[10], 0.01f);

        // Inflate expands radial distance outward from center.
        float[] inf = base.clone();
        SculptBrushEngine.applyStroke(inf, 2, tris, 0.0f, 0.0f, 0.0f, 0.0f,
                new SculptBrushEngine.BrushSettings(SculptBrushEngine.BrushType.INFLATE, SculptBrushEngine.FalloffCurve.LINEAR, 75.0f, 1.0f, false, 0.0f));
        assertTrue("right mid vertex inflated outward", inf[10] > 50.0f);

        // Pinch pulls inward without overshooting past center.
        float[] pinch = base.clone();
        SculptBrushEngine.applyStroke(pinch, 2, tris, 0.0f, 0.0f, 0.0f, 0.0f,
                new SculptBrushEngine.BrushSettings(SculptBrushEngine.BrushType.PINCH, SculptBrushEngine.FalloffCurve.GAUSSIAN, 75.0f, 1.0f, false, 0.0f));
        assertTrue("right mid vertex pinched inward without overshoot", pinch[10] > 0.0f && pinch[10] < 50.0f);

        // Smooth relaxes a spiked center vertex back toward neighbor centroid (0,0).
        float[] spike = base.clone();
        spike[8] = 30.0f;
        spike[9] = -25.0f;
        SculptBrushEngine.applyStroke(spike, 2, tris, 30.0f, -25.0f, 0.0f, 0.0f,
                new SculptBrushEngine.BrushSettings(SculptBrushEngine.BrushType.SMOOTH, SculptBrushEngine.FalloffCurve.SMOOTHSTEP, 100.0f, 1.0f, false, 0.0f));
        assertTrue("smooth reduces spike magnitude", Math.hypot(spike[8], spike[9]) < Math.hypot(30.0f, -25.0f));
    }

    @Test(timeout = 120000)
    public void vertexGlueAutoStitchesSeamsAndSolvesWeightedJoin() {
        VertexGlueManager.clear();
        try {
            float[] torso = { 0, 0,  10, 0,  10, 20 };
            float[] arm = { 10.5f, 0.2f,  30, 0,  10.3f, 20.1f };
            List<VertexGlueLink> links = VertexGlueManager.autoGlueSeam("hero", "torso", torso, 2, "arm", arm, 2, 2.0f, 0.5f);
            assertEquals("2 seam vertices auto-glued", 2, links.size());

            // Perturb arm seam vertex and solve midpoint join.
            arm[0] = 20.0f;
            int solved = VertexGlueManager.solveGlue(torso, 2, arm, 2, links);
            assertEquals("2 glue links solved", 2, solved);
            assertNear("seam vertex A X meets midpoint", 15.0f, torso[2], 1.0E-4f);
            assertNear("seam vertex B X meets midpoint", 15.0f, arm[0], 1.0E-4f);

            // Hard snap weightA=1.0
            VertexGlueLink snap = new VertexGlueLink("g1", "hero", "torso", 1, "arm", 0, 1.0f, true);
            torso[2] = 12.0f;
            arm[0] = 40.0f;
            VertexGlueManager.solveGlue(torso, 2, arm, 2, List.of(snap));
            assertNear("hard snap arm matches torso", 12.0f, arm[0], 1.0E-4f);
        } finally {
            VertexGlueManager.clear();
        }
    }

    @Test(timeout = 120000)
    public void weightBrushSmoothSharpenPruneTo4AndMirrorSymmetry() throws Exception {
        WeightVertex wv = new WeightVertex();
        wv.bones = new Array<>();
        wv.weights = new Array<>();
        String[] boneNames = { "torso", "arm_L", "arm_R", "b3", "b4", "b5" };
        for (String name : boneNames) {
            BoneModel b = TestFixtures.allocate(BoneModel.class);
            b.name = name;
            wv.bones.add(b);
        }

        // 2 symmetric vertices: v0 at (-20, 0), v1 at (+20, 0)
        float[] verts = { -20.0f, 0.0f, 20.0f, 0.0f };
        short[] tris = { 0, 1, 0 };

        WeightedVertexData d0 = new WeightedVertexData();
        d0.floatItems.addAll(0.4f, 0.3f, 0.05f, 0.1f, 0.1f, 0.05f);
        WeightedVertexData d1 = new WeightedVertexData();
        d1.floatItems.addAll(1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        wv.weights.add(d0);
        wv.weights.add(d1);

        int pruned = WeightBrushAndSymmetryEngine.pruneToMaxBones(wv, 4);
        assertEquals("v0 pruned from 6 to 4 bones", 1, pruned);
        int activeV0 = 0;
        float sumV0 = 0.0f;
        for (int b = 0; b < 6; b++) {
            float val = d0.floatItems.get(b);
            if (val > 1.0E-6f) activeV0++;
            sumV0 += val;
        }
        assertTrue("v0 has <= 4 active bones", activeV0 <= 4);
        assertNear("v0 renormalized to 1.0", 1.0f, sumV0, 1.0E-4f);

        int mirrored = WeightBrushAndSymmetryEngine.mirrorWeightsAcrossAxis(wv, verts, 0.0f, 1.0f, true);
        assertEquals("1 vertex mirrored L->R", 1, mirrored);
        assertTrue("arm_R on mirrored right vertex receives arm_L influence", d1.floatItems.get(2) > 0.25f);
        assertNear("arm_L cleared on right vertex", 0.0f, d1.floatItems.get(1), 1.0E-4f);

        float beforeDom = d0.floatItems.get(0);
        WeightBrushAndSymmetryEngine.sharpenWeights(wv, verts, -20.0f, 0.0f, 30.0f, 1.0f);
        assertTrue("sharpen amplifies dominant bone weight", d0.floatItems.get(0) > beforeDom);

        float beforeSmooth = d0.floatItems.get(0);
        WeightBrushAndSymmetryEngine.smoothWeights(wv, tris, verts, -20.0f, 0.0f, 30.0f, 1.0f);
        assertTrue("smooth blends toward neighbor", d0.floatItems.get(0) != beforeSmooth);
    }

    @Test(timeout = 120000)
    public void weightHeatmapGradientAndToggleContractsHold() {
        WeightHeatmapOverlay.setEnabled(false);
        assertFalse("heatmap disabled by default", WeightHeatmapOverlay.isEnabled());
        assertTrue("toggle enables heatmap", WeightHeatmapOverlay.toggle());
        assertFalse("toggle disables heatmap", WeightHeatmapOverlay.toggle());

        Color c0 = WeightHeatmapOverlay.heatColor(0.0f, new Color());
        Color cMid = WeightHeatmapOverlay.heatColor(0.5f, new Color());
        Color c1 = WeightHeatmapOverlay.heatColor(1.0f, new Color());
        assertTrue("zero weight is cool slate (b > r)", c0.b > c0.r);
        assertTrue("mid weight is emerald (g > r)", cMid.g > cMid.r);
        assertTrue("max weight is hot rose (r > g)", c1.r > c1.g);
    }
}
