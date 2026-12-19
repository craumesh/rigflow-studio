package com.ownProject.rigflow.editor.puppet;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.action.ActionContextFlags;
import com.ownProject.rigflow.editor.deform.WarpDeformer;
import com.ownProject.rigflow.editor.deform.WarpDeformerManager;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceModeDescriptor;
import com.ownProject.rigflow.test.Test;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertNotNull;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for puppet parameters and 2.5D keyforms:
 * 1D/2D/3D parameter matrix interpolation + extended extrapolation, 4-corner auto-synthesis,
 * horizontal motion reflection, auto-breath/blink, expression crossfades, HSV palette swap,
 * and dynamic Puppet mode registration.
 */
public final class ParameterAndPuppetModeTest {

    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected <" + expected + "> +/- " + eps + " but was <" + actual + ">",
                Math.abs(expected - actual) <= eps);
    }

    @Test(timeout = 120000)
    public void parameterEngineEvaluates1D2D3DAndExtendedInterpolation() {
        // 1D linear + repeat wrap + extended extrapolation
        PuppetParameter spin = new PuppetParameter("ParamSpin", "Spin", "Body", 0.0f, 0.0f, 360.0f, true);
        assertNear("repeat wraps -30 -> 330", 330.0f, spin.clampOrWrap(-30.0f), 1.0E-3f);

        ParameterBinding b1 = new ParameterBinding("b1", ParameterBinding.TargetKind.BONE, "head",
                List.of("P1"), List.of(new float[] { -10.0f, 10.0f }), 0, 0, true);
        b1.setKeyform(new KeyformPose(-10.0f, 0, 0, 0, 0, 0, null), 0);
        b1.setKeyform(new KeyformPose(10.0f, 0, 0, 0, 0, 0, null), 1);
        assertNear("1D midpoint", 0.0f, b1.evaluate(Map.of("P1", 0.0f)).dx(), 1.0E-3f);
        assertNear("1D extended overshoot at +20", 20.0f, b1.evaluate(Map.of("P1", 20.0f)).dx(), 1.0E-3f);

        // 2D bilinear
        ParameterBinding b2 = new ParameterBinding("b2", ParameterBinding.TargetKind.BONE, "head",
                List.of("PX", "PY"), List.of(new float[] { 0.0f, 1.0f }, new float[] { 0.0f, 1.0f }), 0, 0, false);
        b2.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, null), 0, 0);
        b2.setKeyform(new KeyformPose(10, 0, 0, 0, 0, 0, null), 1, 0);
        b2.setKeyform(new KeyformPose(0, 20, 0, 0, 0, 0, null), 0, 1);
        b2.setKeyform(new KeyformPose(10, 20, 0, 0, 0, 0, null), 1, 1);
        KeyformPose mid2 = b2.evaluate(Map.of("PX", 0.5f, "PY", 0.5f));
        assertNear("2D bilinear dx", 5.0f, mid2.dx(), 1.0E-3f);
        assertNear("2D bilinear dy", 10.0f, mid2.dy(), 1.0E-3f);

        // 3D trilinear
        ParameterBinding b3 = new ParameterBinding("b3", ParameterBinding.TargetKind.BONE, "head",
                List.of("X", "Y", "Z"),
                List.of(new float[] { 0.0f, 1.0f }, new float[] { 0.0f, 1.0f }, new float[] { 0.0f, 1.0f }),
                0, 0, false);
        b3.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, null), 0, 0, 0);
        b3.setKeyform(new KeyformPose(8, 0, 0, 0, 0, 0, null), 1, 1, 1);
        assertNear("3D trilinear center (1/8 of corner)", 1.0f, b3.evaluate(Map.of("X", 0.5f, "Y", 0.5f, "Z", 0.5f)).dx(), 1.0E-3f);
    }

    @Test(timeout = 120000)
    public void fourCornerAutoSynthesisAndReflectMotionMatchSuperposition() {
        // 3x3 head grid binding with 2x2 warp deltas
        ParameterBinding head = new ParameterBinding(
                "head_xy",
                ParameterBinding.TargetKind.WARP_DEFORMER,
                "head_warp",
                List.of("ParamAngleX", "ParamAngleY"),
                List.of(new float[] { -30.0f, 0.0f, 30.0f }, new float[] { -30.0f, 0.0f, 30.0f }),
                2, 2, false);
        head.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, new float[8]), 1, 1); // center
        head.setKeyform(new KeyformPose(-12, 0, -5, 0, 0, 0, new float[] { -4, 0, -2, 0, -4, 0, -2, 0 }), 0, 1); // left
        head.setKeyform(new KeyformPose(0, -8, 0, 0, 0, 0, new float[8]), 1, 0); // down
        head.setKeyform(new KeyformPose(0, 10, 0, 0, 0, 0, new float[8]), 1, 2); // up

        int reflected = head.reflectMotionHorizontal(0);
        assertEquals("left reflected to right", 1, reflected);
        KeyformPose right = head.getKeyform(2, 1);
        assertNear("reflected right dx", 12.0f, right.dx(), 1.0E-3f);
        assertNear("reflected right rotation", 5.0f, right.dRotation(), 1.0E-3f);
        // Column 0 (-4) mirrors to column 1 with negated X (+4)
        assertNear("reflected warp col1 row0 X", 4.0f, right.warpDeltaControlPoints()[2], 1.0E-3f);

        int corners = head.synthesizeFourCorners();
        assertEquals("4 diagonal corners synthesized", 4, corners);
        KeyformPose topRight = head.getKeyform(2, 2);
        assertNear("topRight dx matches right", 12.0f, topRight.dx(), 1.0E-3f);
        assertNear("topRight dy matches up", 10.0f, topRight.dy(), 1.0E-3f);
        KeyformPose bottomLeft = head.getKeyform(0, 0);
        assertNear("bottomLeft dx matches left", -12.0f, bottomLeft.dx(), 1.0E-3f);
        assertNear("bottomLeft dy matches down", -8.0f, bottomLeft.dy(), 1.0E-3f);
    }

    @Test(timeout = 120000)
    public void proceduralAutoBreathAndAutoBlinkAdvanceDeterministically() {
        ProceduralPuppetDriver driver = new ProceduralPuppetDriver();
        Map<String, Float> params = new LinkedHashMap<>();
        params.put("ParamBreath", 0.0f);
        params.put("ParamEyeLOpen", 1.0f);
        params.put("ParamEyeROpen", 1.0f);

        assertFalse("driver disabled by default", driver.enabled);
        driver.step(1.0f, params);
        assertNear("disabled driver does not modify breath", 0.0f, params.get("ParamBreath"), 1.0E-5f);

        driver.enabled = true;
        float minBreath = 1.0f;
        float maxBreath = 0.0f;
        float minEye = 1.0f;
        for (int i = 0; i < 300; i++) { // 5s at 60Hz
            driver.step(1.0f / 60.0f, params);
            float b = params.get("ParamBreath");
            float e = params.get("ParamEyeLOpen");
            assertTrue("breath in [0,1]", b >= -1.0E-4f && b <= 1.0001f);
            assertTrue("eye in [0,1]", e >= -1.0E-4f && e <= 1.0001f);
            minBreath = Math.min(minBreath, b);
            maxBreath = Math.max(maxBreath, b);
            minEye = Math.min(minEye, e);
        }
        assertTrue("breath oscillates across full range", maxBreath > 0.9f && minBreath < 0.1f);
        assertTrue("auto-blink closes eye smoothly during 5s window", minEye < 0.1f);
    }

    @Test(timeout = 120000)
    public void expressionCrossfadeAndPaletteSwapHsvTransformWork() {
        ExpressionController ctrl = new ExpressionController();
        ExpressionPreset blush = new ExpressionPreset("blush", "Blush",
                Map.of("ParamCheek", 1.0f), Map.of("cheek_overlay", true), 0.2f, 0.2f);
        ctrl.register(blush);
        ctrl.setExpressionActive("blush", true);
        ctrl.step(0.1f); // 50% weight
        Map<String, Float> params = new LinkedHashMap<>();
        params.put("ParamCheek", 0.0f);
        ctrl.applyToParameters(params);
        assertNear("halfway smoothstep blend == 0.5", 0.5f, params.get("ParamCheek"), 0.01f);
        ctrl.step(0.2f);
        assertTrue("blush slot visible at full weight", Boolean.TRUE.equals(ctrl.resolveSlotVisibility().get("cheek_overlay")));

        ExpressionPreset parsed = ExpressionPreset.fromJson(blush.toJson());
        assertEquals("expression JSON id", "blush", parsed.id());
        assertEquals("expression JSON visibility", Boolean.TRUE, parsed.slotVisibility().get("cheek_overlay"));

        // HSV shift pure red by +120 deg -> pure green
        PaletteSwapProfile swap = new PaletteSwapProfile("alt", "Emerald", "hero", Map.of(), 120.0f, 1.0f, 1.0f);
        Color out = swap.applyToColor(new Color(1.0f, 0.0f, 0.0f, 1.0f), new Color());
        assertTrue("hue +120 shifts red to green", out.g > 0.95f && out.r < 0.05f && out.b < 0.05f);
        PaletteSwapProfile swapBack = PaletteSwapProfile.fromJson(swap.toJson());
        assertNear("palette JSON hueShiftDeg", 120.0f, swapBack.hueShiftDeg(), 1.0E-3f);
    }

    @Test(timeout = 120000)
    public void puppetModeDescriptorAndVtuberPresetLibraryRegisterCleanly() {
        PuppetRigManager.clear();
        WarpDeformerManager.clear();
        try {
            PuppetRigManager.initializeStandardVtuberRig();
            assertEquals("16 standard VTuber parameters", 16, PuppetRigManager.allParameters().size());

            WarpDeformer cage = WarpDeformer.createUniform("cage1", "head", "avatar", 2, 2, 0, 0, 100, 100, List.of("head"));
            WarpDeformerManager.addOrUpdate(cage);
            ParameterBinding binding = new ParameterBinding("b_warp", ParameterBinding.TargetKind.WARP_DEFORMER, "cage1",
                    List.of("ParamAngleX"), List.of(new float[] { -30.0f, 30.0f }), 2, 2, false);
            binding.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, new float[] { -10, 0, -10, 0, -10, 0, -10, 0 }), 0);
            binding.setKeyform(new KeyformPose(0, 0, 0, 0, 0, 0, new float[] { 10, 0, 10, 0, 10, 0, 10, 0 }), 1);
            PuppetRigManager.addBinding(binding);
            PuppetRigManager.setParameterValue("ParamAngleX", 30.0f);
            PuppetRigManager.evaluateAndApply(null);
            assertNear("warp deformer shifted +10 by ParamAngleX", 10.0f, cage.getControlPointX(0, 0), 1.0E-3f);

            String json = PuppetRigManager.exportJson();
            PuppetRigManager.clear();
            int imported = PuppetRigManager.importJson(json);
            assertEquals("16 params + 1 binding imported", 17, imported);

            WorkspaceModeDescriptor mode = new WorkspaceModeDescriptor("puppet", "Puppet", ActionContextFlags.BOTH, false);
            ViewRegistry.registerMode(mode);
            assertNotNull("puppet mode registered", ViewRegistry.findMode("puppet"));
        } finally {
            PuppetRigManager.clear();
            WarpDeformerManager.clear();
            ViewRegistry.unregisterMode("puppet");
        }
    }
}
