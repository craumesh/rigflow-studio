package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.ui.titlebar.ModeSwitchButton;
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
 * Headless tests for studio header, dock, and modal chrome: unified 40px header metric,
 * borderless pane surfaces & flat tabs in skin.atlas/skin.json, modern home &
 * mode icons, and {@link ModeSwitchButton} segmented hit resolution.
 */
public class HeaderDockModalTest {
    private static final class AtlasRegionMeta {
        int h;
        String split;
    }

    @Test(timeout = 120000)
    public void unifiedHeaderMetricsAndAtlasGeometryHold() throws Exception {
        assertEquals("TITLE_BAR_HEIGHT is 40px", Float.valueOf(40.0f), Float.valueOf(UiMetrics.TITLE_BAR_HEIGHT));

        Map<String, AtlasRegionMeta> regions = new LinkedHashMap<>();
        try (InputStream is = HeaderDockModalTest.class.getResourceAsStream("/skin/skin.atlas")) {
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
                        current.h = Integer.parseInt(parts[3].trim());
                    } else if (key.equals("split")) {
                        current.split = val;
                    }
                }
            }
        }

        AtlasRegionMeta bgEditor = regions.get("bg-editor");
        assertNotNull("bg-editor region exists", bgEditor);
        assertEquals("bg-editor height matches 40px header + 9px frame", 49, bgEditor.h);
        assertEquals("bg-editor split uses 40px header row", "6, 6, 40, 6", bgEditor.split);

        AtlasRegionMeta bgPaneContent = regions.get("bg-paneContent");
        assertNotNull("bg-paneContent region exists", bgPaneContent);
        assertEquals("bg-paneContent uses borderless top-hairline split", "1, 1, 2, 1", bgPaneContent.split);

        String[] requiredRegions = {
                "tab-flat-up", "tab-flat-over", "tab-flat-checked-setup", "tab-flat-checked-animate",
                "icon-modern-home", "icon-modern-home-over", "icon-mode-setup", "icon-mode-animate"
        };
        for (String name : requiredRegions) {
            assertTrue("Header/dock region exists in skin.atlas: " + name, regions.containsKey(name));
        }
    }

    @Test(timeout = 120000)
    public void skinJsonFlatTabStylesConfigureSetupAndAnimateAccents() throws Exception {
        JsonValue root;
        try (InputStream is = HeaderDockModalTest.class.getResourceAsStream("/skin/skin.json")) {
            assertNotNull("skin.json resource present", is);
            root = new JsonReader().parse(is);
        }

        JsonValue imageTextStyles = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton$ImageTextButtonStyle");
        assertNotNull("ImageTextButtonStyle section exists", imageTextStyles);

        JsonValue tabFlatAnimate = imageTextStyles.get("tabFlatAnimate");
        assertNotNull("tabFlatAnimate style declared", tabFlatAnimate);
        assertEquals("tabFlatAnimate up drawable", "tab-flat-up", tabFlatAnimate.getString("up"));
        assertEquals("tabFlatAnimate checked drawable", "tab-flat-checked-animate", tabFlatAnimate.getString("checked"));

        for (String legacyTabStyle : new String[]{"tabLeft", "tabCenter"}) {
            JsonValue style = imageTextStyles.get(legacyTabStyle);
            assertNotNull(legacyTabStyle + " style declared", style);
            assertEquals(legacyTabStyle + " up maps to tab-flat-up", "tab-flat-up", style.getString("up"));
            assertEquals(legacyTabStyle + " checked maps to tab-flat-checked-setup", "tab-flat-checked-setup", style.getString("checked"));
        }
    }

    @Test(timeout = 120000)
    public void modeSwitchSegmentResolutionHandlesLeftRightAndCenterClick() {
        float w = 150.0f;

        // Clicking left ("Setup") segment selects Setup (false) regardless of current mode
        assertFalse("left click in Setup keeps Setup", ModeSwitchButton.resolveClickTarget(30.0f, w, false));
        assertFalse("left click in Animate switches to Setup", ModeSwitchButton.resolveClickTarget(30.0f, w, true));

        // Clicking right ("Animate") segment selects Animate (true) regardless of current mode
        assertTrue("right click in Setup switches to Animate", ModeSwitchButton.resolveClickTarget(120.0f, w, false));
        assertTrue("right click in Animate keeps Animate", ModeSwitchButton.resolveClickTarget(120.0f, w, true));

        // Clicking exact center seam toggles current mode (preserving GuiApp.click(setupButton))
        assertTrue("center click in Setup toggles to Animate", ModeSwitchButton.resolveClickTarget(w * 0.5f, w, false));
        assertFalse("center click in Animate toggles to Setup", ModeSwitchButton.resolveClickTarget(w * 0.5f, w, true));
    }
}
