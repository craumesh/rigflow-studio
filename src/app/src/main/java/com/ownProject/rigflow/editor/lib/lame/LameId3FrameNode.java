package com.ownProject.rigflow.editor.lib.lame;

public final class LameId3FrameNode {
    LameId3FrameNode next;
    int frameId;
    String language;
    LameId3FrameText description = new LameId3FrameText();
    LameId3FrameText content = new LameId3FrameText();
}

