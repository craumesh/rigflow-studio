package com.ownProject.rigflow.editor.lib.kryo;

public class DoubleArraySerializer extends KryoSerializer<double[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, double[] array) {
        if (array == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(array.length + 1, true);
        int length = array.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeDouble(array[j]);
        }
    }

    @Override
    public double[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        double[] array = new double[--length];
        for (int j = 0; j < length; ++j) {
            array[j] = kryoInput.readDouble();
        }
        return array;
    }
}

