package com.ownProject.rigflow.editor.ui.studio;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.ui.pane.EditorPane;
import com.ownProject.rigflow.editor.ui.pane.EditorSplitPane;
import com.ownProject.rigflow.editor.ui.pane.PaneTabButton;

/**
 * Pure 3-column Studio layout math and Scene2D split assembly.
 */
public final class StudioLayoutBuilder {
    public record ColumnWidths(float leftWidth, float centerWidth, float rightWidth) {}

    private StudioLayoutBuilder() {
    }

    public static ColumnWidths computeColumnWidths(float totalWidth, WorkspaceLayoutPreset preset) {
        WorkspaceLayoutPreset p = preset == null ? WorkspaceLayoutPreset.STUDIO_3COL : preset;
        float safeTotal = Math.max(0.0f, totalWidth);
        float leftAndCenter = Math.round(safeTotal * p.outerSplitAmount);
        float right = safeTotal - leftAndCenter;
        float left = Math.round(leftAndCenter * p.leftCenterSplitAmount);
        float center = leftAndCenter - left;
        return new ColumnWidths(left, center, right);
    }

    public static void applyPresetLayout(
            EditorSplitPane rootSplit,
            Actor viewportActor,
            Actor outlinerActor,
            Actor inspectorActor,
            Actor dopesheetActor,
            boolean animateMode,
            WorkspaceLayoutPreset preset) {
        WorkspaceLayoutPreset p = preset == null ? WorkspaceLayoutPreset.STUDIO_3COL : preset;
        rootSplit.clearChildren();
        rootSplit.firstWidget = null;
        rootSplit.secondWidget = null;

        EditorPane editorPane = new EditorPane();
        editorPane.addTab(new PaneTabButton("Editor", viewportActor));

        EditorPane treePane = new EditorPane();
        treePane.addTab(new PaneTabButton("Tree", outlinerActor));

        EditorPane inspectorPane = new EditorPane();
        inspectorPane.addTab(new PaneTabButton("Inspector", inspectorActor));

        EditorSplitPane leftCenterSplit = new EditorSplitPane();
        leftCenterSplit.setVertical(true);
        leftCenterSplit.setSplitAmount(p.leftCenterSplitAmount);
        leftCenterSplit.setFirstPane(treePane);

        if (animateMode && dopesheetActor != null) {
            EditorPane dopesheetPane = new EditorPane();
            dopesheetPane.addTab(new PaneTabButton("Dopesheet", dopesheetActor));
            EditorSplitPane centerAnimateSplit = new EditorSplitPane();
            centerAnimateSplit.setVertical(false);
            centerAnimateSplit.setSplitAmount(p.animateTimelineSplitAmount);
            centerAnimateSplit.setFirstPane(dopesheetPane);
            centerAnimateSplit.setSecondPane(editorPane);
            leftCenterSplit.setSecondSplit(centerAnimateSplit);
        } else {
            leftCenterSplit.setSecondPane(editorPane);
        }

        rootSplit.setVertical(true);
        rootSplit.setSplitAmount(p.outerSplitAmount);
        rootSplit.setFirstSplit(leftCenterSplit);
        rootSplit.setSecondPane(inspectorPane);
    }
}
