package org.rigflow.editor.mesh;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.properties.attachment.RegionAttachmentPropertyPanel;
import org.rigflow.editor.undo.UndoManager;

public final class DuplicateLinkedMeshListener extends ChangeListener {
    private RegionAttachmentPropertyPanel regionPanel;

    public DuplicateLinkedMeshListener(RegionAttachmentPropertyPanel regionPanel) {
        this.regionPanel = regionPanel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        UndoManager.beginGroup();
        MeshAttachmentModel sourceMesh = (MeshAttachmentModel)this.regionPanel.attachmentModel;
        MeshAttachmentModel linkedMesh = (MeshAttachmentModel)sourceMesh.duplicate(false);
        UndoManager.record(sourceMesh.linkedMeshes);
        linkedMesh.inheritDeform = true;
        linkedMesh.setParentMesh(sourceMesh);
        linkedMesh.updateAttachment();
        SkeletonModel skeleton = linkedMesh.getActiveSkeleton();
        EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
        MeshAttachmentModel selection = linkedMesh;
        EditorGlobals.tree.selectItem(selection, true);
    }
}

