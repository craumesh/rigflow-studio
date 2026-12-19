package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.graphics.MultisampleFrameBuffer;
import com.ownProject.rigflow.editor.playback.AnimationPlaybackController;

public final class RenderExportFrameTask implements Runnable {
    private MultisampleFrameBuffer frameBuffer;
    private Pixmap targetPixmap;
    private ImageSequenceEncoder encoder;
    private AnimationPlaybackController controller;

    public RenderExportFrameTask(AnimationPlaybackController playbackController, MultisampleFrameBuffer buffer, Pixmap pixmap, ImageSequenceEncoder sequenceEncoder) {
        this.controller = playbackController;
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
            for (int j = 0; j < skeletonCount; ++j) {
                this.controller.skeletons.get(j).updateWorldTransform();
            }
            this.controller.hideHiddenSlots();
            if (this.controller.imageExportOperation.cancelled) {
                return;
            }
            this.controller.draw(this.frameBuffer, this.targetPixmap, this.encoder.getColor());
        }
        finally {
            this.controller.exitAnimateMode();
            this.controller.restoreSkins();
        }
    }
}

