package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.awt.image.BufferedImage;

final class PackerAlphaProcessor extends ImageProcessor {
    private RigflowPackerSettings packerSettings;
    private EditorTexturePacker editorTexturePacker;

    PackerAlphaProcessor(EditorTexturePacker packer, RigflowPackerSettings baseSettings, RigflowPackerSettings settings) {
        super(baseSettings);
        this.editorTexturePacker = packer;
        this.packerSettings = settings;
    }

    @Override
    protected Rect stripWhitespace(String name, BufferedImage image) {
        FloatArray polygon = this.editorTexturePacker.polygonsByName.get(name);
        int imageWidth = polygon != null && image.getAlphaRaster() != null ? 1 : 0;
        if (imageWidth != 0) {
            imageWidth = this.packerSettings.packing == PackingMode.polygons || this.packerSettings.stripWhitespaceX || this.packerSettings.stripWhitespaceY ? 1 : 0;
        }
        if (imageWidth == 0) {
            return super.stripWhitespace(name, image);
        }
        float scale = this.getScale();
        imageWidth = image.getWidth();
        int imageHeight = image.getHeight();
        int minY = Integer.MAX_VALUE;
        int minX = Integer.MAX_VALUE;
        int maxY = 0;
        int maxX = 0;
        int count = polygon.size;
        for (int j = 0; j < count; j += 2) {
            float px = polygon.get(j) * scale;
            float py = imageHeight - polygon.get(j + 1) * scale;
            minY = Math.min(minY, (int)py);
            minX = Math.min(minX, (int)px);
            maxY = Math.max(maxY, Math.min((int)EditorGlobals.ceilSnap(py), imageHeight));
            maxX = Math.max(maxX, Math.min((int)EditorGlobals.ceilSnap(px), imageWidth));
        }
        return new Rect(image, minX, minY, maxX - minX, maxY - minY, false);
    }
}

