package com.ownProject.rigflow.editor.export;

public abstract class ExportOperation {
    public volatile boolean cancelled;

    /** Sets {@link #cancelled} and wakes a thread waiting on this operation (see {@link #awaitChange}). */
    public final void cancel() {
        synchronized (this) {
            this.cancelled = true;
            this.notifyAll();
        }
    }

    /** Wakes a thread in {@link #awaitChange}: something it waits for may have changed. */
    public final void signalChange() {
        synchronized (this) {
            this.notifyAll();
        }
    }

    /**
     * Blocks until {@code changeCount} differs from {@code seen} or the operation is cancelled. The thread that
     * changes the count calls {@link #signalChange} afterwards.
     */
    public final void awaitChange(java.util.concurrent.atomic.AtomicInteger changeCount, int seen) throws InterruptedException {
        synchronized (this) {
            while (changeCount.get() == seen && !this.cancelled) {
                this.wait();
            }
        }
    }

    public final boolean isCancelled() {
        return this.cancelled;
    }

    public abstract void runExport(StringBuilder stringBuilder);

    public abstract void fillProgress(ExportProgress exportProgress);
}

