package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.Graphics;
import java.awt.Image;

public class NineSliceImage {
    private Image topLeft;
    private Image top;
    private Image topRight;
    private Image left;
    private Image center;
    private Image right;
    private Image bottomLeft;
    private Image bottom;
    private Image bottomRight;
    private int leftWidth;
    private int rightWidth;
    private int topHeight;
    private int bottomHeight;
    private Launcher launcher;

    public NineSliceImage(Launcher launcher, String prefix) {
        this.launcher = launcher;
        this.topLeft = launcher.loadImage(prefix + "-ul.png");
        this.top = launcher.loadImage(prefix + "-u.png");
        this.topRight = launcher.loadImage(prefix + "-ur.png");
        this.left = launcher.loadImage(prefix + "-l.png");
        this.center = launcher.loadImage(prefix + "-c.png");
        this.right = launcher.loadImage(prefix + "-r.png");
        this.bottomLeft = launcher.loadImage(prefix + "-bl.png");
        this.bottom = launcher.loadImage(prefix + "-b.png");
        this.bottomRight = launcher.loadImage(prefix + "-br.png");
        this.leftWidth = this.topLeft.getWidth(null);
        this.rightWidth = this.topRight.getWidth(null);
        this.topHeight = this.top.getHeight(null);
        this.bottomHeight = this.bottom.getHeight(null);
    }

    public final void draw(Graphics graphics, int x, int y, int width, int height) {
        Launcher launcher = this.launcher;
        int centerWidth = width - this.leftWidth - this.rightWidth;
        int centerHeight = height - this.topHeight - this.bottomHeight;
        height = y + height - this.bottomHeight;
        int centerY = y + this.topHeight;
        graphics.drawImage(this.topLeft, x, y, null);
        graphics.drawImage(this.left, x, centerY, this.leftWidth, centerHeight, null);
        graphics.drawImage(this.bottomLeft, x, height, null);
        graphics.drawImage(this.top, x += this.leftWidth, y, centerWidth, this.topHeight, null);
        graphics.drawImage(this.center, x, centerY, centerWidth, centerHeight, null);
        graphics.drawImage(this.bottom, x, height, centerWidth, this.bottomHeight, null);
        graphics.drawImage(this.topRight, x += width - this.leftWidth - this.rightWidth, y, null);
        graphics.drawImage(this.right, x, centerY, this.rightWidth, centerHeight, null);
        graphics.drawImage(this.bottomRight, x, height, null);
    }
}

