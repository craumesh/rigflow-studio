package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.runtime.Slot;

/**
 * Reentrant thread-confined render pass state used by model attachment classes without depending on UI panels or
 * viewport singletons.
 */
public final class RenderPassContext {
    private static int suppressEditorDeformDepth;

    private RenderPassContext() {
    }

    public static Scope suppressEditorDeform() {
        ++suppressEditorDeformDepth;
        return new Scope();
    }

    public static boolean shouldApplyEditorDeform() {
        return suppressEditorDeformDepth == 0;
    }

    public static void syncSlotDeform(Slot slot, FloatArray deformWeights, boolean animateMode) {
        if (suppressEditorDeformDepth == 0) {
            FloatArray deform = slot.deform;
            deform.size = 0;
            if (animateMode) {
                deform.addAll(deformWeights);
            }
        }
    }

    public static final class Scope implements AutoCloseable {
        private boolean closed;

        private Scope() {
        }

        @Override
        public void close() {
            if (!this.closed) {
                this.closed = true;
                if (suppressEditorDeformDepth > 0) {
                    --suppressEditorDeformDepth;
                }
            }
        }
    }
}
