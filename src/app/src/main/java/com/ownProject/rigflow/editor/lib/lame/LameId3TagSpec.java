package com.ownProject.rigflow.editor.lib.lame;

import java.util.ArrayList;

public final class LameId3TagSpec {
    int flags;
    String title;
    String artist;
    String album;
    String comment;
    int trackId3v1;
    byte[] albumArt;
    int albumArtSize;
    int paddingSize;
    int albumArtMimeType;
    ArrayList<String> frameValues;
    int numValues;
    LameId3FrameNode v2Head;
    LameId3FrameNode v2Tail;
}

