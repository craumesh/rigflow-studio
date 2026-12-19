package com.ownProject.rigflow.editor.lib.kryo;

public class FloatArraySerializer extends KryoSerializer<float[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, float[] floats) {
        if (floats == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(floats.length + 1, true);
        int length = floats.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeFloat(floats[j]);
        }
    }

    @Override
    public float[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        float[] floats = new float[--length];
        for (int j = 0; j < length; ++j) {
            floats[j] = kryoInput.readFloat();
        }
        return floats;
    }
}

