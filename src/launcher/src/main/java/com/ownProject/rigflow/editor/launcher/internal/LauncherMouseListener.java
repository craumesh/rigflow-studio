package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import com.ownProject.rigflow.editor.launcher.internal.LauncherButton;

final class LauncherMouseListener
extends MouseAdapter {
    private Launcher launcher;
    private LauncherButton button;

    LauncherMouseListener(LauncherButton button, Launcher launcher) {
        this.button = button;
        this.launcher = launcher;
    }

    @Override
    public final void mousePressed(MouseEvent event) {
        if (this.button.visible && this.button.pressed != this.button.hovered) {
            this.button.pressed = this.button.hovered;
            this.button.launcher.repaint();
        }
    }

    @Override
    public final void mouseReleased(MouseEvent event) {
        if (this.button.pressed) {
            this.button.pressed = false;
            this.button.launcher.repaint();
            if (this.button.bounds.contains(event.getX() - this.button.launcher.frameInsetX, event.getY() - this.button.launcher.frameInsetY)) {
                this.button.activate();
            }
        }
    }
}

