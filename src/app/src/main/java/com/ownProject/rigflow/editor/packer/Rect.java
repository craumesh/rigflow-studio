package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.tool.RectAlias;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;

public final class Rect implements Comparable<Rect> {
    public String name;
    public int offsetX;
    public int offsetY;
    public int regionWidth;
    public int regionHeight;
    public int originalWidth;
    public int originalHeight;
    public int x;
    public int y;
    public int width;
    public int height;
    public int index;
    public int rotation;
    public Set<RectAlias> aliases = new HashSet<>();
    public int[] splits;
    public int[] pads;
    public boolean canRotate = true;
    public FloatArray vertices;
    private boolean isPatch;
    BufferedImage image;
    File file;
    int score1;
    int score2;

    public Rect(BufferedImage source, int left, int top, int newWidth, int newHeight, boolean ninePatch) {
        this.image = new BufferedImage(source.getColorModel(), source.getRaster().createWritableChild(left, top, newWidth, newHeight, 0, 0, null), source.getColorModel().isAlphaPremultiplied(), null);
        this.offsetX = left;
        this.offsetY = top;
        this.regionWidth = newWidth;
        this.regionHeight = newHeight;
        this.originalWidth = source.getWidth();
        this.originalHeight = source.getHeight();
        this.width = newWidth;
        this.height = newHeight;
        this.isPatch = ninePatch;
    }

    public BufferedImage getImage(ImageProcessor imageProcessor) {
        Rect current = this;
        while (current.image == null) {
            BufferedImage bufferedImage;
            try {
                bufferedImage = ImageIO.read(current.file);
            }
            catch (IOException e) {
                throw new RuntimeException("Error reading image: " + current.file, e);
            }
            if (bufferedImage == null) {
                throw new RuntimeException("Unable to read image: " + current.file);
            }
            String imageName = current.name;
            if (current.isPatch) {
                imageName += ".9";
            }
            Rect processed = imageProcessor.processImage(bufferedImage, imageName);
            imageProcessor = null;
            current = processed;
        }
        return current.image;
    }

    Rect() {
    }

    Rect(Rect rect) {
        this.x = rect.x;
        this.y = rect.y;
        this.width = rect.width;
        this.height = rect.height;
    }

     void set(Rect rect) {
        this.name = rect.name;
        this.image = rect.image;
        this.offsetX = rect.offsetX;
        this.offsetY = rect.offsetY;
        this.regionWidth = rect.regionWidth;
        this.regionHeight = rect.regionHeight;
        this.originalWidth = rect.originalWidth;
        this.originalHeight = rect.originalHeight;
        this.x = rect.x;
        this.y = rect.y;
        this.width = rect.width;
        this.height = rect.height;
        this.index = rect.index;
        this.rotation = rect.rotation;
        this.aliases = rect.aliases;
        this.splits = rect.splits;
        this.pads = rect.pads;
        this.canRotate = rect.canRotate;
        this.score1 = rect.score1;
        this.score2 = rect.score2;
        this.file = rect.file;
        this.isPatch = rect.isPatch;
    }

    @Override
    public int hashCode() {
        return 31 + (this.name == null ? 0 : this.name.hashCode());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (this.getClass() != obj.getClass()) {
            return false;
        }
        Rect rect = (Rect)obj;
        return this.name == null ? rect.name == null : this.name.equals(rect.name);
    }

    public String toString() {
        return this.name + (this.index != -1 ? "_" + this.index : "") + "[" + this.x + "," + this.y + " " + this.width + "x" + this.height + "]";
    }

    public static String getAtlasName(String name, boolean flattenPaths) {
        return flattenPaths ? new FileHandle(name).name() : name;
    }

    @Override
    public int compareTo(Rect other) {
        return this.name.compareTo(other.name);
    }
}

