package org.rigflow.editor.export.ui;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.export.ImageExportOperation;
import org.rigflow.editor.graphics.MultisampleFrameBuffer;
import java.util.concurrent.atomic.AtomicReference;

public final class AcquireExportFrameBufferTask implements Runnable {
    private AtomicReference<MultisampleFrameBuffer> frameBufferRef;
    private ImageExportOperation operation;

    public AcquireExportFrameBufferTask(ImageExportOperation imageExportOperation, AtomicReference<MultisampleFrameBuffer> ref) {
        this.operation = imageExportOperation;
        this.frameBufferRef = ref;
    }

    @Override
    public void run() {
        if (this.operation.cancelled) {
            return;
        }
        EditorGlobals.editor.isExporting = true;
        this.frameBufferRef.set(this.operation.createFrameBuffer());
    }
}

