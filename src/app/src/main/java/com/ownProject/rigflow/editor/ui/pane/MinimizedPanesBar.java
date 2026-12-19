package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;

public final class MinimizedPanesBar extends Table {
    public Array<String> tabNames = new Array<>();

    public MinimizedPanesBar(EditorPane editorPane) {
        for (PaneTabButton tab : editorPane.tabs) {
            this.tabNames.add(tab.getName());
        }
        this.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
        this.pad(0.0f).defaults().width(EditorGlobals.iconButtonWidth).growY();
        Drawable downDrawable = EditorGlobals.skin.newDrawable("button-default-down");
        downDrawable.setTopHeight(0.0f);
        downDrawable.setBottomHeight(0.0f);
        Array<PaneTabButton> tabs = editorPane.tabs;
        int lastIndex = tabs.size - 1;
        for (int j = 0; j <= lastIndex; ++j) {
            PaneTabButton paneTabButton = tabs.get(j);
            MinimizedPaneRestoreClickListener restoreListener = new MinimizedPaneRestoreClickListener(-1, paneTabButton);
            IconButton iconButton = new IconButton(EditorGlobals.skin.getDrawable(PaneTabButton.getIconName(paneTabButton.getName())), restoreListener);
            iconButton.pad(0.0f);
            iconButton.getStyle().down = downDrawable;
            iconButton.getStyle().pressedOffsetY = -1.0f;
            iconButton.getStyle().imageDisabled = iconButton.getStyle().imageUp;
            iconButton.getStyle().disabled = EditorGlobals.skin.getDrawable("button-default-blank");
            iconButton.addListener(restoreListener);
            new EditorTooltip(iconButton, EditorGlobals.localizeTooltip(paneTabButton.getName()));
            Cell<IconButton> cell = this.add(iconButton);
            if (j < lastIndex) {
                cell.padRight(-3.0f);
            }
            if (j > 0) {
                cell.padLeft(-3.0f);
            }
        }
    }

    @Override
    public String toString() {
        return this.tabNames.toString();
    }

    static final class IconButton extends ImageButton {
        private ClickListener restoreListener;

        IconButton(Drawable drawable, ClickListener clickListener) {
            super(drawable);
            this.restoreListener = clickListener;
        }

        @Override
        public Actor hit(float x, float y, boolean touchable) {
            return x >= 0.0f && x < this.getWidth() && y >= -5.0f && y < this.getHeight() ? this : null;
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            this.setDisabled(EditorGlobals.ui.isDialogOpen());
            super.draw(batch, this.restoreListener.isOver() && !this.isDisabled() ? 1.0f : 0.7f);
        }
    }

    static final class MinimizedPaneRestoreClickListener extends ClickListener {
        private PaneTabButton paneTabButton;

        MinimizedPaneRestoreClickListener(int button, PaneTabButton tabButton) {
            super(button);
            this.paneTabButton = tabButton;
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            Button target = (Button)inputEvent.getTarget();
            if (target.isDisabled()) {
                return;
            }
            EditorViewManager.restoreViewByName(this.paneTabButton.getName());
        }
    }
}
