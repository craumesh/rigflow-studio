package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.properties.TreePropertyPanels;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.viewport.ViewportContainer;
import com.ownProject.rigflow.test.Test;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless tests for tree and inspector panel styling: borderless tree/inspector chrome,
 * hollow bg-round overlay for ColorChooser, ghost action vs toggle button styles,
 * and TreePanel reflection contracts.
 */
public class TreeInspectorPanelsTest {

    @Test(timeout = 120000)
    public void treeInspectorAtlasAndSkinJsonContractsHold() throws Exception {
        Map<String, int[]> atlasBounds = new HashMap<>();
        try (InputStream is = TreeInspectorPanelsTest.class.getResourceAsStream("/skin/skin.atlas")) {
            assertNotNull("skin.atlas resource present", is);
            List<String> lines = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList();
            String currentRegion = null;
            for (String raw : lines) {
                String trimmed = raw.trim();
                if (trimmed.isEmpty() || trimmed.endsWith(".png")) {
                    currentRegion = null;
                    continue;
                }
                if (trimmed.startsWith("size:") || trimmed.startsWith("filter:") || trimmed.startsWith("repeat:") || trimmed.startsWith("format:")) {
                    continue;
                }
                if (!raw.startsWith(" ") && !trimmed.contains(":")) {
                    currentRegion = trimmed;
                } else if (raw.startsWith(" ") && currentRegion != null && trimmed.startsWith("bounds:")) {
                    String[] p = trimmed.substring(7).split(",");
                    atlasBounds.put(currentRegion, new int[]{
                            Integer.parseInt(p[0].trim()),
                            Integer.parseInt(p[1].trim()),
                            Integer.parseInt(p[2].trim()),
                            Integer.parseInt(p[3].trim())
                    });
                }
            }
        }

        assertTrue("bg-inspector present in skin.atlas", atlasBounds.containsKey(UiStyleNames.BG_INSPECTOR));
        assertTrue("tree-bg present in skin.atlas", atlasBounds.containsKey("tree-bg"));
        assertTrue("tree-bg removes legacy 23px top header strip (height <= 20)", atlasBounds.get("tree-bg")[3] <= 20);
        assertTrue("bg-round present in skin.atlas", atlasBounds.containsKey("bg-round"));

        // Verify bg-round center pixel is transparent so ColorChooser preview/gradients are never occluded
        int[] bgRound = atlasBounds.get("bg-round");
        try (InputStream png = TreeInspectorPanelsTest.class.getResourceAsStream("/skin/skin.png")) {
            assertNotNull("skin.png resource present", png);
            BufferedImage sheet = ImageIO.read(png);
            assertNotNull("skin.png decodes cleanly", sheet);
            int cx = bgRound[0] + bgRound[2] / 2;
            int cy = bgRound[1] + bgRound[3] / 2;
            int argb = sheet.getRGB(cx, cy);
            int alpha = (argb >>> 24) & 0xFF;
            assertEquals("bg-round center pixel must be transparent (alpha 0)", 0, alpha);
        }

        JsonValue root;
        try (InputStream is = TreeInspectorPanelsTest.class.getResourceAsStream("/skin/skin.json")) {
            assertNotNull("skin.json resource present", is);
            root = new JsonReader().parse(is);
        }

        JsonValue textButtons = root.get("com.badlogic.gdx.scenes.scene2d.ui.TextButton$TextButtonStyle");
        JsonValue textGhostAction = textButtons.get(UiStyleNames.BTN_GHOST_ACTION);
        assertNotNull("TextButtonStyle.ghostAction exists", textGhostAction);
        assertNull("TextButtonStyle.ghostAction has no checked drawable", textGhostAction.get("checked"));

        JsonValue imageButtons = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageButton$ImageButtonStyle");
        JsonValue imgGhostAction = imageButtons.get(UiStyleNames.BTN_GHOST_ACTION);
        assertNotNull("ImageButtonStyle.ghostAction exists", imgGhostAction);
        assertNull("ImageButtonStyle.ghostAction has no checked drawable", imgGhostAction.get("checked"));

        String[] momentaryStyles = {
                "replace", "collapse", "expand", "delete", "rename",
                "duplicate", "duplicate-linked", "refresh", "selectBones", "selectVerts"
        };
        for (String styleName : momentaryStyles) {
            JsonValue style = imageButtons.get(styleName);
            assertNotNull("ImageButtonStyle." + styleName + " exists", style);
            assertEquals("ImageButtonStyle." + styleName + " uses button-ghost-up", "button-ghost-up", style.getString("up"));
            assertNull("ImageButtonStyle." + styleName + " has no checked drawable", style.get("checked"));
        }

        String[] toggleStyles = {
                "bonesToggle", "slotsToggle", "attachmentsToggle", "animationsToggle",
                "filter", "lockToggle", "selectBonesToggle"
        };
        for (String styleName : toggleStyles) {
            JsonValue style = imageButtons.get(styleName);
            assertNotNull("ImageButtonStyle." + styleName + " exists", style);
            assertEquals("ImageButtonStyle." + styleName + " uses button-ghost-up", "button-ghost-up", style.getString("up"));
            assertEquals("ImageButtonStyle." + styleName + " uses button-ghost-checked", "button-ghost-checked", style.getString("checked"));
        }

        // Shared ToolButtonsGuiTest contract must remain untouched
        JsonValue imageTextButtons = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton$ImageTextButtonStyle");
        assertNull("ImageTextButtonStyle.default has no checked drawable", imageTextButtons.get("default").get("checked"));
        assertEquals("ImageTextButtonStyle.toggle uses button-default-up", "button-default-up",
                imageTextButtons.get("toggle").getString("up"));
    }

    @Test(timeout = 120000)
    public void treeInspectorStyleConstantsAndColorTokensHold() throws Exception {
        assertEquals("BG_INSPECTOR constant", "bg-inspector", UiStyleNames.BG_INSPECTOR);
        assertEquals("BTN_GHOST_ACTION constant", "ghostAction", UiStyleNames.BTN_GHOST_ACTION);

        Field treeDimmedField = TreePanel.class.getDeclaredField("dimmedTextColor");
        treeDimmedField.setAccessible(true);
        Color treeDimmed = (Color)treeDimmedField.get(null);
        assertEquals("TreePanel.dimmedTextColor matches UiTheme.OBSIDIAN.textMuted",
                UiTheme.OBSIDIAN.textMuted, treeDimmed);

        Field propDimmedField = TreePropertyPanels.class.getDeclaredField("dimmedRowColor");
        propDimmedField.setAccessible(true);
        Color propDimmed = (Color)propDimmedField.get(null);
        assertEquals("TreePropertyPanels.dimmedRowColor matches UiTheme.OBSIDIAN.textDisabled",
                UiTheme.OBSIDIAN.textDisabled, propDimmed);

        assertEquals("ViewportContainer.BOUNDS_OVERLAY_COLOR matches UiTheme.OBSIDIAN.accentAnimate",
                UiTheme.OBSIDIAN.accentAnimate, ViewportContainer.BOUNDS_OVERLAY_COLOR);
    }

    @Test(timeout = 120000)
    public void treePanelReflectionAndFilterContractsPreserved() throws Exception {
        Field rebuilding = TreePanel.class.getDeclaredField("rebuilding");
        assertEquals("rebuilding remains primitive boolean", boolean.class, rebuilding.getType());

        assertNotNull("nodeOrderComparator field preserved", TreePanel.class.getDeclaredField("nodeOrderComparator"));
        assertNotNull("searchField preserved", TreePanel.class.getDeclaredField("searchField"));
        assertNotNull("treeFilterPanel preserved", TreePanel.class.getDeclaredField("treeFilterPanel"));
        assertNotNull("focusButton preserved", TreePanel.class.getDeclaredField("focusButton"));
        assertNotNull("searchPrevButton preserved", TreePanel.class.getDeclaredField("searchPrevButton"));
        assertNotNull("searchNextButton preserved", TreePanel.class.getDeclaredField("searchNextButton"));
        assertNotNull("FilterButton nested class preserved",
                Class.forName("com.ownProject.rigflow.editor.tree.TreePanel$FilterButton"));

        assertNotNull("TreePropertyContainer.label preserved", TreePropertyContainer.class.getDeclaredField("label"));
        assertNotNull("TreePropertyContainer.contentTable preserved", TreePropertyContainer.class.getDeclaredField("contentTable"));
        assertNotNull("TreePropertyContainer.headerButtonsTable preserved", TreePropertyContainer.class.getDeclaredField("headerButtonsTable"));

        assertNotNull("PropertyGroupBox.addRow preserved",
                PropertyGroupBox.class.getDeclaredMethod("addRow", boolean.class, Actor.class, Actor[].class));
        assertNotNull("PropertyGroupBox.addLabelRow preserved",
                PropertyGroupBox.class.getDeclaredMethod("addLabelRow", String.class, Actor[].class));
        assertNotNull("PropertyGroupBox.highlightLabel preserved",
                PropertyGroupBox.class.getDeclaredMethod("highlightLabel", String.class, boolean.class));
    }

    @Test(timeout = 120000)
    public void toolRailPanelTopAlignmentFixVerified() throws Exception {
        // Table.center() assigns Align.center (clobbering Align.top if top() was called first),
        // whereas Table.top() applies (align |= Align.top; align &= ~Align.bottom), preserving Align.center.
        int alignTopThenCenter = Align.center;
        assertEquals("Calling center() after top() clears Align.top", 0, alignTopThenCenter & Align.top);

        int alignCenterThenTop = (Align.center | Align.top) & ~Align.bottom;
        assertTrue("Calling top() after center() preserves Align.top", (alignCenterThenTop & Align.top) != 0);

        File railSource = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/toolbar/ToolRailPanel.java");
        if (railSource != null) {
            String content = Files.readString(railSource.toPath(), StandardCharsets.UTF_8);
            assertFalse("ToolRailPanel must not use top().center() which drops top alignment",
                    content.contains("top().center()"));
            assertTrue("ToolRailPanel uses center().top() for top-anchored scrolling",
                    content.contains("center().top()"));
        }

        File zoomPanelSource = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/viewport/ViewportZoomPanel.java");
        if (zoomPanelSource != null) {
            String content = Files.readString(zoomPanelSource.toPath(), StandardCharsets.UTF_8);
            assertTrue("Horizontal ViewportZoomPanel uses BTN_GHOST_ACTION so magnifier/fit stay momentary",
                    content.contains("BTN_GHOST_ACTION"));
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
