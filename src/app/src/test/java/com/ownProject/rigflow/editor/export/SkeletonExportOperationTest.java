package com.ownProject.rigflow.editor.export;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Unit tests for {@link SkeletonExportOperation} progress/cancellation tracking and
 * {@link RenameNamedItemDialog#resolveEventRenameTarget}.
 */
public class SkeletonExportOperationTest {
    private static SkeletonExportOperation newTestOperation(RigflowPackerSettings packAtlas, int skeletonCount) {
        Array<SkeletonModel> skeletons = new Array<>();
        for (int i = 0; i < skeletonCount; ++i) {
            skeletons.add(null);
        }
        return new SkeletonExportOperation("/tmp/out", ".json", packAtlas, "attachments", "single", skeletons) {
            @Override
            protected void exportSkeleton(SkeletonModel skeletonModel, FileHandle outputFile, StringBuilder warnings) {
            }
        };
    }

    private static void assertNear(String msg, float expected, float actual, float eps) {
        assertTrue(msg + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= eps);
    }

    @Test
    public void fillProgressWithoutPackAtlasTracksSkeletonCountAndHandlesEmptyList() {
        SkeletonExportOperation emptyOp = newTestOperation(null, 0);
        ExportProgress emptyProgress = new ExportProgress();
        emptyOp.fillProgress(emptyProgress);
        assertTrue("empty export progress is finite", !Float.isNaN(emptyProgress.progress));
        assertNear("empty export progress is 1.0", 1.0f, emptyProgress.progress, 1.0E-5f);
        assertEquals("empty current", 0L, emptyProgress.current);
        assertEquals("empty total", 0L, emptyProgress.total);

        SkeletonExportOperation op = newTestOperation(null, 2);
        ExportProgress progress = new ExportProgress();

        op.fillProgress(progress);
        assertNear("0/2 progress", 0.0f, progress.progress, 1.0E-5f);
        assertEquals("0/2 current", 0L, progress.current);
        assertEquals("0/2 total", 2L, progress.total);

        op.exportedCount = 1;
        op.progressText = "hero";
        op.fillProgress(progress);
        assertNear("1/2 progress", 0.5f, progress.progress, 1.0E-5f);
        assertEquals("1/2 current", 1L, progress.current);
        assertEquals("1/2 total", 2L, progress.total);
        assertEquals("1/2 text", "hero", progress.text);

        op.exportedCount = 2;
        op.progressText = "boss";
        op.fillProgress(progress);
        assertNear("2/2 progress", 1.0f, progress.progress, 1.0E-5f);
        assertEquals("2/2 current", 2L, progress.current);
        assertEquals("2/2 total", 2L, progress.total);
        assertEquals("2/2 text", "boss", progress.text);
    }

    @Test
    public void fillProgressWithPackAtlasWeightsPhasesAndTrackerPropagatesCancel() {
        SkeletonExportOperation op = newTestOperation(new RigflowPackerSettings(), 2);
        ExportProgress progress = new ExportProgress();

        op.exportedCount = 1;
        op.progressText = "hero";
        op.fillProgress(progress);
        assertNear("skeleton phase 1/2 weighted 0.33", 0.165f, progress.progress, 1.0E-5f);
        assertEquals("skeleton phase current", 1L, progress.current);
        assertEquals("skeleton phase total", 2L, progress.total);

        op.exportedCount = 2;
        SkeletonExportOperation.PackingProgressTracker tracker = new SkeletonExportOperation.PackingProgressTracker(op);
        tracker.count = 3;
        tracker.total = 6;
        tracker.start(1.0f);
        tracker.setMessage("page0");
        tracker.update(3, 6);

        op.fillProgress(progress);
        assertNear("packing phase total progress = 0.33 + 0.67 * 0.5", 0.665f, progress.progress, 1.0E-5f);
        assertEquals("packing current uses tracker count", 3L, progress.current);
        assertEquals("packing total uses tracker total", 6L, progress.total);
        assertEquals("packing text prefixes message", "Packing: page0", progress.text);

        assertFalse("not cancelled initially", tracker.isCancelled());
        op.cancel();
        assertTrue("tracker sees operation cancellation", tracker.isCancelled());
    }

    @Test
    public void resolveEventRenameTargetPrefersSelectedEventInAnimateMode() {
        EventModel realEvent = new EventModel();
        EventModel panelScratchCopy = new EventModel();

        assertSame("setup mode renames panel event", panelScratchCopy, RenameNamedItemDialog.resolveEventRenameTarget(false, realEvent, panelScratchCopy));
        assertSame("animate mode with selected event renames real event", realEvent, RenameNamedItemDialog.resolveEventRenameTarget(true, realEvent, panelScratchCopy));
        assertSame("animate mode with null selected event falls back to panel event", panelScratchCopy, RenameNamedItemDialog.resolveEventRenameTarget(true, null, panelScratchCopy));
    }
}
