package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton.ImageTextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.dopesheet.TintedIconDrawable;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonAttachmentModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.properties.attachment.MeshAttachmentIconDrawable;
import com.ownProject.rigflow.editor.properties.attachment.RegionAttachmentIconDrawable;
import com.ownProject.rigflow.editor.ui.tooltip.GlobalToastAnimAction;
import com.ownProject.rigflow.editor.ui.widget.ConstantUiValue;

import java.nio.ByteBuffer;

/** Scene2D widget construction, attachment icon lookup, color lightness, and image/animation helpers. */
public final class UiWidgetFactory {
    private UiWidgetFactory() {
    }

    public static ImageTextButton createImageTextButton(String text, String icon) {
        return createImageTextButton(text, icon, "default");
    }

    public static ImageTextButton createImageTextButton(String text, String icon, String styleName) {
        Skin skin = EditorGlobals.skin;
        ImageTextButton button = new ImageTextButton(text, skin, styleName);
        button.getImageCell().space(4.0f);
        ImageTextButtonStyle imageTextButtonStyle = new ImageTextButtonStyle(button.getStyle());
        imageTextButtonStyle.imageUp = skin.getDrawable("icon-" + icon);
        try {
            imageTextButtonStyle.imageDown = skin.getDrawable("icon-" + icon + "-down");
        }
        catch (Exception ignored) {
            // the skin has no pressed variant of this icon
        }
        try {
            imageTextButtonStyle.imageDisabled = skin.getDrawable("icon-" + icon + "-disabled");
        }
        catch (Throwable ignored) {
            // the skin has no disabled variant of this icon
        }
        button.setStyle(imageTextButtonStyle);
        button.getImageCell().padTop(1.0f);
        button.getImage().setScaling(Scaling.none);
        return button;
    }

    public static ImageTextButton createToggleImageTextButton(String text, String icon) {
        return createToggleImageTextButton(text, icon, "toggle");
    }

    public static ImageTextButton createToggleImageTextButton(String text, String icon, String styleName) {
        return applyToggleIcons(new ImageTextButton(text, EditorGlobals.skin, styleName), icon);
    }

    public static ImageTextButton applyToggleIcons(ImageTextButton button, String icon) {
        Skin skin = EditorGlobals.skin;
        button.getImageCell().space(4.0f);
        ImageTextButtonStyle imageTextButtonStyle = new ImageTextButtonStyle(button.getStyle());
        imageTextButtonStyle.imageUp = skin.getDrawable("icon-" + icon);
        try {
            imageTextButtonStyle.imageDisabled = skin.getDrawable("icon-" + icon + "-disabled");
        }
        catch (Throwable ignored) {
            // the skin has no disabled variant of this icon
        }
        try {
            imageTextButtonStyle.imageChecked = skin.getDrawable("icon-" + icon + "-checked");
        }
        catch (Throwable ignored) {
            // the skin has no checked variant of this icon
        }
        button.setStyle(imageTextButtonStyle);
        button.getImageCell().padTop(1.0f);
        button.getImage().setScaling(Scaling.none);
        return button;
    }

    public static ImageButton createImageButton(String icon) {
        return createImageButton(icon, "default");
    }

    public static ImageButton createImageButton(String icon, String styleName) {
        Skin skin = EditorGlobals.skin;
        ImageButton button = new ImageButton(skin, styleName);
        ImageButtonStyle imageButtonStyle = new ImageButtonStyle(button.getStyle());
        imageButtonStyle.imageUp = skin.getDrawable("icon-" + icon);
        try {
            imageButtonStyle.imageDown = skin.getDrawable("icon-" + icon + "-down");
        }
        catch (Throwable ignored) {
            // the skin has no pressed variant of this icon
        }
        try {
            imageButtonStyle.imageOver = skin.getDrawable("icon-" + icon + "-over");
        }
        catch (Throwable ignored) {
            // the skin has no hover variant of this icon
        }
        try {
            imageButtonStyle.imageDisabled = skin.getDrawable("icon-" + icon + "-disabled");
        }
        catch (Throwable ignored) {
            // the skin has no disabled variant of this icon
        }
        button.setStyle(imageButtonStyle);
        button.getImageCell().padBottom(1.0f);
        button.getImage().setScaling(Scaling.none);
        return button;
    }

    public static ImageButton createToggleImageButton(String icon) {
        return createToggleImageButton(icon, "toggle");
    }

    public static ImageButton createToggleImageButton(String icon, String styleName) {
        return applyToggleIcons(new ImageButton(EditorGlobals.skin, styleName), icon);
    }

    public static ImageButton applyToggleIcons(ImageButton button, String icon) {
        Skin skin = EditorGlobals.skin;
        ImageButtonStyle imageButtonStyle = new ImageButtonStyle(button.getStyle());
        imageButtonStyle.imageUp = skin.getDrawable("icon-" + icon);
        try {
            imageButtonStyle.imageDown = skin.getDrawable("icon-" + icon + "-down");
        }
        catch (Throwable ignored) {
            // the skin has no pressed variant of this icon
        }
        try {
            imageButtonStyle.imageOver = skin.getDrawable("icon-" + icon + "-over");
        }
        catch (Throwable ignored) {
            // the skin has no hover variant of this icon
        }
        try {
            imageButtonStyle.imageDisabled = skin.getDrawable("icon-" + icon + "-disabled");
        }
        catch (Throwable ignored) {
            // the skin has no disabled variant of this icon
        }
        try {
            imageButtonStyle.imageChecked = skin.getDrawable("icon-" + icon + "-checked");
        }
        catch (Throwable ignored) {
            // the skin has no checked variant of this icon
        }
        button.setStyle(imageButtonStyle);
        button.getImageCell().padBottom(1.0f);
        button.getImage().setScaling(Scaling.none);
        return button;
    }

    public static Label createLabel() {
        return new Label("", EditorGlobals.skin);
    }

    public static Label createLabel(String text) {
        return new Label(text, EditorGlobals.skin);
    }

    public static BoldHeaderLabel createHeaderLabel(String text) {
        return new BoldHeaderLabel(text);
    }

    public static Value constantValue(float value) {
        return new ConstantUiValue(value);
    }

    public static void finishActions(Actor actor) {
        while (!actor.getActions().isEmpty()) {
            actor.act(999999.0f);
        }
    }

    public static void addListenerToAll(EventListener listener, Actor ... actors) {
        for (Actor actor : actors) {
            actor.addListener(listener);
        }
    }

    public static Table rowTable(int spacing, Object ... cells) {
        Table table = new Table(EditorGlobals.skin);
        table.defaults().space(spacing);
        int count = cells.length;
        for (int j = 0; j < count; ++j) {
            Object cell = cells[j];
            if (cell instanceof Actor) {
                table.add((Actor)cell);
                continue;
            }
            table.add((String)cell);
        }
        return table;
    }

    public static Drawable getAttachmentIcon(AttachmentModel attachment, boolean withPreview) {
        if (attachment instanceof BoundingBoxAttachmentModel) {
            return new TintedIconDrawable("icon-boundingBox", ((BoundingBoxAttachmentModel)attachment).color);
        }
        if (attachment instanceof ClippingAttachmentModel) {
            return new TintedIconDrawable("icon-clipping", ((ClippingAttachmentModel)attachment).color);
        }
        if (attachment instanceof PathAttachmentModel) {
            return new TintedIconDrawable("icon-path", ((PathAttachmentModel)attachment).color);
        }
        if (attachment instanceof PointAttachmentModel) {
            return new TintedIconDrawable("icon-point", ((PointAttachmentModel)attachment).color);
        }
        String iconName = null;
        if (attachment instanceof SkinPlaceholderModel) {
            iconName = "icon-skinPlaceholder";
        }
        if (attachment instanceof SkeletonAttachmentModel) {
            iconName = "icon-skeleton";
        }
        if (attachment instanceof MeshAttachmentModel) {
            MeshAttachmentModel mesh = (MeshAttachmentModel)attachment;
            iconName = mesh.isLinkedMesh() ? "icon-mesh-linked" : (mesh.linkedMeshes.notEmpty() ? "icon-mesh-source" : "icon-mesh");
            if (withPreview) {
                return new MeshAttachmentIconDrawable(iconName, mesh);
            }
        }
        if (attachment instanceof RegionAttachmentModel && withPreview) {
            return new RegionAttachmentIconDrawable("icon-region", (RegionAttachmentModel)attachment);
        }
        if (iconName == null) {
            throw new RuntimeException("Unknown attachment type: " + attachment.getClass());
        }
        return EditorGlobals.skin.getDrawable(iconName);
    }

    public static Table animateExpand(Table table, float spacing, boolean expand) {
        Table parent = (Table)table.getParent();
        table.clearActions();
        table.setClip(true);
        Cell<Table> cell = parent.getCell(table);
        float currentHeight = cell.getActor().getHeight();
        float targetHeight = expand ? cell.getActor().getPrefHeight() : 0.0f;
        float padTop = cell.getPadTopValue().get(cell.getActor());
        float targetPadTop = expand ? spacing : 0.0f;
        table.addAction(new GlobalToastAnimAction(EditorGlobals.advancedPrefs.animations ? 0.3f : 0.1f, cell, padTop, targetPadTop, currentHeight, targetHeight, table, expand));
        return table;
    }

    public static Pixmap premultiplyAlpha(Pixmap pixmap) {
        ByteBuffer pixels = pixmap.getPixels();
        int rowBytes = pixmap.getWidth();
        int height = pixmap.getHeight();
        byte[] row = new byte[rowBytes << 2];
        rowBytes <<= 2;
        for (int j = 0; j < height; ++j) {
            pixels.position(j * rowBytes);
            pixels.get(row);
            for (int k = 0; k < rowBytes; k += 4) {
                float alpha = (float)(row[k + 3] & 0xFF) / 255.0f;
                row[k] = (byte)((float)(row[k] & 0xFF) * alpha);
                row[k + 1] = (byte)((float)(row[k + 1] & 0xFF) * alpha);
                row[k + 2] = (byte)((float)(row[k + 2] & 0xFF) * alpha);
            }
            pixels.position(j * rowBytes);
            pixels.put(row);
        }
        pixels.position(0);
        return pixmap;
    }

    public static Color adjustLightness(Color color) {
        return adjustLightness(color, 0.1f, 0.35f);
    }

    public static Color adjustLightness(Color color, float lightnessOffset, float minLightness) {
        float red = color.r;
        float green = color.g;
        float blue = color.b;
        float max = red > green ? red : green;
        if (blue > max) {
            max = blue;
        }
        float min = red < green ? red : green;
        if (blue < min) {
            min = blue;
        }
        float brightness = max;
        float saturation = max != 0.0f ? (max - min) / max : 0.0f;
        float hue;
        if (saturation == 0.0f) {
            hue = 0.0f;
        } else {
            float redDistance = (max - red) / (max - min);
            float greenDistance = (max - green) / (max - min);
            float blueDistance = (max - blue) / (max - min);
            hue = red == max ? blueDistance - greenDistance : (green == max ? redDistance + 2.0f - blueDistance : greenDistance + 4.0f - redDistance);
            hue /= 6.0f;
            if (hue < 0.0f) {
                hue += 1.0f;
            }
        }
        float lightness = 0.5f * brightness * (2.0f - saturation);
        float hslSaturation = lightness == 0.0f || lightness == 1.0f ? 0.0f : brightness * saturation / (1.0f - Math.abs(lightness * 2.0f - 1.0f));
        lightness = Math.min(1.0f, lightness + lightnessOffset);
        lightness = Math.max(lightness, minLightness);
        brightness = (lightness * 2.0f + hslSaturation * (1.0f - Math.abs(lightness * 2.0f - 1.0f))) / 2.0f;
        saturation = brightness == 0.0f ? 0.0f : 2.0f * (brightness - lightness) / brightness;
        if (saturation == 0.0f) {
            red = brightness;
            green = brightness;
            blue = brightness;
        } else {
            float sector = (hue - (float)Math.floor(hue)) * 6.0f;
            float fraction = sector - (float)Math.floor(sector);
            float p = brightness * (1.0f - saturation);
            float q = brightness * (1.0f - saturation * fraction);
            float t = brightness * (1.0f - saturation * (1.0f - fraction));
            switch ((int)sector) {
                case 0:
                    red = brightness;
                    green = t;
                    blue = p;
                    break;
                case 1:
                    red = q;
                    green = brightness;
                    blue = p;
                    break;
                case 2:
                    red = p;
                    green = brightness;
                    blue = t;
                    break;
                case 3:
                    red = p;
                    green = q;
                    blue = brightness;
                    break;
                case 4:
                    red = t;
                    green = p;
                    blue = brightness;
                    break;
                case 5:
                    red = brightness;
                    green = p;
                    blue = q;
            }
        }
        color.r = red;
        color.g = green;
        color.b = blue;
        return color;
    }
}
