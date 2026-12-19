package com.ownProject.rigflow.editor.project.io;

import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.runtime.animation.SequencePlayMode;

public class LegacyRegionRecord {
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public int intValue;
    @ModelField(id=1001, group="identity")
    public SlotModel slotModel;
    @ModelField(id=1002, group="identity")
    public String name;
    @ModelField(id=1003, group="identity")
    public float x;
    @ModelField(id=1004, group="identity")
    public float y;
    @ModelField(id=1005, group="identity")
    public float scaleX = 1.0f;
    @ModelField(id=1006, group="identity")
    public float scaleY = 1.0f;
    @ModelField(id=1007, group="identity")
    public float rotation;
    // Stored by old project versions (tag 1008) but never used when converting to a region attachment.
    @ModelField(id=1008, group="identity")
    public float ignoredValue;
    @ModelField(id=1009, group="identity")
    public SequencePlayMode sequencePlayMode;
    @ModelField(id=1010, group="identity")
    public float width;
    @ModelField(id=1011, group="identity")
    public float height;
    @ModelField(id=1012, group="identity")
    public boolean visible = true;
    @ModelField(id=1013, group="identity")
    public boolean selectable = true;
    @ModelField(id=1014, group="identity")
    public SkinPlaceholderModel placeholder;
    @ModelField(id=1015, group="identity")
    public boolean exportEnabled = true;

    public RegionAttachmentModel toRegionAttachment(RegionAttachmentModel region) {
        region.slot = this.slotModel;
        region.name = this.name;
        region.setImagePath("");
        region.x = this.x;
        region.y = this.y;
        region.scaleX = this.scaleX;
        region.scaleY = this.scaleY;
        region.rotation = this.rotation;
        region.width = this.width;
        region.height = this.height;
        if (this.visible) {
            this.slotModel.animateAttachment = region;
        }
        if (this.selectable) {
            this.slotModel.activeAttachment = region;
        }
        region.skinPlaceholder = this.placeholder;
        region.exportEnabled = this.exportEnabled;
        return region;
    }
}

