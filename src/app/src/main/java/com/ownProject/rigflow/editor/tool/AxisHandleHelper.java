package com.ownProject.rigflow.editor.tool;

/**
 * Hit-testing helper for 2D X/Y transform tool handles.
 */
public final class AxisHandleHelper {
    public static final float HANDLE_LENGTH = 27.0f;
    public static final float HIT_RADIUS = 15.0f;

    public enum Axis {
        NONE,
        X,
        Y
    }

    private AxisHandleHelper() {
    }

    public static Axis hitTest(float worldX, float worldY, float originX, float originY, float angleX, float angleY, float pixelScale) {
        float handleLength = HANDLE_LENGTH * pixelScale;
        float hitRadius = HIT_RADIUS * pixelScale;
        float hitRadiusSq = hitRadius * hitRadius;
        double radX = angleX * Math.PI / 180.0;
        float dxX = worldX - originX - (float)(handleLength * Math.cos(radX));
        float dyX = worldY - originY - (float)(handleLength * Math.sin(radX));
        float distSqX = dxX * dxX + dyX * dyX;
        double radY = angleY * Math.PI / 180.0;
        float dxY = worldX - originX - (float)(handleLength * Math.cos(radY));
        float dyY = worldY - originY - (float)(handleLength * Math.sin(radY));
        float distSqY = dxY * dxY + dyY * dyY;
        if (distSqX <= hitRadiusSq && distSqX < distSqY) {
            return Axis.X;
        }
        if (distSqY <= hitRadiusSq && distSqY < distSqX) {
            return Axis.Y;
        }
        return Axis.NONE;
    }
}
