package com.ownProject.rigflow.editor;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Interpolation;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.i18n.Localization;

public class AdvancedPrefs {
    public String lang;
    public String font;
    public int fontSize;
    public boolean showWelcome = true;
    public BackgroundType bgType = BackgroundType.checkers;
    public Color bgColor = new Color(0x181B22FF);
    public Color bgTypeColor = new Color(0x1F242EFF);
    public Color bgGradientColor = new Color(0x12151BFF);
    public float bgSize = 50.0f;
    public float dopesheetItemHeight = 23.0f;
    public boolean doubleClick = true;
    public boolean jumpToKeyFrame = true;
    public float autoBackup = 15.0f;
    public boolean deleteConfirm = true;
    public boolean smoothScrolling = true;
    public boolean missingImages = true;
    public boolean showFPS;
    public boolean backfaceCulling;
    public boolean linearFiltering = true;
    public boolean dimSkeletons;
    public float boneScale = 1.0f;
    public float uiScale;
    public boolean uiLinearFiltering;
    public boolean reuseInstance = !EditorGlobals.isMac;
    public int msaa;
    public boolean tooltips = true;
    public boolean animations = true;
    public boolean zoomToMouse = true;
    public boolean mouseMiddlePans;
    public int framerate = 60;
    public ToolbarPosition toolbarPosition = ToolbarPosition.center;
    public ToolbarTextMode toolbarText = ToolbarTextMode.auto;
    public KeyboardLayout keyboardType = KeyboardLayout.qwerty;
    public int treeIndent = 16;
    public boolean pixelGrid;
    @Deprecated
    public boolean pixelArtScaling;

    public final void resetDefaults() {
        this.lang = Localization.SYSTEM_LANGUAGE_ID;
        this.font = Prefs.defaultFont;
        this.fontSize = Prefs.defaultFontSize;
        this.uiScale = Prefs.defaultInterfaceScale;
    }

    public final float getBoneScaleFactor() {
        if (this.boneScale < 1.0f) {
            return Interpolation.linear.apply(0.3f, 1.0f, this.boneScale);
        }
        return Interpolation.linear.apply(1.0f, 2.4f, (this.boneScale - 1.0f) / 2.0f);
    }
}

