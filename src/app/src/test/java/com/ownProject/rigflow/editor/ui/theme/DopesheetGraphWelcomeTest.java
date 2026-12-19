package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.dopesheet.Dopesheet;
import com.ownProject.rigflow.editor.dopesheet.DopesheetKeyCanvas;
import com.ownProject.rigflow.editor.dopesheet.DopesheetPanel;
import com.ownProject.rigflow.editor.graph.GraphControlsPanel;
import com.ownProject.rigflow.editor.welcome.WelcomeRecentProjectsPanel;
import com.ownProject.rigflow.editor.welcome.WelcomeScreen;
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
 * Headless verification for dopesheet, graph editor, and welcome screen styling: hollow dopesheet overlay masks,
 * horizontal dopesheet fade gradients, Obsidian skin styles for dopesheet/graph/welcome cards,
 * design tokens, and Welcome/Graph test contracts.
 */
public class DopesheetGraphWelcomeTest {

    @Test(timeout = 120000)
    public void atlasHollowMasksAndNewRegionsHold() throws Exception {
        Map<String, int[]> atlasBounds = new HashMap<>();
        try (InputStream is = DopesheetGraphWelcomeTest.class.getResourceAsStream("/skin/skin.atlas")) {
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

        assertTrue("button-autokey-checked exists in skin.atlas", atlasBounds.containsKey("button-autokey-checked"));
        assertTrue("bg-welcome-icon exists in skin.atlas", atlasBounds.containsKey(UiStyleNames.BG_WELCOME_ICON));
        assertTrue("bg-card-down exists in skin.atlas", atlasBounds.containsKey(UiStyleNames.BG_CARD_DOWN));
        assertTrue("dopesheet-round exists in skin.atlas", atlasBounds.containsKey("dopesheet-round"));
        assertTrue("dopesheet-key exists in skin.atlas", atlasBounds.containsKey("dopesheet-key"));
        assertTrue("dopesheet-keySmall exists in skin.atlas", atlasBounds.containsKey("dopesheet-keySmall"));
        assertTrue("dopesheet-fade exists in skin.atlas", atlasBounds.containsKey("dopesheet-fade"));
        assertTrue("dopesheet-timelineFade exists in skin.atlas", atlasBounds.containsKey("dopesheet-timelineFade"));

        try (InputStream png = DopesheetGraphWelcomeTest.class.getResourceAsStream("/skin/skin.png")) {
            assertNotNull("skin.png resource present", png);
            BufferedImage sheet = ImageIO.read(png);
            assertNotNull("skin.png decodes cleanly", sheet);

            // Hollow dopesheet-round mask center (6,6) must be transparent so it never paints a solid white overlay
            int[] dRound = atlasBounds.get("dopesheet-round");
            assertEquals("dopesheet-round width 13", 13, dRound[2]);
            assertEquals("dopesheet-round height 13", 13, dRound[3]);
            assertEquals("dopesheet-round center (6,6) must be transparent (alpha 0)",
                    0, alphaAt(sheet, dRound[0] + 6, dRound[1] + 6));

            // Hollow dopesheet-key & dopesheet-keySmall (1px outline only, transparent center)
            int[] dKey = atlasBounds.get("dopesheet-key");
            assertEquals("dopesheet-key center (2,2) must be transparent", 0, alphaAt(sheet, dKey[0] + 2, dKey[1] + 2));
            assertTrue("dopesheet-key left border (0,2) must be opaque > 200", alphaAt(sheet, dKey[0], dKey[1] + 2) > 200);

            int[] dKeySmall = atlasBounds.get("dopesheet-keySmall");
            assertEquals("dopesheet-keySmall center (2,2) must be transparent", 0, alphaAt(sheet, dKeySmall[0] + 2, dKeySmall[1] + 2));
            assertTrue("dopesheet-keySmall top border (2,0) must be opaque > 200", alphaAt(sheet, dKeySmall[0] + 2, dKeySmall[1]) > 200);

            // Horizontal fades: opaque left edge -> transparent right edge
            int[] dFade = atlasBounds.get("dopesheet-fade");
            assertTrue("dopesheet-fade left edge alpha > 100", alphaAt(sheet, dFade[0], dFade[1] + 1) > 100);
            assertTrue("dopesheet-fade right edge alpha < 30", alphaAt(sheet, dFade[0] + dFade[2] - 1, dFade[1] + 1) < 30);

            int[] tFade = atlasBounds.get("dopesheet-timelineFade");
            assertTrue("dopesheet-timelineFade left edge alpha > 100", alphaAt(sheet, tFade[0], tFade[1] + 1) > 100);
            assertTrue("dopesheet-timelineFade right edge alpha < 30", alphaAt(sheet, tFade[0] + tFade[2] - 1, tFade[1] + 1) < 30);
        }
    }

    @Test(timeout = 120000)
    public void skinJsonStylesResolveCleanly() throws Exception {
        JsonValue root;
        try (InputStream is = DopesheetGraphWelcomeTest.class.getResourceAsStream("/skin/skin.json")) {
            assertNotNull("skin.json resource present", is);
            root = new JsonReader().parse(is);
        }

        JsonValue imageTextButtons = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton$ImageTextButtonStyle");
        JsonValue itbGhostAction = imageTextButtons.get(UiStyleNames.BTN_GHOST_ACTION);
        assertNotNull("ImageTextButtonStyle.ghostAction exists", itbGhostAction);
        assertNull("ImageTextButtonStyle.ghostAction has no checked drawable", itbGhostAction.get("checked"));
        assertEquals("ImageTextButtonStyle.ghostAction uses button-ghost-up", "button-ghost-up", itbGhostAction.getString("up"));

        JsonValue autoKey = imageTextButtons.get("autoKey");
        assertNotNull("ImageTextButtonStyle.autoKey exists", autoKey);
        assertEquals("autoKey uses glowing crimson button-autokey-checked", "button-autokey-checked", autoKey.getString("checked"));

        JsonValue cardAction = imageTextButtons.get(UiStyleNames.BTN_CARD_ACTION);
        assertNotNull("ImageTextButtonStyle.cardAction exists", cardAction);
        assertEquals("cardAction up bg-card", UiStyleNames.BG_CARD, cardAction.getString("up"));
        assertEquals("cardAction over bg-card-hover", UiStyleNames.BG_CARD_HOVER, cardAction.getString("over"));
        assertEquals("cardAction down bg-card-down", UiStyleNames.BG_CARD_DOWN, cardAction.getString("down"));

        JsonValue keyAdjust = imageTextButtons.get("keyAdjust");
        assertNotNull("ImageTextButtonStyle.keyAdjust exists", keyAdjust);
        assertEquals("keyAdjust uses button-ghost-up", "button-ghost-up", keyAdjust.getString("up"));
        assertEquals("keyAdjust uses button-ghost-checked", "button-ghost-checked", keyAdjust.getString("checked"));

        // Preserved ToolButtonsGuiTest contract
        assertNull("ImageTextButtonStyle.default has no checked drawable", imageTextButtons.get("default").get("checked"));
        assertEquals("ImageTextButtonStyle.toggle uses button-default-up", "button-default-up",
                imageTextButtons.get("toggle").getString("up"));

        JsonValue imageButtons = root.get("com.badlogic.gdx.scenes.scene2d.ui.ImageButton$ImageButtonStyle");
        String[] momentaryGhost = {"keyCut", "keyCopy", "keyPaste", "keyDelete", "plus", "minus"};
        for (String styleName : momentaryGhost) {
            JsonValue style = imageButtons.get(styleName);
            assertNotNull("ImageButtonStyle." + styleName + " exists", style);
            assertEquals("ImageButtonStyle." + styleName + " uses button-ghost-up", "button-ghost-up", style.getString("up"));
            assertNull("ImageButtonStyle." + styleName + " has no checked drawable", style.get("checked"));
        }

        String[] toggleGhost = {"keyShift", "curveLinear", "curveBezier", "curveStepped"};
        for (String styleName : toggleGhost) {
            JsonValue style = imageButtons.get(styleName);
            assertNotNull("ImageButtonStyle." + styleName + " exists", style);
            assertEquals("ImageButtonStyle." + styleName + " uses button-ghost-up", "button-ghost-up", style.getString("up"));
            assertEquals("ImageButtonStyle." + styleName + " uses button-ghost-checked", "button-ghost-checked", style.getString("checked"));
        }
    }

    @Test(timeout = 120000)
    public void dopesheetAndGraphTokensHold() {
        assertEquals("BG_WELCOME_ICON constant", "bg-welcome-icon", UiStyleNames.BG_WELCOME_ICON);
        assertEquals("BG_CARD_DOWN constant", "bg-card-down", UiStyleNames.BG_CARD_DOWN);

        assertEquals("Dopesheet.gridLineColor matches UiTheme", UiTheme.OBSIDIAN.dopesheet.gridLine, Dopesheet.gridLineColor);
        assertEquals("Dopesheet.headerGridLineColor matches UiTheme", UiTheme.OBSIDIAN.dopesheet.headerGridLine, Dopesheet.headerGridLineColor);
        assertEquals("Dopesheet.loopMarkerColor matches UiTheme", UiTheme.OBSIDIAN.dopesheet.loopMarker, Dopesheet.loopMarkerColor);
        assertEquals("DopesheetKeyCanvas.durationLineColor matches UiTheme", UiTheme.OBSIDIAN.dopesheet.durationLine, DopesheetKeyCanvas.durationLineColor);
    }

    @Test(timeout = 120000)
    public void welcomeAndGraphContractsPreserved() throws Exception {
        assertNotNull("WelcomeScreen.welcomeRecentProjectsPanel field preserved",
                WelcomeScreen.class.getDeclaredField("welcomeRecentProjectsPanel"));
        assertNotNull("WelcomeScreen.showing field preserved",
                WelcomeScreen.class.getDeclaredField("showing"));
        assertNotNull("WelcomeScreen.isNarrowLayout method preserved",
                WelcomeScreen.class.getDeclaredMethod("isNarrowLayout"));
        assertNotNull("WelcomeRecentProjectsPanel.fileBrowser field preserved",
                WelcomeRecentProjectsPanel.class.getDeclaredField("fileBrowser"));
        Class<?> actionButtonClass = Class.forName("com.ownProject.rigflow.editor.welcome.WelcomeActionButton");
        assertTrue("WelcomeActionButton extends ImageTextButton",
                com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton.class.isAssignableFrom(actionButtonClass));

        assertNotNull("DopesheetPanel.currentFrameField preserved",
                DopesheetPanel.class.getDeclaredField("currentFrameField"));
        assertNotNull("DopesheetPanel.dopesheet preserved",
                DopesheetPanel.class.getDeclaredField("dopesheet"));
        assertNotNull("GraphControlsPanel.graphCanvas preserved",
                GraphControlsPanel.class.getDeclaredField("graphCanvas"));
        assertNotNull("GraphControlsPanel.curveLinearButton preserved",
                GraphControlsPanel.class.getDeclaredField("curveLinearButton"));
        assertNotNull("GraphControlsPanel.curveSteppedButton preserved",
                GraphControlsPanel.class.getDeclaredField("curveSteppedButton"));

        File welcomeSource = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/welcome/WelcomeScreen.java");
        if (welcomeSource != null) {
            String src = Files.readString(welcomeSource.toPath(), StandardCharsets.UTF_8);
            assertTrue("WelcomeScreen queries UiExtensionRegistry.getWelcomeActions()",
                    src.contains("UiExtensionRegistry.getWelcomeActions()"));
            // Guard WelcomeGuiTest no-tips/news/learn/changelog label check
            assertFalse("WelcomeScreen must not introduce Tips heading", src.contains("\"Tips\""));
            assertFalse("WelcomeScreen must not introduce News heading", src.contains("\"News\""));
            assertFalse("WelcomeScreen must not introduce Learn heading", src.contains("\"Learn\""));
            assertFalse("WelcomeScreen must not introduce Changelog heading", src.contains("\"Changelog\""));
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
