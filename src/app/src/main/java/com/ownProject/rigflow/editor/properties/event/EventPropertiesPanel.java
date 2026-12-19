package com.ownProject.rigflow.editor.properties.event;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public abstract class EventPropertiesPanel extends PropertyPanelBase {
    NumericSlider intValueSlider;
    NumericSlider floatValueSlider;
    NumericSlider volumeSlider;
    NumericSlider balanceSlider;
    TextField stringValueField;
    TextField audioPathField;
    PropertyGroupBox propertiesGroupBox = new PropertyGroupBox();
    boolean isUpdatingUi;
    IconSelectBox folderSelectBox;
    private Boolean audioRowsShown;

    public EventPropertiesPanel() {
        this.intValueSlider = new NumericSlider("eventint", -50.0f, 50.0f, 1.0f, "blank", "noTrackRound");
        this.intValueSlider.minValue = Integer.MIN_VALUE;
        this.intValueSlider.maxValue = Integer.MAX_VALUE;
        this.intValueSlider.isIntegerOnly = true;
        this.floatValueSlider = new NumericSlider("eventfloat", -50.0f, 50.0f, 0.1f, "blank", "noTrackRound");
        this.floatValueSlider.minValue = Integer.MIN_VALUE;
        this.floatValueSlider.maxValue = Integer.MAX_VALUE;
        this.stringValueField = new EditorTextField("", "blank");
        this.audioPathField = new EditorTextField("", "blank");
        this.volumeSlider = new NumericSlider("volume", 0.0f, 100.0f, 1.0f, "blank", "noTrackRoundFill");
        this.volumeSlider.bgSeparatorVertDrawable = null;
        this.volumeSlider.decimals = 0;
        this.balanceSlider = new NumericSlider("balance", -100.0f, 100.0f, 1.0f, "blank", "noTrackRound");
        this.balanceSlider.decimals = 0;
        this.balanceSlider.slider.setSnapToValues(4.0f, new float[]{0.0f});
        Array<String> folderIcons = Array.with("icon-new", "icon-folder");
        this.folderSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Folder")), folderIcons, "icons");
        this.contentTable.add(this.propertiesGroupBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(this.folderSelectBox);
    }

    public final void setAudioRowsShown(boolean showAudio) {
        if (this.audioRowsShown != null && showAudio == this.audioRowsShown) {
            return;
        }
        this.audioRowsShown = showAudio;
        this.propertiesGroupBox.clearChildren();
        Actor[] actors = new Actor[]{this.intValueSlider};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-eventInteger", EditorGlobals.localize("Integer"));
        PropertyGroupBox propertyGroupBox = this.propertiesGroupBox;
        propertyGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{this.floatValueSlider};
        propertyGroupHeader = new PropertyGroupHeader("icon-eventFloat", EditorGlobals.localize("Float"));
        propertyGroupBox = this.propertiesGroupBox;
        propertyGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{this.stringValueField};
        propertyGroupHeader = new PropertyGroupHeader("icon-eventString", EditorGlobals.localize("String"));
        propertyGroupBox = this.propertiesGroupBox;
        propertyGroupBox.addRow(false, propertyGroupHeader, actors);
        if (showAudio) {
            actors = new Actor[]{new OverlayStack(this.audioPathField)};
            propertyGroupHeader = new PropertyGroupHeader("icon-audio", EditorGlobals.localize("Audio path"));
            propertyGroupBox = this.propertiesGroupBox;
            propertyGroupBox.addRow(false, propertyGroupHeader, actors);
            actors = new Actor[]{new OverlayStack(this.volumeSlider)};
            propertyGroupHeader = new PropertyGroupHeader("icon-volume", EditorGlobals.localize("Volume"));
            propertyGroupBox = this.propertiesGroupBox;
            propertyGroupBox.addRow(false, propertyGroupHeader, actors);
            actors = new Actor[]{new OverlayStack(this.balanceSlider)};
            propertyGroupHeader = new PropertyGroupHeader("icon-balance", EditorGlobals.localize("Balance"));
            propertyGroupBox = this.propertiesGroupBox;
            propertyGroupBox.addRow(true, propertyGroupHeader, actors);
        } else if (!EditorGlobals.editor.animateMode) {
            actors = new Actor[]{new OverlayStack(this.audioPathField)};
            propertyGroupHeader = new PropertyGroupHeader("icon-audio", EditorGlobals.localize("Audio path"));
            propertyGroupBox = this.propertiesGroupBox;
            propertyGroupBox.addRow(true, propertyGroupHeader, actors);
        }
    }
}

