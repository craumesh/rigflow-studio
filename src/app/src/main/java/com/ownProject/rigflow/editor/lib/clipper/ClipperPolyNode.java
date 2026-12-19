package com.ownProject.rigflow.editor.lib.clipper;

import java.util.ArrayList;

public final class ClipperPolyNode {
    ClipperPolyNode parent;
    final ClipperPath polygon = new ClipperPath();
    int index;
    int joinType;
    int endType;
    final ArrayList<ClipperPolyNode> children = new ArrayList<>();
}

