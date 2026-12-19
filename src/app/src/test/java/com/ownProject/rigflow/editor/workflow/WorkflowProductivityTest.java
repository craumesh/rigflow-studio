package com.ownProject.rigflow.editor.workflow;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.app.StudioAsync;
import com.ownProject.rigflow.editor.graph.KeyframeSimplifier;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.pose.BonePoseEntry;
import com.ownProject.rigflow.editor.pose.PoseAsset;
import com.ownProject.rigflow.editor.pose.PoseLibraryManager;
import com.ownProject.rigflow.editor.pose.PoseMirrorMapper;
import com.ownProject.rigflow.editor.validation.RigIssue;
import com.ownProject.rigflow.editor.validation.RigValidator;
import com.ownProject.rigflow.editor.viewport.MotionTrailRenderer;
import com.ownProject.rigflow.editor.viewport.MotionTrailSettings;
import com.ownProject.rigflow.editor.viewport.shader.BoneSdfShader;
import com.ownProject.rigflow.test.Test;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless tests for workflow productivity: Motion Trails, Pose Library & Mirror,
 * RDP Keyframe Simplifier, Rig Validator, batched BoneSdfShader, and JDK 25 StudioAsync.
 */
public class WorkflowProductivityTest {

    @Test(timeout = 120000)
    public void motionTrailSettingsAndVelocityHeatWork() {
        boolean prev = MotionTrailSettings.isEnabled();
        try {
            assertFalse("motion trails default disabled for deterministic screenshots", MotionTrailSettings.isEnabled());
            assertTrue("toggle enables motion trails", MotionTrailSettings.toggle());
            assertTrue("isEnabled reflects toggle", MotionTrailSettings.isEnabled());
            assertFalse("second toggle disables motion trails", MotionTrailSettings.toggle());

            MotionTrailSettings.setFramesBefore(999);
            assertEquals("framesBefore clamped to 120", 120, MotionTrailSettings.getFramesBefore());
            MotionTrailSettings.setFramesAfter(-5);
            assertEquals("framesAfter clamped to 1", 1, MotionTrailSettings.getFramesAfter());
            MotionTrailSettings.setSampleStep(0.01f);
            assertTrue("sampleStep clamped to 0.25", Math.abs(MotionTrailSettings.getSampleStep() - 0.25f) < 1e-4f);

            Color slow = MotionTrailRenderer.computeVelocityColor(0.0f, 10.0f, new Color());
            Color fast = MotionTrailRenderer.computeVelocityColor(10.0f, 10.0f, new Color());
            assertTrue("slow color is cool (blue > red)", slow.b > slow.r);
            assertTrue("fast color is warm (red > blue)", fast.r > fast.b);
        } finally {
            MotionTrailSettings.setEnabled(prev);
            MotionTrailSettings.setFramesBefore(15);
            MotionTrailSettings.setFramesAfter(15);
            MotionTrailSettings.setSampleStep(1.0f);
        }
    }

    @Test(timeout = 120000)
    public void poseMirrorMapperAndPoseAssetRoundTrip() {
        assertEquals("arm_L mirrors to arm_R", "arm_R", PoseMirrorMapper.findMirrorName("arm_L"));
        assertEquals("arm_R mirrors to arm_L", "arm_L", PoseMirrorMapper.findMirrorName("arm_R"));
        assertEquals("leg.L mirrors to leg.R", "leg.R", PoseMirrorMapper.findMirrorName("leg.L"));
        assertEquals("hand-l mirrors to hand-r", "hand-r", PoseMirrorMapper.findMirrorName("hand-l"));
        assertEquals("L_shoulder mirrors to R_shoulder", "R_shoulder", PoseMirrorMapper.findMirrorName("L_shoulder"));
        assertEquals("LeftArm mirrors to RightArm", "RightArm", PoseMirrorMapper.findMirrorName("LeftArm"));
        assertEquals("RightFoot mirrors to LeftFoot", "LeftFoot", PoseMirrorMapper.findMirrorName("RightFoot"));
        assertEquals("팔_좌 mirrors to 팔_우", "팔_우", PoseMirrorMapper.findMirrorName("팔_좌"));
        assertNull("center bone torso has no mirror partner", PoseMirrorMapper.findMirrorName("torso"));

        BonePoseEntry a = new BonePoseEntry("head", 0, 0, 170.0f, 1.0f, 1.0f, 0.0f, 0.0f);
        BonePoseEntry b = new BonePoseEntry("head", 10, 20, -170.0f, 1.2f, 0.8f, 2.0f, 4.0f);
        BonePoseEntry mid = a.lerp(b, 0.5f);
        assertTrue("shortest-angle lerp crosses +-180 cleanly", Math.abs(Math.abs(mid.rotation()) - 180.0f) < 0.01f);
        assertTrue("position X lerps to 5", Math.abs(mid.x() - 5.0f) < 0.01f);

        BonePoseEntry mirrored = b.mirrored(true, true);
        assertEquals("mirror negates X", -10.0f, mirrored.x());
        assertEquals("mirror negates rotation", 170.0f, mirrored.rotation());
        assertEquals("mirror negates shearX", -2.0f, mirrored.shearX());

        PoseAsset asset = new PoseAsset("pose-1", "Wave \"Hi\"", "Emotes", 123456L, List.of(a, b));
        String json = asset.toJson();
        PoseAsset parsed = PoseAsset.fromJson(json);
        assertEquals("pose id round-trips", asset.id(), parsed.id());
        assertEquals("pose name with quotes round-trips", asset.name(), parsed.name());
        assertEquals("entry count round-trips", 2, parsed.entries().size());
        assertEquals("entry bone round-trips", "head", parsed.entries().get(1).boneName());

        try {
            PoseLibraryManager.clear();
            PoseLibraryManager.addPose(asset);
            String arrJson = PoseLibraryManager.exportJson();
            PoseLibraryManager.clear();
            assertEquals("cleared library is empty", 0, PoseLibraryManager.allPoses().size());
            assertEquals("imported 1 pose", 1, PoseLibraryManager.importJson(arrJson));
            assertEquals("restored pose id matches", "pose-1", PoseLibraryManager.allPoses().get(0).id());
        } finally {
            PoseLibraryManager.clear();
        }
    }

    @Test(timeout = 120000)
    public void keyframeSimplifierReducesDenseKeysAndPreservesSteppedAndEndpoints() {
        int n = 25;
        float[] times = new float[n];
        float[] lineVals = new float[n];
        boolean[] stepped = new boolean[n];
        for (int i = 0; i < n; i++) {
            times[i] = i;
            lineVals[i] = i * 2.0f; // perfectly collinear
        }
        stepped[12] = true;
        boolean[] lineMask = KeyframeSimplifier.computeKeepMask(times, new float[][]{lineVals}, stepped, 0.1f);
        assertTrue("start kept", lineMask[0]);
        assertTrue("end kept", lineMask[n - 1]);
        assertTrue("stepped cut preserved", lineMask[12]);
        int kept = 0;
        for (boolean k : lineMask) if (k) kept++;
        assertEquals("collinear curve collapses to start + stepped + end", 3, kept);

        float[] sineVals = new float[n];
        for (int i = 0; i < n; i++) {
            sineVals[i] = (float) Math.sin(i * Math.PI / 12.0) * 100.0f;
        }
        boolean[] sineMask = KeyframeSimplifier.computeKeepMask(times, new float[][]{sineVals}, new boolean[n], 5.0f);
        int sineKept = 0;
        for (boolean k : sineMask) if (k) sineKept++;
        assertTrue("sine curve simplifies substantially (>2 and <15): " + sineKept, sineKept > 2 && sineKept < 15);
    }

    @Test(timeout = 120000)
    public void rigValidatorDetectsAndAutoFixesWeightOverloadInvalidSumsAndOrphans() throws Exception {
        SkeletonModel skel = com.ownProject.rigflow.test.TestFixtures.allocate(SkeletonModel.class);
        skel.name = "Hero";
        skel.bones = new Array<>();
        skel.slots = new Array<>();
        skel.attachments = new Array<>();
        skel.animations = new Array<>();

        BoneModel b1 = new BoneModel(); b1.name = "dup"; skel.bones.add(b1);
        BoneModel b2 = new BoneModel(); b2.name = "dup"; skel.bones.add(b2);

        SlotModel usedSlot = new SlotModel(); usedSlot.name = "body"; skel.slots.add(usedSlot);
        SlotModel emptySlot = new SlotModel(); emptySlot.name = "unused"; skel.slots.add(emptySlot);

        MeshAttachmentModel mesh = new MeshAttachmentModel();
        mesh.name = "torso_mesh";
        mesh.slot = usedSlot;
        // 4 vertices: 0,1,2 form a triangle; vertex 3 is orphaned
        mesh.vertices = new FloatArray(new float[]{0, 0, 100, 0, 50, 100, 200, 200});
        mesh.triangles = new ShortArray(new short[]{0, 1, 2});
        mesh.weighted = true;
        WeightVertex wv = new WeightVertex();
        wv.vertexAttachmentModel = mesh;
        for (int i = 0; i < 6; i++) {
            BoneModel wb = new BoneModel();
            wb.name = "w" + i;
            wv.bones.add(wb);
        }
        // Vertex 0: 6 non-zero bone weights summing to 1.4
        WeightedVertexData v0 = new WeightedVertexData();
        v0.floatItems = new FloatArray(new float[]{0.4f, 0.35f, 0.25f, 0.2f, 0.1f, 0.1f});
        // Vertex 1: valid 1-bone weight
        WeightedVertexData v1 = new WeightedVertexData();
        v1.floatItems = new FloatArray(new float[]{1.0f, 0, 0, 0, 0, 0});
        // Vertex 2: zero sum
        WeightedVertexData v2 = new WeightedVertexData();
        v2.floatItems = new FloatArray(new float[]{0, 0, 0, 0, 0, 0});
        // Vertex 3: valid normalized
        WeightedVertexData v3 = new WeightedVertexData();
        v3.floatItems = new FloatArray(new float[]{0.5f, 0.5f, 0, 0, 0, 0});
        wv.weights.addAll(v0, v1, v2, v3);
        mesh.weights = wv;
        skel.attachments.add(mesh);

        List<RigIssue> issues = RigValidator.validate(skel);
        assertTrue("detects duplicate bone ERROR", issues.stream().anyMatch(i -> i.category() == RigIssue.Category.SKELETON && i.severity() == RigIssue.Severity.ERROR));
        assertTrue("detects empty slot INFO", issues.stream().anyMatch(i -> i.category() == RigIssue.Category.SLOTS));
        assertTrue("detects orphan vertex WARNING", issues.stream().anyMatch(i -> i.category() == RigIssue.Category.MESH_TOPOLOGY && i.message().contains("orphan")));
        assertTrue("detects >4 weight influences WARNING", issues.stream().anyMatch(i -> i.category() == RigIssue.Category.MESH_WEIGHTS && i.message().contains("4 bone")));
        assertTrue("detects unnormalized sum ERROR", issues.stream().anyMatch(i -> i.category() == RigIssue.Category.MESH_WEIGHTS && i.severity() == RigIssue.Severity.ERROR));

        int fixed = RigValidator.fixAll(issues);
        assertTrue("at least 2 auto-fixes ran", fixed >= 2);

        List<RigIssue> after = RigValidator.validate(skel);
        assertFalse("zero weight issues remain after auto-fix",
                after.stream().anyMatch(i -> i.category() == RigIssue.Category.MESH_WEIGHTS));
        int nonZeroV0 = 0;
        float sumV0 = 0.0f;
        for (int i = 0; i < v0.floatItems.size; i++) {
            if (v0.floatItems.get(i) > 1e-5f) nonZeroV0++;
            sumV0 += v0.floatItems.get(i);
        }
        assertEquals("vertex 0 pruned to 4 bone influences", 4, nonZeroV0);
        assertTrue("vertex 0 weights sum to 1.0", Math.abs(sumV0 - 1.0f) < 1e-4f);
    }

    @Test(timeout = 120000)
    public void batchedBoneSdfShaderAndVirtualThreadAsyncContractsHold() throws Exception {
        String combined = BoneSdfShader.BATCHED_VERTEX_SHADER + "\n" + BoneSdfShader.BATCHED_FRAGMENT_SHADER;
        String[] req = {
                "a_position", "a_color", "a_texCoord0", "a_sdfParams",
                "u_projTrans", "u_texture", "texture2D(u_texture, v_texCoords)", "gl_FragColor", "sdSegment"
        };
        for (String token : req) {
            assertTrue("batched BoneSdfShader declares " + token, combined.contains(token));
        }
        assertFalse("batched BoneSdfShader avoids fwidth()", combined.contains("fwidth("));

        Boolean ranOnVirtual = StudioAsync.supplyAsync(StudioAsync::isVirtualThread).get(5, TimeUnit.SECONDS);
        assertTrue("StudioAsync executes tasks on JDK 25 virtual threads", Boolean.TRUE.equals(ranOnVirtual));
    }
}
