package com.ownProject.rigflow.editor.lib.clipper;

public final class ClipperLocalMinima {
    long y;
    ClipperEdge leftBound;
    ClipperEdge rightBound;
    ClipperLocalMinima next;

    protected ClipperLocalMinima(ClipperBase owner) {
    }
}

