package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pools;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class EditorSplitPane extends WidgetGroup {
    public WidgetGroup firstWidget;
    public WidgetGroup secondWidget;
    public float splitAmount = 0.5f;
    public boolean vertical;

    public EditorSplitPane() {
        this.addCaptureListener(new SplitPaneDragInputListener());
        this.addListener(new PaneDockDropListener());
        this.setTouchable(Touchable.childrenOnly);
    }

    public PaneTabButton showTab(String tabId) {
        EditorPane editorPane = this.findPaneWithTab(tabId);
        if (editorPane == null) {
            return null;
        }
        PaneTabButton tab = editorPane.findTab(tabId);
        tab.getPane().showTab(tab);
        return tab;
    }

    public EditorPane findPaneWithTab(String tabId) {
        if (tabId == null) {
            throw new IllegalArgumentException("tabID cannot be null.");
        }
        // Nested splits in the first widget are searched recursively, the chain of second-widget splits iteratively.
        EditorSplitPane split = this;
        while (true) {
            if (split.firstWidget instanceof EditorSplitPane) {
                EditorPane found = ((EditorSplitPane)split.firstWidget).findPaneWithTab(tabId);
                if (found != null) {
                    return found;
                }
            } else if (split.firstWidget instanceof EditorPane && ((EditorPane)split.firstWidget).findTab(tabId) != null) {
                return (EditorPane)split.firstWidget;
            }
            if (!(split.secondWidget instanceof EditorSplitPane)) {
                break;
            }
            split = (EditorSplitPane)split.secondWidget;
        }
        if (split.secondWidget instanceof EditorPane && ((EditorPane)split.secondWidget).findTab(tabId) != null) {
            return (EditorPane)split.secondWidget;
        }
        return null;
    }

    public void collectMinimizedPanes(Array<EditorPane> panes) {
        if (this.firstWidget instanceof EditorSplitPane) {
            ((EditorSplitPane)this.firstWidget).collectMinimizedPanes(panes);
        } else if (this.firstWidget instanceof EditorPane && !(this.firstWidget instanceof DetachedPanePlaceholder) && ((EditorPane)this.firstWidget).minimized) {
            panes.add((EditorPane)this.firstWidget);
        }
        if (this.secondWidget instanceof EditorSplitPane) {
            ((EditorSplitPane)this.secondWidget).collectMinimizedPanes(panes);
        } else if (this.secondWidget instanceof EditorPane && !(this.secondWidget instanceof DetachedPanePlaceholder) && ((EditorPane)this.secondWidget).minimized) {
            panes.add((EditorPane)this.secondWidget);
        }
    }

    public void collectCollapsedPanes(Array<EditorPane> panes) {
        if (this.firstWidget instanceof EditorSplitPane) {
            ((EditorSplitPane)this.firstWidget).collectCollapsedPanes(panes);
        } else if (this.firstWidget instanceof EditorPane && !(this.firstWidget instanceof DetachedPanePlaceholder) && !((EditorPane)this.firstWidget).isCollapsed()) {
            panes.add((EditorPane)this.firstWidget);
        }
        if (this.secondWidget instanceof EditorSplitPane) {
            ((EditorSplitPane)this.secondWidget).collectCollapsedPanes(panes);
        } else if (this.secondWidget instanceof EditorPane && !(this.secondWidget instanceof DetachedPanePlaceholder) && !((EditorPane)this.secondWidget).isCollapsed()) {
            panes.add((EditorPane)this.secondWidget);
        }
    }

    @Override
    public Actor hit(float x, float y, boolean touchable) {
        this.setTouchable(EditorViewManager.draggedTab != null ? Touchable.enabled : Touchable.childrenOnly);
        return super.hit(x, y, touchable);
    }

    public void setFirstSplit(EditorSplitPane split) {
        this.setFirst(split);
    }

    public void setSecondSplit(EditorSplitPane split) {
        this.setSecond(split);
    }

    public void setFirstPane(EditorPane editorPane) {
        this.setFirst(editorPane);
    }

    public void setSecondPane(EditorPane editorPane) {
        this.setSecond(editorPane);
    }

    private void setFirst(WidgetGroup widget) {
        if (this.firstWidget != null) {
            this.firstWidget.remove();
        }
        if (widget != null) {
            this.secondWidget = this.firstWidget;
            this.firstWidget = widget;
        }
        if (widget != null) {
            super.addActor(widget);
        }
    }

    private void setSecond(WidgetGroup widget) {
        if (this.secondWidget != null) {
            this.secondWidget.remove();
        }
        this.secondWidget = widget;
        if (widget != null) {
            super.addActor(widget);
        }
    }

    @Override
    public void childrenChanged() {
        super.childrenChanged();
        if (this.secondWidget != null && this.secondWidget.getParent() != this) {
            this.secondWidget = null;
        }
        if (this.firstWidget != null && this.firstWidget.getParent() != this) {
            this.firstWidget = this.secondWidget;
            this.secondWidget = null;
        }
    }

    @Override
    public void addActor(Actor actor) {
        throw new UnsupportedOperationException("Use setFirst/setSecond.");
    }

    @Override
    public void addActorAt(int index, Actor actor) {
        throw new UnsupportedOperationException("Use setFirst/setSecond.");
    }

    @Override
    public void addActorBefore(Actor actor, Actor relativeActor) {
        throw new UnsupportedOperationException("Use setFirst/setSecond.");
    }

    @Override
    public void addActorAfter(Actor actor, Actor relativeActor) {
        throw new UnsupportedOperationException("Use setFirst/setSecond.");
    }

    public boolean isFirstCollapsed() {
        if (this.firstWidget instanceof EditorSplitPane) {
            EditorSplitPane editorSplitPane = (EditorSplitPane)this.firstWidget;
            return editorSplitPane.isFirstCollapsed() && editorSplitPane.isSecondCollapsed();
        }
        if (this.firstWidget instanceof EditorPane) {
            return ((EditorPane)this.firstWidget).isCollapsed();
        }
        return true;
    }

    public boolean isSecondCollapsed() {
        if (this.secondWidget instanceof EditorSplitPane) {
            EditorSplitPane editorSplitPane = (EditorSplitPane)this.secondWidget;
            return editorSplitPane.isFirstCollapsed() && editorSplitPane.isSecondCollapsed();
        }
        if (this.secondWidget instanceof EditorPane) {
            return ((EditorPane)this.secondWidget).isCollapsed();
        }
        return true;
    }

    public boolean isCollapsed() {
        return this.isFirstCollapsed() && this.isSecondCollapsed();
    }

    @Override
    public void layout() {
        WidgetGroup first = this.firstWidget;
        WidgetGroup second = this.secondWidget;
        boolean firstCollapsed = this.isFirstCollapsed();
        boolean secondCollapsed = this.isSecondCollapsed();
        if (first != null) {
            first.setVisible(!firstCollapsed);
        }
        if (second != null) {
            second.setVisible(!secondCollapsed);
        }
        if (secondCollapsed) {
            second = null;
        }
        if (firstCollapsed) {
            first = second;
            second = null;
        }
        if (first == null) {
            return;
        }
        float availHeight = 0.0f;
        float left = 0.0f;
        float bottom = availHeight;
        float availWidth = this.getWidth() - availHeight * 2.0f;
        availHeight = this.getHeight() - availHeight * 2.0f;
        if (second == null) {
            first.setBounds(left, bottom, availWidth, availHeight);
            first.validate();
            return;
        }
        if (this.vertical) {
            float firstWidth = Math.round(availWidth * this.splitAmount);
            float secondWidth = availWidth - firstWidth + 1.0f;
            firstWidth -= Math.min(0.0f, firstWidth - this.getFirstMinWidth()) - Math.min(0.0f, secondWidth - this.getSecondMinWidth());
            first.setBounds(left, bottom, firstWidth, availHeight);
            second.setBounds(left + firstWidth - 1.0f, bottom, availWidth - firstWidth + 1.0f, availHeight);
        } else {
            float firstHeight = Math.round(availHeight * this.splitAmount);
            float secondHeight = availHeight - firstHeight + 1.0f;
            firstHeight -= Math.min(0.0f, firstHeight - this.getFirstMinHeight()) - Math.min(0.0f, secondHeight - this.getSecondMinHeight());
            first.setBounds(left, bottom, availWidth, firstHeight);
            second.setBounds(left, bottom + firstHeight - 1.0f, availWidth, availHeight - firstHeight + 1.0f);
        }
        first.validate();
        second.validate();
    }

    public void setVertical(boolean isVertical) {
        this.vertical = isVertical;
        this.invalidate();
    }

    public void setSplitAmount(float amount) {
        this.splitAmount = amount;
        this.invalidate();
    }

    private float getFirstMinWidth() {
        return this.firstWidget instanceof EditorPane ? ((EditorPane)this.firstWidget).getMinPaneWidth() : (this.firstWidget instanceof EditorSplitPane ? ((EditorSplitPane)this.firstWidget).getMinPaneWidth() : 0.0f);
    }

    private float getSecondMinWidth() {
        return this.secondWidget instanceof EditorPane ? ((EditorPane)this.secondWidget).getMinPaneWidth() : (this.secondWidget instanceof EditorSplitPane ? ((EditorSplitPane)this.secondWidget).getMinPaneWidth() : 0.0f);
    }

    private float getFirstMinHeight() {
        return this.firstWidget instanceof EditorPane ? ((EditorPane)this.firstWidget).getMinPaneHeight() : (this.firstWidget instanceof EditorSplitPane ? ((EditorSplitPane)this.firstWidget).getMinPaneHeight() : 0.0f);
    }

    private float getSecondMinHeight() {
        return this.secondWidget instanceof EditorPane ? ((EditorPane)this.secondWidget).getMinPaneHeight() : (this.secondWidget instanceof EditorSplitPane ? ((EditorSplitPane)this.secondWidget).getMinPaneHeight() : 0.0f);
    }

     float getMinPaneWidth() {
        float firstMin = this.getFirstMinWidth();
        float secondMin = this.getSecondMinWidth();
        if (!this.vertical) {
            return Math.max(firstMin, secondMin);
        }
        return firstMin + secondMin;
    }

     float getMinPaneHeight() {
        float firstMin = this.getFirstMinHeight();
        float secondMin = this.getSecondMinHeight();
        if (this.vertical) {
            return Math.max(firstMin, secondMin);
        }
        return firstMin + secondMin;
    }

    @Override
    public void act(float delta) {
        SnapshotArray<Actor> children = this.getChildren();
        children.clear();
        if (this.firstWidget != null && (!(this.firstWidget instanceof EditorPane) || ((EditorPane)this.firstWidget).isVisible())) {
            children.add(this.firstWidget);
        }
        if (this.secondWidget != null && (!(this.secondWidget instanceof EditorPane) || ((EditorPane)this.secondWidget).isVisible())) {
            children.add(this.secondWidget);
        }
        super.act(delta);
        children.clear();
        if (this.firstWidget != null) {
            children.add(this.firstWidget);
        }
        if (this.secondWidget != null) {
            children.add(this.secondWidget);
        }
    }

    @Override
    public String toString() {
        WidgetGroup first = null;
        WidgetGroup second = null;
        if (this.firstWidget != null && (!(this.firstWidget instanceof EditorPane) || ((EditorPane)this.firstWidget).isVisible())) {
            first = this.firstWidget;
        }
        if (this.secondWidget != null && (!(this.secondWidget instanceof EditorPane) || ((EditorPane)this.secondWidget).isVisible())) {
            if (first == null) {
                first = this.secondWidget;
            } else {
                second = this.secondWidget;
            }
        }
        if (second == null) {
            if (first == null) {
                return "";
            }
            return first.toString();
        }
        return "[" + first + (this.vertical ? "|" : "-") + second + "]";
    }

    public static final class SplitPaneDragInputListener extends InputListener {
        private boolean isOverHandle;

        @Override
        public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
            boolean wasOverHandle = this.isOverHandle;
            this.isOverHandle = false;
            EditorSplitPane editorSplitPane = (EditorSplitPane)inputEvent.getListenerActor();
            if (editorSplitPane.isFirstCollapsed() || editorSplitPane.isSecondCollapsed()) {
                return false;
            }
            if (editorSplitPane.vertical) {
                this.isOverHandle = Math.abs(Math.round(x) - editorSplitPane.firstWidget.getRight() + 1.0f) <= 2.0f;
            } else {
                this.isOverHandle = Math.abs(Math.round(y) - editorSplitPane.firstWidget.getTop() + 1.0f) <= 2.0f;
            }
            if (this.isOverHandle) {
                inputEvent.stop();
                EditorGlobals.editor.setCursor(editorSplitPane.vertical ? EditorCursor.ew : EditorCursor.ns);
            } else if (wasOverHandle) {
                EditorGlobals.editor.setCursor(EditorCursor.none);
            }
            return false;
        }

        @Override
        public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
            if (this.isOverHandle && pointer == -1 && (actor == null || !actor.isDescendantOf(inputEvent.getListenerActor()))) {
                EditorGlobals.editor.setCursor(EditorCursor.none);
            }
        }

        @Override
        public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
            if (!this.isOverHandle) {
                return false;
            }
            inputEvent.stop();
            return true;
        }

        @Override
        public void touchDragged(InputEvent inputEvent, float x, float y, int pointer) {
            EditorSplitPane listenerActor = (EditorSplitPane)inputEvent.getListenerActor();
            listenerActor.validate();
            Vector2 viewportCenter = EditorViewManager.getViewportCenter();
            EditorViewManager.setSplitPosition(listenerActor, listenerActor.vertical ? (float)Math.round(x) : (float)Math.round(y), !EditorGlobals.isCtrlDown());
            listenerActor.validate();
            EditorViewManager.animateCameraOffset(viewportCenter);
        }

        @Override
        public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
            PaneEvent paneEvent = Pools.obtain(PaneEvent.class);
            paneEvent.type = PaneEventType.SPLIT_RESIZED;
            ((EditorSplitPane)inputEvent.getListenerActor()).fire(paneEvent);
            Pools.free(paneEvent);
        }
    }
}
