package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.test.Test;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless tests for theme tokens and skin atlas: {@link UiTheme}, {@link UiMetrics},
 * {@link UiExtensionRegistry}, {@link UiStyleNames}, and regenerated skin.atlas / skin.json integrity.
 */
public class ThemeAndSkinTest {
    private static final class RegionMeta {
        final String page;
        int w, h;
        String split;
        String offsets;

        RegionMeta(String page) {
            this.page = page;
        }
    }

    @Test(timeout = 120000)
    public void uiThemeRegistryAndListenersWork() {
        assertNotNull("OBSIDIAN preset exists", UiTheme.OBSIDIAN);
        assertEquals("default theme is OBSIDIAN", UiTheme.OBSIDIAN, UiTheme.current());
        assertEquals("find('obsidian') returns OBSIDIAN", UiTheme.OBSIDIAN, UiTheme.find("obsidian"));
        assertNotNull("dopesheet subpalette populated", UiTheme.OBSIDIAN.dopesheet);
        assertNotNull("graph subpalette populated", UiTheme.OBSIDIAN.graph);
        assertNotNull("viewport subpalette populated", UiTheme.OBSIDIAN.viewport);
        assertFalse("setup and animate accents must differ cleanly",
                UiTheme.OBSIDIAN.accentSetup.equals(UiTheme.OBSIDIAN.accentAnimate));

        UiTheme custom = new UiTheme(
                "test-custom", "Test Custom",
                Color.BLACK, Color.DARK_GRAY, Color.GRAY, Color.LIGHT_GRAY,
                Color.DARK_GRAY, Color.BLACK, Color.BLACK, Color.DARK_GRAY, Color.BLACK,
                Color.DARK_GRAY, Color.GRAY, Color.LIGHT_GRAY, Color.WHITE, Color.CYAN,
                Color.WHITE, Color.LIGHT_GRAY, Color.GRAY, Color.DARK_GRAY,
                Color.BLUE, Color.CYAN, Color.ORANGE, Color.GREEN, Color.YELLOW, Color.RED, Color.PURPLE, Color.PINK,
                Color.BLUE, Color.GRAY, Color.BLACK,
                UiTheme.OBSIDIAN.dopesheet, UiTheme.OBSIDIAN.graph, UiTheme.OBSIDIAN.viewport
        );

        AtomicInteger calls = new AtomicInteger();
        UiTheme[] observed = new UiTheme[1];
        UiThemeListener listener = theme -> {
            calls.incrementAndGet();
            observed[0] = theme;
        };
        try {
            UiTheme.register(custom);
            assertTrue("registered theme appears in UiTheme.all()", UiTheme.all().containsKey("test-custom"));

            UiTheme.addListener(listener);
            UiTheme.setCurrent(custom);
            assertEquals("listener notified once on switch to custom", 1, calls.get());
            assertEquals("observed theme equals custom", custom, observed[0]);
            assertEquals("current theme updated", custom, UiTheme.current());

            UiTheme.setCurrent(custom);
            assertEquals("re-setting identical theme does not double-fire listener", 1, calls.get());

            UiTheme.setCurrent(UiTheme.OBSIDIAN);
            assertEquals("listener notified on restore to OBSIDIAN", 2, calls.get());
            assertEquals("observed theme restored to OBSIDIAN", UiTheme.OBSIDIAN, observed[0]);

            UiTheme.removeListener(listener);
            UiTheme.setCurrent(custom);
            assertEquals("removed listener does not fire", 2, calls.get());
        } finally {
            UiTheme.removeListener(listener);
            UiTheme.setCurrent(UiTheme.OBSIDIAN);
        }
    }

    @Test(timeout = 120000)
    public void uiExtensionRegistryOrdersAndUnregistersSlots() {
        try {
            UiExtensionRegistry.clear();
            UiExtensionRegistry.registerHeaderItem("z-item", UiExtensionRegistry.HeaderSlot.RIGHT, 20, Actor::new);
            UiExtensionRegistry.registerHeaderItem("a-item", UiExtensionRegistry.HeaderSlot.RIGHT, 20, Actor::new);
            UiExtensionRegistry.registerHeaderItem("first-item", UiExtensionRegistry.HeaderSlot.RIGHT, 10, Actor::new);
            UiExtensionRegistry.registerHeaderItem("left-item", UiExtensionRegistry.HeaderSlot.LEFT, 5, Actor::new);

            List<UiExtensionRegistry.SlotItem<UiExtensionRegistry.HeaderSlot>> right =
                    UiExtensionRegistry.getHeaderItems(UiExtensionRegistry.HeaderSlot.RIGHT);
            assertEquals("RIGHT slot has 3 items", 3, right.size());
            assertEquals("order 10 comes first", "first-item", right.get(0).id);
            assertEquals("tie-break orders 'a-item' before 'z-item'", "a-item", right.get(1).id);
            assertEquals("'z-item' third", "z-item", right.get(2).id);
            assertNotNull("factory produces Actor", right.get(0).factory.get());

            UiExtensionRegistry.registerToolRailItem("custom-tool", UiExtensionRegistry.ToolRailGroup.CUSTOM, 1, Actor::new);
            assertEquals("CUSTOM rail group has 1 item", 1,
                    UiExtensionRegistry.getToolRailItems(UiExtensionRegistry.ToolRailGroup.CUSTOM).size());

            UiExtensionRegistry.registerStatusBarItem("fps", UiExtensionRegistry.StatusBarSlot.RIGHT, 50, Actor::new);
            assertEquals("RIGHT status bar has 1 item", 1,
                    UiExtensionRegistry.getStatusBarItems(UiExtensionRegistry.StatusBarSlot.RIGHT).size());

            UiExtensionRegistry.registerWelcomeAction(new UiExtensionRegistry.WelcomeActionExtension(
                    "b-action", "Action B", "Sub B", "icon-new", 20, () -> {}));
            UiExtensionRegistry.registerWelcomeAction(new UiExtensionRegistry.WelcomeActionExtension(
                    "a-action", "Action A", "Sub A", "icon-browse", 10, () -> {}));
            List<UiExtensionRegistry.WelcomeActionExtension> welcome = UiExtensionRegistry.getWelcomeActions();
            assertEquals("welcome actions sorted by order", "a-action", welcome.get(0).id);
            assertEquals("second welcome action", "b-action", welcome.get(1).id);

            UiExtensionRegistry.unregister("a-item");
            assertEquals("unregister removes targeted header item", 2,
                    UiExtensionRegistry.getHeaderItems(UiExtensionRegistry.ToolRailGroup.CUSTOM == null ? null : UiExtensionRegistry.HeaderSlot.RIGHT).size());
        } finally {
            UiExtensionRegistry.clear();
        }
    }

    @Test(timeout = 120000)
    public void skinAtlasPreservesAllLegacyRegionsFontsAndValidSplits() throws Exception {
        Map<String, RegionMeta> regions = new LinkedHashMap<>();
        Map<String, int[]> pageSizes = new HashMap<>();
        try (InputStream is = ThemeAndSkinTest.class.getResourceAsStream("/skin/skin.atlas")) {
            assertNotNull("skin.atlas resource present on classpath", is);
            List<String> lines = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList();
            String currentPage = null;
            RegionMeta currentRegion = null;
            for (String raw : lines) {
                String trimmed = raw.trim();
                if (trimmed.isEmpty()) continue;
                if (trimmed.endsWith(".png")) {
                    currentPage = trimmed;
                    currentRegion = null;
                    continue;
                }
                if (trimmed.startsWith("size:") && currentPage != null) {
                    String[] dims = trimmed.substring(5).split(",");
                    pageSizes.put(currentPage, new int[]{Integer.parseInt(dims[0].trim()), Integer.parseInt(dims[1].trim())});
                    continue;
                }
                if (trimmed.startsWith("filter:") || trimmed.startsWith("repeat:") || trimmed.startsWith("format:")) {
                    continue;
                }
                if (!raw.startsWith(" ") && !trimmed.contains(":")) {
                    assertFalse("duplicate atlas region name: " + trimmed, regions.containsKey(trimmed));
                    currentRegion = new RegionMeta(currentPage);
                    regions.put(trimmed, currentRegion);
                } else if (raw.startsWith(" ") && currentRegion != null) {
                    int colon = trimmed.indexOf(':');
                    String key = trimmed.substring(0, colon).trim();
                    String val = trimmed.substring(colon + 1).trim();
                    if (key.equals("bounds")) {
                        String[] parts = val.split(",");
                        int x = Integer.parseInt(parts[0].trim());
                        int y = Integer.parseInt(parts[1].trim());
                        int w = Integer.parseInt(parts[2].trim());
                        int h = Integer.parseInt(parts[3].trim());
                        currentRegion.w = w;
                        currentRegion.h = h;
                        int[] pageDim = pageSizes.get(currentPage);
                        assertNotNull("page dimensions declared before region for " + currentPage, pageDim);
                        assertTrue("region within page X bounds: " + x + "+" + w + "<=" + pageDim[0],
                                x >= 0 && w > 0 && x + w <= pageDim[0]);
                        assertTrue("region within page Y bounds: " + y + "+" + h + "<=" + pageDim[1],
                                y >= 0 && h > 0 && y + h <= pageDim[1]);
                    } else if (key.equals("split")) {
                        currentRegion.split = val;
                        String[] parts = val.split(",");
                        int sl = Integer.parseInt(parts[0].trim());
                        int sr = Integer.parseInt(parts[1].trim());
                        int st = Integer.parseInt(parts[2].trim());
                        int sb = Integer.parseInt(parts[3].trim());
                        assertTrue("valid horizontal split on " + currentRegion.page, sl >= 0 && sr >= 0 && sl + sr <= currentRegion.w);
                        assertTrue("valid vertical split on " + currentRegion.page, st >= 0 && sb >= 0 && st + sb <= currentRegion.h);
                    } else if (key.equals("offsets")) {
                        currentRegion.offsets = val;
                    }
                }
            }
        }

        assertTrue("skin.png page exists", pageSizes.containsKey("skin.png"));
        assertTrue("skin2.png tail page exists", pageSizes.containsKey("skin2.png"));
        assertTrue("skin3.png tail page exists", pageSizes.containsKey("skin3.png"));
        assertTrue("line/line-dashed on skin3.png preserved", regions.containsKey("line/line-dashed"));
        assertTrue("editor/bone-150 on skin2.png preserved", regions.containsKey("editor/bone-150"));

        // Verify all 34 extensible studio chrome regions exist
        String[] requiredExtensions = {
                UiStyleNames.BG_CARD, UiStyleNames.BG_CARD_HOVER, UiStyleNames.BG_HEADER,
                UiStyleNames.BG_STATUSBAR, UiStyleNames.BG_TOOLRAIL, UiStyleNames.BG_HUD,
                UiStyleNames.BG_PILL_TRACK, UiStyleNames.BG_PILL_SETUP, UiStyleNames.BG_PILL_ANIMATE,
                UiStyleNames.BG_NAV_ACTIVE, UiStyleNames.BG_BADGE, UiStyleNames.BG_DIVIDER,
                "button-primary-up", "button-primary-over", "button-primary-down", "button-primary-disabled",
                "button-ghost-up", "button-ghost-over", "button-ghost-down", "button-ghost-checked",
                "button-danger-up", "button-danger-over", "button-danger-down",
                "switch-on", "switch-off", "switch-on-disabled", "switch-off-disabled",
                "tab-flat-up", "tab-flat-over", "tab-flat-checked-setup", "tab-flat-checked-animate",
                "icon-modern-welcome-docs", "icon-modern-chevrons-updown", "icon-modern-sliders"
        };
        for (String ext : requiredExtensions) {
            assertTrue("missing extensible region " + ext, regions.containsKey(ext));
        }

        // Verify exact legacy-regions.txt completeness & font preservation when running from repo checkout
        File legacyManifest = findRepoFile("tools/ui-skin/preserved/legacy-regions.txt");
        if (legacyManifest != null) {
            List<String> rows = Files.readAllLines(legacyManifest.toPath(), StandardCharsets.UTF_8);
            assertEquals("legacy manifest lists 627 skin.png regions", 627, rows.size());
            for (String row : rows) {
                String[] p = row.split("\t", -1);
                String name = p[0];
                int lw = Integer.parseInt(p[3]);
                int lh = Integer.parseInt(p[4]);
                String loffsets = p[7].equals("-") ? null : p[7];
                RegionMeta meta = regions.get(name);
                assertNotNull("legacy region preserved in skin.atlas: " + name, meta);
                if (name.startsWith("font-noto-")) {
                    assertEquals("font width preserved: " + name, lw, meta.w);
                    assertEquals("font height preserved: " + name, lh, meta.h);
                    assertEquals("font offsets preserved: " + name, loffsets, meta.offsets);
                }
            }
        }
    }

    @Test(timeout = 120000)
    public void skinJsonParsesAndResolvesEveryReference() throws Exception {
        Set<String> atlasRegions = new HashSet<>();
        try (InputStream is = ThemeAndSkinTest.class.getResourceAsStream("/skin/skin.atlas")) {
            assertNotNull("skin.atlas resource present", is);
            List<String> lines = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList();
            for (String raw : lines) {
                String trimmed = raw.trim();
                if (!trimmed.isEmpty() && !trimmed.endsWith(".png") && !raw.startsWith(" ") && !trimmed.contains(":")) {
                    atlasRegions.add(trimmed);
                }
            }
        }

        JsonValue root;
        try (InputStream is = ThemeAndSkinTest.class.getResourceAsStream("/skin/skin.json")) {
            assertNotNull("skin.json resource present", is);
            root = new JsonReader().parse(is);
        }

        Set<String> colors = new HashSet<>();
        JsonValue colorSection = root.get("com.badlogic.gdx.graphics.Color");
        assertNotNull("Color section exists", colorSection);
        for (JsonValue c = colorSection.child; c != null; c = c.next) {
            colors.add(c.name);
        }

        Set<String> drawables = new HashSet<>(atlasRegions);
        JsonValue tintedSection = root.get("com.badlogic.gdx.scenes.scene2d.ui.Skin$TintedDrawable");
        assertNotNull("TintedDrawable section exists", tintedSection);
        for (JsonValue td = tintedSection.child; td != null; td = td.next) {
            String baseName = td.getString("name", null);
            assertNotNull("TintedDrawable " + td.name + " declares base name", baseName);
            assertTrue("TintedDrawable " + td.name + " references valid atlas region " + baseName, atlasRegions.contains(baseName));
            JsonValue colorVal = td.get("color");
            if (colorVal != null && colorVal.isString()) {
                assertTrue("TintedDrawable " + td.name + " references valid Color " + colorVal.asString(),
                        colors.contains(colorVal.asString()));
            }
            drawables.add(td.name);
        }

        // Verify all new extensible styles are declared
        JsonValue textButtonSection = root.get("com.badlogic.gdx.scenes.scene2d.ui.TextButton$TextButtonStyle");
        assertNotNull("primary TextButtonStyle", textButtonSection.get(UiStyleNames.BTN_PRIMARY));
        assertNotNull("ghost TextButtonStyle", textButtonSection.get(UiStyleNames.BTN_GHOST));
        assertNotNull("danger TextButtonStyle", textButtonSection.get(UiStyleNames.BTN_DANGER));

        JsonValue imageButtonSection = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageButton$ImageButtonStyle");
        assertNotNull("ghost ImageButtonStyle", imageButtonSection.get(UiStyleNames.BTN_GHOST));
        assertNotNull("railTool ImageButtonStyle", imageButtonSection.get(UiStyleNames.BTN_RAIL_TOOL));
        assertNotNull("railToggle ImageButtonStyle", imageButtonSection.get(UiStyleNames.BTN_RAIL_TOGGLE));

        JsonValue imageTextSection = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton$ImageTextButtonStyle");
        assertNotNull("cardAction ImageTextButtonStyle", imageTextSection.get(UiStyleNames.BTN_CARD_ACTION));
        assertNotNull("navItem ImageTextButtonStyle", imageTextSection.get(UiStyleNames.BTN_NAV_ITEM));
        assertNotNull("tabFlat ImageTextButtonStyle", imageTextSection.get(UiStyleNames.BTN_TAB_FLAT));

        JsonValue checkSection = root.get("com.badlogic.gdx.scenes.scene2d.ui.CheckBox$CheckBoxStyle");
        assertNotNull("switch CheckBoxStyle", checkSection.get(UiStyleNames.CHECK_SWITCH));

        JsonValue labelSection = root.get("com.badlogic.gdx.scenes.scene2d.ui.Label$LabelStyle");
        assertNotNull("section LabelStyle", labelSection.get(UiStyleNames.LABEL_SECTION));
        assertNotNull("heading LabelStyle", labelSection.get(UiStyleNames.LABEL_HEADING));
        assertNotNull("muted LabelStyle", labelSection.get(UiStyleNames.LABEL_MUTED));
        assertNotNull("badge LabelStyle", labelSection.get(UiStyleNames.LABEL_BADGE));
        assertNotNull("mono LabelStyle", labelSection.get(UiStyleNames.LABEL_MONO));
        assertEquals("tooltip LabelStyle uses white fontColor", "white", labelSection.get("tooltip").getString("fontColor"));

        // Verify drawable fields across all style blocks resolve cleanly
        Set<String> drawableKeys = Set.of(
                "up", "down", "over", "disabled", "checked", "background", "focusedBackground",
                "backgroundOver", "backgroundOpen", "backgroundDisabled", "selection", "cursor",
                "imageUp", "imageOver", "imageDown", "imageDisabled", "imageChecked", "imageCheckedOver",
                "hScrollKnob", "vScrollKnob", "minus", "plus", "minusOver", "plusOver", "stageBackground",
                "checkboxOn", "checkboxOff", "checkboxOffDisabled", "checkboxOnDisabled", "checkboxOver",
                "knob", "knobOver", "knobBefore", "disabledKnob", "disabledKnobBefore"
        );
        for (JsonValue section = root.child; section != null; section = section.next) {
            if (section.name.equals("com.badlogic.gdx.graphics.Color")
                    || section.name.equals("com.badlogic.gdx.scenes.scene2d.ui.Skin$TintedDrawable")) {
                continue;
            }
            verifyDrawableFields(section, drawableKeys, drawables);
        }
    }

    @Test(timeout = 120000)
    public void uiMetricsAndStyleNamesInvariantsHold() {
        assertTrue("TITLE_BAR_HEIGHT > 0", UiMetrics.TITLE_BAR_HEIGHT > 0.0f);
        assertTrue("TOOL_RAIL_WIDTH > 0", UiMetrics.TOOL_RAIL_WIDTH > 0.0f);
        assertTrue("STATUS_BAR_HEIGHT > 0", UiMetrics.STATUS_BAR_HEIGHT > 0.0f);
        assertTrue("TAB_HEIGHT > 0", UiMetrics.TAB_HEIGHT > 0.0f);
        assertTrue("MODAL_HEADER_HEIGHT > 0", UiMetrics.MODAL_HEADER_HEIGHT > 0.0f);
        assertTrue("MODAL_FOOTER_HEIGHT > 0", UiMetrics.MODAL_FOOTER_HEIGHT > 0.0f);
        assertTrue("scaled returns positive pixel value", UiMetrics.scaled(12.0f) >= 6.0f);
        assertEquals("badge style constant matches expected name", "badge", UiStyleNames.LABEL_BADGE);
        assertEquals("switch style constant matches expected name", "switch", UiStyleNames.CHECK_SWITCH);
    }

    private static void verifyDrawableFields(JsonValue node, Set<String> drawableKeys, Set<String> validDrawables) {
        for (JsonValue child = node.child; child != null; child = child.next) {
            if (child.isObject()) {
                verifyDrawableFields(child, drawableKeys, validDrawables);
            } else if (child.isString() && drawableKeys.contains(child.name)) {
                String ref = child.asString();
                assertTrue("skin.json drawable ref '" + ref + "' (in " + node.name + "." + child.name + ") exists in skin.atlas or TintedDrawable",
                        validDrawables.contains(ref));
            }
        }
    }

    private static File findRepoFile(String relativePath) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 6 && dir != null; i++) {
            File candidate = new File(dir, relativePath);
            if (candidate.isFile()) return candidate;
            dir = dir.getParentFile();
        }
        return null;
    }
}
