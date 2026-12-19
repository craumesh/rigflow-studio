package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.util.ArrayList;

public abstract class CodecRegistry {
    private static CodecRegistry instance;

    public static synchronized CodecRegistry getInstance() {
        if (instance == null) {
            instance = new DefaultCodecRegistry();
            instance.init();
        }
        return instance;
    }

    protected abstract void init();

    public abstract String[] getCodecClasses(MediaFormat inputFormat, MediaFormat outputFormat);

    public final MediaCodec[] getCodecs(MediaFormat inputFormat, MediaFormat outputFormat) {
        String[] classNames = this.getCodecClasses(inputFormat, outputFormat);
        ArrayList<MediaCodec> codecs = new ArrayList<>(classNames.length);
        for (int j = 0; j < classNames.length; ++j) {
            try {
                codecs.add((MediaCodec)Class.forName(classNames[j]).newInstance());
            }
            catch (Throwable e) {
                EditorGlobals.logWarning("Codec not found: " + classNames[j]);
                this.unregisterCodec(classNames[j]);
            }
        }
        ArrayList<MediaCodec> codecList = codecs;
        return codecList.toArray(new MediaCodec[codecList.size()]);
    }

    public abstract void unregisterCodec(String codecClass);
}

