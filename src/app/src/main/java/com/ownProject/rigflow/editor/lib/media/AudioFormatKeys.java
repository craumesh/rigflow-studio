package com.ownProject.rigflow.editor.lib.media;

import java.nio.ByteOrder;
import javax.sound.sampled.AudioFormat;

public final class AudioFormatKeys extends FormatKeys {
    public static final String ENCODING_PCM_SIGNED = AudioFormat.Encoding.PCM_SIGNED.toString();
    public static final String ENCODING_PCM_UNSIGNED = AudioFormat.Encoding.PCM_UNSIGNED.toString();
    public static final String ENCODING_ULAW = AudioFormat.Encoding.ULAW.toString();
    public static final String ENCODING_ALAW = AudioFormat.Encoding.ALAW.toString();
    public static final FormatKey SAMPLE_SIZE_IN_BITS = new FormatKey("sampleSizeInBits", Integer.class);
    public static final FormatKey CHANNELS = new FormatKey("channels", Integer.class);
    public static final FormatKey FRAME_SIZE = new FormatKey("frameSize", Integer.class);
    public static final FormatKey BYTE_ORDER = new FormatKey("byteOrder", ByteOrder.class);
    public static final FormatKey SAMPLE_RATE = new FormatKey("sampleRate", Rational.class);
    public static final FormatKey SIGNED = new FormatKey("signed", Boolean.class);
}

