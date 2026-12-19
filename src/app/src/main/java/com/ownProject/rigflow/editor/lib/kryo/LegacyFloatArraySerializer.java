package com.ownProject.rigflow.editor.lib.kryo;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.project.io.ProjectIO;

public final class LegacyFloatArraySerializer extends KryoSerializer<FloatArray> {
    private KryoFloatArraySerializer kryoFloatArraySerializer;

    public LegacyFloatArraySerializer(ProjectIO projectIO, KryoFloatArraySerializer floatArraySerializer) {
        this.kryoFloatArraySerializer = floatArraySerializer;
    }

    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, FloatArray floatArray) {
    }

    @Override
    public FloatArray readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        return ProjectIO.loadVersion() < 15 ? this.kryoFloatArraySerializer.readObject(kryo, kryoInput, cls) : new FloatArray();
    }
}

