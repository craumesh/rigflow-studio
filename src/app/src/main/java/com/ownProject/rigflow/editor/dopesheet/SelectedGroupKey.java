package com.ownProject.rigflow.editor.dopesheet;

import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import java.util.Objects;

public final class SelectedGroupKey {
    AnimationKey animationKey;
    TimelineGroupModel timelineGroupModel;

    public SelectedGroupKey(AnimationKey sourceKey) {
        this.animationKey = sourceKey.childKeys.first();
        this.timelineGroupModel = sourceKey.timelineGroupModel;
    }

    public int hashCode() {
        int hash = 1;
        hash = hash * 31 + (this.animationKey == null ? 0 : this.animationKey.hashCode());
        hash = hash * 31 + (this.timelineGroupModel == null ? 0 : this.timelineGroupModel.hashCode());
        return hash;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null) {
            return false;
        }
        if (this.getClass() != other.getClass()) {
            return false;
        }
        SelectedGroupKey otherEntry = (SelectedGroupKey)other;
        return Objects.equals(this.animationKey, otherEntry.animationKey) && Objects.equals(this.timelineGroupModel, otherEntry.timelineGroupModel);
    }
}

