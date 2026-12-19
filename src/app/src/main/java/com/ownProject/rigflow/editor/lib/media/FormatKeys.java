package com.ownProject.rigflow.editor.lib.media;

public class FormatKeys {
    public static final FormatKey MEDIA_TYPE_KEY = new FormatKey("mediaType", MediaType.class);
    public static final FormatKey ENCODING_KEY = new FormatKey("encoding", String.class);
    public static final FormatKey MIME_TYPE_KEY = new FormatKey("mimeType", String.class);
    public static final FormatKey FRAME_RATE_KEY = new FormatKey("frameRate", Rational.class);
    public static final FormatKey KEY_FRAME_INTERVAL_KEY = new FormatKey("keyFrameInterval", Integer.class);
}

