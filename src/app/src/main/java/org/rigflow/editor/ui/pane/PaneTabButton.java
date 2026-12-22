package org.rigflow.editor.ui.pane;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton.ImageTextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.badlogic.gdx.utils.Pools;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.ui.theme.UiStyleNames;

public final class PaneTabButton extends ImageTextButton {
    public final Actor content;
    private final String tabName;
    private Cell iconCell;
    private boolean isFirst;

    public PaneTabButton(String name, Actor actor) {
        super(EditorGlobals.localizeName(name), EditorGlobals.skin, UiStyleNames.BTN_TAB_FLAT);
        if (name == null) {
            throw new IllegalArgumentException("text cannot be null.");
        }
        if (actor == null) {
            throw new IllegalArgumentException("actor cannot be null.");
        }
        if (EditorGlobals.ui == null) {
            throw new IllegalArgumentException("skin cannot be null.");
        }
        this.tabName = name;
        this.content = actor;
        actor.setName(name);
        this.setName(name);
        if (actor instanceof EditorPaneContent && !((EditorPaneContent)actor).hasPaneChrome()) {
            return;
        }
        this.pad(4.0f, 10.0f, 4.0f, 12.0f);
        this.iconCell = this.getImageCell();
        this.iconCell.pad(0.0f, 0.0f, 0.0f, 5.0f).size(Value.prefWidth, Value.prefHeight);
        this.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorPane editorPane = getPane();
                if (editorPane != null) {
                    editorPane.showTab(PaneTabButton.this);
                }
            }
        });
        this.addListener(new DragListener() {
            @Override
            public void dragStart(InputEvent inputEvent, float x, float y, int pointer) {
                EditorViewManager.draggedTab = PaneTabButton.this;
                PaneTabButton dragButton = PaneTabButton.this;
                ImageTextButton.ImageTextButtonStyle imageTextButtonStyle = new ImageTextButtonStyle(dragButton.getStyle());
                imageTextButtonStyle.up = null;
                imageTextButtonStyle.checked = null;
                ImageTextButton imageTextButton = new ImageTextButton(EditorGlobals.localizeName(getName()), imageTextButtonStyle);
                imageTextButton.getImageCell().pad(0.0f, 0.0f, 0.0f, 5.0f).size(Value.prefWidth, Value.prefHeight);
                imageTextButton.setChecked(true);
                Table table = new Table(EditorGlobals.skin);
                table.setBackground(EditorGlobals.skin.getDrawable("bg-drag"));
                table.defaults().pad(-2.0f, 5.0f, 0.0f, 5.0f).left();
                table.add(imageTextButton);
                table.pack();
                EditorViewManager.dragActor = table;
                EditorGlobals.stage.addActor(EditorViewManager.dragActor);
            }

            @Override
            public void drag(InputEvent inputEvent, float x, float y, int pointer) {
                Stage hitActor = inputEvent.getStage();
                Actor actor = hitActor.hit(inputEvent.getStageX(), inputEvent.getStageY(), true);
                if (actor == null) {
                    EditorViewManager.dropHighlight.remove();
                    EditorViewManager.tabInsertIndicator.remove();
                    EditorViewManager.dropTargetPane = null;
                } else {
                    PaneDropEvent splitEvent = Pools.obtain(PaneDropEvent.class);
                    splitEvent.stageX = inputEvent.getStageX();
                    splitEvent.stageY = inputEvent.getStageY();
                    actor.fire(splitEvent);
                    Pools.free(splitEvent);
                }
                EditorViewManager.dragActor.setPosition(inputEvent.getStageX() + 14.0f, inputEvent.getStageY() - EditorViewManager.dragActor.getHeight() - 20.0f);
                EditorViewManager.dragActor.toFront();
            }

            @Override
            public void dragStop(InputEvent inputEvent, float x, float y, int pointer) {
                if (EditorViewManager.dragActor != null) {
                    EditorViewManager.dragActor.remove();
                    EditorViewManager.dragActor = null;
                }
                if (EditorViewManager.dropTargetPane != null) {
                    Vector2 cameraCenter = EditorViewManager.getViewportCenter();
                    EditorPane sourcePane = EditorViewManager.draggedTab.getPane();
                    EditorSplitPane sourceSplit = (EditorSplitPane)sourcePane.getParent();
                    if (EditorViewManager.dropTabIndex != -1) {
                        if (EditorViewManager.dropTargetPane == sourcePane && sourcePane.tabs.indexOf(EditorViewManager.draggedTab, true) < EditorViewManager.dropTabIndex) {
                            --EditorViewManager.dropTabIndex;
                        }
                        sourcePane.removeTab(EditorViewManager.draggedTab);
                        PaneTabButton draggedTab = EditorViewManager.draggedTab;
                        int insertIndex = EditorViewManager.dropTabIndex;
                        EditorPane targetPane = EditorViewManager.dropTargetPane;
                        if (insertIndex > targetPane.tabs.size) {
                            targetPane.addTab(draggedTab);
                        } else {
                            if (insertIndex == 0) {
                                if (targetPane.tabs.notEmpty()) {
                                    targetPane.tabs.first().setFirst(false);
                                }
                                draggedTab.setFirst(true);
                            } else {
                                draggedTab.setFirst(false);
                            }
                            targetPane.tabs.insert(insertIndex, draggedTab);
                            targetPane.tabGroup.add(draggedTab);
                            targetPane.showTab(draggedTab);
                            targetPane.rebuildTabBar();
                        }
                    } else {
                        sourcePane.removeTab(EditorViewManager.draggedTab);
                        EditorSplitPane parent = (EditorSplitPane)EditorViewManager.dropTargetPane.getParent();
                        float splitAmount = 0.3f;
                        if (EditorViewManager.dropVertical == sourceSplit.vertical) {
                            if (sourceSplit == parent) {
                                splitAmount = sourceSplit.splitAmount;
                                if (sourceSplit.secondWidget == sourcePane) {
                                    splitAmount = 1.0f - splitAmount;
                                }
                            } else {
                                splitAmount = Math.max(115.0f, sourcePane.getWidth()) / EditorViewManager.dropTargetPane.getWidth();
                            }
                        }
                        if (sourceSplit != parent && sourcePane.tabs.isEmpty()) {
                            EditorViewManager.relayoutSplits(sourceSplit, sourcePane, true, false, false);
                            sourcePane.setMinimized(false);
                        }
                        EditorSplitPane newSplit = new EditorSplitPane();
                        newSplit.setVertical(EditorViewManager.dropVertical);
                        if (parent.firstWidget == EditorViewManager.dropTargetPane) {
                            parent.setFirstSplit(newSplit);
                        } else {
                            parent.setSecondSplit(newSplit);
                        }
                        EditorPane editorPane = new EditorPane();
                        editorPane.addTab(EditorViewManager.draggedTab);
                        if (EditorViewManager.dropAsFirst) {
                            newSplit.setFirstPane(editorPane);
                            newSplit.setSecondPane(EditorViewManager.dropTargetPane);
                            newSplit.setSplitAmount(splitAmount);
                        } else {
                            newSplit.setFirstPane(EditorViewManager.dropTargetPane);
                            newSplit.setSecondPane(editorPane);
                            newSplit.setSplitAmount(1.0f - splitAmount);
                        }
                    }
                    if (sourcePane.tabs.isEmpty()) {
                        sourcePane.remove();
                    }
                    PaneEvent paneEvent = Pools.obtain(PaneEvent.class);
                    paneEvent.type = PaneEventType.TAB_MOVED;
                    fire(paneEvent);
                    Pools.free(paneEvent);
                    EditorViewManager.animateCameraOffset(cameraCenter);
                }
                EditorViewManager.draggedTab = null;
                EditorViewManager.dropHighlight.remove();
                EditorViewManager.tabInsertIndicator.remove();
            }
        });
    }

    public void setLabelVisible(boolean showLabel) {
        this.setText((showLabel ? EditorGlobals.localizeName(this.getName()) : ""));
        if (this.iconCell != null) {
            this.iconCell.padRight(showLabel ? 5.0f : 0.0f);
        }
    }

    public void setFirst(boolean first) {
        this.isFirst = first;
        if (this.content instanceof EditorPaneContent && !((EditorPaneContent)this.content).hasPaneChrome()) {
            return;
        }
        boolean animateMode = EditorGlobals.editor != null && EditorGlobals.editor.animateMode;
        String styleName = animateMode ? "tabFlatAnimate" : UiStyleNames.BTN_TAB_FLAT;
        ImageTextButtonStyle imageTextButtonStyle = new ImageTextButtonStyle(EditorGlobals.skin.get(styleName, ImageTextButtonStyle.class));
        imageTextButtonStyle.imageChecked = EditorGlobals.skin.getDrawable(PaneTabButton.getIconName(this.getName()));
        imageTextButtonStyle.imageOver = imageTextButtonStyle.imageChecked;
        imageTextButtonStyle.imageUp = EditorGlobals.skin.getDrawable(PaneTabButton.getIconName(this.getName()) + "-inactive");
        this.setStyle(imageTextButtonStyle);
    }

    public void refreshModeAccent(boolean animateMode) {
        if (this.content instanceof EditorPaneContent && !((EditorPaneContent)this.content).hasPaneChrome()) {
            return;
        }
        com.badlogic.gdx.scenes.scene2d.utils.Drawable checkedDrawable = EditorGlobals.skin.getDrawable(animateMode ? "tab-flat-checked-animate" : "tab-flat-checked-setup");
        ImageTextButtonStyle style = this.getStyle();
        style.checked = checkedDrawable;
        style.down = checkedDrawable;
    }

    public EditorPane getPane() {
        Actor parent = this.getParent();
        if (parent == null) {
            throw new IllegalStateException("Tab has no parent: " + this.tabName);
        }
        parent = (EditorPane)parent.getParent();
        if (parent == null) {
            throw new IllegalStateException("Tab has no pane: " + this.tabName);
        }
        return (EditorPane)parent;
    }

    @Override
    public boolean isPressed() {
        return false;
    }

    @Override
    public boolean isOver() {
        if (EditorViewManager.draggedTab == this) {
            return true;
        }
        if (EditorViewManager.draggedTab != null) {
            return false;
        }
        return super.isOver();
    }

    @Override
    public String toString() {
        return this.tabName;
    }

    /** The skin has an icon for every built-in view. Dynamic views, such as the studios and those of plugins, share one. */
    public static String getIconName(String name) {
        return "icon-tab" + (ViewRegistry.findDynamicView(name) != null ? "Overview" : name.replace(" ", ""));
    }
}

