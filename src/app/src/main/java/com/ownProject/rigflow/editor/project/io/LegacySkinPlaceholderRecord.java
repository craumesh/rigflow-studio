package com.ownProject.rigflow.editor.project.io;

import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;

public final class LegacySkinPlaceholderRecord extends LegacyRegionRecord {
    public SkinPlaceholderModel toSkinPlaceholder(SkinPlaceholderModel placeholder) {
        placeholder.slot = this.slotModel;
        placeholder.name = this.name;
        if (this.visible) {
            this.slotModel.animateAttachment = placeholder;
        }
        if (this.selectable) {
            this.slotModel.activeAttachment = placeholder;
        }
        placeholder.exportEnabled = this.exportEnabled;
        return placeholder;
    }
}

