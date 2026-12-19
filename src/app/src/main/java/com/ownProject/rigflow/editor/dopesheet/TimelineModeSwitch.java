package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;

/**
 * Compact segmented mode pill (Keys | Curves) switching between Dopesheet and Graph inside the unified bottom Timeline studio.
 */
public final class TimelineModeSwitch {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);

    private TimelineModeSwitch() {
    }

    public static Table create(boolean curvesActive) {
        UiTheme theme = UiTheme.current();
        Table pill = new Table(EditorGlobals.skin);
        pill.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_PILL_TRACK));
        pill.pad(2.0f);

        TextButton keysButton = new TextButton(EditorGlobals.localize("Keys"), segmentStyle(!curvesActive, theme));
        keysButton.pad(1.0f, 8.0f, 1.0f, 8.0f);
        keysButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        keysButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                EditorViewManager.showView(EditorView.dopesheet);
            }
        });

        TextButton curvesButton = new TextButton(EditorGlobals.localize("Curves"), segmentStyle(curvesActive, theme));
        curvesButton.pad(1.0f, 8.0f, 1.0f, 8.0f);
        curvesButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        curvesButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                EditorViewManager.showView(EditorView.graph);
            }
        });

        pill.add(keysButton).height(18.0f).padRight(2.0f);
        pill.add(curvesButton).height(18.0f);
        return pill;
    }

    private static TextButtonStyle segmentStyle(boolean active, UiTheme theme) {
        TextButtonStyle style = new TextButtonStyle(EditorGlobals.skin.get(UiStyleNames.BTN_GHOST, TextButtonStyle.class));
        if (active) {
            style.up = EditorGlobals.skin.getDrawable(UiStyleNames.BG_PILL_ANIMATE);
            style.over = style.up;
            style.down = style.up;
            style.checked = null;
            style.fontColor = new Color(theme.textPrimary);
            style.overFontColor = new Color(theme.textPrimary);
        } else {
            style.up = EditorGlobals.skin.getDrawable("button-ghost-up");
            style.over = EditorGlobals.skin.getDrawable("button-ghost-over");
            style.down = EditorGlobals.skin.getDrawable("button-ghost-down");
            style.checked = null;
            style.fontColor = new Color(MUTED_TEXT);
            style.overFontColor = new Color(theme.textPrimary);
        }
        style.pressedOffsetY = 0.0f;
        return style;
    }
}
