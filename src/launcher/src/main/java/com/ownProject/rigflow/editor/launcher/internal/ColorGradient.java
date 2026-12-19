package com.ownProject.rigflow.editor.launcher.internal;

import java.awt.Color;
import java.util.ArrayList;

public class ColorGradient {
    public final ArrayList colors = new ArrayList(256);

    public ColorGradient(Color start, Color end) {
        for (int i = 0; i < 256; ++i) {
            float t = (float)i / 255.0f;
            Color endColor = end;
            Color startColor = start;
            int red = (int)((float)startColor.getRed() + t * (float)(endColor.getRed() - startColor.getRed()));
            int green = (int)((float)startColor.getGreen() + t * (float)(endColor.getGreen() - startColor.getGreen()));
            int blue = (int)((float)startColor.getBlue() + t * (float)(endColor.getBlue() - startColor.getBlue()));
            this.colors.add(new Color(red, green, blue));
        }
    }
}

