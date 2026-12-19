package com.ownProject.rigflow.editor.i18n;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData;
import com.badlogic.gdx.graphics.g2d.BitmapFont.Glyph;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeBitmapFontData;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;

public final class FontMetricsCache {
    public static float textTopPad;
    public static int smallFontSize;

    public static void loadFonts() {
        float scale = EditorGlobals.editor.uiScale;
        EditorGlobals.fontName = EditorGlobals.advancedPrefs.font;
        if (EditorGlobals.fontName.equals("Bitmap") && scale > 1.0f) {
            EditorGlobals.fontName = "Unicode";
            EditorGlobals.advancedPrefs.font = "Unicode";
        }
        smallFontSize = Math.max(EditorGlobals.advancedPrefs.fontSize - 2, 11);
        FileHandle fontFile = FontMetricsCache.getFontFile(EditorGlobals.fontName);
        if (fontFile == null && !EditorGlobals.fontName.equals("Bitmap")) {
            EditorGlobals.logWarning("Missing font file: " + EditorGlobals.fontName);
        }
        if (fontFile != null) {
            if (EditorGlobals.advancedPrefs.fontSize <= 0) {
                EditorGlobals.advancedPrefs.fontSize = 15;
            }
            FreeTypeFontGenerator generator = new FreeTypeFontGenerator(fontFile);
            FreeTypeFontParameter parameter = new FreeTypeFontParameter();
            parameter.incremental = true;
            parameter.size = (int)EditorGlobals.floorSnap(EditorGlobals.advancedPrefs.fontSize * scale);
            parameter.renderCount = 2;
            parameter.gamma = EditorGlobals.advancedPrefs.fontSize == 11 ? 1.3f : 1.25f;
            parameter.characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ\nabcdefghijklmnopqrstuvwxyz\n1234567890 \n\"!`?'.,;:()[]{}<>|/@\\^$-%+=#_&~*\u0000\u007f";
            if (EditorGlobals.advancedPrefs.uiLinearFiltering) {
                parameter.magFilter = TextureFilter.Linear;
            }
            EditorGlobals.defaultFont = generator.generateFont(parameter, FontMetricsCache.createFontData());
            parameter = new FreeTypeFontParameter();
            parameter.incremental = true;
            parameter.size = (int)EditorGlobals.floorSnap(EditorGlobals.advancedPrefs.fontSize * scale);
            parameter.renderCount = 2;
            parameter.gamma = EditorGlobals.advancedPrefs.fontSize == 11 ? 1.3f : 1.25f;
            parameter.characters = "0123456789.-";
            if (EditorGlobals.advancedPrefs.uiLinearFiltering) {
                parameter.magFilter = TextureFilter.Linear;
            }
            EditorGlobals.numberFont = generator.generateFont(parameter, FontMetricsCache.createFontData());
            parameter = new FreeTypeFontParameter();
            parameter.incremental = true;
            parameter.size = (int)EditorGlobals.floorSnap(EditorGlobals.advancedPrefs.fontSize * scale);
            parameter.renderCount = 2;
            parameter.gamma = 1.25f;
            parameter.characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ\nabcdefghijklmnopqrstuvwxyz\n1234567890 \n\"!`?'.,;:()[]{}<>|/@\\^$-%+=#_&~*\u0000\u007f";
            if (EditorGlobals.advancedPrefs.uiLinearFiltering) {
                parameter.magFilter = TextureFilter.Linear;
            }
            EditorGlobals.noShadowFont = generator.generateFont(parameter, FontMetricsCache.createFontData());
            parameter = new FreeTypeFontParameter();
            parameter.incremental = true;
            parameter.size = (int)EditorGlobals.floorSnap(22.0f * scale);
            parameter.renderCount = 2;
            parameter.gamma = 1.25f;
            parameter.characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ\nabcdefghijklmnopqrstuvwxyz\n1234567890 \n\"!`?'.,;:()[]{}<>|/@\\^$-%+=#_&~*\u0000\u007f";
            if (EditorGlobals.advancedPrefs.uiLinearFiltering) {
                parameter.magFilter = TextureFilter.Linear;
            }
            EditorGlobals.titleFont = generator.generateFont(parameter, FontMetricsCache.createFontData());
            parameter = new FreeTypeFontParameter();
            parameter.size = (int)EditorGlobals.floorSnap(22.0f * scale);
            parameter.renderCount = 2;
            parameter.gamma = 1.25f;
            parameter.characters = EditorGlobals.localize("SETUP") + EditorGlobals.localize("ANIMATE");
            if (EditorGlobals.advancedPrefs.uiLinearFiltering) {
                parameter.magFilter = TextureFilter.Linear;
            }
            EditorGlobals.modeFont = generator.generateFont(parameter, FontMetricsCache.createFontData());
            if (smallFontSize == 13 || smallFontSize == 15) {
                EditorGlobals.smallFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-" + smallFontSize + "-noshadow.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-" + smallFontSize + "-noshadow"));
            } else {
                parameter = new FreeTypeFontParameter();
                parameter.incremental = true;
                parameter.size = (int)EditorGlobals.floorSnap(smallFontSize * scale);
                parameter.renderCount = 2;
                parameter.gamma = smallFontSize == 11 ? 1.3f : 1.25f;
                parameter.characters = "01234567890-";
                if (EditorGlobals.advancedPrefs.uiLinearFiltering) {
                    parameter.magFilter = TextureFilter.Linear;
                }
                EditorGlobals.smallFont = generator.generateFont(parameter, FontMetricsCache.createFontData());
            }
        } else {
            if (EditorGlobals.advancedPrefs.fontSize != 13 && EditorGlobals.advancedPrefs.fontSize != 15) {
                EditorGlobals.advancedPrefs.fontSize = 15;
            }
            if (smallFontSize != 13 && smallFontSize != 15) {
                smallFontSize = 13;
            }
            EditorGlobals.smallFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-" + smallFontSize + "-noshadow.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-" + smallFontSize + "-noshadow"));
            EditorGlobals.defaultFont = EditorGlobals.advancedPrefs.fontSize == 13 ? EditorGlobals.smallFont : new BitmapFont(Gdx.files.internal("fonts/font-noto-" + EditorGlobals.advancedPrefs.fontSize + "-noshadow.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-" + EditorGlobals.advancedPrefs.fontSize + "-noshadow"));
            EditorGlobals.numberFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-" + EditorGlobals.advancedPrefs.fontSize + "-noshadow.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-" + EditorGlobals.advancedPrefs.fontSize + "-noshadow"));
            EditorGlobals.noShadowFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-" + EditorGlobals.advancedPrefs.fontSize + "-noshadow.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-" + EditorGlobals.advancedPrefs.fontSize + "-noshadow"));
            EditorGlobals.titleFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-22.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-22"));
            EditorGlobals.modeFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-22-mode.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-22-mode"));
        }
        FontMetricsCache.configureFontMetrics(EditorGlobals.defaultFont, scale, EditorGlobals.advancedPrefs.fontSize);
        if (EditorGlobals.defaultFont != EditorGlobals.smallFont) {
            FontMetricsCache.configureFontMetrics(EditorGlobals.smallFont, scale, smallFontSize);
        }
        FontMetricsCache.configureFontMetrics(EditorGlobals.numberFont, scale, EditorGlobals.advancedPrefs.fontSize);
        FontMetricsCache.configureFontMetrics(EditorGlobals.noShadowFont, scale, EditorGlobals.advancedPrefs.fontSize);
        FontMetricsCache.configureFontMetrics(EditorGlobals.titleFont, scale, 22);
        FontMetricsCache.configureFontMetrics(EditorGlobals.modeFont, scale, 22);
        BitmapFont titleFont = EditorGlobals.titleFont;
        titleFont.getData().padTop = fontFile != null ? -2.0f : -4.0f;
        EditorGlobals.defaultFont.getData().blankLineScale = 0.4f;
        EditorGlobals.defaultFont.getData().breakChars = new char[]{'\\', '/'};
        EditorGlobals.noShadowFont.getData().blankLineScale = 0.4f;
        EditorGlobals.noShadowFont.getData().breakChars = new char[]{'\\', '/'};
        try {
            EditorGlobals.chineseSimplifiedFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-13-sc.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-13-sc"));
            EditorGlobals.chineseTraditionalFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-13-tc.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-13-tc"));
            EditorGlobals.koreanFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-13-kr.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-13-kr"));
            EditorGlobals.japaneseFont = new BitmapFont(Gdx.files.internal("fonts/font-noto-13-ja.fnt"), EditorGlobals.ui.textureAtlas.findRegion("font-noto-13-ja"));
        }
        catch (Throwable e) {
            throw new RuntimeException("Unable to load font files. Please reinstall Rigflow and disable any antivirus or anti-malware software.", e);
        }
        FontMetricsCache.removePadding(EditorGlobals.defaultFont.getData());
        if (EditorGlobals.defaultFont != EditorGlobals.smallFont) {
            FontMetricsCache.removePadding(EditorGlobals.smallFont.getData());
        }
        FontMetricsCache.removePadding(EditorGlobals.numberFont.getData());
        FontMetricsCache.removePadding(EditorGlobals.noShadowFont.getData());
        FontMetricsCache.removePadding(EditorGlobals.titleFont.getData());
        FontMetricsCache.removePadding(EditorGlobals.modeFont.getData());
        EditorGlobals.numberFont.setFixedWidthGlyphs("-0123456789");
        EditorGlobals.defaultFont.getData().cursorX = -1.0f;
        EditorGlobals.numberFont.getData().cursorX = -1.0f;
        EditorGlobals.noShadowFont.getData().cursorX = -1.0f;
        BitmapFont defaultFont = EditorGlobals.defaultFont;
        textTopPad = defaultFont.getData().descent - defaultFont.getData().capHeight + defaultFont.getData().getGlyph('M').height;
        EditorGlobals.fontSize = EditorGlobals.advancedPrefs.fontSize;
    }

    public static File findFontDiskFile(String fontName) {
        if (fontName == null) {
            return null;
        }
        String fileName;
        if (fontName.equals("Unicode")) {
            fileName = "NotoSans-Regular.ttf";
        } else if (fontName.equals("Chinese Simplified")) {
            fileName = "NotoSansSC-Regular.otf";
        } else if (fontName.equals("Chinese Traditional")) {
            fileName = "NotoSansTC-Regular.otf";
        } else if (fontName.equals("Japanese")) {
            fileName = "NotoSansJP-Regular.otf";
        } else if (fontName.equals("Korean")) {
            fileName = "NotoSansKR-Regular.otf";
        } else {
            return null;
        }
        String property = System.getProperty("rigflow.fonts");
        if (property != null && !property.isEmpty()) {
            File file = new File(property, fileName);
            if (file.isFile()) {
                return file;
            }
        }
        Object launcher = Editor.launcherInstance;
        for (Class<?> type : new Class<?>[]{launcher == null ? null : launcher.getClass(), Editor.class}) {
            if (type == null) continue;
            try {
                File file = new File(new File(type.getProtectionDomain().getCodeSource().getLocation().toURI()).getParentFile(), "fonts/" + fileName);
                if (file.isFile()) {
                    return file;
                }
            }
            catch (Throwable ignored) { // no code source (e.g. a class from the JDK)
            }
        }
        return null;
    }

    public static FileHandle getFontFile(String fontName) {
        File file = FontMetricsCache.findFontDiskFile(fontName);
        if (file != null && Gdx.files != null) {
            return Gdx.files.absolute(file.getAbsolutePath());
        }
        return null;
    }

    private static FreeTypeBitmapFontData createFontData() {
        if (EditorGlobals.fontName.equals("Japanese") && EditorGlobals.advancedPrefs.lang.equals("Japanese")) {
            return new FreeTypeBitmapFontData() {
                @Override
                public int getWrapIndex(Array<Glyph> glyphs, int start) {
                    int wrapIndex;
                    for (int j = start - 1; j >= 1; --j) {
                        int currentChar = glyphs.get(j).id;
                        boolean canStartLine;
                        switch (currentChar) {
                            case 33: 
                            case 34: 
                            case 41: 
                            case 44: 
                            case 46: 
                            case 58: 
                            case 59: 
                            case 63: 
                            case 93: 
                            case 187: 
                            case 8208: 
                            case 8211: 
                            case 8217: 
                            case 8252: 
                            case 8263: 
                            case 8264: 
                            case 8265: 
                            case 12289: 
                            case 12290: 
                            case 12293: 
                            case 12297: 
                            case 12299: 
                            case 12301: 
                            case 12303: 
                            case 12305: 
                            case 12309: 
                            case 12311: 
                            case 12313: 
                            case 12316: 
                            case 12319: 
                            case 12347: 
                            case 12353: 
                            case 12355: 
                            case 12357: 
                            case 12359: 
                            case 12361: 
                            case 12387: 
                            case 12419: 
                            case 12421: 
                            case 12423: 
                            case 12430: 
                            case 12437: 
                            case 12438: 
                            case 12448: 
                            case 12449: 
                            case 12451: 
                            case 12453: 
                            case 12455: 
                            case 12457: 
                            case 12483: 
                            case 12515: 
                            case 12517: 
                            case 12519: 
                            case 12526: 
                            case 12533: 
                            case 12534: 
                            case 12539: 
                            case 12540: 
                            case 12541: 
                            case 12542: 
                            case 12784: 
                            case 12785: 
                            case 12786: 
                            case 12787: 
                            case 12788: 
                            case 12789: 
                            case 12790: 
                            case 12791: 
                            case 12792: 
                            case 12793: 
                            case 12794: 
                            case 12795: 
                            case 12796: 
                            case 12797: 
                            case 12798: 
                            case 12799: 
                            case 65373: 
                            case 65376:
                                canStartLine = false;
                                break;
                            default:
                                canStartLine = true;
                        }
                        if (!canStartLine) continue;
                        int prevChar = glyphs.get(j - 1).id;
                        boolean canEndLine;
                        switch (prevChar) {
                            case 34: 
                            case 40: 
                            case 91: 
                            case 171: 
                            case 8216: 
                            case 12296: 
                            case 12298: 
                            case 12300: 
                            case 12302: 
                            case 12304: 
                            case 12308: 
                            case 12310: 
                            case 12312: 
                            case 12317: 
                            case 65371: 
                            case 65375:
                                canEndLine = false;
                                break;
                            default:
                                canEndLine = true;
                        }
                        if (!canEndLine || LineBreakChars.isAsciiOrJoiner(currentChar) && LineBreakChars.isAsciiOrJoiner(prevChar) && !Character.isWhitespace(currentChar)) continue;
                        wrapIndex = j;
                        return wrapIndex;
                    }
                    wrapIndex = start;
                    return wrapIndex;
                }
            };
        }
        if (EditorGlobals.fontName.equals("Korean") && EditorGlobals.advancedPrefs.lang.equals("Korean")) {
            return new FreeTypeBitmapFontData() {
                @Override
                public int getWrapIndex(Array<Glyph> glyphs, int start) {
                    int wrapIndex;
                    for (int j = start - 1; j >= 1; --j) {
                        int currentChar = glyphs.get(j).id;
                        boolean canStartLine;
                        switch (currentChar) {
                            case 33: 
                            case 34: 
                            case 37: 
                            case 41: 
                            case 44: 
                            case 46: 
                            case 58: 
                            case 59: 
                            case 63: 
                            case 93: 
                            case 125: 
                            case 162: 
                            case 176: 
                            case 8217: 
                            case 8224: 
                            case 8225: 
                            case 8451: 
                            case 12294: 
                            case 12296: 
                            case 12298: 
                            case 12300: 
                            case 12302: 
                            case 12309: 
                            case 65281: 
                            case 65285: 
                            case 65289: 
                            case 65292: 
                            case 65294: 
                            case 65306: 
                            case 65307: 
                            case 65311: 
                            case 65341: 
                            case 65373:
                                canStartLine = false;
                                break;
                            default:
                                canStartLine = true;
                        }
                        if (!canStartLine) continue;
                        int prevChar = glyphs.get(j - 1).id;
                        boolean canEndLine;
                        switch (prevChar) {
                            case 32: 
                            case 34: 
                            case 35: 
                            case 36: 
                            case 40: 
                            case 91: 
                            case 92: 
                            case 123: 
                            case 163: 
                            case 165: 
                            case 8216: 
                            case 12293: 
                            case 12295: 
                            case 12297: 
                            case 12299: 
                            case 12301: 
                            case 12308: 
                            case 65284: 
                            case 65288: 
                            case 65339: 
                            case 65371: 
                            case 65376: 
                            case 65509: 
                            case 65510:
                                canEndLine = false;
                                break;
                            default:
                                canEndLine = true;
                        }
                        if (!canEndLine || currentChar < 127 && prevChar < 127 && !Character.isWhitespace(currentChar)) continue;
                        wrapIndex = j;
                        return wrapIndex;
                    }
                    wrapIndex = start;
                    return wrapIndex;
                }
            };
        }
        if (EditorGlobals.fontName.equals("Chinese Simplified") && EditorGlobals.advancedPrefs.lang.equals("Chinese Simplified")) {
            return new FreeTypeBitmapFontData() {
                @Override
                public int getWrapIndex(Array<Glyph> glyphs, int start) {
                    int wrapIndex;
                    for (int j = start - 1; j >= 1; --j) {
                        int currentChar = glyphs.get(j).id;
                        boolean canStartLine;
                        switch (currentChar) {
                            case 33: 
                            case 37: 
                            case 41: 
                            case 44: 
                            case 46: 
                            case 58: 
                            case 59: 
                            case 62: 
                            case 63: 
                            case 93: 
                            case 125: 
                            case 162: 
                            case 168: 
                            case 176: 
                            case 183: 
                            case 711: 
                            case 713: 
                            case 8213: 
                            case 8214: 
                            case 8217: 
                            case 8221: 
                            case 8222: 
                            case 8223: 
                            case 8224: 
                            case 8225: 
                            case 8250: 
                            case 8451: 
                            case 8758: 
                            case 12289: 
                            case 12290: 
                            case 12291: 
                            case 12294: 
                            case 12296: 
                            case 12298: 
                            case 12300: 
                            case 12302: 
                            case 12309: 
                            case 12311: 
                            case 12318: 
                            case 65112: 
                            case 65114: 
                            case 65116: 
                            case 65281: 
                            case 65282: 
                            case 65285: 
                            case 65287: 
                            case 65289: 
                            case 65292: 
                            case 65294: 
                            case 65306: 
                            case 65307: 
                            case 65311: 
                            case 65341: 
                            case 65344: 
                            case 65372: 
                            case 65373: 
                            case 65374:
                                canStartLine = false;
                                break;
                            default:
                                canStartLine = true;
                        }
                        if (!canStartLine) continue;
                        int prevChar = glyphs.get(j - 1).id;
                        boolean canEndLine;
                        switch (prevChar) {
                            case 36: 
                            case 40: 
                            case 42: 
                            case 44: 
                            case 163: 
                            case 165: 
                            case 183: 
                            case 8216: 
                            case 8220: 
                            case 12296: 
                            case 12298: 
                            case 12300: 
                            case 12302: 
                            case 12304: 
                            case 12308: 
                            case 12310: 
                            case 12317: 
                            case 65111: 
                            case 65113: 
                            case 65115: 
                            case 65284: 
                            case 65288: 
                            case 65294: 
                            case 65339: 
                            case 65371: 
                            case 65505: 
                            case 65509:
                                canEndLine = false;
                                break;
                            default:
                                canEndLine = true;
                        }
                        if (!canEndLine || currentChar < 127 && prevChar < 127 && !Character.isWhitespace(currentChar)) continue;
                        wrapIndex = j;
                        return wrapIndex;
                    }
                    wrapIndex = start;
                    return wrapIndex;
                }
            };
        }
        if (EditorGlobals.fontName.equals("Chinese Traditional") && EditorGlobals.advancedPrefs.lang.equals("Chinese Traditional")) {
            return new FreeTypeBitmapFontData() {
                @Override
                public int getWrapIndex(Array<Glyph> glyphs, int start) {
                    int wrapIndex;
                    for (int j = start - 1; j >= 1; --j) {
                        int currentChar = glyphs.get(j).id;
                        boolean canStartLine;
                        switch (currentChar) {
                            case 33: 
                            case 34: 
                            case 41: 
                            case 44: 
                            case 46: 
                            case 58: 
                            case 59: 
                            case 63: 
                            case 93: 
                            case 125: 
                            case 162: 
                            case 183: 
                            case 8211: 
                            case 8212: 
                            case 8217: 
                            case 8226: 
                            case 12289: 
                            case 12290: 
                            case 12294: 
                            case 12297: 
                            case 12299: 
                            case 12301: 
                            case 12309: 
                            case 12318: 
                            case 65072: 
                            case 65073: 
                            case 65074: 
                            case 65075: 
                            case 65078: 
                            case 65080: 
                            case 65082: 
                            case 65084: 
                            case 65086: 
                            case 65088: 
                            case 65090: 
                            case 65104: 
                            case 65105: 
                            case 65106: 
                            case 65107: 
                            case 65108: 
                            case 65109: 
                            case 65110: 
                            case 65111: 
                            case 65112: 
                            case 65114: 
                            case 65116: 
                            case 65281: 
                            case 65289: 
                            case 65292: 
                            case 65294: 
                            case 65306: 
                            case 65307: 
                            case 65311: 
                            case 65341: 
                            case 65372: 
                            case 65373: 
                            case 65380:
                                canStartLine = false;
                                break;
                            default:
                                canStartLine = true;
                        }
                        if (!canStartLine) continue;
                        int prevChar = glyphs.get(j - 1).id;
                        boolean canEndLine;
                        switch (prevChar) {
                            case 34: 
                            case 40: 
                            case 91: 
                            case 123: 
                            case 163: 
                            case 165: 
                            case 8216: 
                            case 8245: 
                            case 12296: 
                            case 12298: 
                            case 12300: 
                            case 12302: 
                            case 12308: 
                            case 12317: 
                            case 65076: 
                            case 65077: 
                            case 65079: 
                            case 65081: 
                            case 65083: 
                            case 65085: 
                            case 65087: 
                            case 65089: 
                            case 65091: 
                            case 65103: 
                            case 65113: 
                            case 65115: 
                            case 65288: 
                            case 65371:
                                canEndLine = false;
                                break;
                            default:
                                canEndLine = true;
                        }
                        if (!canEndLine || currentChar < 127 && prevChar < 127 && !Character.isWhitespace(currentChar)) continue;
                        wrapIndex = j;
                        return wrapIndex;
                    }
                    wrapIndex = start;
                    return wrapIndex;
                }
            };
        }
        return new FreeTypeBitmapFontData();
    }

    private static void configureFontMetrics(BitmapFont bitmapFont, float scale, int fontSize) {
        BitmapFontData fontData = bitmapFont.getData();
        FontMetricsCache.loadKerning(fontData, fontSize);
        if (EditorGlobals.fontName.equals("Unicode") || EditorGlobals.fontName.equals("Bitmap")) {
            if (fontSize == 11) {
                fontData.padTop = scale * 1.0f;
                fontData.padBottom = scale * 1.0f;
            } else if (fontSize == 13) {
                fontData.padTop = scale * 2.0f;
                fontData.padBottom = scale * 1.0f;
            } else if (fontSize == 15) {
                fontData.padTop = 4.0f * scale;
                fontData.padBottom = 0.0f;
            } else if (fontSize == 17) {
                fontData.padTop = scale * 2.0f;
                fontData.padBottom = scale * 1.0f;
            }
            fontData.missingGlyph = fontData.getGlyph('\ufffd');
        } else {
            if (fontSize == 11) {
                fontData.padTop = scale * 1.0f;
                fontData.padBottom = scale * 1.0f;
            } else if (fontSize == 13) {
                fontData.padTop = 3.0f * scale;
                fontData.padBottom = 0.0f;
            } else if (fontSize == 15) {
                fontData.padTop = 3.0f * scale;
                fontData.padBottom = 0.0f;
            } else if (fontSize == 17) {
                fontData.padTop = scale * 2.0f;
                fontData.padBottom = 0.0f;
            }
            fontData.missingGlyph = fontData.getGlyph('\u2b1a');
        }
        if (fontSize == 11) {
            fontData.setLineHeight(EditorGlobals.floorSnap(16.0f * scale));
        } else if (fontSize == 13) {
            fontData.setLineHeight(EditorGlobals.floorSnap(18.0f * scale));
        } else if (fontSize == 15) {
            fontData.setLineHeight(EditorGlobals.floorSnap(20.0f * scale));
        } else if (fontSize == 17) {
            fontData.setLineHeight(EditorGlobals.floorSnap(22.0f * scale));
        }
        bitmapFont.setUseIntegerPositions(scale == 1.0f);
        float inverseScale = 1.0f / scale;
        fontData.setScale(inverseScale, inverseScale);
        fontData.spaceXadvance = (int)fontData.spaceXadvance;
        fontData.xHeight = (int)fontData.xHeight;
        fontData.capHeight = (int)fontData.capHeight;
        fontData.ascent = EditorGlobals.ceilSnap(fontData.ascent);
    }

    private static void loadKerning(BitmapFontData fontData, int fontSize) {
        String suffix = "";
        if (EditorGlobals.fontName.equals("Japanese")) {
            suffix = "-ja";
        } else if (EditorGlobals.fontName.equals("Chinese Simplified")) {
            suffix = "-sc";
        } else if (EditorGlobals.fontName.equals("Chinese Traditional")) {
            suffix = "-tc";
        } else if (EditorGlobals.fontName.equals("Korean")) {
            suffix = "-ko";
        } else {
            int[] kerningPairs = null;
            if (EditorGlobals.advancedPrefs.fontSize == 11) {
                kerningPairs = new int[]{114, 97, -1, 80, 97, -1, 84, 114, -1, 108, 97, -1};
            } else if (EditorGlobals.advancedPrefs.fontSize == 13) {
                kerningPairs = new int[]{84, 114, -1, 80, 111, -1, 80, 97, -1, 118, 97, -1, 115, 102, -1};
            } else if (EditorGlobals.advancedPrefs.fontSize == 15) {
                kerningPairs = new int[]{108, 121, 1, 108, 117, 1, 114, 114, -1, 114, 109, -1, 114, 112, -1, 114, 97, -1, 116, 114, -1, 116, 104, -1, 101, 110, -1, 101, 114, -1, 101, 112, -1, 101, 104, -1, 104, 121, 1, 65, 110, -1, 111, 110, -1, 111, 114, -1, 111, 112, -1, 111, 109, -1, 111, 108, -1, 112, 112, -1, 83, 112, -1, 83, 107, -1, 83, 109, -1, 83, 104, -1, 83, 109, -1, 83, 104, -1, 121, 98, -1, 121, 112, -1, 121, 98, -1, 84, 114, -1, 84, 97, -1, 84, 111, -1, 84, 104, -1, 115, 104, -1, 115, 112, -1, 72, 105, -1, 77, 105, -1, 79, 112, -1, 69, 110, -1, 78, 111, -1, 65, 108, -1};
            } else if (EditorGlobals.advancedPrefs.fontSize == 17) {
                if (EditorGlobals.editor.uiScale < 1.25f) {
                    kerningPairs = new int[]{114, 97, -1, 114, 100, -1, 101, 105, 1, 101, 110, 1, 109, 97, -1, 104, 101, -1, 102, 111, -1, 115, 108, 1, 111, 110, 1, 68, 111, -1, 68, 101, -1, 84, 111, -1, 84, 101, -1};
                }
            } else {
                BitmapFont modeFont = EditorGlobals.modeFont;
                if (fontData == modeFont.getData()) {
                    kerningPairs = new int[]{65, 84, -2};
                }
            }
            if (kerningPairs != null) {
                int pairsLength = kerningPairs.length;
                for (int j = 0; j < pairsLength; j += 3) {
                    Glyph glyph = fontData.getGlyph((char)kerningPairs[j]);
                    if (glyph == null) continue;
                    glyph.setKerning(kerningPairs[j + 1], kerningPairs[j + 2]);
                }
            }
        }
        BufferedReader reader = Gdx.files.internal("fonts/font-noto-" + fontSize + ".kern.txt").reader(8192, "UTF-8");
        try {
            KerningFile.read(reader, suffix.isEmpty() ? "default" : suffix.substring(1), new KerningFile.PairConsumer() {
                public void kerning(char first, char second, int amount) {
                    Glyph firstGlyph = fontData.getGlyph(first);
                    if (firstGlyph != null) {
                        firstGlyph.setKerning(second, amount);
                    }
                }
            });
        }
        catch (IOException ex) {
            throw new RuntimeException("Error reading kerning for font size " + fontSize, ex);
        }
        finally {
            StreamUtils.closeQuietly(reader);
        }
    }

    private static void removePadding(BitmapFontData fontData) {
        float padding = fontData.padTop + fontData.padBottom - 1.0f;
        fontData.xHeight += padding;
        fontData.capHeight += padding;
        fontData.ascent -= padding;
        fontData.descent -= fontData.padBottom;
        fontData.padTop = 0.0f;
        fontData.padLeft = 0.0f;
        fontData.padBottom = 0.0f;
        fontData.padRight = 0.0f;
    }

    public static float getNumberWidth(int digits) {
        BitmapFont numberFont = EditorGlobals.numberFont;
        return numberFont.getData().getGlyph('0').xadvance * digits + numberFont.getData().getGlyph('.').xadvance;
    }

    public static float getNumberFieldWidth(int digits, EditorTextField editorTextField) {
        BitmapFont numberFont = EditorGlobals.numberFont;
        TextField textField = (TextField)editorTextField;
        return (numberFont.getData().getGlyph('0').xadvance * digits + numberFont.getData().getGlyph('.').xadvance) + editorTextField.getStyle().background.getLeftWidth() + textField.getStyle().background.getRightWidth();
    }
}

