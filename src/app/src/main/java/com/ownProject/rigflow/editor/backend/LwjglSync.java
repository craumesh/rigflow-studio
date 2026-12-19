package com.ownProject.rigflow.editor.backend;

/**
 * Frame rate limiter, a port of LWJGL 2's {@code Display.sync}: sleeps until the next frame is due,
 * using short sleeps plus yields near the deadline and adapting to how long sleeps really take.
 */
final class LwjglSync {
    private static final long NANOS_IN_SECOND = 1000L * 1000L * 1000L;

    private long nextFrame;
    private boolean initialised;
    private final RunningAvg sleepDurations = new RunningAvg(10);
    private final RunningAvg yieldDurations = new RunningAvg(10);

    /** Waits so that this method returns at most {@code fps} times per second. */
    void sync(int fps) {
        if (fps <= 0) {
            return;
        }
        if (!this.initialised) {
            this.initialise();
        }
        try {
            for (long t0 = System.nanoTime(), t1; this.nextFrame - t0 > this.sleepDurations.avg(); t0 = t1) {
                Thread.sleep(1);
                this.sleepDurations.add((t1 = System.nanoTime()) - t0);
            }
            this.sleepDurations.dampenForLowResTicker();
            for (long t0 = System.nanoTime(), t1; this.nextFrame - t0 > this.yieldDurations.avg(); t0 = t1) {
                Thread.yield();
                this.yieldDurations.add((t1 = System.nanoTime()) - t0);
            }
        }
        catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        this.nextFrame = Math.max(this.nextFrame + NANOS_IN_SECOND / fps, System.nanoTime());
    }

    private void initialise() {
        this.initialised = true;
        this.sleepDurations.init(1000 * 1000);
        this.yieldDurations.init((int)(-(System.nanoTime() - System.nanoTime()) * 1.333));
        this.nextFrame = System.nanoTime();
    }

    private static final class RunningAvg {
        private final long[] slots;
        private int offset;
        private static final long DAMPEN_THRESHOLD = 10 * 1000L * 1000L;
        private static final float DAMPEN_FACTOR = 0.9f;

        RunningAvg(int slotCount) {
            this.slots = new long[slotCount];
        }

        void init(long value) {
            while (this.offset < this.slots.length) {
                this.slots[this.offset++] = value;
            }
        }

        void add(long value) {
            this.slots[this.offset++ % this.slots.length] = value;
            this.offset %= this.slots.length;
        }

        long avg() {
            long sum = 0;
            for (long slot : this.slots) {
                sum += slot;
            }
            return sum / this.slots.length;
        }

        void dampenForLowResTicker() {
            if (this.avg() > DAMPEN_THRESHOLD) {
                for (int i = 0; i < this.slots.length; i++) {
                    this.slots[i] *= DAMPEN_FACTOR;
                }
            }
        }
    }
}
