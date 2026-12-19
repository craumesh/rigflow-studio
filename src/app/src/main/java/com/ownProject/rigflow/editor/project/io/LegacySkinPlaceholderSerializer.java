package com.ownProject.rigflow.editor.project.io;

import com.ownProject.rigflow.editor.lib.kryo.Kryo;
import com.ownProject.rigflow.editor.lib.kryo.KryoInput;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;

final class LegacySkinPlaceholderSerializer extends ProjectModelFieldSerializer {
    private ProjectIO projectIO;

    public LegacySkinPlaceholderSerializer(ProjectIO projectIO) {
        super(projectIO, LegacySkinPlaceholderRecord.class);
        this.projectIO = projectIO;
    }

    @Override
    public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        SkinPlaceholderModel placeholderModel = new SkinPlaceholderModel();
        this.projectIO.pendingInstance = placeholderModel;
        LegacySkinPlaceholderRecord record = (LegacySkinPlaceholderRecord)super.readObject(kryo, kryoInput, LegacySkinPlaceholderRecord.class);
        record.toSkinPlaceholder(placeholderModel);
        return placeholderModel;
    }
}

