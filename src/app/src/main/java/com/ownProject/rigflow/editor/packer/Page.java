package com.ownProject.rigflow.editor.packer;
import com.badlogic.gdx.utils.Array;

public class Page {
    public String imageName;
    public Array<Rect> outputRects;
    public Array<Rect> remainingRects;
    public int occupancy;
    public int x;
    public int y;
    public int width;
    public int height;
    public int imageWidth;
    public int imageHeight;
}

