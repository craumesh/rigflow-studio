package com.ownProject.rigflow.editor.action.view;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.EditorPane;
import com.ownProject.rigflow.editor.ui.pane.EditorSplitPane;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.pane.MinimizedPanesBar;
import com.ownProject.rigflow.editor.ui.pane.PaneTabButton;

public final class MinimizeViewsAction extends EditorAction {

    @Override
    public boolean execute() {
        if (EditorViewManager.minimizedViews.notEmpty()) {
            return false;
        }
        Array<String> minimizedNames = EditorGlobals.editor.animateMode ? EditorGlobals.editor.prefsPanes.minimizedAnimate : EditorGlobals.editor.prefsPanes.minimizedSetup;
        Array<EditorPane> panesToRestore = new Array<>();
        for (String viewName : minimizedNames) {
            EditorView editorView;
            try {
                editorView = EditorView.findByName(viewName);
            }
            catch (RuntimeException e) {
                // A saved name of a view that no longer exists.
                continue;
            }
            EditorPane editorPane = editorView.getPane();
            if (editorPane == null || !editorPane.minimized || editorPane.locked || panesToRestore.contains(editorPane, true)) continue;
            panesToRestore.add(editorPane);
        }
        minimizedNames.clear();
        if (panesToRestore.notEmpty()) {
            Array<EditorPane> panes = new Array<>();
            Array<Actor> minimizedBars = new Array<>();
            for (EditorPane editorPane : panesToRestore) {
                panes.add(editorPane);
                minimizedBars.add(EditorGlobals.ui.titleBarPanel.findMinimizedPanesBar(editorPane.getActiveTab().getName()));
                EditorViewManager.tryRestoreView(editorPane.getActiveTab().getName(), false);
            }
            int count = panes.size;
            for (int j = 0; j < count; ++j) {
                EditorViewManager.animatePane(panes.get(j), minimizedBars.get(j), null, true);
                ((MinimizedPanesBar)minimizedBars.get(j)).remove();
            }
        } else {
            Array<EditorPane> panes = new Array<>();
            EditorGlobals.ui.editorSplitPane.collectCollapsedPanes(panes);
            EditorPane parent = (EditorPane)EditorView.editor.actor.getParent();
            Array<Vector2> paneSizes = new Array<>();
            int paneCount = panes.size;
            for (int paneIndex = 0; paneIndex < paneCount; ++paneIndex) {
                EditorPane editorPane = panes.get(paneIndex);
                paneSizes.add(new Vector2(editorPane.getWidth(), editorPane.getHeight()));
                if (editorPane == parent) continue;
                PaneTabButton activeTab = editorPane.getActiveTab();
                EditorView activeView = EditorView.findByName(activeTab.getName());
                if (!editorPane.isCollapsed()) {
                    EditorViewManager.collapseView(activeView.itemName, false, false);
                }
                minimizedNames.add(activeView.itemName);
            }
            paneCount = panes.size;
            for (int paneIndex = 0; paneIndex < paneCount; ++paneIndex) {
                EditorPane editorPane = panes.get(paneIndex);
                if (editorPane == parent) continue;
                if (!editorPane.isCollapsed()) {
                    EditorViewManager.relayoutSplits((EditorSplitPane)editorPane.getParent(), editorPane, true, false, true);
                }
                Vector2 paneSize = paneSizes.get(paneIndex);
                editorPane.setSize(paneSize.x, paneSize.y);
            }
        }
        EditorGlobals.editor.prefsPanes.save();
        return true;
    }
}

