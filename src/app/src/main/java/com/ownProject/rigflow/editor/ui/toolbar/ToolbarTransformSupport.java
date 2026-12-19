package com.ownProject.rigflow.editor.ui.toolbar;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.AxisSpace;

/**
 * Shared math helpers for {@link MainToolbar} numeric transform fields and update synchronization.
 */
public final class ToolbarTransformSupport {
    public static final float TRANSLATE_EPSILON = 1.0E-4f;
    public static final float SCALE_EPSILON = 1.0E-4f;
    public static final float ROTATE_EPSILON = 0.001f;
    public static final float SHEAR_EPSILON = 0.001f;

    private ToolbarTransformSupport() {
    }

    public static float wrapShearAngle(float degrees) {
        return degrees - (float)((16384 - (int)(16384.499999999996 - (degrees / 360.0f))) * 360);
    }

    public static float attachmentWorldRotationBase(float boneWorldRotationX, float boneWorldScaleX) {
        return boneWorldScaleX < 0.0f ? 360.0f - boneWorldRotationX : boneWorldRotationX;
    }

    public static float attachmentLocalToWorldRotation(float localRotation, float boneWorldRotationX, float boneWorldScaleX) {
        return localRotation + attachmentWorldRotationBase(boneWorldRotationX, boneWorldScaleX);
    }

    public static float attachmentWorldToLocalRotation(float targetWorldRotation, float boneWorldRotationX, float boneWorldScaleX) {
        return targetWorldRotation - attachmentWorldRotationBase(boneWorldRotationX, boneWorldScaleX);
    }

    public static boolean worldAttachmentRotationsMatch(float displayedPositiveAngle, float candidateLocalRotation, float candidateBoneWorldRotationX, float candidateBoneWorldScaleX, float epsilon) {
        float candidateWorld = EditorGlobals.positiveAngle(attachmentLocalToWorldRotation(candidateLocalRotation, candidateBoneWorldRotationX, candidateBoneWorldScaleX));
        return Math.abs(candidateWorld - displayedPositiveAngle) <= epsilon;
    }

    public static Vector2 computeAxisTranslateTarget(AxisSpace axisSpace, boolean xAxis, float newValue, float currentLocalX, float currentLocalY, float localRotation, float currentWorldX, float currentWorldY, Matrix3 parentWorldMatrix, Vector2 out) {
        if (axisSpace == AxisSpace.world) {
            out.set(xAxis ? newValue : currentWorldX, xAxis ? currentWorldY : newValue);
            if (parentWorldMatrix != null) {
                try {
                    out.mul(new Matrix3(parentWorldMatrix).inv());
                }
                catch (GdxRuntimeException ignored) {
                    // non-invertible bone matrix: keep the world position
                }
            }
            return out;
        }
        if (axisSpace == AxisSpace.local) {
            out.set(currentLocalX, currentLocalY);
            EditorGlobals.rotateVector(out, -localRotation);
            if (xAxis) {
                out.x = newValue;
            } else {
                out.y = newValue;
            }
            EditorGlobals.rotateVector(out, localRotation);
            return out;
        }
        return out.set(xAxis ? newValue : currentLocalX, xAxis ? currentLocalY : newValue);
    }

    public static Vector2 computeVertexTranslateDelta(AxisSpace axisSpace, boolean xAxis, float newValue, float currentX, float currentY, float activeRotation, Vector2 outDelta) {
        if (axisSpace == AxisSpace.local) {
            outDelta.set(currentX, currentY);
            EditorGlobals.rotateVector(outDelta, -activeRotation);
            float baseX = outDelta.x;
            float baseY = outDelta.y;
            outDelta.set(0.0f, 0.0f);
            if (xAxis) {
                if (!EditorGlobals.isEqual(baseX, newValue, TRANSLATE_EPSILON)) {
                    outDelta.x = newValue - baseX;
                }
            } else if (!EditorGlobals.isEqual(baseY, newValue, TRANSLATE_EPSILON)) {
                outDelta.y = newValue - baseY;
            }
            return outDelta;
        }
        outDelta.set(0.0f, 0.0f);
        if (xAxis) {
            if (!EditorGlobals.isEqual(currentX, newValue, TRANSLATE_EPSILON)) {
                outDelta.x = newValue - currentX;
            }
        } else if (!EditorGlobals.isEqual(currentY, newValue, TRANSLATE_EPSILON)) {
            outDelta.y = newValue - currentY;
        }
        return outDelta;
    }

    public static float computeVertexScaleFactor(float currentScale, float inputScale) {
        return !MathUtils.isEqual(currentScale, 0.0f) ? inputScale / currentScale : currentScale;
    }

    public static float computeAxisShearDelta(float oldShearX, float oldShearY, float appliedAxisShear, boolean xAxis) {
        return appliedAxisShear - (xAxis ? oldShearX : oldShearY);
    }
}
