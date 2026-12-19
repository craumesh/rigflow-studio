package com.ownProject.rigflow.editor.graphics;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.glutils.FileTextureData;

public final class TrimOffsetTextureData extends FileTextureData {
    public float offsetX;
    public float offsetY;

    public TrimOffsetTextureData(FileHandle fileHandle, Pixmap pixmap) {
        super(fileHandle, pixmap, Format.RGBA8888, false);
    }
}

