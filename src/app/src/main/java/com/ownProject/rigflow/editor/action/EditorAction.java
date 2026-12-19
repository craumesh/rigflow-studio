package com.ownProject.rigflow.editor.action;

public class EditorAction {
    public final int context;
    public String name;
    public boolean isGlobal;

    public EditorAction() {
        this.context = ActionContextFlags.BOTH;
    }

    public EditorAction(int context) {
        this.context = context;
    }

    public EditorAction(boolean isGlobal) {
        this.context = ActionContextFlags.BOTH;
        this.isGlobal = isGlobal;
    }

    public boolean execute() {
        return false;
    }

    public void release() {
    }

    public String toString() {
        return this.name;
    }
}

