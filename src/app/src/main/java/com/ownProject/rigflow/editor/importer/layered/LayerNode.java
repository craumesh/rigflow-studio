package com.ownProject.rigflow.editor.importer.layered;

/**
 * Single parsed layer or folder group from a layered raster document (PSD or Krita KRA).
 *
 * @param name display name of the layer or group
 * @param groupPath slash-delimited enclosing folder hierarchy (empty for root layers)
 * @param left X pixel offset in canvas coordinates (top-left origin)
 * @param top Y pixel offset in canvas coordinates (top-left origin)
 * @param width layer bitmap width in pixels (0 for empty/group layers)
 * @param height layer bitmap height in pixels (0 for empty/group layers)
 * @param opacity normalized layer opacity in {@code [0, 1]}
 * @param visible whether the layer is visible in the source document
 * @param blendModeKey 4-char PSD blend key (e.g. {@code "norm"}, {@code "mul "}, {@code "scrn"}) or Krita composite op
 * @param clippingMask {@code true} when clipped onto the base layer immediately beneath it
 * @param isGroup {@code true} for folder/group nodes that carry no pixels
 * @param rgbaPixels straight RGBA8888 pixels ({@code width * height * 4} bytes), or {@code null} when empty/group
 */
public record LayerNode(
        String name,
        String groupPath,
        int left,
        int top,
        int width,
        int height,
        float opacity,
        boolean visible,
        String blendModeKey,
        boolean clippingMask,
        boolean isGroup,
        byte[] rgbaPixels) {

    public LayerNode {
        name = (name == null || name.isBlank()) ? "layer" : name;
        groupPath = groupPath == null ? "" : groupPath;
        width = Math.max(0, width);
        height = Math.max(0, height);
        opacity = Math.max(0.0f, Math.min(1.0f, Float.isFinite(opacity) ? opacity : 1.0f));
        blendModeKey = (blendModeKey == null || blendModeKey.isEmpty()) ? "norm" : blendModeKey;
    }

    public boolean hasPixels() {
        return !this.isGroup && this.width > 0 && this.height > 0 && this.rgbaPixels != null
                && this.rgbaPixels.length >= this.width * this.height * 4;
    }
}
