package com.ownProject.rigflow.editor.packer;
import com.badlogic.gdx.utils.FloatArray;

public abstract class ProgressTracker {
    private float scale = 1.0f;
    private float lastUpdate;
    private final FloatArray portions = new FloatArray(8);
    private String message = "";
    public int count;
    public int total;

    public void reset() {
        this.scale = 1.0f;
        this.message = "";
        this.count = 0;
        this.total = 0;
        this.progress(0.0f);
    }

    public final void start(float portion) {
        if (portion == 0.0f) {
            throw new IllegalArgumentException("portion cannot be 0.");
        }
        this.portions.add(this.lastUpdate);
        this.portions.add(this.scale * portion);
        this.portions.add(this.scale);
        this.scale *= portion;
    }

    public final boolean update(int completed, int totalCount) {
        this.updatePercent(totalCount == 0 ? 0.0f : (float)completed / (float)totalCount);
        return this.isCancelled();
    }

    private void updatePercent(float percent) {
        this.lastUpdate = this.portions.get(this.portions.size - 3) + this.portions.get(this.portions.size - 2) * percent;
        this.progress(this.lastUpdate);
    }

    public final void end() {
        this.scale = this.portions.pop();
        float portion = this.portions.pop();
        this.lastUpdate = this.portions.pop() + portion;
        this.progress(this.lastUpdate);
    }

    public boolean isCancelled() {
        return false;
    }

    public final void setMessage(String message) {
        this.message = message;
        this.progress(this.lastUpdate);
    }

    public final String getMessage() {
        return this.message;
    }

    public abstract void progress(float progress);
}

