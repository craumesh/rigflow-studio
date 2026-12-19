package com.ownProject.rigflow.editor.packer;

import java.awt.RenderingHints;

public enum ResamplingFilter {
    nearest(RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR),
    bilinear(RenderingHints.VALUE_INTERPOLATION_BILINEAR),
    bicubic(RenderingHints.VALUE_INTERPOLATION_BICUBIC);

    public final Object value;

    private ResamplingFilter(Object hint) {
        this.value = hint;
    }
}

