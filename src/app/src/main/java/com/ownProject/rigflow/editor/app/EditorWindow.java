package com.ownProject.rigflow.editor.app;
import com.badlogic.gdx.InputProcessor;

public interface EditorWindow {
    void render();

    void show();

    void hide();

    InputProcessor getInputProcessor();

    void setCursor(EditorCursor editorCursor);

    void toggleMaximize();

    void toggleMaximizeAt(int x, int y);

    void toggleFullscreen();

    void toggleFullscreenAt(int x, int y);

    void minimize();

    boolean isMinimized();

    boolean isFullscreen();

    boolean isMaximized();

    void restore();

    boolean isInsideWindow();

    boolean isResizing();

    void setAlwaysOnTop(boolean alwaysOnTop);

    boolean isAlwaysOnTop();

    void restoreFromMinimized();

    void flashWindow();

    boolean executeRunnables();

    void requestExit();
}

