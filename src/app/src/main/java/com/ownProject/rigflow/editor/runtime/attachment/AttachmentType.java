package com.ownProject.rigflow.editor.runtime.attachment;

public enum AttachmentType {
    region,
    boundingbox,
    mesh,
    linkedmesh,
    path,
    point,
    clipping;

    public static final AttachmentType[] VALUES;

    private AttachmentType() {
    }

    static {
        VALUES = AttachmentType.values();
    }
}

