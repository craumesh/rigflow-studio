package com.ownProject.rigflow.editor.tool;

import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Unit tests for Commit 3B consolidated tool helpers ({@link AxisHandleHelper} and {@link AttachmentRotateSupport}).
 */
public class ToolAndWidgetCleanupTest {
    @Test
    public void axisHandleHitTestSelectsNearestAxisWithinRadius() {
        // origin=(10, 20), angleX=0, angleY=90, pixelScale=2.0 -> tips at (64, 20) and (10, 74), radius=30
        assertEquals("hits X axis handle", AxisHandleHelper.Axis.X, AxisHandleHelper.hitTest(64.0f, 25.0f, 10.0f, 20.0f, 0.0f, 90.0f, 2.0f));
        assertEquals("hits Y axis handle", AxisHandleHelper.Axis.Y, AxisHandleHelper.hitTest(5.0f, 70.0f, 10.0f, 20.0f, 0.0f, 90.0f, 2.0f));
        assertEquals("rejects point outside hit radius", AxisHandleHelper.Axis.NONE, AxisHandleHelper.hitTest(100.0f, 100.0f, 10.0f, 20.0f, 0.0f, 90.0f, 2.0f));

        // Exact equidistant point within radius resolves to NONE
        assertEquals("equidistant tie breaks to NONE", AxisHandleHelper.Axis.NONE, AxisHandleHelper.hitTest(37.0f, 20.0f, 10.0f, 20.0f, 0.0f, 0.0f, 1.0f));

        // Rotated X axis (180 degrees -> tip at (10 - 54, 20) = (-44, 20))
        assertEquals("hits rotated X handle", AxisHandleHelper.Axis.X, AxisHandleHelper.hitTest(-40.0f, 24.0f, 10.0f, 20.0f, 180.0f, 90.0f, 2.0f));
    }

    @Test
    public void attachmentRotateSupportComputesDragAndNudgeDeltas() {
        float posDelta = AttachmentRotateSupport.computeDragDelta(15.0f, 15.0f, 0.0f, 0.0f, 10.0f, 0.0f, 0.0f, 10.0f, 1.0f, false);
        assertTrue("positive 90 deg drag delta: " + posDelta, Math.abs(90.0f - posDelta) < 1.0E-4f);

        float reflectedDelta = AttachmentRotateSupport.computeDragDelta(15.0f, 15.0f, 0.0f, 0.0f, 10.0f, 0.0f, 0.0f, 10.0f, -1.0f, false);
        assertTrue("reflected drag delta: " + reflectedDelta, Math.abs(-90.0f - reflectedDelta) < 1.0E-4f);

        float angle37 = (float)Math.toRadians(37.0);
        float snapped = AttachmentRotateSupport.computeDragDelta(
            10.0f,
            5.0f,
            0.0f,
            0.0f,
            10.0f,
            0.0f,
            (float)Math.cos(angle37) * 10.0f,
            (float)Math.sin(angle37) * 10.0f,
            1.0f,
            true
        );
        // 10 + 37 - 0 - 5 = 42 -> 42 - (42 % 15) = 30
        assertTrue("15-degree snap: " + snapped, Math.abs(30.0f - snapped) < 1.0E-3f);

        float angleNeg22 = (float)Math.toRadians(-22.0);
        float negSnapped = AttachmentRotateSupport.computeDragDelta(
            0.0f,
            0.0f,
            0.0f,
            0.0f,
            10.0f,
            0.0f,
            (float)Math.cos(angleNeg22) * 10.0f,
            (float)Math.sin(angleNeg22) * 10.0f,
            1.0f,
            true
        );
        // -22 - (-22 % 15 = -7) = -15
        assertTrue("negative 15-degree snap: " + negSnapped, Math.abs(-15.0f - negSnapped) < 1.0E-3f);

        assertTrue("nudge prioritizes non-zero X negated", Math.abs(-1.5f - AttachmentRotateSupport.nudgeDelta(1.5f, 4.0f)) < 1.0E-6f);
        assertTrue("nudge uses Y when X is zero", Math.abs(4.0f - AttachmentRotateSupport.nudgeDelta(0.0f, 4.0f)) < 1.0E-6f);
        assertTrue("nudge preserves negative Y when X is zero", Math.abs(-2.5f - AttachmentRotateSupport.nudgeDelta(0.0f, -2.5f)) < 1.0E-6f);
    }
}
