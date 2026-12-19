package com.ownProject.rigflow.editor.export.ui;

public final class ExportFrameRange {
    public int start;
    public int end;
    public int pauseFrames;

    public int getFrameCount() {
        return this.end - this.start;
    }
}

