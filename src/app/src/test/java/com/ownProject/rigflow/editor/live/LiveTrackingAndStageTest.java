package com.ownProject.rigflow.editor.live;

import com.ownProject.rigflow.editor.action.ActionContextFlags;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceModeDescriptor;
import com.ownProject.rigflow.test.Test;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertNotNull;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for live tracking, state machine, stage camera, and post-processing:
 * OSC 1.0 codec + VMC bone/blend mapping, ARKit 52 + MediaPipe JSON + live UDP loopback,
 * AnimationStateMachine transitions/crossfade/exit time/JSON, StageCameraRig + parallax
 * + StagePostProcessConfig defaults, and dynamic Live mode / LiveStudioPanel contracts.
 */
public final class LiveTrackingAndStageTest {

    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected <" + expected + "> +/- " + eps + " but was <" + actual + ">",
                Math.abs(expected - actual) <= eps);
    }

    @Test(timeout = 120000)
    public void oscCodecRoundTripsMessagesBundlesAndDrivesVmcPuppetParams() {
        byte[] boneMsg = OscPacketCodec.encodeMessage(
                "/VMC/Ext/Bone/Pos",
                "Head",
                0.0f, 0.0f, 0.0f,
                // ~20 deg yaw around +Y: qy = sin(10 deg), qw = cos(10 deg)
                0.0f, (float) Math.sin(Math.toRadians(10.0)), 0.0f, (float) Math.cos(Math.toRadians(10.0)));
        byte[] blendMsg = OscPacketCodec.encodeMessage("/VMC/Ext/Blend/Val", "Blink_L", 0.8f);
        byte[] bundle = OscPacketCodec.encodeBundle(1L, List.of(boneMsg, blendMsg));

        List<OscPacketCodec.OscMessage> decoded = OscPacketCodec.decodePacket(bundle, 0, bundle.length);
        assertEquals("bundle contains 2 OSC messages", 2, decoded.size());
        assertEquals("first msg address", "/VMC/Ext/Bone/Pos", decoded.get(0).address());
        assertEquals("bone name", "Head", decoded.get(0).stringArg(0, ""));

        PuppetRigManager.initializeStandardVtuberRig();
        TrackingReceiverBridge rx = new TrackingReceiverBridge();
        rx.smoothingAlpha = 1.0f;
        rx.deadzone = 0.0f;
        assertFalse("receiver starts stopped", rx.isRunning());

        int applied = rx.ingestOscPacket(bundle);
        assertTrue("applied VMC params", applied >= 4);
        assertNear("Head yaw -> ParamAngleX ~20 deg", 20.0f, PuppetRigManager.getParameterValue("ParamAngleX"), 0.5f);
        assertNear("Blink_L 0.8 -> ParamEyeLOpen 0.2", 0.2f, PuppetRigManager.getParameterValue("ParamEyeLOpen"), 0.01f);
        assertEquals("packet count incremented", 1L, rx.packetsReceived());
    }

    @Test(timeout = 120000)
    public void arkit52AndMediaPipeJsonWorkOverLiveUdpLoopback() throws Exception {
        PuppetRigManager.initializeStandardVtuberRig();
        TrackingReceiverBridge rx = new TrackingReceiverBridge();
        rx.smoothingAlpha = 1.0f;
        rx.deadzone = 0.0f;

        String arkitJson = """
                {
                  "blendshapes": {
                    "eyeBlinkRight": 0.9,
                    "jawOpen": 0.75,
                    "mouthSmileLeft": 0.8,
                    "mouthSmileRight": 0.8,
                    "browInnerUp": 0.5,
                    "eyeLookOutRight": 1.0
                  }
                }
                """;
        int arkitApplied = rx.ingestJsonFrame(arkitJson);
        assertTrue("ARKit blendshapes applied", arkitApplied >= 4);
        assertNear("eyeBlinkRight -> ParamEyeROpen 0.1", 0.1f, PuppetRigManager.getParameterValue("ParamEyeROpen"), 0.01f);
        assertNear("jawOpen -> ParamMouthOpenY 0.75", 0.75f, PuppetRigManager.getParameterValue("ParamMouthOpenY"), 0.01f);
        assertNear("smile -> ParamMouthForm 0.8", 0.8f, PuppetRigManager.getParameterValue("ParamMouthForm"), 0.01f);

        int port = rx.startUdp(0);
        assertTrue("ephemeral UDP port bound", port > 0 && rx.isRunning());
        try (DatagramSocket sender = new DatagramSocket()) {
            byte[] payload = "{\"headYaw\":-15.0,\"headPitch\":12.0,\"mouthOpen\":0.4}".getBytes(StandardCharsets.UTF_8);
            sender.send(new DatagramPacket(payload, payload.length, InetAddress.getByName("127.0.0.1"), port));
            long deadline = System.currentTimeMillis() + 3000L;
            while (rx.packetsReceived() < 2L && System.currentTimeMillis() < deadline) {
                Thread.sleep(15L);
            }
        } finally {
            rx.stop();
        }
        assertFalse("receiver stops cleanly", rx.isRunning());
        assertTrue("loopback UDP packet received", rx.packetsReceived() >= 2L);
        assertNear("MediaPipe headYaw -> ParamAngleX", -15.0f, PuppetRigManager.getParameterValue("ParamAngleX"), 0.2f);
        assertNear("MediaPipe headPitch -> ParamAngleY", 12.0f, PuppetRigManager.getParameterValue("ParamAngleY"), 0.2f);
    }

    @Test(timeout = 120000)
    public void stateMachineHandlesTriggersFloatConditionsCrossfadesExitTimeAndJson() {
        AnimationStateMachine sm = new AnimationStateMachine();
        sm.defineParam("speed", AnimationStateMachine.ParamType.FLOAT, 0.0f);
        sm.defineParam("jump", AnimationStateMachine.ParamType.TRIGGER, 0.0f);
        sm.addState(new AnimationStateMachine.StateNode("idle", "idle", true, 1.0f, 1.0f));
        sm.addState(new AnimationStateMachine.StateNode("run", "run", true, 1.0f, 0.8f));
        sm.addState(new AnimationStateMachine.StateNode("jump", "jump", false, 1.0f, 0.5f));
        sm.addTransition(new AnimationStateMachine.StateTransition(
                "idle", "run", 0.2f, false, 1.0f,
                List.of(new AnimationStateMachine.Condition("speed", AnimationStateMachine.CompareOp.GT, 0.5f))));
        sm.addTransition(new AnimationStateMachine.StateTransition(
                "", "jump", 0.1f, false, 1.0f,
                List.of(new AnimationStateMachine.Condition("jump", AnimationStateMachine.CompareOp.TRIGGER, 1.0f))));
        sm.addTransition(new AnimationStateMachine.StateTransition(
                "jump", "idle", 0.2f, true, 1.0f, List.of()));
        sm.setEntryState("idle");
        sm.reset();

        assertEquals("starts in idle", "idle", sm.step(0.1f).activeStateId());

        sm.setFloat("speed", 1.0f);
        AnimationStateMachine.StepSnapshot runSnap = sm.step(0.05f);
        assertEquals("transitions to run", "run", runSnap.activeStateId());
        assertEquals("blend-from previous state", "idle", runSnap.previousStateId());
        assertNear("initial blend alpha is 0", 0.0f, runSnap.blendAlpha(), 1.0E-3f);

        AnimationStateMachine.StepSnapshot midFade = sm.step(0.1f);
        assertNear("mid-crossfade alpha is 0.5", 0.5f, midFade.blendAlpha(), 1.0E-3f);

        sm.fireTrigger("jump");
        assertEquals("any-state trigger enters jump", "jump", sm.step(0.05f).activeStateId());
        sm.step(0.3f);
        assertEquals("stays in jump before exit time", "jump", sm.activeStateId());
        sm.step(0.3f);
        assertEquals("auto-returns to idle at exit time", "idle", sm.activeStateId());

        AnimationStateMachine restored = AnimationStateMachine.fromJson(sm.toJson());
        assertEquals("round-trip state count", 3, restored.states().size());
        assertEquals("round-trip transition count", 3, restored.transitions().size());
        assertEquals("round-trip entry state", "idle", restored.activeStateId());
    }

    @Test(timeout = 120000)
    public void stageCameraRigParallaxShakeAndPostProcessDefaultsHold() {
        StageCameraRig rig = new StageCameraRig();
        rig.setKeyframe(new StageCameraRig.CameraKeyframe(0.0f, 0.0f, 0.0f, 1.0f, 0.0f));
        rig.setKeyframe(new StageCameraRig.CameraKeyframe(1.0f, 100.0f, 50.0f, 2.0f, 10.0f));
        StageCameraRig.CameraSample mid = rig.evaluateAt(0.5f);
        assertNear("midpoint smoothstep x", 50.0f, mid.x(), 0.01f);
        assertNear("midpoint smoothstep zoom", 1.5f, mid.zoom(), 0.01f);

        rig.triggerShake(10.0f, 4.0f);
        assertTrue("shake active", rig.currentShakeIntensity() > 9.0f);
        rig.stepShake(1.0f);
        assertTrue("shake decays exponentially", rig.currentShakeIntensity() < 0.5f);

        StageCameraRig.ParallaxOffset bg = StageCameraRig.computeParallaxOffset(1.0f, 100.0f, 0.0f);
        StageCameraRig.ParallaxOffset fg = StageCameraRig.computeParallaxOffset(-0.5f, 100.0f, 0.0f);
        assertNear("background shifts opposite camera lag", 50.0f, bg.offsetX(), 0.01f);
        assertNear("foreground shifts faster than focal plane", -100.0f, fg.offsetX(), 0.01f);

        StageCameraRig restored = StageCameraRig.fromJson(rig.toJson());
        assertEquals("camera keyframe JSON round-trip", 2, restored.keyframes().size());

        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        cfg.resetDefaults();
        assertFalse("post-process disabled by default", cfg.enabled);
        assertFalse("bloom disabled by default", cfg.bloomEnabled);
        assertFalse("outline disabled by default", cfg.outlineEnabled);
        assertFalse("background override inactive by default", StagePostProcessConfig.isOverrideBackgroundActive());

        cfg.outputMode = StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA;
        assertTrue("transparent override active", StagePostProcessConfig.isOverrideBackgroundActive());
        assertNear("transparent clear alpha is 0", 0.0f, cfg.clearColorForMode().a, 1.0E-4f);
        cfg.resetDefaults();
    }

    @Test(timeout = 120000)
    public void liveModeDescriptorAndOutputCyclingContractsHold() {
        ViewRegistry.registerMode(new WorkspaceModeDescriptor(
                LiveStudioPanel.MODE_ID, "Live", ActionContextFlags.BOTH, false));
        WorkspaceModeDescriptor mode = ViewRegistry.findMode(LiveStudioPanel.MODE_ID);
        assertNotNull("Live mode registered", mode);
        assertEquals("Live mode label", "Live", mode.displayName());

        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        cfg.resetDefaults();
        assertEquals("cycle 1 -> TRANSPARENT_ALPHA",
                StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA, LiveStudioPanel.cycleOutputMode());
        assertEquals("cycle 2 -> CHROMA_GREEN",
                StagePostProcessConfig.OutputMode.CHROMA_GREEN, LiveStudioPanel.cycleOutputMode());
        assertEquals("cycle 3 -> CHROMA_MAGENTA",
                StagePostProcessConfig.OutputMode.CHROMA_MAGENTA, LiveStudioPanel.cycleOutputMode());
        assertEquals("cycle 4 -> NORMAL",
                StagePostProcessConfig.OutputMode.NORMAL, LiveStudioPanel.cycleOutputMode());

        LiveStudioPanel.ensureDefaultPreviewStates();
        assertFalse("default preview states populated", LiveStudioPanel.stateMachine().states().isEmpty());
    }
}
