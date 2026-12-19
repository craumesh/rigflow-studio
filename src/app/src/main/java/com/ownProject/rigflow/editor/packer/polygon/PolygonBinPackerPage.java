package com.ownProject.rigflow.editor.packer.polygon;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.packer.Page;

public final class PolygonBinPackerPage extends Page {
    public Array<PackerPolygon> placedPolygons;
    public Array<PackerPolygon> unplacedPolygons;
    public Array<PackerPolygon> placedOutlines;
}

