package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.utils.Array;

public final class PaneDockDropListener implements EventListener {
    private static Vector2 topCenter = new Vector2();
    private static Vector2 rightCenter = new Vector2();
    private static Vector2 bottomCenter = new Vector2();
    private static Vector2 leftCenter = new Vector2();

    public static int computeTabInsertIndex(Array<? extends Actor> tabs, float localCursorX) {
        int tabCount = tabs.size;
        for (int tabIndex = 0; tabIndex < tabCount; ++tabIndex) {
            Actor tab = tabs.get(tabIndex);
            if (localCursorX < tab.getX() + tab.getWidth() / 2.0f) {
                return tabIndex;
            }
        }
        return tabCount;
    }

    @Override
    public boolean handle(Event event) {
        if (!(event instanceof PaneDropEvent)) {
            return false;
        }
        PaneDropEvent dropEvent = (PaneDropEvent)event;
        Stage stage = dropEvent.getStage();
        dropEvent.stop();
        EditorViewManager.dropHighlight.remove();
        EditorViewManager.tabInsertIndicator.remove();
        EditorViewManager.dropTargetPane = null;
        EditorViewManager.dragActor.getColor().a = 0.7f;
        EditorSplitPane listenerActor = (EditorSplitPane)dropEvent.getListenerActor();
        boolean isFirstCollapsed = listenerActor.isFirstCollapsed();
        boolean isSecondCollapsed = listenerActor.isSecondCollapsed();
        if (isFirstCollapsed && isSecondCollapsed) {
            return false;
        }
        listenerActor.stageToLocalCoordinates(EditorViewManager.tmpVector.set(dropEvent.stageX, dropEvent.stageY));
        float cursorX = EditorViewManager.tmpVector.x;
        float cursorY = EditorViewManager.tmpVector.y;
        WidgetGroup targetWidget;
        if (isFirstCollapsed) {
            targetWidget = listenerActor.secondWidget;
        } else if (isSecondCollapsed) {
            targetWidget = listenerActor.firstWidget;
        } else if (listenerActor.vertical) {
            targetWidget = cursorX < listenerActor.firstWidget.getWidth() ? listenerActor.firstWidget : listenerActor.secondWidget;
        } else {
            targetWidget = cursorY < listenerActor.firstWidget.getHeight() ? listenerActor.firstWidget : listenerActor.secondWidget;
        }
        if (!(targetWidget instanceof EditorPane)) {
            return false;
        }
        EditorPane editorPane = (EditorPane)targetWidget;
        Array<PaneTabButton> tabs = editorPane.tabs;
        if (tabs.size == 1 && tabs.contains(EditorViewManager.draggedTab, true)) {
            return false;
        }
        EditorViewManager.dropTargetPane = editorPane;
        EditorViewManager.dragActor.getColor().a = 1.0f;
        if (cursorY - editorPane.getY() > editorPane.getHeight() - editorPane.tabBar.getHeight()) {
            cursorX -= editorPane.getX();
            int insertIndex = computeTabInsertIndex(tabs, cursorX);
            Button insertTab = (Button)tabs.get(Math.min(tabs.size - 1, insertIndex));
            float markerX = insertTab.getX();
            if (insertIndex == tabs.size) {
                markerX += insertTab.getWidth();
                if (insertTab == tabs.first() && tabs.size > 1) {
                    markerX -= 6.0f;
                }
            }
            Vector2 markerPos = editorPane.tabBar.localToStageCoordinates(EditorViewManager.tmpVector.set(markerX, 0.0f));
            EditorViewManager.tabInsertIndicator.setPosition(markerPos.x - 6.0f, markerPos.y + 6.0f);
            stage.addActor(EditorViewManager.tabInsertIndicator);
            EditorViewManager.dropTabIndex = insertIndex;
            return false;
        }
        EditorViewManager.dropTabIndex = -1;
        float topDistSq = topCenter.set(editorPane.getX() + editorPane.getWidth() / 2.0f, editorPane.getTop()).dst2(cursorX, cursorY);
        float rightDistSq = rightCenter.set(editorPane.getRight(), editorPane.getY() + editorPane.getHeight() / 2.0f).dst2(cursorX, cursorY);
        float bottomDistSq = bottomCenter.set(editorPane.getX() + editorPane.getWidth() / 2.0f, editorPane.getY()).dst2(cursorX, cursorY);
        float leftDistSq = leftCenter.set(editorPane.getX(), editorPane.getY() + editorPane.getHeight() / 2.0f).dst2(cursorX, cursorY);
        boolean isRightClosest = rightDistSq < topDistSq && rightDistSq < bottomDistSq && rightDistSq < leftDistSq;
        boolean isLeftClosest = leftDistSq < topDistSq && leftDistSq < rightDistSq && leftDistSq < bottomDistSq;
        Vector2 paneOrigin = editorPane.localToStageCoordinates(EditorViewManager.tmpVector.set(0.0f, 0.0f));
        EditorViewManager.dropVertical = isLeftClosest || isRightClosest;
        if (EditorViewManager.dropVertical) {
            EditorViewManager.dropAsFirst = leftDistSq < rightDistSq;
            if (!EditorViewManager.dropAsFirst) {
                paneOrigin.x += editorPane.getWidth() * 0.6f;
            }
            EditorViewManager.dropHighlight.setBounds(paneOrigin.x, paneOrigin.y, editorPane.getWidth() * 0.4f, editorPane.getHeight() - editorPane.tabBar.getHeight());
        } else {
            EditorViewManager.dropAsFirst = bottomDistSq < topDistSq;
            if (!EditorViewManager.dropAsFirst) {
                paneOrigin.y = (float)(paneOrigin.y + (editorPane.getHeight() - editorPane.tabBar.getHeight()) * 0.6);
            }
            EditorViewManager.dropHighlight.setBounds(paneOrigin.x, paneOrigin.y, editorPane.getWidth(), (editorPane.getHeight() - editorPane.tabBar.getHeight()) * 0.4f);
        }
        stage.addActor(EditorViewManager.dropHighlight);
        return false;
    }
}

