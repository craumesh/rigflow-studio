package com.ownProject.rigflow.editor.export;

public final class ExportProgress {
    public String text = "";
    public int current;
    public int total;
    public float progress;

    public synchronized void update(String newText, int newCurrent, int newTotal, float newProgress) {
        this.text = newText;
        this.current = newCurrent;
        this.total = newTotal;
        this.progress = newProgress;
    }

    public synchronized void copyFrom(ExportProgress other) {
        this.text = other.text;
        this.current = other.current;
        this.total = other.total;
        this.progress = other.progress;
    }
}

