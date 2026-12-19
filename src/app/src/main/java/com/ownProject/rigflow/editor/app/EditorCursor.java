package com.ownProject.rigflow.editor.app;

import org.lwjgl.glfw.GLFW;

/** Mouse cursors the editor shows, backed by GLFW standard cursors. */
public enum EditorCursor {
    none,
    hand,
    text,
    ns,
    ew,
    nw,
    ne,
    sw,
    se,
    move,
    moving,
    cross;

    /** GLFW cursor handle; 0 means the default arrow. */
    public long glfwCursor;

    private EditorCursor() {
    }

    /** Creates the cursors. Must be called on the thread that owns the GLFW window, after glfwInit. */
    static void createCursors() {
        if (hand.glfwCursor != 0L) {
            return;
        }
        none.glfwCursor = 0L;
        hand.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_POINTING_HAND_CURSOR);
        text.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_IBEAM_CURSOR);
        ns.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_RESIZE_NS_CURSOR);
        ew.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_RESIZE_EW_CURSOR);
        nw.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_RESIZE_NWSE_CURSOR);
        se.glfwCursor = nw.glfwCursor;
        ne.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_RESIZE_NESW_CURSOR);
        sw.glfwCursor = ne.glfwCursor;
        move.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_RESIZE_ALL_CURSOR);
        moving.glfwCursor = move.glfwCursor;
        cross.glfwCursor = GLFW.glfwCreateStandardCursor(GLFW.GLFW_CROSSHAIR_CURSOR);
    }
}
