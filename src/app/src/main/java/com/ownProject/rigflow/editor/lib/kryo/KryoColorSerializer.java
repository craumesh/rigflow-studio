package com.ownProject.rigflow.editor.lib.kryo;
import com.badlogic.gdx.graphics.Color;

public class KryoColorSerializer extends KryoSerializer<Color> {
    
    @Override
    public Color readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        return new Color(kryoInput.readInt());
    }

    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, Color color) {
        kryoOutput.writeInt(Color.rgba8888(color));
    }
}

