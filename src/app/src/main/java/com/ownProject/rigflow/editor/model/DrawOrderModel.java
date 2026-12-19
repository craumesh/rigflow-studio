package com.ownProject.rigflow.editor.model;

public class DrawOrderModel extends EditorModelBase implements OrderableModel {
    @ModelField(id=1001, group="identity")
    public boolean expanded;

    public DrawOrderModel() {
    }

    public DrawOrderModel(DrawOrderModel drawOrder) {
        this.expanded = drawOrder.expanded;
    }

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    @Override
    public void setExpanded(boolean isExpanded) {
        this.expanded = isExpanded;
    }
}

