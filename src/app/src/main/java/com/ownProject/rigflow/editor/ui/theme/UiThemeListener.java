package com.ownProject.rigflow.editor.ui.theme;

/**
 * Listener notified when the active {@link UiTheme} changes at runtime.
 */
@FunctionalInterface
public interface UiThemeListener {
    void onThemeChanged(UiTheme newTheme);
}
