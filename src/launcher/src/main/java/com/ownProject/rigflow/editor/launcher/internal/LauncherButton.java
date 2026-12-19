package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import com.ownProject.rigflow.editor.launcher.internal.LauncherMouseMotionListener;
import com.ownProject.rigflow.editor.launcher.internal.NineSliceImage;
import com.ownProject.rigflow.editor.launcher.internal.LauncherMouseListener;

public class LauncherButton {
    private String text;
    final Rectangle bounds;
    boolean hovered;
    boolean pressed;
    public boolean visible;
    private int textX = -1;
    final Launcher launcher;

    public LauncherButton(Launcher launcher, String text, int x, int y, int width, int height) {
        this.launcher = launcher;
        this.text = text;
        this.bounds = new Rectangle(launcher.scaleX(x), launcher.scaleY(y), launcher.scaleX(width), launcher.scaleY(height));
        launcher.addMouseMotionListener(new LauncherMouseMotionListener(this, launcher));
        launcher.addMouseListener(new LauncherMouseListener(this, launcher));
    }

    public final void paint(Graphics graphics) {
        Object slice = this.launcher;
        if (!this.visible) {
            return;
        }
        graphics.setColor(Color.WHITE);
        slice = this.pressed ? this.launcher.buttonDownImage : (this.hovered ? this.launcher.buttonHoverImage : this.launcher.buttonUpImage);
        ((NineSliceImage)slice).draw(graphics, this.bounds.x, this.bounds.y, this.bounds.width, this.bounds.height);
        if (this.textX == -1) {
            int textWidth = this.launcher.fontMetrics.stringWidth(this.text);
            this.textX = this.bounds.x + Math.round(this.bounds.width / 2 - textWidth / 2);
        }
        int textBaseline = this.bounds.y + this.bounds.height / 2 + this.launcher.fontAscent / 2 - this.launcher.scaleY(2.0f);
        if (this.pressed) {
            textBaseline += this.launcher.scaleY(1.0f);
        }
        graphics.drawString(this.text, this.textX, textBaseline);
    }

    void activate() {
    }
}

