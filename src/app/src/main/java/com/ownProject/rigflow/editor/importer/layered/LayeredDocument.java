package com.ownProject.rigflow.editor.importer.layered;

import java.util.List;

/**
 * Parsed multi-layer raster document in bottom-to-top paint order (matching RigFlow draw order).
 */
public record LayeredDocument(
        String title,
        int canvasWidth,
        int canvasHeight,
        List<LayerNode> layers,
        String sourceFormat) {

    public LayeredDocument {
        title = (title == null || title.isBlank()) ? "document" : title;
        canvasWidth = Math.max(1, canvasWidth);
        canvasHeight = Math.max(1, canvasHeight);
        layers = layers == null ? List.of() : List.copyOf(layers);
        sourceFormat = (sourceFormat == null || sourceFormat.isBlank()) ? "PSD" : sourceFormat;
    }
}
