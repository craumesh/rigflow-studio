package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.ui.statusbar.StatusBarPanel;
import com.ownProject.rigflow.editor.ui.toolbar.MainToolbar;
import com.ownProject.rigflow.editor.ui.toolbar.ToolRailPanel;
import com.ownProject.rigflow.test.Test;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless tests for tool rail, HUD, and status bar: left 46px vertical tool rail adaptive sizing,
 * floating bottom Transform HUD responsive breakpoint, integrated 26px status bar zoom formatting,
 * and atlas regions / skin styles.
 */
public class RailHudStatusTest {
    private static final class AtlasRegionMeta {
        int w;
        int h;
        String split;
    }

    @Test(timeout = 120000)
    public void railAndHudSkinRegionsAndStylesResolve() throws Exception {
        Map<String, AtlasRegionMeta> regions = new LinkedHashMap<>();
        try (InputStream is = RailHudStatusTest.class.getResourceAsStream("/skin/skin.atlas")) {
            assertNotNull("skin.atlas resource present", is);
            List<String> lines = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList();
            AtlasRegionMeta current = null;
            for (String raw : lines) {
                String trimmed = raw.trim();
                if (trimmed.isEmpty() || trimmed.endsWith(".png") || trimmed.startsWith("size:")
                        || trimmed.startsWith("filter:") || trimmed.startsWith("repeat:") || trimmed.startsWith("format:")) {
                    continue;
                }
                if (!raw.startsWith(" ") && !trimmed.contains(":")) {
                    current = new AtlasRegionMeta();
                    regions.put(trimmed, current);
                } else if (raw.startsWith(" ") && current != null) {
                    int colon = trimmed.indexOf(':');
                    if (colon <= 0) continue;
                    String key = trimmed.substring(0, colon).trim();
                    String val = trimmed.substring(colon + 1).trim();
                    if (key.equals("bounds")) {
                        String[] parts = val.split(",");
                        current.w = Integer.parseInt(parts[2].trim());
                        current.h = Integer.parseInt(parts[3].trim());
                    } else if (key.equals("split")) {
                        current.split = val;
                    }
                }
            }
        }

        String[] requiredRegions = {"bg-toolrail-right", "button-rail-checked", "zoom-status-bg"};
        for (String name : requiredRegions) {
            AtlasRegionMeta meta = regions.get(name);
            assertNotNull("Rail/HUD region exists in skin.atlas: " + name, meta);
            assertTrue("positive bounds on " + name, meta.w > 0 && meta.h > 0);
            assertNotNull("valid 9-patch split on " + name, meta.split);
        }

        JsonValue root;
        try (InputStream is = RailHudStatusTest.class.getResourceAsStream("/skin/skin.json")) {
            assertNotNull("skin.json resource present", is);
            root = new JsonReader().parse(is);
        }

        JsonValue imageTextStyles = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton$ImageTextButtonStyle");
        assertNotNull("ImageTextButtonStyle section exists", imageTextStyles);
        JsonValue railToolText = imageTextStyles.get("railTool");
        assertNotNull("ImageTextButtonStyle.railTool declared", railToolText);
        assertEquals("ImageTextButtonStyle.railTool checked uses button-rail-checked", "button-rail-checked", railToolText.getString("checked"));
        JsonValue railToggleText = imageTextStyles.get("railToggle");
        assertNotNull("ImageTextButtonStyle.railToggle declared", railToggleText);
        assertEquals("ImageTextButtonStyle.railToggle checked uses button-ghost-checked", "button-ghost-checked", railToggleText.getString("checked"));

        JsonValue imageBtnStyles = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageButton$ImageButtonStyle");
        assertEquals("ImageButtonStyle.railTool checked uses button-rail-checked",
                "button-rail-checked", imageBtnStyles.get("railTool").getString("checked"));

        JsonValue sliderStyles = root.get("com.badlogic.gdx.scenes.scene2d.ui.Slider$SliderStyle");
        assertNotNull("SliderStyle section exists", sliderStyles);
        JsonValue horizZoom = sliderStyles.get("editorZoomHoriz");
        assertNotNull("SliderStyle.editorZoomHoriz declared", horizZoom);
        assertEquals("editorZoomHoriz uses zoom-status-bg", "zoom-status-bg", horizZoom.getString("background"));
    }

    @Test(timeout = 120000)
    public void toolRailAdaptiveSizingFitsAnimateModeHeight() {
        assertFalse("634px height uses full-size rail buttons", ToolRailPanel.isCompactMode(634.0f));
        assertTrue("370px Animate height switches to compact rail buttons", ToolRailPanel.isCompactMode(370.0f));

        assertEquals("normal rail button height", Float.valueOf(28.0f), Float.valueOf(ToolRailPanel.computeButtonHeight(634.0f)));
        assertEquals("compact rail button height", Float.valueOf(23.0f), Float.valueOf(ToolRailPanel.computeButtonHeight(370.0f)));
        assertEquals("normal rail gap", Float.valueOf(2.0f), Float.valueOf(ToolRailPanel.computeButtonGap(634.0f)));
        assertEquals("compact rail gap", Float.valueOf(1.0f), Float.valueOf(ToolRailPanel.computeButtonGap(370.0f)));

        float compactBtnH = ToolRailPanel.computeButtonHeight(370.0f);
        float compactGap = ToolRailPanel.computeButtonGap(370.0f);
        float compactTotal = 8.0f + (13.0f * compactBtnH) + (8.0f * compactGap) + (4.0f * 5.0f);
        assertTrue("13 compact rail buttons + 4 dividers fit within 370px height (was " + compactTotal + ")", compactTotal < 370.0f);
    }

    @Test(timeout = 120000)
    public void transformHudResponsiveRowThresholdWorks() {
        assertTrue("597px canvas accommodates 545px single-row HUD", MainToolbar.shouldUseSingleRowHud(597.0f, 545.0f));
        assertFalse("350px narrow canvas collapses HUD to two compact rows", MainToolbar.shouldUseSingleRowHud(350.0f, 545.0f));
    }

    @Test(timeout = 120000)
    public void statusBarZoomPercentFormattingHandlesEdgeCases() {
        assertEquals("1.0f zoom -> 100%", "100%", StatusBarPanel.formatZoomPercent(1.0f));
        assertEquals("0.5f zoom -> 200%", "200%", StatusBarPanel.formatZoomPercent(0.5f));
        assertEquals("2.0f zoom -> 50%", "50%", StatusBarPanel.formatZoomPercent(2.0f));
        String zeroGuarded = StatusBarPanel.formatZoomPercent(0.0f);
        assertTrue("zero zoom safely guarded cleanly", zeroGuarded.endsWith("%") && !zeroGuarded.contains("Infinity"));
    }
}
