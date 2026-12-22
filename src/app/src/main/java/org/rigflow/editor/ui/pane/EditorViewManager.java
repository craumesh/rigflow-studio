package org.rigflow.editor.ui.pane;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.BooleanArray;
import com.badlogic.gdx.utils.FloatArray;
import org.rigflow.editor.action.ActionContextFlags;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.ui.widget.ImageWidget;
import org.rigflow.editor.utils.UnstableOrderedSet;

public final class EditorViewManager {
    public static ImageWidget dropHighlight;
    public static ImageWidget tabInsertIndicator;
    public static final UnstableOrderedSet<EditorView> minimizedViews = new UnstableOrderedSet<>();
    static Actor dragActor;
    static PaneTabButton draggedTab;
    static EditorPane dropTargetPane;
    static int dropTabIndex;
    static boolean dropVertical;
    static boolean dropAsFirst;
    static final Vector2 tmpVector = new Vector2();
    public static boolean isCameraAnimating;

    public static void showView(EditorView editorView) {
        if (editorView == EditorView.editor) {
            return;
        }
        if (minimizedViews.contains(editorView)) {
            return;
        }
        boolean shouldMinimize = true;
        if (editorView.contextFlags == ActionContextFlags.ANIMATE && !EditorGlobals.editor.animateMode) {
            EditorGlobals.ui.enterAnimateMode();
            shouldMinimize = false;
        } else if (editorView.contextFlags == ActionContextFlags.SETUP && EditorGlobals.editor.animateMode) {
            EditorGlobals.ui.enterSetupMode();
            shouldMinimize = false;
        }
        EditorPane pane = EditorGlobals.ui.editorSplitPane.findPaneWithTab(editorView.itemName);
        if (pane == null) {
            EditorViewManager.restoreViewByName(editorView.itemName);
            return;
        }
        PaneTabButton tab = pane.findTab(editorView.itemName);
        if (pane.minimized || pane.locked) {
            EditorViewManager.restoreViewByName(editorView.itemName);
            return;
        }
        if (pane.getActiveTab() != tab) {
            pane.showTab(tab);
            return;
        }
        if (!shouldMinimize) return;
        shouldMinimize = false;
        EditorViewManager.minimizeView(editorView.itemName, shouldMinimize);
    }

    public static void minimizeView(String viewName, boolean isLocked) {
        Vector2 cameraAnchor = EditorViewManager.getViewportCenter();
        EditorViewManager.collapseView(viewName, isLocked, true);
        EditorViewManager.animateCameraOffset(cameraAnchor);
    }

    public static void showDynamicView(WorkspaceViewDescriptor descriptor) {
        if (descriptor == null || EditorGlobals.ui == null || EditorGlobals.ui.editorSplitPane == null) {
            return;
        }
        String tabName = descriptor.displayName();
        EditorPane existing = EditorGlobals.ui.editorSplitPane.findPaneWithTab(tabName);
        if (existing != null) {
            PaneTabButton tab = existing.findTab(tabName);
            if (tab != null) {
                existing.showTab(tab);
            }
            return;
        }
        Actor actor = ViewRegistry.dynamicActor(descriptor);
        if (actor == null) {
            return;
        }
        EditorPane targetDock = EditorGlobals.ui.editorSplitPane.findPaneWithTab(EditorView.inspector.itemName);
        if (targetDock == null) {
            targetDock = EditorGlobals.ui.editorSplitPane.findPaneWithTab(EditorView.tree.itemName);
        }
        if (targetDock != null && !targetDock.isCollapsed()) {
            PaneTabButton tab = new PaneTabButton(tabName, actor);
            targetDock.addTab(tab);
            targetDock.showTab(tab);
            EditorGlobals.ui.editorSplitPane.validate();
        }
    }

    public static void collapseView(String viewName, boolean isLocked, boolean shouldRelayout) {
        if (ViewRegistry.findDynamicView(viewName) != null) {
            if (EditorGlobals.ui != null && EditorGlobals.ui.editorSplitPane != null) {
                EditorPane pane = EditorGlobals.ui.editorSplitPane.findPaneWithTab(viewName);
                if (pane != null) {
                    PaneTabButton tab = pane.findTab(viewName);
                    if (tab != null) {
                        pane.removeTab(tab);
                        EditorGlobals.ui.editorSplitPane.validate();
                    }
                }
            }
            return;
        }
        EditorView view = EditorView.findByName(viewName);
        if (view == EditorView.editor) {
            return;
        }
        if (minimizedViews.contains(view)) {
            return;
        }
        if (view == EditorView.weights && EditorGlobals.ui.weightsPanel.hasAttachment() && EditorGlobals.editor.selectionMgr.selectionBox == EditorGlobals.actions.weightsTool) {
            EditorGlobals.editor.selectionMgr.clearSelection();
        }
        PaneTabButton pane = EditorGlobals.ui.editorSplitPane.showTab(viewName);
        EditorPane editorPane = pane.getPane();
        EditorSplitPane parentSplit = (EditorSplitPane)editorPane.getParent();
        MinimizedPanesBar minimizedBar;
        Actor targetActor;
        if (isLocked) {
            minimizedBar = null;
            targetActor = EditorGlobals.ui.titleBarPanel.hoverSelectBox;
        } else {
            minimizedBar = new MinimizedPanesBar(editorPane);
            EditorGlobals.ui.titleBarPanel.titleWidgetGroup.addActorAt(0, minimizedBar);
            EditorGlobals.ui.titleBarPanel.validate();
            targetActor = minimizedBar;
            minimizedBar.setVisible(false);
        }
        EditorViewManager.animatePane(editorPane, targetActor, minimizedBar, false);
        if (shouldRelayout) {
            EditorViewManager.relayoutSplits(parentSplit, editorPane, true, isLocked, true);
        }
        if (view == EditorView.inspector && EditorGlobals.tree != null) {
            EditorGlobals.tree.syncPropertyHosting();
        }
    }

    public static void restoreView(EditorView editorView) {
        EditorViewManager.restoreViewByName(editorView.itemName);
    }

    public static void toggleView(EditorView editorView) {
        EditorPane pane = EditorGlobals.ui.editorSplitPane.findPaneWithTab(editorView.itemName);
        if (pane != null && !pane.isCollapsed()) {
            if (pane.tabs.size > 1) {
                PaneTabButton activeTab = pane.getActiveTab();
                PaneTabButton tab = pane.findTab(editorView.itemName);
                if (activeTab == tab) {
                    PaneTabButton otherTab = pane.tabs.get(0);
                    if (otherTab == tab) {
                        otherTab = pane.tabs.get(1);
                    }
                    pane.showTab(otherTab);
                    return;
                }
            }
        }
        EditorViewManager.showView(editorView);
    }

    public static void restoreViewByName(String viewName) {
        Vector2 cameraAnchor = EditorViewManager.getViewportCenter();
        if (EditorViewManager.tryRestoreView(viewName, true)) {
            EditorViewManager.animateCameraOffset(cameraAnchor);
        }
    }

    public static boolean tryRestoreView(String viewName, boolean animate) {
        EditorView targetPane = EditorView.findByName(viewName);
        if (targetPane == EditorView.editor) {
            return false;
        }
        if (minimizedViews.contains(targetPane)) {
            return false;
        }
        PaneTabButton paneTabButton = EditorGlobals.ui.editorSplitPane.showTab(viewName);
        if (paneTabButton != null) {
            EditorPane pane = paneTabButton.getPane();
            if (!pane.isCollapsed()) {
                return false;
            }
            if (pane.minimized || pane.locked) {
                EditorPane sourceActor = pane;
                EditorViewManager.relayoutSplits((EditorSplitPane)sourceActor.getParent(), pane, false, false, false);
                if (animate) {
                    MinimizedPanesBar minimizedPanesBar = EditorGlobals.ui.titleBarPanel.findMinimizedPanesBar(viewName);
                    if (minimizedPanesBar != null) {
                        EditorViewManager.animatePane(pane, minimizedPanesBar, null, true);
                        minimizedPanesBar.remove();
                    } else {
                        EditorViewManager.animatePane(pane, EditorGlobals.ui.titleBarPanel.hoverSelectBox, null, true);
                    }
                }
                EditorGlobals.ui.editorSplitPane.validate();
            }
        } else {
            EditorPane bottomTimeline = targetPane == EditorView.graph
                    ? EditorGlobals.ui.editorSplitPane.findPaneWithTab(EditorView.dopesheet.itemName)
                    : null;
            EditorPane rightDock = (bottomTimeline == null
                    && targetPane != EditorView.inspector
                    && targetPane != EditorView.tree
                    && targetPane != EditorView.dopesheet)
                    ? EditorGlobals.ui.editorSplitPane.findPaneWithTab(EditorView.inspector.itemName)
                    : null;
            EditorPane targetDock = (bottomTimeline != null && !bottomTimeline.isCollapsed()) ? bottomTimeline : rightDock;
            if (targetDock != null && !targetDock.isCollapsed()) {
                targetDock.addTab(new PaneTabButton(viewName, targetPane.actor));
                EditorGlobals.ui.editorSplitPane.validate();
            } else {
                EditorPane parent = (EditorPane)EditorGlobals.ui.topBar.getParent();
                EditorSplitPane parentSplit = (EditorSplitPane)parent.getParent();
                boolean isFirst = parentSplit.firstWidget == parent;
                EditorPane newPane = new EditorPane();
                newPane.addTab(new PaneTabButton(viewName, EditorView.findByName(viewName).actor));
                EditorSplitPane newSplit = new EditorSplitPane();
                newSplit.setVertical(true);
                float targetRatio = 1.0f - newPane.getPrefWidth() / Math.max(1.0f, parent.getWidth());
                newSplit.setSplitAmount(MathUtils.clamp(targetRatio, 0.25f, 0.72f));
                if (isFirst) {
                    parentSplit.setFirstSplit(newSplit);
                } else {
                    parentSplit.setSecondSplit(newSplit);
                }
                newSplit.setFirstPane(parent);
                newSplit.setSecondPane(newPane);
                EditorGlobals.ui.editorSplitPane.validate();
                if (animate) {
                    EditorViewManager.animatePane(newPane, EditorGlobals.ui.titleBarPanel.hoverSelectBox, null, true);
                }
            }
        }
        EditorGlobals.editor.prefsPanes.save();
        if (targetPane == EditorView.inspector && EditorGlobals.tree != null) {
            EditorGlobals.tree.syncPropertyHosting();
        }
        return true;
    }

    public static void relayoutSplits(EditorSplitPane splitPane, EditorPane pane, boolean collapse, boolean lock, boolean detach) {
        boolean debug = false;
        EditorSplitPane parentSplit = splitPane;
        pane.setMinimized(true);
        while (splitPane.isCollapsed()) {
            splitPane = (EditorSplitPane)splitPane.getParent();
        }
        pane.setMinimized(false);
        WidgetGroup child = (EditorPane)EditorGlobals.ui.topBar.getParent();
        EditorSplitPane editorSplit = (EditorSplitPane)child.getParent();
        Array<EditorSplitPane> splits = new Array<>();
        FloatArray sizes = new FloatArray();
        BooleanArray firstFlags = new BooleanArray();
        EditorSplitPane current = editorSplit;
        while (current.vertical == splitPane.vertical) {
            if (current.firstWidget == child) {
                if (!current.isSecondCollapsed()) {
                    splits.add(current);
                    firstFlags.add(false);
                    sizes.add(current.vertical ? current.secondWidget.getWidth() : current.secondWidget.getHeight());
                }
            } else if (!current.isFirstCollapsed()) {
                splits.add(current);
                firstFlags.add(true);
                sizes.add(current.vertical ? current.firstWidget.getWidth() : current.firstWidget.getHeight());
            }
            if (current.isAscendantOf(splitPane)) break;
            child = current;
            current = (EditorSplitPane)current.getParent();
        }
        if (collapse) {
            if (lock) {
                pane.setLocked(true);
            } else {
                pane.setMinimized(true);
            }
        } else {
            pane.setLocked(false);
            pane.setMinimized(false);
        }
        boolean paneIsFirst = parentSplit.firstWidget == pane;
        EditorPane animatedPane = pane;
        if (detach) {
            animatedPane = EditorViewManager.detachPane(pane, false);
        }
        EditorSplitPane commonAncestor = null;
        current = splitPane;
        while (current.vertical == splitPane.vertical) {
            int splitIndex = splits.indexOf(current, true);
            if (splitIndex != -1) {
                commonAncestor = current;
                splits.truncate(splitIndex);
                firstFlags.truncate(splitIndex);
                sizes.truncate(splitIndex);
                break;
            }
            if (current == EditorGlobals.ui.editorSplitPane) break;
            current = (EditorSplitPane)current.getParent();
        }
        if (commonAncestor == null && splitPane == editorSplit) {
            commonAncestor = splitPane;
        }
        if (debug) {
            EditorGlobals.logDebug("Ancestor common w/ editor: " + commonAncestor);
        }
        float paneSize;
        if (commonAncestor != null) {
            if (collapse) {
                pane.minimizedWidth = pane.getWidth();
                pane.minimizedHeight = pane.getHeight();
                pane.minimizedSplitAmount = parentSplit.splitAmount;
                paneSize = splitPane.vertical ? pane.getWidth() : pane.getHeight();
                if (!paneIsFirst) {
                    paneSize -= 1.0f;
                }
                paneSize = -paneSize;
            } else {
                paneSize = splitPane.vertical ? pane.minimizedWidth : pane.minimizedHeight;
            }
        } else {
            paneSize = 0.0f;
            if (collapse) {
                pane.minimizedWidth = parentSplit.getWidth();
                pane.minimizedHeight = parentSplit.getHeight();
                pane.minimizedSplitAmount = parentSplit.splitAmount;
            }
        }
        paneSize = Math.round(paneSize);
        if (debug) {
            EditorGlobals.logDebug("Minimized size: " + pane.minimizedWidth + "," + pane.minimizedHeight + "px, " + pane.minimizedSplitAmount + "%");
            EditorGlobals.logDebug("Pane size: " + paneSize + "px");
        }
        if (commonAncestor != null) {
            if (commonAncestor == splitPane) {
                current = commonAncestor;
                float commonTotal = splitPane.vertical ? current.getWidth() : current.getHeight();
                float commonPaneSize = paneSize;
                if (current.firstWidget.isAscendantOf(animatedPane)) {
                    if (debug) {
                        EditorGlobals.logDebug("Common: " + commonPaneSize + " / " + commonTotal + " " + current + " true");
                    }
                    current.setSplitAmount(MathUtils.clamp(commonPaneSize / commonTotal, 0.0f, 1.0f));
                } else {
                    if (debug) {
                        EditorGlobals.logDebug("Common: " + commonPaneSize + " / " + commonTotal + " " + current + " false");
                    }
                    float secondSize = commonTotal - commonPaneSize + 1.0f;
                    current.setSplitAmount(MathUtils.clamp(secondSize / commonTotal, 0.0f, 1.0f));
                }
                current.layout();
            } else {
                child = splitPane;
                current = splitPane == EditorGlobals.ui.editorSplitPane ? EditorGlobals.ui.editorSplitPane : (EditorSplitPane)splitPane.getParent();
                while (true) {
                    float totalSize = current.vertical ? current.getWidth() : current.getHeight();
                    float childSize;
                    if (current.firstWidget == child) {
                        childSize = (current.vertical ? current.firstWidget.getWidth() : current.firstWidget.getHeight()) + paneSize;
                        if (debug) {
                            EditorGlobals.logDebug("Pane to common: " + childSize + " / " + totalSize + " " + current + " true");
                        }
                        current.setSplitAmount(MathUtils.clamp(childSize / totalSize, 0.0f, 1.0f));
                    } else {
                        childSize = (current.vertical ? current.secondWidget.getWidth() : current.secondWidget.getHeight()) + paneSize;
                        if (debug) {
                            EditorGlobals.logDebug("Pane to common: " + childSize + " / " + totalSize + " " + current + " false");
                        }
                        float remainingSize = totalSize - childSize + 1.0f;
                        current.setSplitAmount(MathUtils.clamp(remainingSize / totalSize, 0.0f, 1.0f));
                    }
                    current.layout();
                    if (current == commonAncestor) break;
                    child = current;
                    current = (EditorSplitPane)current.getParent();
                }
            }
        }
        if (!collapse && commonAncestor != null) {
            splits.insert(0, parentSplit);
            firstFlags.insert(0, paneIsFirst);
            sizes.insert(0, paneSize + (paneIsFirst ? 0.0f : 1.0f));
        }
        EditorGlobals.ui.editorSplitPane.validate();
        for (int j = splits.size - 1; j >= 0; --j) {
            current = splits.get(j);
            float splitSize = current.vertical ? current.getWidth() : current.getHeight();
            float savedSize = sizes.get(j);
            if (debug) {
                EditorGlobals.logDebug("Common to editor: " + savedSize + " / " + splitSize + " " + current + " " + firstFlags.get(j));
            }
            if (!firstFlags.get(j)) {
                savedSize = splitSize - savedSize + 1.0f;
            }
            current.setSplitAmount(savedSize / splitSize);
            current.layout();
        }
        if (!collapse && commonAncestor == null) {
            parentSplit.setSplitAmount(pane.minimizedSplitAmount);
        }
        if (debug) {
            EditorGlobals.logInfo("");
        }
    }

    public static void setSplitPosition(EditorSplitPane splitPane, float width, boolean resizeChildren) {
        WidgetGroup first = splitPane.firstWidget;
        WidgetGroup second = splitPane.secondWidget;
        boolean vertical = splitPane.vertical;
        float total = vertical ? splitPane.getWidth() : splitPane.getHeight();
        float firstSize = vertical ? first.getWidth() : first.getHeight();
        float secondSize = total - firstSize + 1.0f;
        float firstShrink = Math.max(0.0f, EditorViewManager.getShrinkableSize(first, vertical, true, firstSize, Integer.MAX_VALUE));
        float secondShrink = Math.max(0.0f, EditorViewManager.getShrinkableSize(second, vertical, false, secondSize, Integer.MAX_VALUE));
        width = MathUtils.clamp(width, firstSize - firstShrink, firstSize + secondShrink);
        splitPane.setSplitAmount(width / total);
        if (resizeChildren) {
            EditorViewManager.resizeNested(first, vertical, true, width);
            float remaining = total - width + 1.0f;
            EditorViewManager.resizeNested(second, vertical, false, remaining);
        }
    }

    private static float getShrinkableSize(WidgetGroup widget, boolean vertical, boolean fromFirst, float size, float limit) {
        while (!(limit <= 0.0f)) {
            if (widget instanceof EditorPane) {
                EditorPane pane = (EditorPane)widget;
                if (pane.isCollapsed()) {
                    return limit;
                }
                return size - (vertical ? pane.getMinPaneWidth() : pane.getMinPaneHeight());
            }
            EditorSplitPane split = (EditorSplitPane)widget;
            if (split.vertical != vertical) {
                return Math.min(limit, size - (vertical ? split.getMinPaneWidth() : split.getMinPaneHeight()));
            }
            boolean firstCollapsed = split.isFirstCollapsed();
            boolean secondCollapsed = split.isSecondCollapsed();
            if (firstCollapsed) {
                if (secondCollapsed) {
                    return limit;
                }
                widget = split.secondWidget;
                continue;
            }
            if (secondCollapsed) {
                widget = split.firstWidget;
                continue;
            }
            if (fromFirst) {
                float firstSize = vertical ? split.firstWidget.getWidth() : split.firstWidget.getHeight();
                size = size - firstSize + 1.0f;
                widget = split.secondWidget;
                continue;
            }
            float secondSize = vertical ? split.secondWidget.getWidth() : split.secondWidget.getHeight();
            size = size - secondSize + 1.0f;
            widget = split.firstWidget;
        }
        return 0.0f;
    }

    private static void resizeNested(WidgetGroup widget, boolean vertical, boolean fromFirst, float size) {
        while (widget instanceof EditorSplitPane) {
            EditorSplitPane editorSplitPane = (EditorSplitPane)widget;
            if (editorSplitPane.vertical != vertical) {
                return;
            }
            boolean firstCollapsed = editorSplitPane.isFirstCollapsed();
            boolean secondCollapsed = editorSplitPane.isSecondCollapsed();
            if (firstCollapsed) {
                if (secondCollapsed) {
                    return;
                }
                EditorViewManager.resizeNested(editorSplitPane.secondWidget, editorSplitPane.vertical, fromFirst, size);
                return;
            }
            if (secondCollapsed) {
                EditorViewManager.resizeNested(editorSplitPane.firstWidget, editorSplitPane.vertical, fromFirst, size);
                return;
            }
            if (fromFirst) {
                float firstSize = vertical ? editorSplitPane.firstWidget.getWidth() : editorSplitPane.firstWidget.getHeight();
                float remainingSecond = size - firstSize + 1.0f;
                editorSplitPane.setSplitAmount(firstSize / size);
                EditorViewManager.resizeNested(editorSplitPane.secondWidget, editorSplitPane.vertical, fromFirst, remainingSecond);
                return;
            }
            float secondSize = vertical ? editorSplitPane.secondWidget.getWidth() : editorSplitPane.secondWidget.getHeight();
            float remainingFirst = size - secondSize + 1.0f;
            editorSplitPane.setSplitAmount(remainingFirst / size);
            size = remainingFirst;
            widget = editorSplitPane.firstWidget;
        }
    }

    private static DetachedPanePlaceholder detachPane(EditorPane pane, boolean isUnlocked) {
        EditorSplitPane parentSplit = (EditorSplitPane)pane.getParent();
        boolean isFirst = parentSplit.firstWidget == pane;
        DetachedPanePlaceholder placeholder = new DetachedPanePlaceholder(pane);
        placeholder.setLocked(!isUnlocked);
        if (isFirst) {
            parentSplit.setFirstPane(placeholder);
        } else {
            parentSplit.setSecondPane(placeholder);
        }
        EditorGlobals.stage.addActor(pane);
        return placeholder;
    }

    public static void animatePane(EditorPane pane, Actor target, MinimizedPanesBar minimizedPanesBar, boolean restoring) {
        for (PaneTabButton tab : pane.tabs) {
            EditorView view = ViewRegistry.findBuiltIn(tab.getName());
            if (view != null) minimizedViews.add(view);
        }
        EditorSplitPane parent = (EditorSplitPane)pane.getParent();
        Vector2 panePosition = pane.localToStageCoordinates(EditorGlobals.tempVec2B.set(0.0f, 0.0f));
        Vector2 targetPosition = target.localToStageCoordinates(EditorGlobals.tempVec2A.set(0.0f, 0.0f)).add(target.getWidth() / 2.0f, target.getHeight() / 2.0f).sub(pane.getWidth() / 2.0f, pane.getHeight() / 2.0f);
        boolean isFirst = parent.firstWidget == pane;
        if (restoring) {
            EditorViewManager.detachPane(pane, true);
        }
        float duration = 0.3f;
        if (EditorGlobals.advancedPrefs.animations) {
            pane.setOrigin(Align.center);
            if (restoring) {
                pane.setPosition(targetPosition.x, targetPosition.y);
                pane.addAction(Actions.moveTo(panePosition.x, panePosition.y, duration, Interpolation.pow2Out));
                pane.getColor().a = 0.3f;
                pane.addAction(Actions.alpha(1.0f, duration, Interpolation.pow2Out));
                pane.setScale(target.getWidth() / pane.getWidth(), target.getHeight() / pane.getHeight());
                pane.addAction(Actions.scaleTo(1.0f, 1.0f, duration, Interpolation.pow2In));
            } else {
                pane.setPosition(panePosition.x, panePosition.y);
                pane.addAction(Actions.moveTo(targetPosition.x, targetPosition.y, duration, Interpolation.pow3In));
                pane.getColor().a = 1.0f;
                pane.addAction(Actions.alpha(0.3f, duration, Interpolation.pow2In));
                pane.setScale(1.0f);
                pane.addAction(Actions.scaleTo(target.getWidth() / pane.getWidth(), target.getHeight() / pane.getHeight(), duration, Interpolation.pow2Out));
            }
        }
        pane.addAction(Actions.sequence(Actions.delay(EditorGlobals.advancedPrefs.animations ? duration : 0.0f), new AttachPaneAction(isFirst, parent, pane, minimizedPanesBar)));
        pane.act(0.0f);
    }

    public static Vector2 getViewportCenter() {
        EditorGlobals.ui.rootOverlayTable.validate();
        Stack stack = EditorGlobals.ui.topBar.stack;
        return stack.localToStageCoordinates(new Vector2(stack.getWidth() / 2.0f, stack.getHeight() / 2.0f));
    }

    public static void animateCameraOffset(Vector2 previousCenter) {
        EditorGlobals.finishActions(EditorGlobals.ui.editorSplitPane);
        Vector2 currentCenter = EditorViewManager.getViewportCenter();
        Vector3 startPosition = new Vector3(EditorGlobals.viewport.camera.position);
        float zoom = EditorGlobals.viewport.camera.zoom;
        Vector3 targetPosition = new Vector3(startPosition).add((previousCenter.x - currentCenter.x) * zoom, (previousCenter.y - currentCenter.y) * zoom, 0.0f);
        isCameraAnimating = true;
        EditorGlobals.ui.editorSplitPane.addAction(new CameraMoveAction(EditorGlobals.advancedPrefs.animations ? 0.3f : 0.1f, Interpolation.pow2Out, startPosition, targetPosition));
    }

    static final class AttachPaneAction extends Action {
        private boolean isFirstWidget;
        private EditorSplitPane editorSplitPane;
        private EditorPane editorPane;
        private MinimizedPanesBar minimizedPanesBar;

        AttachPaneAction(boolean isFirstWidget, EditorSplitPane editorSplitPane, EditorPane editorPane, MinimizedPanesBar minimizedPanesBar) {
            this.isFirstWidget = isFirstWidget;
            this.editorSplitPane = editorSplitPane;
            this.editorPane = editorPane;
            this.minimizedPanesBar = minimizedPanesBar;
        }

        @Override
        public boolean act(float delta) {
            if (this.isFirstWidget) {
                this.editorSplitPane.setFirstPane(this.editorPane);
            } else {
                this.editorSplitPane.setSecondPane(this.editorPane);
            }
            if (this.minimizedPanesBar != null) {
                this.minimizedPanesBar.setVisible(true);
            }
            this.editorPane.setScale(1.0f, 1.0f);
            this.editorPane.getColor().a = 1.0f;
            EditorGlobals.editor.prefsPanes.save();
            for (PaneTabButton paneTabButton : this.editorPane.tabs) {
                EditorView view = ViewRegistry.findBuiltIn(paneTabButton.getName());
                if (view != null) EditorViewManager.minimizedViews.remove(view);
            }
            return true;
        }
    }

    static final class CameraMoveAction extends TemporalAction {
        private Vector3 startPosition;
        private Vector3 targetPosition;

        CameraMoveAction(float duration, Interpolation interpolation, Vector3 startPosition, Vector3 targetPosition) {
            super(duration, interpolation);
            this.startPosition = startPosition;
            this.targetPosition = targetPosition;
        }

        @Override
        public void update(float percent) {
            Vector3 target = this.targetPosition;
            Vector3 cameraPosition = EditorGlobals.viewport.camera.position.set(this.startPosition);
            cameraPosition.x += percent * (target.x - cameraPosition.x);
            cameraPosition.y += percent * (target.y - cameraPosition.y);
            cameraPosition.z += percent * (target.z - cameraPosition.z);
        }

        @Override
        public void end() {
            EditorViewManager.isCameraAnimating = false;
        }
    }
}
