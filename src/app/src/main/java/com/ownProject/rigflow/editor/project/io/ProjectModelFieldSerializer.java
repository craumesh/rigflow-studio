package com.ownProject.rigflow.editor.project.io;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.lib.kryo.Kryo;
import com.ownProject.rigflow.editor.lib.kryo.KryoException;
import com.ownProject.rigflow.editor.lib.kryo.KryoInput;
import com.ownProject.rigflow.editor.lib.kryo.TaggedFieldSerializer;
import com.ownProject.rigflow.editor.model.PostLoadNormalizable;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;

class ProjectModelFieldSerializer extends TaggedFieldSerializer {
    private ProjectIO ownerProjectIO;

    public ProjectModelFieldSerializer(ProjectIO projectIO, Class type) {
        super(projectIO.kryo, type);
        this.ownerProjectIO = projectIO;
    }

    @Override
    public Object readObject(Kryo kryo, KryoInput kryoInput, Class cls) {
        Object value = super.readObject(kryo, kryoInput, cls);
        if (value instanceof PostLoadNormalizable) {
            PostLoadNormalizable postLoadNormalizable = (PostLoadNormalizable)value;
            try {
                postLoadNormalizable.normalizeLoaded();
            }
            catch (KryoException e) {
                throw e;
            }
            catch (RuntimeException e) {
                this.ownerProjectIO.pendingNormalize.add(postLoadNormalizable);
                EditorGlobals.logDebug("Deserializer failed: " + value.getClass().getSimpleName(), e);
            }
        }
        if (value instanceof TooltipProvider) {
            this.ownerProjectIO.pendingIndexUpdates.add((TooltipProvider)value);
        }
        return value;
    }

    @Override
    public Object createCopy(Kryo kryo, Object obj) {
        if (this.ownerProjectIO.copyTarget != null) {
            return this.ownerProjectIO.copyTarget;
        }
        return super.createCopy(kryo, obj);
    }
}

