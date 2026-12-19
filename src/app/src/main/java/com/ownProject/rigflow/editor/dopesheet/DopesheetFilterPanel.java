package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.TiledDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.PlaceholderTimeline;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.project.io.LegacyFlipYTimeline;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.tool.CurrentToolFilterKey;
import com.ownProject.rigflow.editor.ui.menu.FilterToggleButton;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuItemButton;
import com.ownProject.rigflow.editor.ui.toolbar.MainToolbar;

public final class DopesheetFilterPanel extends FilterToggleButton {
    private final ObjectMap<Class<?>, PopupMenuItemButton> itemsByTimeline = new ObjectMap<>();
    public PopupMenuItemButton currentToolItem;
    private TiledDrawable separatorDrawable;

    public DopesheetFilterPanel() {
        super(EditorGlobals.prefs.dopesheetFilters, EditorGlobals.prefs.dopesheetFilter);
        PopupMenuItemButton rotateItem = this.selectionPopupMenu.addItem("icon-rotate", EditorGlobals.localize("Rotate"), "rotate");
        PopupMenuItemButton translateItem = this.selectionPopupMenu.addItem("icon-translate", EditorGlobals.localize("Translate"), "translate");
        PopupMenuItemButton scaleItem = this.selectionPopupMenu.addItem("icon-scale", EditorGlobals.localize("Scale"), "scale");
        PopupMenuItemButton shearItem = this.selectionPopupMenu.addItem("icon-shear", EditorGlobals.localize("Shear"), "shear");
        this.currentToolItem = this.selectionPopupMenu.addItem("icon-currentToolFilter", EditorGlobals.localize("Current tool"), "tool");
        PopupMenuItemButton colorItem = this.selectionPopupMenu.addItem("icon-color", EditorGlobals.localize("Color"), "color");
        PopupMenuItemButton attachmentItem = this.selectionPopupMenu.addItem("icon-attachment", EditorGlobals.localize("Attach"), "attach");
        PopupMenuItemButton deformItem = this.selectionPopupMenu.addItem("icon-mesh", EditorGlobals.localize("Deform"), "deform");
        PopupMenuItemButton ikItem = this.selectionPopupMenu.addItem("icon-constraintIK-colored", EditorGlobals.localize("IK"), "ik");
        PopupMenuItemButton transformItem = this.selectionPopupMenu.addItem("icon-constraintTransform-colored", EditorGlobals.localize("Transform"), "transform");
        PopupMenuItemButton pathItem = this.selectionPopupMenu.addItem("icon-constraintPath-colored", EditorGlobals.localize("Path"), "path");
        PopupMenuItemButton eventItem = this.selectionPopupMenu.addItem("icon-event", EditorGlobals.localize("Event"), "event");
        PopupMenuItemButton drawOrderItem = this.selectionPopupMenu.addItem("icon-drawOrderRoot", EditorGlobals.localize("Draw order"), "drawOrder");
        this.selectionPopupMenu.getCell(this.currentToolItem).padBottom(7.0f);
        this.separatorDrawable = EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz-light");
        rotateItem.getImageCell().padLeft(4.0f);
        translateItem.getImageCell().padLeft(4.0f);
        scaleItem.getImageCell().padLeft(4.0f);
        shearItem.getImageCell().padLeft(4.0f);
        this.currentToolItem.getImageCell().padLeft(3.0f).padBottom(-2.0f).padTop(2.0f);
        colorItem.getImageCell().padLeft(4.0f);
        attachmentItem.getImageCell().padLeft(4.0f);
        ikItem.getImageCell().padLeft(6.0f);
        eventItem.getImageCell().padLeft(6.0f);
        drawOrderItem.getImageCell().padLeft(6.0f);
        rotateItem.getLabelCell().padLeft(-2.0f);
        translateItem.getLabelCell().padLeft(-2.0f);
        scaleItem.getLabelCell().padLeft(-1.0f);
        shearItem.getLabelCell().padLeft(-1.0f);
        this.currentToolItem.getLabelCell().padLeft(0.0f);
        colorItem.getLabelCell().padLeft(2.0f);
        attachmentItem.getLabelCell().padLeft(2.0f);
        drawOrderItem.getLabelCell().padLeft(-1.0f);
        this.itemsByTimeline.put(RotateTimeline.class, rotateItem);
        this.itemsByTimeline.put(TranslateTimeline.class, translateItem);
        this.itemsByTimeline.put(ScaleTimeline.class, scaleItem);
        this.itemsByTimeline.put(ShearTimeline.class, shearItem);
        this.itemsByTimeline.put(CurrentToolFilterKey.class, this.currentToolItem);
        this.itemsByTimeline.put(TwoColorTimeline.class, colorItem);
        this.itemsByTimeline.put(AttachmentTimeline.class, attachmentItem);
        this.itemsByTimeline.put(DeformTimeline.class, deformItem);
        this.itemsByTimeline.put(DeformTimeline.class, deformItem);
        this.itemsByTimeline.put(IkConstraintTimeline.class, ikItem);
        this.itemsByTimeline.put(TransformConstraintTimeline.class, transformItem);
        this.itemsByTimeline.put(PathConstraintPositionTimeline.class, pathItem);
        this.itemsByTimeline.put(PathConstraintSpacingTimeline.class, pathItem);
        this.itemsByTimeline.put(PathConstraintMixTimeline.class, pathItem);
        this.itemsByTimeline.put(EventTimeline.class, eventItem);
        this.itemsByTimeline.put(DrawOrderTimeline.class, drawOrderItem);
        this.syncMenuSelection();
        this.filterButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.dopesheetFilter = filterButton.isChecked();
                EditorGlobals.prefs.save();
                onFilterChanged();
            }
        });
    }

    @Override
    public void onFilterChanged() {
        for (Object item : EditorGlobals.editor.getActiveAnimations(new Array())) {
            AnimationModel animation = (AnimationModel)item;
            animation.summaryGroup.rebuildAllSummaryKeys();
            for (TimelineGroupModel group : animation.timelineGroups) {
                group.rebuildSummaryKeys();
            }
        }
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.clearSelection();
        EditorGlobals.ui.dopesheet.dopesheet.refresh();
    }

    public boolean isTimelineShown(Class<?> timelineClass) {
        if (timelineClass == PlaceholderTimeline.class || timelineClass == LegacyFlipYTimeline.class) {
            return false;
        }
        if (!this.filterButton.isChecked() || EditorGlobals.prefs.dopesheetFilters.isEmpty()) {
            return true;
        }
        if (this.currentToolItem.isChecked()) {
            MainToolbar toolbar = EditorGlobals.ui.mainToolbar;
            if (timelineClass == RotateTimeline.class && (toolbar.rotateButton.isChecked() || toolbar.poseButton.isChecked())) {
                return true;
            }
            if (timelineClass == TranslateTimeline.class && (toolbar.translateButton.isChecked() || toolbar.poseButton.isChecked())) {
                return true;
            }
            if (timelineClass == ScaleTimeline.class && toolbar.scaleButton.isChecked()) {
                return true;
            }
            if (timelineClass == ShearTimeline.class && toolbar.shearButton.isChecked()) {
                return true;
            }
        }
        PopupMenuItemButton item = this.itemsByTimeline.get(timelineClass);
        if (item == null) {
            throw new RuntimeException("Invalid dopesheet timeline type: " + timelineClass);
        }
        return item.isChecked();
    }

    @Override
    public void drawMenuOverlay(Batch batch, float value) {
        this.separatorDrawable.draw(batch, this.selectionPopupMenu.getX() + this.currentToolItem.getX(), this.selectionPopupMenu.getY() + this.currentToolItem.getY() - 4.0f, this.selectionPopupMenu.getWidth(), 1.0f);
    }
}

