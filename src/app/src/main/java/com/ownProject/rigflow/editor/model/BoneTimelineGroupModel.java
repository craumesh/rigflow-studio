package com.ownProject.rigflow.editor.model;

final class BoneTimelineGroupModel extends TimelineGroupModel {
    final BoneModel boneModel;

    BoneTimelineGroupModel(BoneModel bone) {
        this.boneModel = bone;
        this.bone = this.boneModel;
    }

    @Override
    public boolean isExpandable() {
        return false;
    }
}

