package com.ownProject.rigflow.editor.action.view;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class GhostingAction extends EditorAction {
    private boolean wasAfterChecked;
    private boolean wasBeforeChecked;
    private boolean wasCurrentChecked;
    private boolean wasKeyframesAfterChecked;
    private boolean wasKeyframesBeforeChecked;

    public GhostingAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        boolean anyChecked = EditorGlobals.ui.dopesheetHeaderBar.afterCheckBox.isChecked() || EditorGlobals.ui.dopesheetHeaderBar.beforeCheckBox.isChecked() || EditorGlobals.ui.dopesheetHeaderBar.currentCheckBox.isChecked() || EditorGlobals.ui.dopesheetHeaderBar.keyframesAfterCheckBox.isChecked() || EditorGlobals.ui.dopesheetHeaderBar.keyframesBeforeCheckBox.isChecked();
        if (!anyChecked) {
            EditorGlobals.ui.dopesheetHeaderBar.afterCheckBox.setChecked(this.wasAfterChecked);
            EditorGlobals.ui.dopesheetHeaderBar.beforeCheckBox.setChecked(this.wasBeforeChecked);
            EditorGlobals.ui.dopesheetHeaderBar.currentCheckBox.setChecked(this.wasCurrentChecked);
            EditorGlobals.ui.dopesheetHeaderBar.keyframesAfterCheckBox.setChecked(this.wasKeyframesAfterChecked);
            EditorGlobals.ui.dopesheetHeaderBar.keyframesBeforeCheckBox.setChecked(this.wasKeyframesBeforeChecked);
        } else {
            this.wasAfterChecked = EditorGlobals.ui.dopesheetHeaderBar.afterCheckBox.isChecked();
            this.wasBeforeChecked = EditorGlobals.ui.dopesheetHeaderBar.beforeCheckBox.isChecked();
            this.wasCurrentChecked = EditorGlobals.ui.dopesheetHeaderBar.currentCheckBox.isChecked();
            this.wasKeyframesAfterChecked = EditorGlobals.ui.dopesheetHeaderBar.keyframesAfterCheckBox.isChecked();
            this.wasKeyframesBeforeChecked = EditorGlobals.ui.dopesheetHeaderBar.keyframesBeforeCheckBox.isChecked();
            EditorGlobals.ui.dopesheetHeaderBar.afterCheckBox.setChecked(false);
            EditorGlobals.ui.dopesheetHeaderBar.beforeCheckBox.setChecked(false);
            EditorGlobals.ui.dopesheetHeaderBar.currentCheckBox.setChecked(false);
            EditorGlobals.ui.dopesheetHeaderBar.keyframesAfterCheckBox.setChecked(false);
            EditorGlobals.ui.dopesheetHeaderBar.keyframesBeforeCheckBox.setChecked(false);
        }
        return true;
    }
}

