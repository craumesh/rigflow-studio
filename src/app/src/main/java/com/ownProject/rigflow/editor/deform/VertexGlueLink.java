package com.ownProject.rigflow.editor.deform;

import java.util.Objects;

/**
 * Seam stitch constraint locking two vertices across separate mesh slots together.
 */
public record VertexGlueLink(
        String id,
        String skeletonName,
        String slotA,
        int vertexIndexA,
        String slotB,
        int vertexIndexB,
        float weightA,
        boolean enabled) {

    public VertexGlueLink {
        Objects.requireNonNull(id, "id must not be null");
        skeletonName = skeletonName == null ? "" : skeletonName;
        Objects.requireNonNull(slotA, "slotA must not be null");
        Objects.requireNonNull(slotB, "slotB must not be null");
        vertexIndexA = Math.max(0, vertexIndexA);
        vertexIndexB = Math.max(0, vertexIndexB);
        weightA = Math.max(0.0f, Math.min(1.0f, Float.isFinite(weightA) ? weightA : 0.5f));
    }
}
