package com.ownProject.rigflow.editor.export;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.SafeTempFiles;
import com.ownProject.rigflow.editor.audio.AudioUnavailableException;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.export.ui.AcquireExportFrameBufferTask;
import com.ownProject.rigflow.editor.export.ui.ExportFrameRange;
import com.ownProject.rigflow.editor.files.CountingOutputStream;
import com.ownProject.rigflow.editor.graphics.MultisampleFrameBuffer;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.packer.ProgressTracker;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.packer.TexturePackingService;
import com.ownProject.rigflow.editor.playback.AnimationPlaybackController;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;

public class ImageExportOperation extends ExportOperation {
    public ExportImage exportImage;
    public final Array<AnimationPlaybackController> controllers = new Array<>();
    public final UnstableOrderedSet<SkeletonModel> exportedSkeletons = new UnstableOrderedSet<>();
    public int boundsX;
    public int boundsY;
    public int boundsWidth;
    public int boundsHeight;
    public int maxOutputWidth = 1;
    public int maxOutputHeight = 1;
    public byte[] rowBuffer;
    Object progressLock = new Object();
    private int controllerIndex;
    private int framesDone;
    private int controllerFrameCount;
    private float frameProgress;
    String progressText;
    int packingDone;
    int packingTotal;
    float packingProgress;
    private boolean isPacking;
    public int rangeStart;
    public int rangeEnd;
    public int frameCount;
    public int pauseFrameCount;
    public int fullFrameCount;
    public boolean hasAudio;
    public final boolean isPreview;
    public long outputBytes;
    public long audioBytes;
    private long previewDeadline;
    public volatile Pixmap pixmap;

    public ImageExportOperation(ExportImage settings, boolean preview, int frame) {
        this.exportImage = settings;
        this.isPreview = preview;
        EditorGlobals.assertMainThread();
        this.updateAllSkeletons();
        if (preview) {
            this.previewDeadline = System.currentTimeMillis() + 500L;
        }
        switch (settings.skeletonType) {
            case all:
                AnimationPlaybackController controller = new AnimationPlaybackController(this);
                this.controllers.add(controller);
                for (SkeletonModel skeletonModel : EditorGlobals.editor.project.getExportSkeletons()) {
                    if (!skeletonModel.visible) continue;
                    if (settings.isCurrentExport()) {
                        controller.addSkeleton(skeletonModel, null, null);
                        continue;
                    }
                    AnimationModel animation = skeletonModel.getSelectedAnimation(false);
                    if (animation == null || !animation.exportEnabled) continue;
                    controller.addSkeleton(skeletonModel, animation, skeletonModel.skin);
                }
                if (!this.exportedSkeletons.isEmpty()) break;
                throw new RuntimeException("No current animation for any skeleton.");
            case separate:
                for (SkeletonModel skeletonModel : EditorGlobals.editor.project.getExportSkeletons()) {
                    if (!skeletonModel.visible) continue;
                    this.addSkeletonControllers(skeletonModel, false);
                }
                break;
            case single:
                SkeletonModel singleSkeleton = EditorGlobals.editor.project.findSkeleton(settings.skeleton);
                if (singleSkeleton == null) {
                    throw new RuntimeException("Skeleton not found: " + settings.skeleton);
                }
                this.addSkeletonControllers(singleSkeleton, true);
                break;
            default:
                throw new RuntimeException("Invalid skeleton type: " + settings.skeletonType);
        }
        this.rangeStart = 0;
        this.rangeEnd = 0x7FFFFFFE;
        this.controllers.peek();
        for (AnimationPlaybackController controllerItem : this.controllers) {
            controllerItem.computeBounds();
            controllerItem.computeFrameRanges();
            this.fullFrameCount += controllerItem.frameCount;
        }
        if (settings.rangeStart >= 0 && settings.rangeEnd >= settings.rangeStart) {
            this.rangeStart = Math.min(settings.rangeStart, this.fullFrameCount - 1);
            this.rangeEnd = Math.min(settings.rangeEnd, this.fullFrameCount - 1);
        } else {
            this.rangeStart = 0;
            this.rangeEnd = 0x7FFFFFFE;
        }
        Array<AnimationPlaybackController> allControllers = new Array<>(this.controllers);
        for (int j = this.controllers.size - 1; j >= 0; --j) {
            AnimationPlaybackController animationPlaybackController = this.controllers.get(j);
            animationPlaybackController.computeFrameRanges();
            if (animationPlaybackController.frameCount != 0) continue;
            this.controllers.removeIndex(j);
        }
        if (this.controllers.isEmpty()) {
            throw new RuntimeException("No frames to export.");
        }
        this.controllers.peek();
        for (AnimationPlaybackController controllerItem : this.controllers) {
            if (settings.hasAudio()) {
                animationLoop: for (AnimationModel controllerAnimation : controllerItem.animations) {
                    if (controllerAnimation == null) continue;
                    TimelineGroupModel timelineGroup = controllerAnimation.getEventTimelineGroup();
                    if (timelineGroup == null) continue;
                    int timelineCount = timelineGroup.timelines.size;
                    for (int j = 0; j < timelineCount; ++j) {
                        TimelineModel timeline = timelineGroup.timelines.get(j);
                        if (!timeline.event.hasAudioPath()) continue;
                        controllerItem.hasAudio = true;
                        this.hasAudio = true;
                        break animationLoop;
                    }
                }
            }
            this.frameCount += controllerItem.frameCount;
            this.pauseFrameCount += controllerItem.pauseFrameCount;
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (AnimationPlaybackController playbackController : this.controllers) {
            playbackController.computeOutputSize();
            minX = Math.min(minX, playbackController.boundsX);
            minY = Math.min(minY, playbackController.boundsY);
            maxX = Math.max(maxX, playbackController.boundsX + playbackController.boundsWidth);
            maxY = Math.max(maxY, playbackController.boundsY + playbackController.boundsHeight);
        }
        maxX -= minX;
        maxY -= minY;
        maxX = Math.max(1, maxX);
        maxY = Math.max(1, maxY);
        this.boundsX = minX;
        this.boundsY = minY;
        this.boundsWidth = maxX;
        this.boundsHeight = maxY;
        if (settings.isSingleFile() || settings.isLayeredOutput() || settings.hasMultipleOutputs() && settings.maxBounds) {
            for (AnimationPlaybackController playbackController : this.controllers) {
                playbackController.boundsX = minX;
                playbackController.boundsY = minY;
                playbackController.boundsWidth = maxX;
                playbackController.boundsHeight = maxY;
                playbackController.computeOutputSize();
            }
            this.maxOutputWidth = 1;
            this.maxOutputHeight = 1;
        }
        for (AnimationPlaybackController playbackController : this.controllers) {
            this.maxOutputWidth = Math.max(this.maxOutputWidth, playbackController.outputWidth);
            this.maxOutputHeight = Math.max(this.maxOutputHeight, playbackController.outputHeight);
        }
        if (preview) {
            for (AnimationPlaybackController playbackController : this.controllers) {
                if (!playbackController.hasAudio) continue;
                for (ExportFrameRange frameRange : playbackController.frameRanges) {
                    double seconds = frameRange.getFrameCount() / settings.fps;
                    this.audioBytes += Math.round(seconds * 44100.0 * 2.0 * 2.0);
                }
            }
            this.rangeStart = this.rangeEnd = frame;
            this.controllers.clear();
            this.controllers.addAll(allControllers);
            for (int j = this.controllers.size - 1; j >= 0; --j) {
                AnimationPlaybackController playbackController = this.controllers.get(j);
                playbackController.computeFrameRanges();
                if (playbackController.frameCount != 0) continue;
                this.controllers.removeIndex(j);
            }
        }
        this.rowBuffer = new byte[this.maxOutputWidth << 2];
    }

    public final void updateAllSkeletons() {
        for (SkeletonModel skeletonModel : EditorGlobals.editor.project.getExportSkeletons()) {
            EditorGlobals.editor.updateSkeleton(skeletonModel);
        }
    }

    @Override
    public final void runExport(StringBuilder stringBuilder) {
        ImageSequenceEncoder encoder = null;
        try {
            encoder = this.exportImage.createEncoder();
            this.runExport(encoder);
        }
        finally {
            StreamUtils.closeQuietly(encoder);
        }
    }

    public final void runExport(ImageSequenceEncoder encoder) {
        this.pixmap = null;
        EditorGlobals.assertBackgroundThread();
        if (this.cancelled) {
            return;
        }
        AtomicReference<MultisampleFrameBuffer> frameBufferRef = new AtomicReference<>();
        try {
            EditorGlobals.runOnMainThreadAndWait(new AcquireExportFrameBufferTask(this, frameBufferRef));
            if (this.cancelled) {
                return;
            }
            ExportImage settings = this.exportImage;
            encoder.exportImage = settings;
            this.pixmap = this.exportImage.isSingleFile() ? this.exportSingleFile(encoder, frameBufferRef.get()) : (this.exportImage.isFilePerFrame() ? this.exportFilePerFrame(encoder, frameBufferRef.get()) : this.exportFilePerAnimation(encoder, frameBufferRef.get()));
            if (this.cancelled && this.pixmap != null) {
                this.pixmap.dispose();
                this.pixmap = null;
            }
        }
        catch (Throwable throwable) {
            if (this.pixmap != null) {
                try {
                    this.pixmap.dispose();
                }
                catch (Throwable ignored) {
                    // already failing: keep the original error
                }
                this.pixmap = null;
            }
            if (throwable instanceof RuntimeException) {
                throw (RuntimeException)throwable;
            }
            throw new RuntimeException("Error during export.", throwable);
        }
        finally {
            if (!this.isPreview && this.pixmap != null) {
                this.pixmap.dispose();
            }
            EditorGlobals.postToMainThread(new ReleaseExportFrameBufferTask(frameBufferRef));
        }
    }

    private Pixmap exportSingleFile(ImageSequenceEncoder encoder, MultisampleFrameBuffer frameBuffer) throws IOException {
        CountingOutputStream countingOut = null;
        Pixmap framePixmap = null;
        String output = this.exportImage.output;
        if (!output.endsWith(encoder.getExtension())) {
            output += encoder.getExtension();
        }
        try {
            countingOut = new CountingOutputStream(this.isPreview ? null : EditorGlobals.openOutputStream(output));
            if (this.cancelled) {
                return null;
            }
            framePixmap = this.ensurePixmapSize(framePixmap, this.maxOutputWidth, this.maxOutputHeight);
            encoder.begin(this, countingOut, framePixmap.getWidth(), framePixmap.getHeight(), this.frameCount);
            int count = this.controllers.size;
            while (this.controllerIndex < count) {
                if (this.cancelled) {
                    return framePixmap;
                }
                String controllerName;
                AnimationPlaybackController controller;
                synchronized (this.progressLock) {
                    controller = this.controllers.get(this.controllerIndex++);
                    controllerName = controller.getOutputName();
                    if (controller.skeletons.size > 1) {
                        this.progressText = new FileHandle(output).name();
                    } else {
                        this.progressText = controllerName;
                    }
                    this.framesDone = 0;
                    this.controllerFrameCount = controller.frameCount;
                }
                for (ExportFrameRange rangeItem : controller.frameRanges) {
                    if (this.exportImage.isLayeredOutput()) {
                        controller.exportLayers(encoder, frameBuffer, framePixmap, rangeItem.start, rangeItem.end);
                    } else if (this.exportImage.isCurrentExport()) {
                        controller.exportCurrentFrame(encoder, frameBuffer, framePixmap, controllerName);
                    } else {
                        controller.exportFrameRange(encoder, frameBuffer, framePixmap, controllerName, rangeItem.start, rangeItem.end);
                    }
                }
            }
            encoder.finish();
            countingOut.close();
            if (this.isPreview) {
                this.outputBytes += (long)countingOut.count;
            }
        } catch (AudioUnavailableException ex) {
            if (ex.fatal && !this.isPreview && output != null) {
                StreamUtils.closeQuietly(countingOut);
                new FileHandle(output).deleteDirectory();
            }
            throw ex;
        } finally {
            StreamUtils.closeQuietly(countingOut);
        }
        return framePixmap;
    }

    private Pixmap exportFilePerFrame(ImageSequenceEncoder encoder, MultisampleFrameBuffer frameBuffer) throws IOException {
        FileHandle outputFile = new FileHandle(this.exportImage.output);
        RigflowPackerSettings packSettings = null;
        if (!this.isPreview && this.exportImage instanceof ExportAtlasImage) {
            packSettings = ((ExportAtlasImage)this.exportImage).packAtlas;
            if (packSettings != null) {
                outputFile = new FileHandle(SafeTempFiles.createTempDirectory("pack", false));
            }
        }
        Pixmap framePixmap = null;
        try {
            int controllerCount = this.controllers.size;
            while (this.controllerIndex < controllerCount) {
                if (this.cancelled) {
                    return null;
                }
                AnimationPlaybackController playbackController;
                synchronized (this.progressLock) {
                    playbackController = this.controllers.get(this.controllerIndex++);
                    this.controllerFrameCount = playbackController.frameCount;
                }
                if (this.cancelled) {
                    return null;
                }
                framePixmap = this.ensurePixmapSize(framePixmap, playbackController.outputWidth, playbackController.outputHeight);
                String outputName = playbackController.getOutputName();
                String baseName;
                String fileName;
                String outputDir;
                if (this.exportImage.hasMultipleOutputs() || this.isPreview) {
                    outputDir = outputFile.path();
                    fileName = playbackController.getOutputName();
                    baseName = fileName;
                } else if (outputFile.isDirectory()) {
                    outputDir = outputFile.path();
                    fileName = playbackController.getOutputName();
                    baseName = fileName;
                } else {
                    outputDir = outputFile.parent().path();
                    fileName = outputFile.name();
                    baseName = outputFile.nameWithoutExtension();
                }
                synchronized (this.progressLock) {
                    this.progressText = baseName;
                    this.framesDone = 0;
                }
                try {
                    playbackController.waitUntilReady(encoder, false);
                    for (ExportFrameRange rangeItem : playbackController.frameRanges) {
                        float frameStep = playbackController.frameStep;
                        float frameTime = frameStep * rangeItem.start;
                        int frame = rangeItem.start;
                        int endFrame = rangeItem.end;
                        while (frame < endFrame) {
                            if (this.cancelled) {
                                return framePixmap;
                            }
                            String extension = encoder.getExtension();
                            if (fileName.endsWith(extension)) {
                                fileName = fileName.substring(0, fileName.length() - extension.length());
                            }
                            String framePath = fileName;
                            if (framePath.endsWith(extension)) {
                                framePath = framePath.substring(0, framePath.length() - extension.length());
                            }
                            framePath = this.exportImage.isCurrentExport() ? framePath + extension : framePath + "_" + EditorGlobals.zeroPad(frame, this.controllerFrameCount) + extension;
                            CountingOutputStream countingOutputStream = null;
                            framePath = new FileHandle(outputDir).child(framePath).path();
                            try {
                                countingOutputStream = new CountingOutputStream(this.isPreview ? null : EditorGlobals.openOutputStream(framePath));
                                if (this.cancelled) {
                                    return framePixmap;
                                }
                                encoder.begin(this, countingOutputStream, framePixmap.getWidth(), framePixmap.getHeight(), 1);
                                if (this.exportImage.isCurrentExport()) {
                                    playbackController.exportCurrentFrame(encoder, frameBuffer, framePixmap, outputName);
                                } else {
                                    playbackController.exportFrame(encoder, frameBuffer, framePixmap, outputName, frame, rangeItem.end, frameTime);
                                }
                                encoder.finish();
                                countingOutputStream.close();
                                if (this.isPreview) {
                                    this.outputBytes += (long)countingOutputStream.count;
                                }
                            }
                            catch (AudioUnavailableException ex) {
                                if (ex.fatal && !this.isPreview && framePath != null) {
                                    StreamUtils.closeQuietly(countingOutputStream);
                                    new FileHandle(framePath).deleteDirectory();
                                }
                                throw ex;
                            }
                            finally {
                                StreamUtils.closeQuietly(countingOutputStream);
                            }
                            ++frame;
                            frameTime += frameStep;
                        }
                    }
                }
                finally {
                    playbackController.refreshPose();
                }
            }
            if (packSettings == null) return framePixmap;
            synchronized (this.progressLock) {
                this.progressText = EditorGlobals.localize("Packing...");
                this.isPacking = true;
            }
            FileHandle fileHandle = new FileHandle(this.exportImage.output);
            UnstableOrderedMap<String, FloatArray> meshPolygons = TexturePackingService.collectMeshPolygons(EditorGlobals.editor.project.skeletons);
            ImageExportPackingProgressTracker imageExportPackingProgressTracker = new ImageExportPackingProgressTracker(this);
            TexturePackingService.packFolder(null, packSettings, outputFile.path(), fileHandle.parent().path(), meshPolygons, fileHandle.name(), imageExportPackingProgressTracker);
            if (!imageExportPackingProgressTracker.isCancelled()) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        EditorGlobals.ui.showToast(EditorGlobals.localize("Texture packing complete."));
                    }
                });
            }
        }
        finally {
            if (packSettings != null) {
                outputFile.deleteDirectory();
            }
        }
        return framePixmap;
    }

    private Pixmap exportFilePerAnimation(ImageSequenceEncoder encoder, MultisampleFrameBuffer frameBuffer) throws IOException {
        Pixmap framePixmap = null;
        int controllerCount = this.controllers.size;
        while (this.controllerIndex < controllerCount) {
            if (this.cancelled) {
                return null;
            }
            AnimationPlaybackController playbackController;
            synchronized (this.progressLock) {
                playbackController = this.controllers.get(this.controllerIndex++);
                this.framesDone = 0;
                this.controllerFrameCount = playbackController.frameCount;
            }
            framePixmap = this.ensurePixmapSize(framePixmap, playbackController.outputWidth, playbackController.outputHeight);
            CountingOutputStream countingOutputStream = null;
            String outputPath = null;
            String controllerName = playbackController.getOutputName();
            String baseName;
            if (this.exportImage.hasMultipleOutputs()) {
                outputPath = controllerName;
                baseName = outputPath;
                if (!outputPath.endsWith(encoder.getExtension())) {
                    outputPath += encoder.getExtension();
                }
                outputPath = new FileHandle(this.exportImage.output).child(outputPath).path();
            } else {
                outputPath = this.exportImage.output;
                baseName = new FileHandle(outputPath).nameWithoutExtension();
            }
            try {
                countingOutputStream = new CountingOutputStream(this.isPreview ? null : EditorGlobals.openOutputStream(outputPath));
                if (this.cancelled) {
                    return framePixmap;
                }
                synchronized (this.progressLock) {
                    this.progressText = baseName;
                }
                encoder.begin(this, countingOutputStream, framePixmap.getWidth(), framePixmap.getHeight(), playbackController.frameCount);
                for (ExportFrameRange rangeItem : playbackController.frameRanges) {
                    if (this.exportImage.isCurrentExport()) {
                        playbackController.exportCurrentFrame(encoder, frameBuffer, framePixmap, controllerName);
                        continue;
                    }
                    playbackController.exportFrameRange(encoder, frameBuffer, framePixmap, controllerName, rangeItem.start, rangeItem.end);
                }
                encoder.finish();
                countingOutputStream.close();
                if (!this.isPreview) continue;
                this.outputBytes += (long)countingOutputStream.count;
            }
            catch (AudioUnavailableException ex) {
                if (ex.fatal && !this.isPreview && outputPath != null) {
                    StreamUtils.closeQuietly(countingOutputStream);
                    new FileHandle(outputPath).deleteDirectory();
                }
                throw ex;
            }
            finally {
                StreamUtils.closeQuietly(countingOutputStream);
            }
        }
        return framePixmap;
    }

    private Pixmap ensurePixmapSize(Pixmap current, int width, int height) {
        if (current == null || current.getWidth() != width || current.getHeight() != height) {
            if (current != null) {
                current.dispose();
            }
            current = new Pixmap(width, height, Format.RGBA8888);
        }
        return current;
    }

    public final MultisampleFrameBuffer createFrameBuffer() {
        try {
            return new MultisampleFrameBuffer(Format.RGBA8888, this.maxOutputWidth, this.maxOutputHeight, this.exportImage.msaa, true);
        }
        catch (RuntimeException ex) {
            try {
                return new MultisampleFrameBuffer(Format.RGBA8888, this.maxOutputWidth, this.maxOutputHeight, this.exportImage.msaa, false);
            }
            catch (RuntimeException fallbackEx) {
                throw new RuntimeException("Unable to create frame buffer: " + this.maxOutputWidth + "x" + this.maxOutputHeight + "\nAre you using the latest graphics drivers?\n" + "Is this buffer size too large for your GPU?", fallbackEx);
            }
        }
    }

    private void addSkeletonControllers(SkeletonModel skeletonModel, boolean isRequired) {
        int animationCount = isRequired ? 1 : 0;
        if (this.exportImage.isCurrentExport()) {
            this.addAnimationControllers(skeletonModel, null);
            return;
        }
        switch (this.exportImage.animationType) {
            case all:
                animationCount = skeletonModel.animations.size;
                for (int j = 0; j < animationCount; ++j) {
                    AnimationModel animation = skeletonModel.animations.get(j);
                    if (!animation.exportEnabled) continue;
                    this.addAnimationControllers(skeletonModel, animation);
                }
                break;
            case current: {
                AnimationModel animation = skeletonModel.getSelectedAnimation(false);
                if (animation == null) {
                    if (animationCount != 0) {
                        throw new RuntimeException("No current animation for skeleton: " + skeletonModel.name);
                    }
                    return;
                }
                if (!animation.exportEnabled) {
                    if (animationCount != 0) {
                        throw new RuntimeException("Animation has export disabled: " + EditorGlobals.describeAnimation(animation));
                    }
                    return;
                }
                this.addAnimationControllers(skeletonModel, animation);
                break;
            }
            case single: {
                AnimationModel animation = (AnimationModel)skeletonModel.animationsRoot.findItemByPath(this.exportImage.animation);
                if (animation == null) {
                    throw new RuntimeException("Animation not found: " + this.exportImage.animation);
                }
                if (!animation.exportEnabled) {
                    throw new RuntimeException("Animation has export disabled: " + EditorGlobals.describeAnimation(animation));
                }
                this.addAnimationControllers(skeletonModel, animation);
                break;
            }
            default:
                throw new RuntimeException("Invalid animation type: " + this.exportImage.animationType);
        }
    }

    private void addAnimationControllers(SkeletonModel skeletonModel, AnimationModel animation) {
        SkinModel skinModel = null;
        switch (this.exportImage.skinType) {
            case all:
                if (this.exportImage.skinNone || skeletonModel.skins.isEmpty()) {
                    AnimationPlaybackController controller = new AnimationPlaybackController(this);
                    controller.addSkeleton(skeletonModel, animation, null);
                    this.controllers.add(controller);
                }
                int skinCount = skeletonModel.skins.size;
                for (int j = 0; j < skinCount; ++j) {
                    AnimationPlaybackController controller = new AnimationPlaybackController(this);
                    controller.addSkeleton(skeletonModel, animation, skeletonModel.skins.get(j));
                    this.controllers.add(controller);
                }
                break;
            case current:
                skinModel = skeletonModel.skin;
                // fall through: a skeleton without a current skin uses the named skin
            case single:
                if (skinModel == null && this.exportImage.skin != null) {
                    skinModel = (SkinModel)skeletonModel.skinsRoot.findItemByPath(this.exportImage.skin);
                    if (skinModel == null) {
                        throw new RuntimeException("Skin not found: " + this.exportImage.skin);
                    }
                }
                AnimationPlaybackController controller = new AnimationPlaybackController(this);
                controller.addSkeleton(skeletonModel, animation, skinModel);
                this.controllers.add(controller);
                break;
            default:
                throw new RuntimeException("Invalid skin type: " + this.exportImage.skinType);
        }
    }

    public final void advanceFrame() {
        synchronized (this.progressLock) {
            ++this.framesDone;
            this.frameProgress = 0.0f;
        }
    }

    public final void setFrameProgress(float progress) {
        synchronized (this.progressLock) {
            this.frameProgress = progress;
        }
    }

    @Override
    public final void fillProgress(ExportProgress exportProgress) {
        synchronized (this.progressLock) {
            exportProgress.text = this.progressText;
            float controllerCount = this.controllers.size;
            if (controllerCount == 0.0f || this.controllerFrameCount == 0) {
                exportProgress.progress = 0.0f;
            } else {
                exportProgress.progress = Math.max(0, this.controllerIndex - 1) / controllerCount + Math.min(1.0f, (float)this.framesDone / (float)this.controllerFrameCount) / controllerCount;
                if (exportProgress.progress < 1.0f) {
                    exportProgress.progress += Math.min(1.0f, this.frameProgress) / this.controllerFrameCount / controllerCount;
                }
            }
            if (this.exportImage instanceof ExportAtlasImage && ((ExportAtlasImage)this.exportImage).packAtlas != null) {
                exportProgress.progress *= 0.75f;
                exportProgress.progress += 0.25f * this.packingProgress;
            }
            if (this.isPacking) {
                exportProgress.current = this.packingDone;
                exportProgress.total = this.packingTotal;
            } else {
                exportProgress.current = this.framesDone;
                exportProgress.total = this.controllerFrameCount;
            }
        }
    }

    public final void checkPreviewTimeout() {
        if (System.currentTimeMillis() > this.previewDeadline) {
            throw new PreviewTimeoutException();
        }
    }

    static final class ImageExportPackingProgressTracker extends ProgressTracker {
        private ImageExportOperation imageExportOperation;

        ImageExportPackingProgressTracker(ImageExportOperation operation) {
            this.imageExportOperation = operation;
        }

        @Override
        public void progress(float progress) {
            synchronized (this.imageExportOperation.progressLock) {
                this.imageExportOperation.progressText = EditorGlobals.localize("Packing: ") + this.getMessage();
                this.imageExportOperation.packingDone = this.count;
                this.imageExportOperation.packingTotal = this.total;
                this.imageExportOperation.packingProgress = progress;
            }
        }

        @Override
        public boolean isCancelled() {
            return this.imageExportOperation.isCancelled();
        }
    }

    static final class ReleaseExportFrameBufferTask implements Runnable {
        private AtomicReference<MultisampleFrameBuffer> frameBufferRef;

        ReleaseExportFrameBufferTask(AtomicReference<MultisampleFrameBuffer> ref) {
            this.frameBufferRef = ref;
        }

        @Override
        public void run() {
            MultisampleFrameBuffer frameBuffer = this.frameBufferRef.get();
            if (frameBuffer != null) {
                frameBuffer.dispose();
            }
            EditorGlobals.editor.isExporting = false;
        }
    }
}
