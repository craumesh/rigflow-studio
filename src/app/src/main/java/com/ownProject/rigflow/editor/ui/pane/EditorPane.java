package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiMetrics;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;

public class EditorPane extends Table {
    Table tabBar;
    private Cell contentCell;
    public ButtonGroup<Button> tabGroup = new EditorButtonGroup<>();
    public Array<PaneTabButton> tabs = new Array<>();
    ImageButton paneMenuButton;
    public boolean minimized;
    public boolean locked;
    PaneMenuPopup paneTitleBar;
    public float minimizedSplitAmount;
    public float minimizedWidth;
    public float minimizedHeight;
    private boolean updatingLayout;

    public EditorPane() {
        this.setClip(true);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-pane"));
        this.setTouchable(Touchable.enabled);
        this.paneMenuButton = new ImageButton(EditorGlobals.skin, "paneMenu");
        this.tabBar = new Table();
        this.tabBar.defaults().fillY().height(UiMetrics.TAB_HEIGHT);
        this.add(this.tabBar).growX().right().padBottom(0.0f).row();
        this.contentCell = this.add().grow().minSize(0.0f, 0.0f);
        this.paneTitleBar = new PaneMenuPopup(this);
        this.paneMenuButton.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (inputEvent.getButton() == Input.Buttons.RIGHT) {
                    fireMinimize();
                    paneMenuButton.setChecked(false);
                    return;
                }
                if (this.getTapCount() > 1 && EditorGlobals.advancedPrefs.doubleClick) {
                    fireClose();
                    paneMenuButton.setChecked(false);
                    EditorGlobals.finishActions(paneTitleBar);
                    return;
                }
                if (paneTitleBar.hasParent()) {
                    paneMenuButton.setChecked(false);
                    paneTitleBar.hideMenu();
                    return;
                }
                paneTitleBar.showMenu();
            }
        });
        this.addCaptureListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (focused && isCollapsed()) {
                    focusEvent.cancel();
                }
            }

            @Override
            public void scrollFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (focused && isCollapsed()) {
                    focusEvent.cancel();
                }
            }
        });
    }

    public final void fireClose() {
        PaneEvent event = Pools.obtain(PaneEvent.class);
        event.type = PaneEventType.CLOSE;
        this.fire(event);
        Pools.free(event);
    }

    public final void fireMinimize() {
        PaneEvent event = Pools.obtain(PaneEvent.class);
        event.type = PaneEventType.MINIMIZE;
        this.fire(event);
        Pools.free(event);
    }

    public final void setMinimized(boolean isMinimized) {
        this.minimized = isMinimized;
        this.invalidateHierarchy();
    }

    public final void setLocked(boolean isLocked) {
        this.locked = isLocked;
        this.invalidateHierarchy();
    }

    public final boolean isCollapsed() {
        return this.minimized || this.locked;
    }

    public final void addTab(PaneTabButton paneTabButton) {
        if (paneTabButton == null) {
            throw new IllegalArgumentException("tab cannot be null.");
        }
        paneTabButton.setFirst(this.tabs.isEmpty());
        this.tabs.add(paneTabButton);
        this.tabGroup.add(paneTabButton);
        this.showTab(paneTabButton);
    }

    public final void showTab(PaneTabButton paneTabButton) {
        if (paneTabButton == null) {
            throw new IllegalArgumentException("tab cannot be null.");
        }
        paneTabButton.setChecked(true);
        if (paneTabButton.content instanceof EditorPaneContent) {
            EditorPaneContent content = (EditorPaneContent)paneTabButton.content;
            this.contentCell.align(content.getContentAlign());
            if (!content.hasPaneChrome()) {
                this.setBackground((Drawable)null);
                this.setTouchable(Touchable.childrenOnly);
            }
        } else {
            this.contentCell.top().left();
        }
        this.contentCell.setActor(paneTabButton.content);
        this.tabBar.toFront();
        this.rebuildTabBar();
        PaneEvent paneEvent = Pools.obtain(PaneEvent.class);
        paneEvent.type = PaneEventType.TAB_SHOWN;
        this.fire(paneEvent);
        Pools.free(paneEvent);
        this.invalidate();
        this.validate();
    }

    public final PaneTabButton findTab(String tabName) {
        if (tabName == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        int tabCount = this.tabs.size;
        for (int j = 0; j < tabCount; ++j) {
            PaneTabButton paneTabButton = this.tabs.get(j);
            if (!paneTabButton.getName().equals(tabName)) continue;
            return paneTabButton;
        }
        return null;
    }

    public final PaneTabButton getActiveTab() {
        return (PaneTabButton)this.tabGroup.getChecked();
    }

    public final void removeTab(PaneTabButton paneTabButton) {
        if (paneTabButton == null) {
            throw new IllegalArgumentException("tab cannot be null.");
        }
        this.tabGroup.remove(paneTabButton);
        int index = this.tabs.indexOf(paneTabButton, true);
        if (index == -1) {
            return;
        }
        this.tabs.removeIndex(index);
        if (this.tabs.notEmpty()) {
            this.tabs.first().setFirst(true);
            this.showTab(this.tabs.get(Math.max(0, index - 1)));
        }
        this.rebuildTabBar();
    }

    void rebuildTabBar() {
        boolean showTabBar = true;
        PaneTabButton paneTabButton = this.getActiveTab();
        if (paneTabButton != null && paneTabButton.content instanceof EditorPaneContent) {
            showTabBar = ((EditorPaneContent)paneTabButton.content).hasPaneChrome();
        }
        this.tabBar.clearChildren();
        this.tabBar.setVisible(showTabBar);
        this.tabBar.setBackground(showTabBar ? EditorGlobals.skin.getDrawable(UiStyleNames.BG_HEADER) : null);
        if (!showTabBar) {
            return;
        }
        Cell<Actor> cell = null;
        int tabCount = this.tabs.size;
        for (int j = 0; j < tabCount; ++j) {
            cell = this.tabBar.add(this.tabs.get(j));
        }
        if (cell == null) {
            cell = this.add();
        }
        cell.expandX().left();
        if (paneTabButton != null && paneTabButton.content instanceof PaneHeaderProvider) {
            this.tabBar.add(((PaneHeaderProvider)paneTabButton.content).getHeaderTable()).fill().center().spaceLeft(4.0f);
        }
        this.tabBar.add(this.paneMenuButton).size(UiMetrics.TAB_HEIGHT - 4.0f).fill().padRight(3.0f).center();
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (EditorGlobals.ui.welcomeScreen.showing && !EditorGlobals.ui.welcomeScreen.hasBeenShown) {
            return;
        }
        super.draw(batch, parentAlpha);
    }

    @Override
    public Actor hit(float x, float y, boolean touchable) {
        if (this.isCollapsed()) {
            return null;
        }
        Actor hit = super.hit(x, y, touchable);
        if (hit != null) {
            PaneTabButton paneTabButton = this.getActiveTab();
            if (paneTabButton != null && paneTabButton.content instanceof PaneHeaderProvider && hit.isDescendantOf(((PaneHeaderProvider)paneTabButton.content).getHeaderTable())) {
                return hit;
            }
            if (hit.isDescendantOf(this.paneMenuButton)) {
                return hit;
            }
        }
        float paneWidth = this.getWidth();
        float paneHeight = this.getHeight();
        if (x < 0.0f || x >= paneWidth || y < 0.0f || y >= paneHeight) {
            return null;
        }
        if (x <= 2.0f || x >= paneWidth - 3.0f || y <= 2.0f || y >= paneHeight - 3.0f) {
            return this;
        }
        return hit;
    }

    float getMinPaneWidth() {
        if (this.isCollapsed()) {
            return 0.0f;
        }
        PaneTabButton paneTabButton = this.getActiveTab();
        if (this.tabs.size == 1 && paneTabButton.content instanceof EditorPaneContent) {
            return Math.max(115.0f, ((EditorPaneContent)paneTabButton.content).getContentMinWidth() + this.tabBar.getMinWidth());
        }
        return 115.0f;
    }

    float getMinPaneHeight() {
        if (this.isCollapsed()) {
            return 0.0f;
        }
        PaneTabButton paneTabButton = this.getActiveTab();
        if (this.tabs.size == 1 && paneTabButton.content instanceof EditorPaneContent) {
            return ((EditorPaneContent)paneTabButton.content).getContentMinHeight() + this.tabBar.getMinHeight();
        }
        return 155.0f;
    }

    @Override
    public void invalidateHierarchy() {
        if (this.updatingLayout) {
            return;
        }
        super.invalidateHierarchy();
    }

    @Override
    public void layout() {
        this.updatingLayout = true;
        float reservedWidth = this.paneMenuButton.getWidth() + 1.0f;
        PaneTabButton activeTab = this.getActiveTab();
        if (activeTab != null && activeTab.content instanceof PaneHeaderProvider) {
            reservedWidth += ((PaneHeaderProvider)activeTab.content).getHeaderTable().getPrefWidth() + 4.0f;
        }
        int labeledCount = 0;
        float tabsWidth = 0.0f;
        int tabCount = this.tabs.size;
        int index;
        PaneTabButton tab;
        for (index = 0; index < tabCount; ++index) {
            tab = this.tabs.get(index);
            if (tab.getText().length() > 0) {
                ++labeledCount;
            }
            tab.setLabelVisible(true);
            tabsWidth += tab.getPrefWidth();
        }
        if (this.getWidth() - reservedWidth < tabsWidth) {
            tabCount = this.tabs.size;
            for (index = 0; index < tabCount; ++index) {
                tab = this.tabs.get(index);
                if (tab == activeTab) continue;
                tab.setLabelVisible(false);
            }
            tabsWidth = 0.0f;
            tabCount = this.tabs.size;
            for (index = 0; index < tabCount; ++index) {
                tabsWidth += this.tabs.get(index).getPrefWidth();
            }
            if (this.getWidth() - reservedWidth < tabsWidth) {
                activeTab.setLabelVisible(false);
            }
        }
        this.updatingLayout = false;
        index = 0;
        int totalTabs = this.tabs.size;
        for (tabCount = 0; tabCount < totalTabs; ++tabCount) {
            if (this.tabs.get(tabCount).getText().length() <= 0) continue;
            ++index;
        }
        if (labeledCount != index) {
            this.invalidateHierarchy();
        }
        super.layout();
    }

    @Override
    public String toString() {
        if (this.tabs.size == 1) {
            return this.tabs.first().toString();
        }
        StringBuilder stringBuilder = new StringBuilder(32);
        int tabCount = this.tabs.size;
        int index;
        PaneTabButton tab;
        for (index = 0; index < tabCount; ++index) {
            tab = this.tabs.get(index);
            if (!tab.isChecked()) continue;
            stringBuilder.append(tab);
        }
        tabCount = this.tabs.size;
        for (index = 0; index < tabCount; ++index) {
            tab = this.tabs.get(index);
            if (tab.isChecked()) continue;
            stringBuilder.append(',');
            stringBuilder.append(tab);
        }
        return stringBuilder.toString();
    }

    public static EditorPane findParentPane(Actor actor) {
        while (actor != null) {
            actor = actor.getParent();
            if (!(actor instanceof EditorPane)) continue;
            return (EditorPane)actor;
        }
        throw new RuntimeException("Actor is not in a pane.");
    }
}

