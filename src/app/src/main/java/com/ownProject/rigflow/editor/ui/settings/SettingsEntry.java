package com.ownProject.rigflow.editor.ui.settings;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;

class SettingsEntry implements Comparable<SettingsEntry> {
    Table contentTable;
    Container<Actor> container;
    final SettingsSection settingsSection;
    String prefFieldName;
    String displayName;
    String tooltipText;
    String[] prefFieldNames;
    float sliderMin;
    float sliderMax;
    float sliderStep;
    float inputMin;
    float inputMax;
    Label label;
    Actor controlActor;

    public SettingsEntry(SettingsSection section, String prefFieldName, String displayName, String tooltipText) {
        this(section, prefFieldName, displayName, tooltipText, 0.0f, 0.0f, 0.0f, -1.0f, -1.0f);
    }

    public SettingsEntry(SettingsSection section, String prefFieldName, String displayName, String tooltipText, float sliderMin, float sliderMax, float sliderStep, float inputMin, float inputMax) {
        this.settingsSection = section;
        this.prefFieldName = prefFieldName;
        this.displayName = displayName;
        this.tooltipText = tooltipText;
        this.sliderMin = sliderMin;
        this.sliderMax = sliderMax;
        this.sliderStep = sliderStep;
        this.inputMin = inputMin;
        this.inputMax = inputMax;
        SettingsDialog.allEntries.add(this);
        if (prefFieldName != null) {
            this.prefFieldNames = new String[]{prefFieldName};
        }
    }

    public Actor createActor(SettingsDialog settingsDialog) {
        return null;
    }

    public void configureActor(Actor actor) {
    }

    @Override
    public int compareTo(SettingsEntry other) {
        int order = this.settingsSection.compareTo(other.settingsSection);
        if (order != 0) {
            return order;
        }
        int rank = this.displayName.startsWith(EditorGlobals.localize("Rigflow version:")) ? 0 : 1;
        int otherRank = other.displayName.startsWith(EditorGlobals.localize("Rigflow version:")) ? 0 : 1;
        order = rank - otherRank;
        return order != 0 ? order : this.displayName.compareTo(other.displayName);
    }
}

