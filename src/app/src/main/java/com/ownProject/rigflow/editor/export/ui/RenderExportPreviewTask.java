package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

final class RenderExportPreviewTask implements Runnable {
    final ExportImage exportImage;
    final ImageExportOperation imageExportOperation;
    final ExportPreviewPanel exportPreviewPanel;

    RenderExportPreviewTask(ExportPreviewPanel panel, ExportImage settings, ImageExportOperation operation) {
        this.exportPreviewPanel = panel;
        this.exportImage = settings;
        this.imageExportOperation = operation;
    }

    @Override
    public void run() {
        AtomicBoolean cancelled = new AtomicBoolean();
        EditorGlobals.runOnMainThreadAndWait(new Runnable() {
            @Override
            public void run() {
                if (!exportPreviewPanel.hasParent()) {
                    cancelled.set(true);
                } else {
                    if (!exportPreviewPanel.progressBar.hasParent()) {
                        exportPreviewPanel.progressBar.elapsed = 0.2f;
                    }
                    exportPreviewPanel.addActor(exportPreviewPanel.progressBar);
                    exportPreviewPanel.progressBar.removeAction(exportPreviewPanel.progressBarAction);
                    exportPreviewPanel.progressBarAction = Actions.fadeIn(0.1f, Interpolation.fade);
                    exportPreviewPanel.progressBar.addAction(exportPreviewPanel.progressBarAction);
                }
            }
        });
        if (!this.exportPreviewPanel.threadPoolExecutor.getQueue().isEmpty()) {
            return;
        }
        Pixmap pixmap = null;
        boolean failed = false;
        AtomicLong headerBytes = new AtomicLong();
        if (!cancelled.get()) {
            ImageSequenceEncoder imageSequenceEncoder = this.exportPreviewPanel.imageSequenceEncoder;
            if (imageSequenceEncoder != null && imageSequenceEncoder.exportImage.getClass() != this.exportImage.getClass()) {
                StreamUtils.closeQuietly(imageSequenceEncoder);
                imageSequenceEncoder = null;
            }
            if (imageSequenceEncoder == null) {
                this.exportPreviewPanel.imageSequenceEncoder = imageSequenceEncoder = this.exportImage.createEncoder();
            }
            try {
                this.imageExportOperation.runExport(imageSequenceEncoder);
                pixmap = this.imageExportOperation.pixmap;
                headerBytes.set(imageSequenceEncoder.getHeaderSize());
                failed = false;
            }
            catch (Throwable e) {
                EditorGlobals.logError("Export preview could not be generated:\n", e);
                StreamUtils.closeQuietly(imageSequenceEncoder);
                this.exportPreviewPanel.imageSequenceEncoder = null;
                pixmap = null;
                failed = true;
            }
        }
        Pixmap resultPixmap = pixmap;
        boolean hasFailed = failed;
        EditorGlobals.runOnMainThreadAndWait(new Runnable() {
            @Override
            public void run() {
                if (exportPreviewPanel.threadPoolExecutor.getQueue().isEmpty()) {
                    exportPreviewPanel.progressBar.removeAction(exportPreviewPanel.progressBarAction);
                    exportPreviewPanel.progressBarAction = Actions.sequence(Actions.fadeOut(0.3f, Interpolation.fade), Actions.removeActor());
                    exportPreviewPanel.progressBar.addAction(exportPreviewPanel.progressBarAction);
                    if (hasFailed) {
                        exportPreviewPanel.showMessage(EditorGlobals.localize("Error generating preview."));
                        if (exportPreviewPanel.previewTexture != null) {
                            exportPreviewPanel.previewTexture.dispose();
                        }
                        exportPreviewPanel.previewTexture = null;
                    }
                }
                if (exportPreviewPanel.isPreviewAborted) {
                    return;
                }
                if (resultPixmap == null) {
                    return;
                }
                if (!exportPreviewPanel.hasParent()) {
                    return;
                }
                if (cancelled.get()) {
                    return;
                }
                if (exportPreviewPanel.isAwaitingFirstPreview) {
                    exportPreviewPanel.isZoomFitPending = true;
                }
                exportPreviewPanel.isAwaitingFirstPreview = false;
                if (exportPreviewPanel.previewTexture != null) {
                    exportPreviewPanel.previewTexture.dispose();
                }
                exportPreviewPanel.previewTexture = new Texture(resultPixmap);
                long totalBytes = imageExportOperation.outputBytes;
                int frameCount = imageExportOperation.frameCount;
                String sizeText;
                if (frameCount > 1 && !exportImage.hasMultipleOutputs()) {
                    if (exportImage.excludeRepeatFrameBytes) {
                        frameCount -= imageExportOperation.pauseFrameCount;
                    }
                    sizeText = "~" + EditorGlobals.formatBytes(Math.round((double)((totalBytes - headerBytes.get()) * frameCount) * (double)exportImage.getRenderProgressWeight() + headerBytes.get() + imageExportOperation.audioBytes));
                } else {
                    sizeText = EditorGlobals.formatBytes(totalBytes);
                    if (frameCount > 1 && exportImage.hasMultipleOutputs()) {
                        sizeText = sizeText + " (" + EditorGlobals.localize("this frame") + ")";
                    }
                }
                exportPreviewPanel.showMessage(exportPreviewPanel.previewTexture.getWidth() + "x" + exportPreviewPanel.previewTexture.getHeight() + ", " + sizeText);
                exportPreviewPanel.isCropFollowingTarget = true;
            }
        });
        if (resultPixmap != null) {
            resultPixmap.dispose();
        }
    }
}

