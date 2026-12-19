package com.ownProject.rigflow.editor.packer.polygon;

enum PolygonPlacementMode {
    bottomLeft,
    closeToOrigin;

    static final PolygonPlacementMode[] cachedValues;

    private PolygonPlacementMode() {
    }

    static {
        cachedValues = PolygonPlacementMode.values();
    }
}

