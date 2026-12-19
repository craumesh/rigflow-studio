package com.ownProject.rigflow.editor.lib.kryo;

public class StringArraySerializer extends KryoSerializer<String[]> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, String[] stringArray) {
        if (stringArray == null) {
            kryoOutput.writeByte((byte)0);
            return;
        }
        kryoOutput.writeVarInt(stringArray.length + 1, true);
        int length = stringArray.length;
        for (int j = 0; j < length; ++j) {
            kryoOutput.writeString(stringArray[j]);
        }
    }

    @Override
    public String[] readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        int length = kryoInput.readVarInt(true);
        if (length == 0) {
            return null;
        }
        String[] stringArray = new String[--length];
        for (int j = 0; j < length; ++j) {
            stringArray[j] = kryoInput.readString();
        }
        return stringArray;
    }
}

