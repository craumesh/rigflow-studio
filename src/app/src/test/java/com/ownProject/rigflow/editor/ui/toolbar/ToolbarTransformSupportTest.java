package com.ownProject.rigflow.editor.ui.toolbar;

import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Unit tests for {@link ToolbarTransformSupport} and regressions for MainToolbar transform bugs.
 */
public class ToolbarTransformSupportTest {
    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= eps);
    }

    @Test
    public void localAxisTranslateYUpdatesBothXAndYWithoutCrossAxisTypo() {
        Vector2 out = new Vector2();

        // Regression for MainToolbar translateY local-axis typo where (!isEqual(model.y, position.x)) skipped model.x update.
        // Attachment at (0, 10) rotated 90 deg -> in local coordinates (10, 0). Setting local Y = -10 gives parent (10, 10).
        // Old code checked !isEqual(model.y=10, target.x=10) == false and left model.x at 0 instead of 10.
        ToolbarTransformSupport.computeAxisTranslateTarget(
            AxisSpace.local,
            false,
            -10.0f,
            0.0f,
            10.0f,
            90.0f,
            0.0f,
            0.0f,
            null,
            out
        );
        assertNear("local translateY target.x updated", 10.0f, out.x, 1.0E-4f);
        assertNear("local translateY target.y updated", 10.0f, out.y, 1.0E-4f);

        // Local translateX keeps local Y unchanged while rotating back to parent space.
        // Parent (3, 10) rotated 90 deg -> local (10, -3). Setting local X = 5 -> (5, -3) -> rotated +90 deg = (3, 5).
        ToolbarTransformSupport.computeAxisTranslateTarget(
            AxisSpace.local,
            true,
            5.0f,
            3.0f,
            10.0f,
            90.0f,
            0.0f,
            0.0f,
            null,
            out
        );
        assertNear("local translateX target.x", 3.0f, out.x, 1.0E-4f);
        assertNear("local translateX target.y", 5.0f, out.y, 1.0E-4f);

        // Parent space updates only the edited axis.
        ToolbarTransformSupport.computeAxisTranslateTarget(AxisSpace.parent, true, 42.0f, 3.0f, 7.0f, 90.0f, 0.0f, 0.0f, null, out);
        assertNear("parent X x", 42.0f, out.x, 1.0E-4f);
        assertNear("parent X y preserved", 7.0f, out.y, 1.0E-4f);
        ToolbarTransformSupport.computeAxisTranslateTarget(AxisSpace.parent, false, -9.0f, 3.0f, 7.0f, 90.0f, 0.0f, 0.0f, null, out);
        assertNear("parent Y x preserved", 3.0f, out.x, 1.0E-4f);
        assertNear("parent Y y", -9.0f, out.y, 1.0E-4f);

        // World space multiplies by inverse of translated + rotated parent matrix.
        Matrix3 parentWorld = new Matrix3().setToTranslation(100.0f, 200.0f).rotate(90.0f);
        ToolbarTransformSupport.computeAxisTranslateTarget(AxisSpace.world, true, 95.0f, 0.0f, 0.0f, 0.0f, 90.0f, 220.0f, parentWorld, out);
        assertNear("world X mapped to parent local x", 20.0f, out.x, 1.0E-4f);
        assertNear("world X mapped to parent local y", 5.0f, out.y, 1.0E-4f);

        // Singular / non-invertible parent matrix keeps the requested world coordinate without throwing.
        Matrix3 singular = new Matrix3().setToScaling(0.0f, 1.0f);
        ToolbarTransformSupport.computeAxisTranslateTarget(AxisSpace.world, false, 77.0f, 0.0f, 0.0f, 0.0f, 15.0f, 30.0f, singular, out);
        assertNear("singular matrix keeps x", 15.0f, out.x, 1.0E-4f);
        assertNear("singular matrix keeps y", 77.0f, out.y, 1.0E-4f);
    }

    @Test
    public void vertexTranslateDeltaSupportsWorldLocalAndParent() {
        Vector2 delta = new Vector2();

        ToolbarTransformSupport.computeVertexTranslateDelta(AxisSpace.world, true, 25.0f, 10.0f, 30.0f, 0.0f, delta);
        assertNear("world vertex X delta.x", 15.0f, delta.x, 1.0E-4f);
        assertNear("world vertex X delta.y", 0.0f, delta.y, 1.0E-4f);

        ToolbarTransformSupport.computeVertexTranslateDelta(AxisSpace.parent, false, 12.0f, 10.0f, 30.0f, 90.0f, delta);
        assertNear("parent vertex Y delta.x", 0.0f, delta.x, 1.0E-4f);
        assertNear("parent vertex Y delta.y", -18.0f, delta.y, 1.0E-4f);

        // Center in bone space at (0, 10), rotated 90 deg -> in local vertex frame at (10, 0).
        // Setting local Y to 6 yields delta (0, 6) in local frame.
        ToolbarTransformSupport.computeVertexTranslateDelta(AxisSpace.local, false, 6.0f, 0.0f, 10.0f, 90.0f, delta);
        assertNear("local vertex Y delta.x", 0.0f, delta.x, 1.0E-4f);
        assertNear("local vertex Y delta.y", 6.0f, delta.y, 1.0E-4f);
    }

    @Test
    public void attachmentWorldRotationRoundTripAndMultiSelectMatch() {
        // Non-reflected bone: local=25, boneWorldRot=45 -> world=70, round-trip recovers 25.
        float worldNormal = ToolbarTransformSupport.attachmentLocalToWorldRotation(25.0f, 45.0f, 1.0f);
        assertNear("normal bone attachment world rotation", 70.0f, worldNormal, 1.0E-4f);
        float backNormal = ToolbarTransformSupport.attachmentWorldToLocalRotation(worldNormal, 45.0f, 1.0f);
        assertNear("normal bone round-trip local rotation", 25.0f, backNormal, 1.0E-4f);

        // Reflected parent bone (worldScaleX < 0): baseRotation = 360 - 30 = 330.
        // Local=15 -> world=345, round-trip recovers 15.
        float worldReflected = ToolbarTransformSupport.attachmentLocalToWorldRotation(15.0f, 30.0f, -1.0f);
        assertNear("reflected bone attachment world rotation", 345.0f, worldReflected, 1.0E-4f);
        float backReflected = ToolbarTransformSupport.attachmentWorldToLocalRotation(worldReflected, 30.0f, -1.0f);
        assertNear("reflected bone round-trip local rotation", 15.0f, backReflected, 1.0E-4f);

        // Multi-select match regression: previously RegionAttachment used `- worldRotationX` and wrong reflection formula.
        float displayed = EditorGlobals.positiveAngle(worldNormal); // 70 deg
        assertTrue(
            "matches differently rotated bone reaching same world angle",
            ToolbarTransformSupport.worldAttachmentRotationsMatch(displayed, 10.0f, 60.0f, 1.0f, 1.0E-4f)
        );
        assertTrue(
            "matches reflected bone reaching same world angle (360 - 300 + 10 = 70)",
            ToolbarTransformSupport.worldAttachmentRotationsMatch(displayed, 10.0f, 300.0f, -1.0f, 1.0E-4f)
        );
        assertFalse(
            "mismatches different world angle",
            ToolbarTransformSupport.worldAttachmentRotationsMatch(displayed, 20.0f, 60.0f, 1.0f, 1.0E-4f)
        );
    }

    @Test
    public void shearYDeltaUsesOldShearYNotShearX() {
        // Regression for MainToolbar shearY listener reading getActiveShearX() instead of getActiveShearY().
        float oldShearX = 25.0f;
        float oldShearY = 5.0f;
        assertNear("shearY delta subtracts oldShearY (+7, not -13)", 7.0f, ToolbarTransformSupport.computeAxisShearDelta(oldShearX, oldShearY, 12.0f, false), 1.0E-4f);
        assertNear("shearX delta subtracts oldShearX", 5.0f, ToolbarTransformSupport.computeAxisShearDelta(oldShearX, oldShearY, 30.0f, true), 1.0E-4f);

        assertNear("wrapShearAngle 370 -> 10", 10.0f, ToolbarTransformSupport.wrapShearAngle(370.0f), 1.0E-4f);
        assertNear("wrapShearAngle -200 -> 160", 160.0f, ToolbarTransformSupport.wrapShearAngle(-200.0f), 1.0E-4f);
        assertNear("wrapShearAngle -180 stays -180", -180.0f, ToolbarTransformSupport.wrapShearAngle(-180.0f), 1.0E-4f);

        assertNear("computeVertexScaleFactor ratio", 1.5f, ToolbarTransformSupport.computeVertexScaleFactor(2.0f, 3.0f), 1.0E-4f);
        assertNear("computeVertexScaleFactor zero guard", 0.0f, ToolbarTransformSupport.computeVertexScaleFactor(0.0f, 3.0f), 1.0E-4f);
    }
}
