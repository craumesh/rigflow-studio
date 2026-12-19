package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.test.Test;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless verification for tooltip callout pills and theme polish: seamless tooltip arrow callout pills,
 * Welcome card alignment and uniform subtitle height, Settings pill switches,
 * Transform HUD single/two-row density, Inspector column padding, and UI extension registry smoke.
 */
public class SkinFinalPolishTest {

    @Test(timeout = 120000)
    public void tooltipArrowAtlasRegionsAreSeamlessPills() throws Exception {
        Map<String, int[]> atlasBounds = new HashMap<>();
        Map<String, String> atlasSplits = new HashMap<>();
        try (InputStream is = SkinFinalPolishTest.class.getResourceAsStream("/skin/skin.atlas")) {
            assertNotNull("skin.atlas resource present", is);
            List<String> lines = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList();
            String currentRegion = null;
            for (String raw : lines) {
                String trimmed = raw.trim();
                if (trimmed.isEmpty() || trimmed.endsWith(".png")) {
                    currentRegion = null;
                    continue;
                }
                if (trimmed.startsWith("size:") || trimmed.startsWith("filter:")
                        || trimmed.startsWith("repeat:") || trimmed.startsWith("format:")) {
                    continue;
                }
                if (!raw.startsWith(" ") && !trimmed.contains(":")) {
                    currentRegion = trimmed;
                } else if (raw.startsWith(" ") && currentRegion != null) {
                    if (trimmed.startsWith("bounds:")) {
                        String[] p = trimmed.substring(7).split(",");
                        atlasBounds.put(currentRegion, new int[]{
                                Integer.parseInt(p[0].trim()),
                                Integer.parseInt(p[1].trim()),
                                Integer.parseInt(p[2].trim()),
                                Integer.parseInt(p[3].trim())
                        });
                    } else if (trimmed.startsWith("split:")) {
                        atlasSplits.put(currentRegion, trimmed.substring(6).trim());
                    }
                }
            }
        }

        int[] leftBounds = atlasBounds.get("bg-tooltipArrowLeft");
        assertNotNull("bg-tooltipArrowLeft exists in skin.atlas", leftBounds);
        assertEquals("bg-tooltipArrowLeft width 24", 24, leftBounds[2]);
        assertEquals("bg-tooltipArrowLeft height 24", 24, leftBounds[3]);
        assertEquals("bg-tooltipArrowLeft split", "13, 6, 0, 24", atlasSplits.get("bg-tooltipArrowLeft"));

        int[] rightBounds = atlasBounds.get("bg-tooltipArrowRight");
        assertNotNull("bg-tooltipArrowRight exists in skin.atlas", rightBounds);
        assertEquals("bg-tooltipArrowRight width 24", 24, rightBounds[2]);
        assertEquals("bg-tooltipArrowRight height 24", 24, rightBounds[3]);
        assertEquals("bg-tooltipArrowRight split", "6, 13, 0, 24", atlasSplits.get("bg-tooltipArrowRight"));

        try (InputStream png = SkinFinalPolishTest.class.getResourceAsStream("/skin/skin.png")) {
            assertNotNull("skin.png resource present", png);
            BufferedImage sheet = ImageIO.read(png);
            assertNotNull("skin.png decodes cleanly", sheet);

            assertTrue("bg-tooltipArrowLeft interior (15,12) opaque > 240",
                    alphaAt(sheet, leftBounds[0] + 15, leftBounds[1] + 12) > 240);
            assertEquals("bg-tooltipArrowLeft exterior corner (1,1) transparent",
                    0, alphaAt(sheet, leftBounds[0] + 1, leftBounds[1] + 1));
            assertTrue("bg-tooltipArrowLeft arrow tip vicinity (3,12) opaque > 100",
                    alphaAt(sheet, leftBounds[0] + 3, leftBounds[1] + 12) > 100);

            assertTrue("bg-tooltipArrowRight interior (8,12) opaque > 240",
                    alphaAt(sheet, rightBounds[0] + 8, rightBounds[1] + 12) > 240);
            assertEquals("bg-tooltipArrowRight exterior corner (22,1) transparent",
                    0, alphaAt(sheet, rightBounds[0] + 22, rightBounds[1] + 1));
            assertTrue("bg-tooltipArrowRight arrow tip vicinity (20,12) opaque > 100",
                    alphaAt(sheet, rightBounds[0] + 20, rightBounds[1] + 12) > 100);
        }
    }

    @Test(timeout = 120000)
    public void polishContractsHoldAcrossWelcomeSettingsHudAndInspector() throws Exception {
        File welcomeActionSrc = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/welcome/WelcomeActionButton.java");
        if (welcomeActionSrc != null) {
            String src = Files.readString(welcomeActionSrc.toPath(), StandardCharsets.UTF_8);
            assertTrue("WelcomeActionButton left-aligns card title label", src.contains("getLabel().setAlignment(Align.left)"));
        }

        File welcomeScreenSrc = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/welcome/WelcomeScreen.java");
        if (welcomeScreenSrc != null) {
            String src = Files.readString(welcomeScreenSrc.toPath(), StandardCharsets.UTF_8);
            assertTrue("WelcomeScreen unifies Card 4 subtitle", src.contains("\"Import JSON or binary data\""));
        }

        File settingsSrc = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/settings/SettingsDialog.java");
        if (settingsSrc != null) {
            String src = Files.readString(settingsSrc.toPath(), StandardCharsets.UTF_8);
            assertTrue("SettingsDialog boolean rows use CHECK_SWITCH pill toggle",
                    src.contains("new EditorCheckBox(\"\", UiStyleNames.CHECK_SWITCH)"));
        }

        File editorUiSrc = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/EditorUi.java");
        if (editorUiSrc != null) {
            String src = Files.readString(editorUiSrc.toPath(), StandardCharsets.UTF_8);
            assertTrue("EditorUi anchors menuTooltip beside logoImage", src.contains("logoImage.getPrefWidth()"));
            assertFalse("EditorUi no longer places menuTooltip over rail at (8, -32)",
                    src.contains("logoImage, true, 8, -32)"));
        }

        File toolbarSrc = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/toolbar/MainToolbar.java");
        if (toolbarSrc != null) {
            String src = Files.readString(toolbarSrc.toPath(), StandardCharsets.UTF_8);
            assertTrue("MainToolbar clamps compact Transform HUD field width (40.0f, 46.0f)", src.contains("40.0f, 46.0f"));
            assertTrue("MainToolbar balances two-row HUD with topRow/bottomRow", src.contains("Table topRow = new Table()"));
        }

        File propertyGroupSrc = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/properties/PropertyGroupBox.java");
        if (propertyGroupSrc != null) {
            String src = Files.readString(propertyGroupSrc.toPath(), StandardCharsets.UTF_8);
            assertTrue("PropertyGroupBox narrows label column to 58.0f", src.contains("EditorGlobals.scaleCeil(58.0f)"));
        }
    }

    @Test(timeout = 120000)
    public void extensibleThemeAndRegistryEndToEndSmoke() {
        assertSame("Default active theme is OBSIDIAN", UiTheme.OBSIDIAN, UiTheme.current());
        assertEquals("OBSIDIAN registered by id", UiTheme.OBSIDIAN, UiTheme.find("obsidian"));
        assertTrue("Header height metric positive", UiMetrics.TITLE_BAR_HEIGHT == 40.0f);
        assertTrue("Status bar height metric positive", UiMetrics.STATUS_BAR_HEIGHT == 26.0f);
        assertTrue("Tool rail width metric positive", UiMetrics.TOOL_RAIL_WIDTH == 46.0f);

        try {
            UiExtensionRegistry.clear();
            UiExtensionRegistry.registerHeaderItem("u6-hdr-b", UiExtensionRegistry.HeaderSlot.RIGHT, 20, Actor::new);
            UiExtensionRegistry.registerHeaderItem("u6-hdr-a", UiExtensionRegistry.HeaderSlot.RIGHT, 10, Actor::new);
            UiExtensionRegistry.registerToolRailItem("u6-rail", UiExtensionRegistry.ToolRailGroup.CUSTOM, 5, Actor::new);
            UiExtensionRegistry.registerStatusBarItem("u6-status", UiExtensionRegistry.StatusBarSlot.RIGHT, 5, Actor::new);
            UiExtensionRegistry.registerWelcomeAction(new UiExtensionRegistry.WelcomeActionExtension(
                    "u6-welcome", "Custom Extension", "Extensible card", "icon-modern-welcome-docs", 1, () -> {}));

            List<UiExtensionRegistry.SlotItem<UiExtensionRegistry.HeaderSlot>> hdr =
                    UiExtensionRegistry.getHeaderItems(UiExtensionRegistry.HeaderSlot.RIGHT);
            assertEquals("header slot has 2 items", 2, hdr.size());
            assertEquals("header slot ordered by weight", "u6-hdr-a", hdr.get(0).id);
            assertEquals("tool rail custom group has 1 item", 1,
                    UiExtensionRegistry.getToolRailItems(UiExtensionRegistry.ToolRailGroup.CUSTOM).size());
            assertEquals("status bar right slot has 1 item", 1,
                    UiExtensionRegistry.getStatusBarItems(UiExtensionRegistry.StatusBarSlot.RIGHT).size());
            assertEquals("welcome extension registered", 1, UiExtensionRegistry.getWelcomeActions().size());

            UiExtensionRegistry.unregister("u6-hdr-a");
            UiExtensionRegistry.unregister("u6-rail");
            UiExtensionRegistry.unregister("u6-status");
            UiExtensionRegistry.unregister("u6-welcome");
            assertEquals("header item remaining after unregister", 1,
                    UiExtensionRegistry.getHeaderItems(UiExtensionRegistry.HeaderSlot.RIGHT).size());
            assertEquals("tool rail cleared after unregister", 0,
                    UiExtensionRegistry.getToolRailItems(UiExtensionRegistry.ToolRailGroup.CUSTOM).size());
            assertEquals("status bar cleared after unregister", 0,
                    UiExtensionRegistry.getStatusBarItems(UiExtensionRegistry.StatusBarSlot.RIGHT).size());
            assertEquals("welcome actions cleared after unregister", 0,
                    UiExtensionRegistry.getWelcomeActions().size());
        } finally {
            UiExtensionRegistry.clear();
        }
    }

    private static int alphaAt(BufferedImage img, int x, int y) {
        return (img.getRGB(x, y) >>> 24) & 0xFF;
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
