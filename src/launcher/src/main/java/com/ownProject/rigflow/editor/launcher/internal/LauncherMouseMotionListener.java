package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import com.ownProject.rigflow.editor.launcher.internal.LauncherButton;

final class LauncherMouseMotionListener
extends MouseMotionAdapter {
    private Launcher launcher;
    private LauncherButton button;

    LauncherMouseMotionListener(LauncherButton button, Launcher launcher) {
        this.button = button;
        this.launcher = launcher;
    }

    @Override
    public final void mouseMoved(MouseEvent event) {
        boolean wasHovered = this.button.hovered;
        boolean wasPressed = this.button.pressed;
        if (this.button.visible && this.button.bounds.contains(event.getX() - this.button.launcher.frameInsetX, event.getY() - this.button.launcher.frameInsetY)) {
            this.button.hovered = true;
        } else {
            this.button.hovered = false;
            this.button.pressed = false;
        }
        if (wasHovered != this.button.hovered || wasPressed != this.button.pressed) {
            this.button.launcher.repaint();
        }
    }

    @Override
    public final void mouseDragged(MouseEvent event) {
        this.mouseMoved(event);
    }
}

