package com.ownProject.rigflow.editor.i18n;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeBitmapFontData;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The TrueType fonts the settings offer (Unicode, Korean, Japanese, Chinese Simplified and Traditional) are found
 * (fonts/ in the project; build.sh copies it next to the jars and points the GUI tests at it) and render the scripts
 * they are for. Without them the editor fell back to the bitmap font with a "Launcher reinstall required" warning.
 */
public class FontsGuiTest {
    @Test(timeout = 120000)
    public void everyFontIsFoundAndHasItsGlyphs() {
        GuiApp.start();
        String[][] fonts = {
            {"Unicode", "AbcЖλ"},
            {"Korean", "한글설정"},
            {"Japanese", "あア漢"},
            {"Chinese Simplified", "简体中文"},
            {"Chinese Traditional", "繁體中文"},
        };
        for (String[] font : fonts) {
            String name = font[0], text = font[1];
            FileHandle file = GuiApp.ui(() -> FontMetricsCache.getFontFile(name));
            assertNotNull("font file for " + name, file);
            String missing = GuiApp.ui(() -> {
                FreeTypeFontGenerator generator = new FreeTypeFontGenerator(file);
                try {
                    FreeTypeFontParameter parameter = new FreeTypeFontParameter();
                    parameter.size = 15;
                    parameter.characters = text;
                    FreeTypeBitmapFontData data = generator.generateData(parameter);
                    StringBuilder out = new StringBuilder();
                    for (char c : text.toCharArray()) {
                        if (data.getGlyph(c) == null || data.getGlyph(c).width == 0) out.append(c);
                    }
                    for (com.badlogic.gdx.graphics.g2d.TextureRegion region : data.regions) region.getTexture().dispose();
                    return out.toString();
                } finally {
                    generator.dispose();
                }
            });
            assertEquals(name + ": characters without a glyph", "", missing);
        }
    }
}
