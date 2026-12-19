package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;

public final class LinkedMeshRef {
    public String parent;
    public String skin;
    public int slotIndex;
    public MeshAttachment mesh;
    public boolean inheritDeform;

    public LinkedMeshRef(MeshAttachment mesh, String skin, int slotIndex, String parent, boolean inheritDeform) {
        this.mesh = mesh;
        this.skin = skin;
        this.slotIndex = slotIndex;
        this.parent = parent;
        this.inheritDeform = inheritDeform;
    }
}

