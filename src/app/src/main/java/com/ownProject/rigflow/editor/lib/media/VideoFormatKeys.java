package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.export.ImageExportOperation;

public final class VideoFormatKeys extends FormatKeys {
    public static final FormatKey WIDTH_KEY = new FormatKey("dimX", "width", Integer.class);
    public static final FormatKey HEIGHT_KEY = new FormatKey("dimY", "height", Integer.class);
    public static final FormatKey DEPTH_KEY = new FormatKey("dimZ", "depth", Integer.class);
    public static final FormatKey DATA_CLASS_KEY = new FormatKey("dataClass", Class.class);
    public static final FormatKey COMPRESSOR_NAME_KEY = new FormatKey("compressorName", String.class);
    private static FormatKey PIXEL_ASPECT_RATIO_KEY = new FormatKey("pixelAspectRatio", Rational.class);
    public static final FormatKey FIXED_FRAME_RATE_KEY = new FormatKey("fixedFrameRate", Boolean.class);
    private static FormatKey INTERLACE_KEY = new FormatKey("interlace", Boolean.class);
    public static final FormatKey QUALITY_KEY = new FormatKey("quality", Float.class);
    public static final FormatKey PLAN_KEY = new FormatKey("plan", ImageExportOperation.class);
}

