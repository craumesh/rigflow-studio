package com.ownProject.rigflow.editor;

import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;

public class GraphPreset implements NamedItem, Comparable {
    @ModelField(id=5001, group="settings")
    public String name;
    @ModelField(id=5002, group="settings")
    public CurveType type;
    @ModelField(id=5003, group="settings")
    public float[] curve = new float[]{0.25f, 0.0f, 0.75f, 1.0f};

    @Override
    public String getItemName() {
        return this.name;
    }

    public String toString() {
        return this.name;
    }

    public int compareTo(Object otherObj) {
        GraphPreset other = (GraphPreset)otherObj;
        return this.name.equals("Default") ? -1 : (other.name.equals("Default") ? 1 : this.name.compareTo(other.name));
    }
}

