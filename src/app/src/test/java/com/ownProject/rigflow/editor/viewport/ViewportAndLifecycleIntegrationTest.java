package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.deform.SoaDeformBatch;
import com.ownProject.rigflow.editor.deform.WarpDeformer;
import com.ownProject.rigflow.editor.deform.WarpDeformerManager;
import com.ownProject.rigflow.editor.live.StagePostProcessConfig;
import com.ownProject.rigflow.editor.physics.SpringPhysicsConfig;
import com.ownProject.rigflow.editor.physics.SpringPhysicsManager;
import com.ownProject.rigflow.editor.plugin.PluginContext;
import com.ownProject.rigflow.editor.plugin.PluginManager;
import com.ownProject.rigflow.editor.plugin.RigFlowPlugin;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectSidecarStore;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.ownProject.rigflow.test.Assert.*;

public class ViewportAndLifecycleIntegrationTest {

    @Test
    public void warpCanvasOverlayInteractiveDragStartsMovesAndReleasesCleanly() {
        WarpDeformer d = WarpDeformer.createUniform("w_drag", "Drag", "Skel", 3, 3, 0f, 0f, 100f, 100f, List.of("body"));
        try {
            WarpCanvasOverlay.setActiveDeformer(d);
            assertFalse("not dragging initially", WarpCanvasOverlay.isDragging());
            assertFalse("miss outside radius", WarpCanvasOverlay.beginDrag(500f, 500f, 10f));
            assertFalse("still not dragging", WarpCanvasOverlay.isDragging());

            // Control point (1,1) is at (50, 50)
            assertTrue("hit center control point", WarpCanvasOverlay.beginDrag(52f, 48f, 10f));
            assertTrue("dragging active", WarpCanvasOverlay.isDragging());
            assertEquals("center index selected", 4, WarpCanvasOverlay.selectedControlIndex());

            assertTrue("updateDrag moves control point", WarpCanvasOverlay.updateDrag(68f, 77f));
            assertTrue("X moved", Math.abs(d.getControlPointX(1, 1) - 68f) < 1e-4f);
            assertTrue("Y moved", Math.abs(d.getControlPointY(1, 1) - 77f) < 1e-4f);

            WarpCanvasOverlay.endDrag();
            assertFalse("drag stopped on release", WarpCanvasOverlay.isDragging());
            assertFalse("updateDrag ignored after release", WarpCanvasOverlay.updateDrag(0f, 0f));
            assertTrue("position preserved", Math.abs(d.getControlPointX(1, 1) - 68f) < 1e-4f);
        } finally {
            WarpCanvasOverlay.clearSelection();
        }
    }

    @Test
    public void stagePostProcessPassStaysZeroCostWhenDisabledAndResetsCleanly() {
        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        try {
            cfg.resetDefaults();
            StagePostProcessPass.dispose();
            assertFalse("disabled by default", StagePostProcessPass.isActive());
            assertFalse("beginCapture no-op when disabled", StagePostProcessPass.beginCapture(1280, 720));
            assertFalse("zero GPU resources allocated", StagePostProcessPass.hasAllocatedGpuResources());

            cfg.enabled = true;
            cfg.bloomEnabled = true;
            cfg.outlineEnabled = true;
            assertTrue("active when enabled", StagePostProcessPass.isActive());
            assertTrue("bloom active", StagePostProcessPass.isBloomActive());
            assertTrue("outline active", StagePostProcessPass.isOutlineActive());
            assertTrue("sprite batch shader defined", StagePostProcessPass.VERT_SPRITE_BATCH.contains("u_projTrans"));
            // Without GL context in unit tests, beginCapture must fail safely without throwing
            assertFalse("safe false without GL context", StagePostProcessPass.beginCapture(640, 480));
            StagePostProcessPass.endAndComposite(640, 480);
            StagePostProcessPass.dispose();
            assertFalse("cleanly disposed", StagePostProcessPass.hasAllocatedGpuResources());
        } finally {
            cfg.resetDefaults();
            StagePostProcessPass.dispose();
        }
    }

    @Test
    public void warpDeformerManagerUsesSoaHotPathMatchingScalarDeformVertices() {
        WarpDeformerManager.clear();
        try {
            WarpDeformer parent = WarpDeformer.createUniform("wp", "Parent", "Hero", 3, 3, -50f, -50f, 100f, 100f, List.of("cape"));
            parent.setControlPoint(2, 2, 65f, 70f);
            WarpDeformer child = WarpDeformer.createUniform("wc", "Child", "Hero", 3, 3, -50f, -50f, 100f, 100f, List.of("cape"));
            child.parentDeformerId = "wp";
            child.setControlPoint(1, 1, 12f, -15f);
            WarpDeformerManager.addOrUpdate(parent);
            WarpDeformerManager.addOrUpdate(child);

            int count = 80; // forces scratch buffer growth beyond initial 64
            float[] soaVerts = new float[count * 4];
            float[] scalarVerts = new float[count * 4];
            for (int i = 0; i < count; i++) {
                float x = -45f + (i % 10) * 10f;
                float y = -45f + (i / 10) * 12f;
                soaVerts[i * 4] = scalarVerts[i * 4] = x;
                soaVerts[i * 4 + 1] = scalarVerts[i * 4 + 1] = y;
                soaVerts[i * 4 + 2] = scalarVerts[i * 4 + 2] = 0.5f;
                soaVerts[i * 4 + 3] = scalarVerts[i * 4 + 3] = 0.25f;
            }

            WarpDeformerManager.applyToSlotVertices("Hero", "cape", soaVerts, 0, count, 4);
            parent.deformVertices(scalarVerts, 0, count, 4);
            child.deformVertices(scalarVerts, 0, count, 4);

            float maxErr = 0f;
            for (int i = 0; i < soaVerts.length; i++) {
                maxErr = Math.max(maxErr, Math.abs(soaVerts[i] - scalarVerts[i]));
            }
            assertTrue("SoA hot path matches scalar chain (err=" + maxErr + ")", maxErr < 1.0E-4f);
        } finally {
            WarpDeformerManager.clear();
        }
    }

    @Test
    public void soaRuntimeMeshAttachmentMatchesComputeWorldVerticesForTop4Bones() {
        SkeletonData data = new SkeletonData();
        data.name = "Skel";
        BoneData bd0 = new BoneData(0, "root", null);
        BoneData bd1 = new BoneData(1, "child", bd0);
        bd1.x = 15f;
        bd1.rotation = 30f;
        data.bones.add(bd0, bd1);
        SlotData sd = new SlotData(0, "mesh_slot", bd0);
        data.slots.add(sd);

        Skeleton sk = new Skeleton(data);
        Bone b0 = sk.bones.get(0);
        Bone b1 = sk.bones.get(1);
        b0.a = 1f; b0.b = 0f; b0.c = 0f; b0.d = 1f; b0.worldX = 10f; b0.worldY = -5f;
        b1.a = 0.866f; b1.b = -0.5f; b1.c = 0.5f; b1.d = 0.866f; b1.worldX = 25f; b1.worldY = 12f;

        Slot slot = sk.slots.get(0);
        slot.deform = new FloatArray();

        MeshAttachment mesh = new MeshAttachment("m");
        mesh.worldVerticesLength = 4; // 2 vertices
        mesh.bones = new int[] { 2, 0, 1, 1, 0 };
        mesh.vertices = new float[] {
                10f, 0f, 0.4f,
                2f, 5f, 0.6f,
                -3f, 8f, 1.0f
        };

        float[] ref = new float[6];
        float[] soa = new float[6];
        mesh.computeWorldVertices(slot, 0, 4, ref, 0, 3);
        assertTrue("handled top-4 weighted mesh", SoaDeformBatch.evaluateRuntimeMeshAttachment(mesh, slot, soa, 0, 3));
        for (int i = 0; i < ref.length; i++) {
            assertTrue("vertex match[" + i + "]", Math.abs(ref[i] - soa[i]) < 1.0E-4f);
        }

        // Deform present -> must decline and let caller fall back
        slot.deform.add(1f, 2f);
        assertFalse("declines when slot.deform is non-empty", SoaDeformBatch.evaluateRuntimeMeshAttachment(mesh, slot, soa, 0, 3));
    }

    @Test
    public void projectSwitchIsolationAndPluginShutdownLifecycleHold() throws Exception {
        TestFixtures.headless(() -> {
            ProjectSidecarStore.activateProject(null);
            ProjectSidecarStore.clearAllManagers();
            AtomicBoolean unloaded = new AtomicBoolean(false);
            String pluginId = "test.lifecycle.shutdown";
            try {
                Project p1 = new Project();
                Project p2 = new Project();
                ProjectSidecarStore.activateProject(p1);
                SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                        "s1", "Hair", "Sk", List.of("root"), SpringPhysicsConfig.Preset.HAIR_SILKY));
                assertEquals("p1 owns physics", 1, SpringPhysicsManager.all().size());

                ProjectSidecarStore.activateProject(p2);
                assertEquals("p2 starts isolated", 0, SpringPhysicsManager.all().size());
                ProjectSidecarStore.activateProject(p1);
                assertEquals("p1 restored", 1, SpringPhysicsManager.all().size());

                PluginManager.registerBuiltIn(new RigFlowPlugin() {
                    @Override public String id() { return pluginId; }
                    @Override public String displayName() { return "Shutdown Hook Test"; }
                    @Override public String version() { return "1.0.0"; }
                    @Override public void onLoad(PluginContext context) {}
                    @Override public void onUnload() { unloaded.set(true); }
                });
                PluginManager.unloadAll();
                assertTrue("plugin unloaded cleanly", unloaded.get());
            } finally {
                PluginManager.unloadPlugin(pluginId);
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
            }
            return null;
        });
    }
}
