package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.MathUtils;

/**
 * Shared drag and nudge angle calculation for {@link PointRotateTool} and {@link RegionRotateTool}.
 */
public final class AttachmentRotateSupport {
    private AttachmentRotateSupport() {
    }

    public static float computeDragDelta(float startRotation, float currentRotation, float centerX, float centerY, float dragStartX, float dragStartY, float dragX, float dragY, float reflectionSign, boolean snap15) {
        float startAngle = (float)Math.atan2(dragStartY - centerY, dragStartX - centerX) * MathUtils.radiansToDegrees * reflectionSign;
        float currentAngle = (float)Math.atan2(dragY - centerY, dragX - centerX) * MathUtils.radiansToDegrees * reflectionSign;
        float delta = startRotation + currentAngle - startAngle - currentRotation;
        if (snap15) {
            delta -= delta % 15.0f;
        }
        return delta;
    }

    public static float nudgeDelta(float x, float y) {
        return x != 0.0f ? -x : y;
    }
}
