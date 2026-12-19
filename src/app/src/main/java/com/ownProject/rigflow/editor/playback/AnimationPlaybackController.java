package com.ownProject.rigflow.editor.playback;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pools;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.export.ui.ExportFrameRange;
import com.ownProject.rigflow.editor.export.ui.RenderExportFrameTask;
import com.ownProject.rigflow.editor.graphics.MultisampleFrameBuffer;
import com.ownProject.rigflow.editor.graphics.g2d.TwoColorPolygonBatch;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.AttachmentModelSource;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.EditorBoundingBoxAttachment;
import com.ownProject.rigflow.editor.model.EditorClippingAttachment;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.EditorPathAttachment;
import com.ownProject.rigflow.editor.model.EditorSlot;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.BoundingBoxAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.PointAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.viewport.LineRenderer;
import com.ownProject.rigflow.editor.viewport.ViewportRenderState;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AnimationPlaybackController {
    public final ImageExportOperation imageExportOperation;
    final ExportImage exportImage;
    public final Array<SkeletonModel> skeletons = new Array<>();
    public final Array<AnimationModel> animations = new Array<>();
    public final Array<EditorModelBase> skins = new Array<>();
    public float frameStep;
    private float durationWithPause;
    private float animationDuration;
    public final Array<ExportFrameRange> frameRanges = new Array<>();
    public int frameCount;
    private int layerCount;
    public int pauseFrameCount;
    private int maxEndFrame;
    public boolean hasAudio;
    public int boundsX;
    public int boundsY;
    public int boundsWidth;
    public int boundsHeight;
    public int outputWidth;
    public int outputHeight;
    private int padLeft;
    private int padRight;
    private int padTop;
    private int padBottom;
    private final Array<PlaybackViewportBounds> viewportBounds = new Array<>();
    private Boolean savedAnimateMode;
    public boolean skipOverlays;

    public AnimationPlaybackController(ImageExportOperation operation) {
        this.imageExportOperation = operation;
        this.exportImage = operation.exportImage;
    }

    public void computeBounds() {
        EditorGlobals.assertMainThread();
        this.animationDuration = EditorGlobals.editor.getMaxAnimationDuration(this.animations);
        this.durationWithPause = this.animationDuration + this.exportImage.getAnimationPause() * EditorGlobals.editor.project.fps;
        this.frameStep = this.exportImage.isCurrentExport() ? 1.0f : EditorGlobals.editor.project.fps / this.exportImage.fps;
        if (this.exportImage.cropWidth > 0 && this.exportImage.cropHeight > 0) {
            this.boundsX = (int)EditorGlobals.ceilSnap(this.exportImage.cropX);
            this.boundsY = (int)EditorGlobals.ceilSnap(this.exportImage.cropY);
            this.boundsWidth = Math.max(1, (int)EditorGlobals.ceilSnap(this.exportImage.cropWidth));
            this.boundsHeight = Math.max(1, (int)EditorGlobals.ceilSnap(this.exportImage.cropHeight));
            if (this.exportImage.isCurrentExport() && this.exportImage.isLayeredOutput()) {
                this.enterAnimateMode();
                try {
                    this.applyExportSkins();
                    if (this.imageExportOperation.isPreview) {
                        this.imageExportOperation.checkPreviewTimeout();
                    }
                    this.applyAnimations(0.0f);
                    this.hideHiddenSlots();
                    this.layerCount = this.collectLayers().size;
                }
                finally {
                    this.exitAnimateMode();
                    this.restoreSkins();
                }
                this.imageExportOperation.updateAllSkeletons();
            }
        } else {
            float minX = Integer.MAX_VALUE;
            float minY = Integer.MAX_VALUE;
            float maxX = Integer.MIN_VALUE;
            float maxY = Integer.MIN_VALUE;
            this.enterAnimateMode();
            try {
                this.applyExportSkins();
                for (float frame = 0.0f; frame < this.durationWithPause + this.frameStep; frame += this.frameStep) {
                    if (this.imageExportOperation.isPreview) {
                        this.imageExportOperation.checkPreviewTimeout();
                    }
                    this.applyAnimations(frame);
                    this.hideHiddenSlots();
                    float[] bounds = EditorGlobals.editor.computeSelectionBounds(this.skeletons, true, false, this.exportImage.renderImages, this.exportImage.renderBones, this.exportImage.renderOthers, true);
                    minX = Math.min(minX, bounds[0]);
                    minY = Math.min(minY, bounds[1]);
                    maxX = Math.max(maxX, bounds[0] + bounds[2]);
                    maxY = Math.max(maxY, bounds[1] + bounds[3]);
                    if (this.exportImage.isCurrentExport()) {
                        if (this.exportImage.isLayeredOutput()) {
                            this.layerCount = this.collectLayers().size;
                        }
                        break;
                    }
                }
            }
            finally {
                this.exitAnimateMode();
                this.restoreSkins();
            }
            this.imageExportOperation.updateAllSkeletons();
            this.boundsX = (int)EditorGlobals.floorSnap(minX);
            this.boundsY = (int)EditorGlobals.floorSnap(minY);
            this.boundsWidth = Math.max(1, (int)EditorGlobals.ceilSnap(maxX -= minX));
            this.boundsHeight = Math.max(1, (int)EditorGlobals.ceilSnap(maxY -= minY));
        }
    }

    public void computeFrameRanges() {
        EditorGlobals.assertMainThread();
        this.frameCount = 0;
        this.pauseFrameCount = 0;
        this.frameRanges.clear();
        if (this.exportImage.isCurrentExport()) {
            ExportFrameRange currentRange = new ExportFrameRange();
            if (this.exportImage.isLayeredOutput()) {
                currentRange.start = this.imageExportOperation.rangeStart;
                currentRange.end = Math.min(this.layerCount, this.imageExportOperation.rangeEnd + 1);
                this.frameCount = currentRange.getFrameCount();
            } else {
                if (this.imageExportOperation.rangeEnd >= 0) {
                    if (this.imageExportOperation.rangeStart != 0) {
                        --this.imageExportOperation.rangeStart;
                        return;
                    }
                    currentRange.start = 0;
                    currentRange.end = 1;
                    --this.imageExportOperation.rangeEnd;
                }
                this.frameCount = 1;
            }
            this.frameRanges.add(currentRange);
            this.maxEndFrame = currentRange.end;
            return;
        }
        this.maxEndFrame = 0;
        int repeatCount = this.exportImage.getAnimationRepeat();
        for (int j = 0; j < repeatCount; ++j) {
            ExportFrameRange range = new ExportFrameRange();
            int frameIndex = 0;
            float frame = 0.0f;
            float totalFrames = this.durationWithPause + this.frameStep;
            while (frame < totalFrames) {
                boolean isFirst = frame == 0.0f;
                boolean isLast = frame + this.frameStep >= totalFrames;
                if (!isLast || isFirst || this.exportImage.getAnimationPause() != 0.0f || this.exportImage.lastFrame) {
                    if (this.imageExportOperation.rangeEnd >= 0) {
                        if (this.imageExportOperation.rangeStart == 0) {
                            if (range.end == 0) {
                                range.start = frameIndex;
                                range.end = frameIndex + 1;
                            } else {
                                ++range.end;
                            }
                            if (frame > this.animationDuration) {
                                ++range.pauseFrames;
                            }
                        } else {
                            --this.imageExportOperation.rangeStart;
                        }
                        --this.imageExportOperation.rangeEnd;
                    }
                    if (this.exportImage.isCurrentExport()) break;
                }
                frame += this.frameStep;
                ++frameIndex;
            }
            if (range.getFrameCount() <= 0) continue;
            this.frameRanges.add(range);
            this.maxEndFrame = Math.max(this.maxEndFrame, range.end);
            this.frameCount += range.getFrameCount();
            this.pauseFrameCount += range.pauseFrames;
        }
    }

    public void computeOutputSize() {
        if (this.exportImage.scale <= 0.0f) {
            int maxWidth = this.exportImage.fitWidth;
            int maxHeight = this.exportImage.fitHeight;
            if (maxWidth <= 0 && maxHeight <= 0) {
                maxWidth = this.boundsWidth;
                maxHeight = this.boundsHeight;
            } else {
                if (maxWidth <= 0) {
                    maxWidth = Integer.MAX_VALUE;
                }
                if (maxHeight <= 0) {
                    maxHeight = Integer.MAX_VALUE;
                }
            }
            Vector2 fitted = Scaling.fit.apply(this.boundsWidth, this.boundsHeight, maxWidth, maxHeight);
            if (!this.exportImage.enlarge && (fitted.x > this.boundsWidth || fitted.y > this.boundsHeight)) {
                this.outputWidth = this.boundsWidth;
                this.outputHeight = this.boundsHeight;
            } else {
                this.outputWidth = (int)EditorGlobals.ceilSnap(fitted.x);
                this.outputHeight = (int)EditorGlobals.ceilSnap(fitted.y);
            }
            if (this.exportImage.pad) {
                if (this.exportImage.fitWidth > 0) {
                    this.padLeft = (int)((this.exportImage.fitWidth - this.outputWidth) / 2.0f);
                    this.padRight = (int)EditorGlobals.ceilSnap((this.exportImage.fitWidth - this.outputWidth) / 2.0f);
                    this.outputWidth = this.exportImage.fitWidth;
                }
                if (this.exportImage.fitHeight > 0) {
                    this.padTop = (int)((this.exportImage.fitHeight - this.outputHeight) / 2.0f);
                    this.padBottom = (int)EditorGlobals.ceilSnap((this.exportImage.fitHeight - this.outputHeight) / 2.0f);
                    this.outputHeight = this.exportImage.fitHeight;
                }
            }
        } else {
            this.outputWidth = (int)EditorGlobals.ceilSnap(this.boundsWidth * this.exportImage.scale / 100.0f);
            this.outputHeight = (int)EditorGlobals.ceilSnap(this.boundsHeight * this.exportImage.scale / 100.0f);
        }
    }

    public void exportCurrentFrame(ImageSequenceEncoder encoder, MultisampleFrameBuffer frameBuffer, Pixmap pixmap, String fileName) throws IOException {
        EditorGlobals.assertBackgroundThread();
        try {
            this.waitUntilReady(encoder, false);
            if (this.imageExportOperation.cancelled) {
                return;
            }
            EditorGlobals.runOnMainThreadAndWait(new RenderExportFrameTask(this, frameBuffer, pixmap, encoder));
            if (this.imageExportOperation.cancelled) {
                return;
            }
            encoder.writeFrame(pixmap, fileName, -1, 0);
            this.imageExportOperation.advanceFrame();
        }
        finally {
            this.refreshPose();
        }
    }

    public void exportLayers(ImageSequenceEncoder encoder, MultisampleFrameBuffer frameBuffer, Pixmap pixmap, int startLayer, int endLayer) throws IOException {
        EditorGlobals.assertBackgroundThread();
        try {
            this.waitUntilReady(encoder, false);
            if (this.imageExportOperation.cancelled) {
                return;
            }
            RenderExportLayersTask renderTask = new RenderExportLayersTask(this, endLayer, startLayer, frameBuffer, pixmap, encoder);
            while (renderTask.layers == null || !renderTask.layers.isEmpty()) {
                EditorGlobals.runOnMainThreadAndWait(renderTask);
                if (this.imageExportOperation.cancelled) {
                    return;
                }
                encoder.writeFrame(pixmap, renderTask.layerName, -1, 0);
                this.imageExportOperation.advanceFrame();
            }
        }
        finally {
            this.refreshPose();
        }
    }

    public void exportFrameRange(ImageSequenceEncoder encoder, MultisampleFrameBuffer frameBuffer, Pixmap pixmap, String fileName, int startFrame, int endFrame) throws IOException {
        EditorGlobals.assertBackgroundThread();
        try {
            this.waitUntilReady(encoder, true);
            encoder.writeAudio(this, startFrame / this.exportImage.fps, endFrame / this.exportImage.fps);
            float time = this.frameStep * startFrame;
            for (int frame = startFrame; frame < endFrame; ++frame) {
                this.exportFrame(encoder, frameBuffer, pixmap, fileName, frame, endFrame, time);
                if (this.imageExportOperation.cancelled) {
                    return;
                }
                time += this.frameStep;
            }
        }
        finally {
            this.refreshPose();
        }
    }

    public void exportFrame(ImageSequenceEncoder encoder, MultisampleFrameBuffer frameBuffer, Pixmap pixmap, String fileName, int frame, int endFrame, float time) throws IOException {
        if (this.imageExportOperation.cancelled) {
            return;
        }
        EditorGlobals.runOnMainThreadAndWait(new Runnable() {
            @Override
            public void run() {
                if (imageExportOperation.cancelled) {
                    return;
                }
                enterAnimateMode();
                try {
                    applyExportSkins();
                    applyAnimations(time);
                    hideHiddenSlots();
                    if (imageExportOperation.cancelled) {
                        return;
                    }
                    draw(frameBuffer, pixmap, encoder.getColor());
                }
                finally {
                    exitAnimateMode();
                    restoreSkins();
                }
            }
        });
        if (this.imageExportOperation.cancelled) {
            return;
        }
        encoder.writeFrame(pixmap, fileName, frame, endFrame);
        this.imageExportOperation.advanceFrame();
    }

    public void draw(MultisampleFrameBuffer frameBuffer, Pixmap pixmap, Color color) {
        EditorGlobals.assertMainThread();
        this.assertAnimateMode();
        // This is the thread that loads assets, so it finishes the queued loads itself instead of waiting for them.
        EditorGlobals.ui.assetManager.finishLoading();
        try (ViewportRenderState savedState = ViewportRenderState.save(EditorGlobals.viewport)) {
        EditorGlobals.viewport.camera.zoom = 1.0f;
        EditorGlobals.viewport.camera.update();
        frameBuffer.bind();
        try {
            Gdx.gl.glViewport(0, 0, this.outputWidth, this.outputHeight);
            Gdx.gl.glClearColor(color.r, color.g, color.b, color.a);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            Gdx.gl.glBlendFuncSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
            TwoColorPolygonBatch batch = EditorGlobals.viewport.twoColorPolygonBatch;
            batch.transformMatrix.idt();
            float scaleX = (float)this.boundsWidth / (float)(this.outputWidth - this.padLeft - this.padRight);
            float scaleY = (float)this.boundsHeight / (float)(this.outputHeight - this.padTop - this.padBottom);
            batch.projectionMatrix.setToOrtho2D(this.boundsX - this.padLeft * scaleX, (this.boundsY + this.boundsHeight) + this.padTop * scaleY, this.boundsWidth + (this.padLeft + this.padRight) * scaleX, -(this.boundsHeight + (this.padTop + this.padBottom) * scaleY));
            LineRenderer lineRenderer = EditorGlobals.viewport.lineRenderer;
            lineRenderer.getTransformMatrix().idt();
            lineRenderer.setProjectionMatrix(batch.projectionMatrix);
            ShapeRenderer shapeRenderer = EditorGlobals.viewport.shapeRenderer;
            shapeRenderer.getTransformMatrix().idt();
            shapeRenderer.translate(0.375f, 0.375f, 0.0f);
            shapeRenderer.setProjectionMatrix(batch.projectionMatrix);
            if (this.exportImage.renderImages) {
                if (EditorGlobals.advancedPrefs.backfaceCulling) {
                    Gdx.gl.glCullFace(GL20.GL_BACK);
                    Gdx.gl.glEnable(GL20.GL_CULL_FACE);
                }
                TextureFilter textureFilter = this.exportImage.linearFiltering ? TextureFilter.Linear : TextureFilter.Nearest;
                int skeletonCount = this.skeletons.size;
                for (int j = 0; j < skeletonCount; ++j) {
                    if (this.imageExportOperation.cancelled) {
                        return;
                    }
                    SkeletonModel skeletonModel = this.skeletons.get(j);
                    Array<Slot> drawOrder = skeletonModel.runtimeSkeleton.drawOrder;
                    int slotCount = drawOrder.size;
                    for (int slotIndex = 0; slotIndex < slotCount; ++slotIndex) {
                        Slot slot = drawOrder.get(slotIndex);
                        Attachment attachment = slot.attachment;
                        if (attachment == null) continue;
                        AttachmentModel attachmentModel = ((AttachmentModelSource)attachment).getAttachmentModel();
                        Texture texture = null;
                        if (attachmentModel instanceof RegionAttachmentModel) {
                            TextureRegion region = ((RegionAttachmentModel)attachmentModel).runtimeAttachment.getRegion();
                            texture = region.getTexture();
                        } else if (attachmentModel instanceof MeshAttachmentModel) {
                            TextureRegion region = ((MeshAttachmentModel)attachmentModel).runtimeAttachment.getRegion();
                            texture = region.getTexture();
                        }
                        if (texture == null) continue;
                        texture.setFilter(textureFilter, textureFilter);
                    }
                    skeletonModel.runtimeSkeleton.color.set(Color.WHITE);
                    EditorGlobals.viewport.clippingStats.drawSkeleton(skeletonModel.runtimeSkeleton, null, true);
                }
                if (EditorGlobals.advancedPrefs.backfaceCulling) {
                    Gdx.gl.glDisable(GL20.GL_CULL_FACE);
                }
            }
            lineRenderer.setColor(Color.WHITE);
            if (this.exportImage.renderOthers) {
                int otherSkeletonCount = this.skeletons.size;
                for (int j = 0; j < otherSkeletonCount; ++j) {
                    if (this.imageExportOperation.cancelled) {
                        return;
                    }
                    SkeletonModel skeleton = this.skeletons.get(j);
                    Array<?> runtimeSkeletonDrawOrder = skeleton.runtimeSkeleton.drawOrder;
                    int slotCount = runtimeSkeletonDrawOrder.size;
                    for (int k = 0; k < slotCount; ++k) {
                        EditorSlot editorSlot = (EditorSlot)runtimeSkeletonDrawOrder.get(k);
                        if (!editorSlot.slotModel.visible) continue;
                        Attachment attachment = editorSlot.attachment;
                        if (attachment == null) continue;
                        AttachmentModel attachmentModel = ((AttachmentModelSource)attachment).getAttachmentModel();
                        if (attachmentModel instanceof BoundingBoxAttachmentModel) {
                            BoundingBoxAttachmentModel boundingBoxAttachmentModel = (BoundingBoxAttachmentModel)attachmentModel;
                            EditorBoundingBoxAttachment runtimeAttachment = boundingBoxAttachmentModel.runtimeAttachment;
                            boundingBoxAttachmentModel.runtimeAttachment.computeWorldVertices(boundingBoxAttachmentModel.slot.runtimeSlot, 0, runtimeAttachment.worldVerticesLength, boundingBoxAttachmentModel.worldVertices.items, 0, 2);
                            continue;
                        }
                        if (attachmentModel instanceof ClippingAttachmentModel) {
                            ClippingAttachmentModel clippingAttachmentModel = (ClippingAttachmentModel)attachmentModel;
                            EditorClippingAttachment runtimeAttachment = clippingAttachmentModel.runtimeAttachment;
                            clippingAttachmentModel.runtimeAttachment.computeWorldVertices(clippingAttachmentModel.slot.runtimeSlot, 0, runtimeAttachment.worldVerticesLength, clippingAttachmentModel.worldVertices.items, 0, 2);
                            continue;
                        }
                        if (!(attachmentModel instanceof PathAttachmentModel)) continue;
                        PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)attachmentModel;
                        EditorPathAttachment runtimeAttachment = pathAttachmentModel.runtimeAttachment;
                        pathAttachmentModel.runtimeAttachment.computeWorldVertices(pathAttachmentModel.slot.runtimeSlot, 0, runtimeAttachment.worldVerticesLength, pathAttachmentModel.worldVertices.items, 0, 2);
                    }
                }
                EditorGlobals.viewport.drawVertexAttachments(this.skeletons, true, null, false, true, true);
            }
            if (this.exportImage.renderBones) {
                EditorGlobals.viewport.boneRenderer.drawBones(this.skeletons, true, true);
            }
            if (this.exportImage.renderOthers) {
                EditorGlobals.viewport.drawVertexAttachments(this.skeletons, false, null, false, true, true);
                if (!this.skipOverlays) {
                    EditorGlobals.viewport.collectNameLabels(this.viewportBounds, this.skeletons, true);
                }
                Vector3 screenOrigin = EditorGlobals.viewport.camera.project(EditorGlobals.tempVec3A.set(0.0f, 0.0f, 0.0f));
                Vector2 stageOrigin = EditorGlobals.tempVec2A.set(screenOrigin.x, (Gdx.graphics.getHeight() - 1) - screenOrigin.y);
                EditorGlobals.stage.screenToStageCoordinates(stageOrigin);
                int boundsCount = this.viewportBounds.size;
                for (int j = 0; j < boundsCount; ++j) {
                    PlaybackViewportBounds playbackViewportBounds = this.viewportBounds.get(j);
                    playbackViewportBounds.x -= stageOrigin.x;
                    playbackViewportBounds.y -= stageOrigin.y;
                }
                if (!this.skipOverlays) {
                    EditorGlobals.viewport.drawNameLabels(this.viewportBounds, lineRenderer);
                }
                Pools.freeAll(this.viewportBounds, true);
                this.viewportBounds.clear();
            }
            if (this.imageExportOperation.cancelled) {
                return;
            }
            ByteBuffer byteBuffer = pixmap.getPixels();
            byteBuffer.position(0);
            frameBuffer.resolveBuffer();
            frameBuffer.resolveFrameBuffer.bind();
            Gdx.gl.glPixelStorei(GL20.GL_PACK_ALIGNMENT, 1);
            Gdx.gl.glReadPixels(0, 0, this.outputWidth, this.outputHeight, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, byteBuffer);
            if (this.imageExportOperation.cancelled) {
                return;
            }
            int rowBytes = this.outputWidth << 2;
            byte[] rowBuffer = this.imageExportOperation.rowBuffer;
            if (this.padLeft > 0 || this.padRight > 0 || this.padTop > 0 || this.padBottom > 0) {
                byte padRed = (byte)(color.r * 255.0f);
                byte padGreen = (byte)(color.g * 255.0f);
                byte padBlue = (byte)(color.b * 255.0f);
                byte padAlpha = (byte)(color.a * 255.0f);
                for (int j = 0; j < this.outputHeight; ++j) {
                    if (this.imageExportOperation.cancelled) {
                        return;
                    }
                    if (j < this.padBottom || j >= this.outputHeight - this.padTop) {
                        for (int byteIndex = 0; byteIndex < rowBytes; byteIndex += 4) {
                            rowBuffer[byteIndex] = padRed;
                            rowBuffer[byteIndex + 1] = padGreen;
                            rowBuffer[byteIndex + 2] = padBlue;
                            rowBuffer[byteIndex + 3] = padAlpha;
                        }
                    } else {
                        if (this.padLeft <= 0 && this.padRight <= 0) continue;
                        byteBuffer.get(rowBuffer, 0, rowBytes);
                        int padEnd = this.padLeft << 2;
                        for (int byteIndex = 0; byteIndex < padEnd; byteIndex += 4) {
                            rowBuffer[byteIndex] = padRed;
                            rowBuffer[byteIndex + 1] = padGreen;
                            rowBuffer[byteIndex + 2] = padBlue;
                            rowBuffer[byteIndex + 3] = padAlpha;
                        }
                        for (int byteIndex = rowBytes - (this.padRight << 2); byteIndex < rowBytes; byteIndex += 4) {
                            rowBuffer[byteIndex] = padRed;
                            rowBuffer[byteIndex + 1] = padGreen;
                            rowBuffer[byteIndex + 2] = padBlue;
                            rowBuffer[byteIndex + 3] = padAlpha;
                        }
                    }
                    byteBuffer.position(j * rowBytes);
                    byteBuffer.put(rowBuffer, 0, rowBytes);
                }
                byteBuffer.position(0);
            }
            for (int j = 0; j < this.outputHeight; ++j) {
                if (this.imageExportOperation.cancelled) {
                    return;
                }
                byteBuffer.get(rowBuffer, 0, rowBytes);
                for (int k = 0; k < rowBytes; k += 4) {
                    int red = rowBuffer[k] & 0xFF;
                    int green = rowBuffer[k + 1] & 0xFF;
                    int blue = rowBuffer[k + 2] & 0xFF;
                    int alpha = rowBuffer[k + 3] & 0xFF;
                    if (alpha == 0) continue;
                    int halfAlpha = alpha / 2;
                    rowBuffer[k] = (byte)MathUtils.clamp((red * 255 + halfAlpha) / alpha, 0, 255);
                    rowBuffer[k + 1] = (byte)MathUtils.clamp((green * 255 + halfAlpha) / alpha, 0, 255);
                    rowBuffer[k + 2] = (byte)MathUtils.clamp((blue * 255 + halfAlpha) / alpha, 0, 255);
                }
                byteBuffer.position(j * rowBytes);
                byteBuffer.put(rowBuffer, 0, rowBytes);
            }
            byteBuffer.position(0);
        }
        finally {
            frameBuffer.resolveBuffer();
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        }
    }

    public void addSkeleton(SkeletonModel skeletonModel, AnimationModel animation, SkinModel skin) {
        this.skeletons.add(skeletonModel);
        this.animations.add(animation);
        this.skins.add(skin);
        this.imageExportOperation.exportedSkeletons.add(skeletonModel);
    }

     void applyAnimations(float frame) {
        EditorGlobals.assertMainThread();
        int animationCount = this.animations.size;
        for (int j = 0; j < animationCount; ++j) {
            AnimationModel animation = this.animations.get(j);
            if (animation == null) {
                this.skeletons.get(j).updateWorldTransform();
                continue;
            }
            this.assertAnimateMode();
            animation.applyFrameRange(-1.0f, frame, false, true);
        }
        this.hideHiddenSlots();
    }

    private void assertAnimateMode() {
        if (this.savedAnimateMode == null || !EditorGlobals.editor.animateMode) {
            throw new IllegalStateException("Animate mode required.");
        }
    }

    public void enterAnimateMode() {
        if (this.savedAnimateMode != null) {
            throw new IllegalStateException("Already in animate mode.");
        }
        this.savedAnimateMode = EditorGlobals.editor.animateMode;
        EditorGlobals.editor.animateMode = true;
    }

    public void exitAnimateMode() {
        if (this.savedAnimateMode == null) {
            throw new IllegalStateException("Not in animate mode.");
        }
        EditorGlobals.editor.animateMode = this.savedAnimateMode;
        this.savedAnimateMode = null;
    }

    public void applyExportSkins() {
        EditorGlobals.assertMainThread();
        int skeletonCount = this.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = this.skeletons.get(j);
            skeleton.previousSkin = skeleton.skin;
            skeleton.setSkinActive((SkinModel)this.skins.get(j), true, false);
            if (this.exportImage.skinType == ExportScopeType.current) continue;
            skeleton.pinnedSkinsBackup.clear();
            skeleton.pinnedSkinsBackup.addAll(skeleton.pinnedSkins);
            skeleton.pinnedSkins.clear();
        }
    }

    public void restoreSkins() {
        EditorGlobals.assertMainThread();
        int skeletonCount = this.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = this.skeletons.get(j);
            skeleton.setSkinActive(skeleton.previousSkin, true, false);
            if (this.exportImage.skinType == ExportScopeType.current) continue;
            skeleton.pinnedSkins.addAll(skeleton.pinnedSkinsBackup);
            skeleton.pinnedSkinsBackup.clear();
        }
        this.imageExportOperation.updateAllSkeletons();
    }

    public void hideHiddenSlots() {
        EditorGlobals.assertMainThread();
        int skeletonCount = this.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = this.skeletons.get(j);
            int slotCount = skeleton.runtimeSkeleton.slots.size;
            for (int k = 0; k < slotCount; ++k) {
                SlotModel slotModel = skeleton.slots.get(k);
                if (EditorGlobals.prefs.showRegions && slotModel.visible) continue;
                ((Slot)skeleton.runtimeSkeleton.slots.get(k)).setAttachment(null);
            }
        }
    }

    public void waitUntilReady(ImageSequenceEncoder encoder, boolean waitForAudio) throws IOException {
        if (this.imageExportOperation.cancelled) {
            return;
        }
        EditorGlobals.runOnMainThreadAndWait(new Runnable() {
            @Override
            public void run() {
                int skeletonCount = skeletons.size;
                for (int j = 0; j < skeletonCount; ++j) {
                    SkeletonModel skeleton = skeletons.get(j);
                    SkinModel skinModel = (SkinModel)skins.get(j);
                    skeleton.previousSkin = skeleton.skin;
                    skeleton.playbackSkin = skinModel;
                    if (exportImage.skinType != ExportScopeType.current) {
                        skeleton.pinnedSkinsBackup.addAll(skeleton.pinnedSkins);
                    }
                    AnimationModel animation = animations.get(j);
                    if (animation == null) continue;
                    animation.skeleton.playbackAnimation = animation;
                    if (waitForAudio) {
                        animation.skeleton.playbackAudioAnimation = animation;
                    }
                    animation.skeleton.updateWorldTransform();
                }
                if (imageExportOperation.cancelled) {
                    return;
                }
                EditorGlobals.ui.assetManager.update(250);
            }
        });
        if (this.imageExportOperation.cancelled) {
            return;
        }
        // The main thread loads the queued assets a slice at a time, drawing frames (and so the progress dialog and
        // its cancel button) in between. update returns true once nothing is left to load.
        AtomicBoolean assetsLoaded = new AtomicBoolean();
        while (!this.imageExportOperation.cancelled) {
            EditorGlobals.runOnMainThreadAndWait(new Runnable() {
                @Override
                public void run() {
                    assetsLoaded.set(EditorGlobals.ui.assetManager.update(100));
                }
            });
            if (assetsLoaded.get()) break;
        }
        if (waitForAudio && !this.imageExportOperation.cancelled) {
            this.waitForAudio();
        }
    }

    /**
     * Waits until every audio file the exported skeletons have started loading has decoded or failed to, then applies
     * the animations' audio. Woken by the decoding thread after each file and by cancelling the export.
     */
    private void waitForAudio() throws IOException {
        AtomicBoolean audioReady = new AtomicBoolean();
        java.util.concurrent.atomic.AtomicInteger decodesFinished = new java.util.concurrent.atomic.AtomicInteger();
        ImageExportOperation operation = this.imageExportOperation;
        Runnable listener = new Runnable() {
            @Override
            public void run() {
                decodesFinished.incrementAndGet();
                operation.signalChange();
            }
        };
        com.ownProject.rigflow.editor.audio.AudioManager audioManager = EditorGlobals.editor.audioManager;
        audioManager.addDecodeFinishedListener(listener);
        try {
            while (true) {
                int seen = decodesFinished.get();
                EditorGlobals.runOnMainThreadAndWait(new ApplyAnimationsWhenAudioReadyTask(this, audioReady));
                if (audioReady.get() || operation.cancelled) return;
                operation.awaitChange(decodesFinished, seen);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new java.io.InterruptedIOException("Interrupted while waiting for audio to decode.");
        } finally {
            audioManager.removeDecodeFinishedListener(listener);
        }
    }

    public void refreshPose() {
        EditorGlobals.runOnMainThreadAndWait(new Runnable() {
            @Override
            public void run() {
                int skeletonCount = skeletons.size;
                for (int j = 0; j < skeletonCount; ++j) {
                    SkeletonModel skeletonModel = skeletons.get(j);
                    skeletonModel.previousSkin = null;
                    skeletonModel.playbackSkin = null;
                    skeletonModel.playbackAnimation = null;
                    skeletonModel.playbackAudioAnimation = null;
                    skeletonModel.updateWorldTransform();
                }
            }
        });
    }

     Array<AttachmentModelSource> collectLayers() {
        Array<AttachmentModelSource> layers = new Array<>();
        if (this.exportImage.renderBones) {
            layers.add(null);
        }
        for (SkeletonModel entry : this.skeletons) {
            Array<Slot> drawOrder = entry.runtimeSkeleton.drawOrder;
            for (int j = drawOrder.size - 1; j >= 0; --j) {
                Slot slot = drawOrder.get(j);
                AttachmentModelSource attachment = (AttachmentModelSource)slot.attachment;
                if (attachment == null) continue;
                if (this.exportImage.renderImages && (attachment instanceof RegionAttachment || attachment instanceof MeshAttachment)) {
                    layers.add(attachment);
                    continue;
                }
                if (!this.exportImage.renderOthers || !(attachment instanceof PathAttachment) && !(attachment instanceof BoundingBoxAttachment) && !(attachment instanceof ClippingAttachment) && !(attachment instanceof PointAttachment)) continue;
                layers.add(attachment);
            }
        }
        return layers;
    }

    public String getOutputName() {
        String name = this.skeletons.first().name;
        if (this.skins.size == 1 && this.skins.first() != null) {
            name = name + "-" + ((SkinModel)this.skins.first()).getFullPath().replace('/', '-');
        }
        if (this.animations.size == 1 && this.animations.first() != null) {
            name = name + "-" + this.animations.first().getFullPath().replace('/', '-');
        }
        return name.replaceAll("(^-)|([/\\\\?*])", "");
    }

    public String toString() {
        return this.getOutputName();
    }

    static final class ApplyAnimationsWhenAudioReadyTask implements Runnable {
        private AtomicBoolean audioReady;
        private AnimationPlaybackController controller;

        ApplyAnimationsWhenAudioReadyTask(AnimationPlaybackController playbackController, AtomicBoolean readyFlag) {
            this.controller = playbackController;
            this.audioReady = readyFlag;
        }

        @Override
        public void run() {
            int skeletonCount = this.controller.skeletons.size;
            for (int skeletonIndex = 0; skeletonIndex < skeletonCount; ++skeletonIndex) {
                SkeletonModel model = this.controller.skeletons.get(skeletonIndex);
                for (AudioFileItem audioFileItem : model.loadedAudio) {
                    if (audioFileItem.pcmBuffer != null || audioFileItem.loadFailed) continue;
                    return;
                }
            }
            this.audioReady.set(true);
            EditorGlobals.editor.activeAnimationsDirty = false;
            skeletonCount = this.controller.skeletons.size;
            for (int skeletonIndex = 0; skeletonIndex < skeletonCount; ++skeletonIndex) {
                AnimationModel animationModel = this.controller.animations.get(skeletonIndex);
                if (animationModel == null) continue;
                SkeletonModel skeletonModel = this.controller.skeletons.get(skeletonIndex);
                skeletonModel.updateAudioSources(this.controller.animations.get(skeletonIndex));
            }
        }
    }

    static final class RenderExportLayersTask implements Runnable {
        Array<AttachmentModelSource> layers;
        String layerName;
        private int endLayer;
        private int startLayer;
        private MultisampleFrameBuffer frameBuffer;
        private Pixmap targetPixmap;
        private ImageSequenceEncoder encoder;
        private AnimationPlaybackController controller;

        RenderExportLayersTask(AnimationPlaybackController playbackController, int endLayerIndex, int startLayerIndex, MultisampleFrameBuffer buffer, Pixmap pixmap, ImageSequenceEncoder sequenceEncoder) {
            this.controller = playbackController;
            this.endLayer = endLayerIndex;
            this.startLayer = startLayerIndex;
            this.frameBuffer = buffer;
            this.targetPixmap = pixmap;
            this.encoder = sequenceEncoder;
        }

        @Override
        public void run() {
            if (this.controller.imageExportOperation.cancelled) {
                return;
            }
            this.controller.enterAnimateMode();
            try {
                this.controller.applyExportSkins();
                int skeletonCount = this.controller.skeletons.size;
                int skeletonIndex;
                for (skeletonIndex = 0; skeletonIndex < skeletonCount; ++skeletonIndex) {
                    this.controller.skeletons.get(skeletonIndex).updateWorldTransform();
                }
                this.controller.hideHiddenSlots();
                if (this.controller.imageExportOperation.cancelled) {
                    return;
                }
                if (this.layers == null) {
                    this.layers = this.controller.collectLayers();
                    skeletonIndex = Math.min(this.endLayer, this.layers.size);
                    this.layers.truncate(skeletonIndex);
                    if (this.startLayer > 0 && this.startLayer - 1 < this.layers.size) {
                        this.layers.removeRange(0, this.startLayer - 1);
                    }
                }
                if (this.layers.isEmpty()) {
                    return;
                }
                AttachmentModelSource layer = this.layers.pop();
                this.layerName = layer == null ? "bones" : layer.getAttachmentModel().name;
                for (SkeletonModel skeletonModel : this.controller.skeletons) {
                    Array<?> drawOrder = skeletonModel.runtimeSkeleton.drawOrder;
                    for (int slotIndex = drawOrder.size - 1; slotIndex >= 0; --slotIndex) {
                        EditorSlot editorSlot = (EditorSlot)drawOrder.get(slotIndex);
                        if (((AttachmentModelSource)editorSlot.attachment) == layer) continue;
                        editorSlot.setAttachment(null);
                        editorSlot.slotModel.setCurrentAttachment(null, false);
                    }
                }
                boolean savedRenderBones = this.controller.exportImage.renderBones;
                boolean savedRenderImages = this.controller.exportImage.renderImages;
                boolean savedRenderOthers = this.controller.exportImage.renderOthers;
                this.controller.skipOverlays = !savedRenderOthers;
                this.controller.exportImage.renderBones = layer == null;
                this.controller.exportImage.renderOthers = true;
                this.controller.exportImage.renderImages = true;
                this.controller.draw(this.frameBuffer, this.targetPixmap, this.encoder.getColor());
                this.controller.exportImage.renderBones = savedRenderBones;
                this.controller.exportImage.renderImages = savedRenderImages;
                this.controller.exportImage.renderOthers = savedRenderOthers;
            }
            finally {
                this.controller.exitAnimateMode();
                this.controller.restoreSkins();
            }
        }
    }
}
