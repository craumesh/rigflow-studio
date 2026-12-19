package com.ownProject.rigflow.editor.ui.command;

import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless verification for navigation and command palette: {@link FuzzyMatcher}, {@link CommandRegistry},
 * {@link StudioCommand}, inline top menu bar, Ctrl+K Command Palette, workspace preset switcher,
 * and retiring intrusive startup arrow tooltips.
 */
public class NavigationCommandPaletteTest {

    @Test(timeout = 120000)
    public void fuzzyMatcherRanksExactPrefixBoundaryAndSubsequenceMatches() {
        StudioCommand exact = new StudioCommand("1", StudioCommand.CAT_ACTION, "Save Project", "", "Ctrl+S", "", () -> {});
        StudioCommand prefix = new StudioCommand("2", StudioCommand.CAT_ACTION, "Save Project As", "", "Ctrl+Shift+S", "", () -> {});
        StudioCommand boundary = new StudioCommand("3", StudioCommand.CAT_ACTION, "Auto Save Enabled", "", "", "", () -> {});
        StudioCommand categoryOnly = new StudioCommand("4", StudioCommand.CAT_VIEW, "Inspector", "Both", "", "save inspector dock", () -> {});

        int sExact = FuzzyMatcher.score("Save Project", exact);
        int sPrefix = FuzzyMatcher.score("save", exact);
        int sBoundary = FuzzyMatcher.score("save", boundary);
        int sCategory = FuzzyMatcher.score("save", categoryOnly);
        assertTrue("exact score exceeds prefix score", sExact > sPrefix);
        assertTrue("prefix score exceeds word-boundary score", sPrefix > sBoundary);
        assertTrue("word-boundary score exceeds fallback score", sBoundary > sCategory);

        StudioCommand ikConstraint = new StudioCommand("5", StudioCommand.CAT_ACTION, "New IK Constraint", "", "", "", () -> {});
        assertTrue("multi-token word query matches", FuzzyMatcher.score("new ik", ikConstraint) > 0);
        assertTrue("ordered fuzzy subsequence matches (nkc)", FuzzyMatcher.score("nkc", ikConstraint) > 0);
        assertEquals("non-matching query returns -1", -1, FuzzyMatcher.score("xyz123", ikConstraint));
        assertTrue("empty query returns baseline > 0", FuzzyMatcher.score("", prefix) > 0);
    }

    @Test(timeout = 120000)
    public void commandRegistrySearchOrdersLimitsAndManagesCustomCommands() {
        try {
            CommandRegistry.clearCustom();
            AtomicInteger runCount = new AtomicInteger();
            CommandRegistry.register(new StudioCommand(
                    "custom.rig.reset", StudioCommand.CAT_PLUGIN, "Reset Rig Pose", "Pose Tool", "", "reset rig", runCount::incrementAndGet));
            CommandRegistry.register(new StudioCommand(
                    "custom.rig.mirror", StudioCommand.CAT_PLUGIN, "Mirror Weights", "Mesh Tool", "", "", () -> {}));

            List<StudioCommand> all = CommandRegistry.getCustomCommands();
            assertEquals("2 custom commands registered", 2, all.size());

            List<StudioCommand> filtered = CommandRegistry.search(all, "reset", 1);
            assertEquals("limit=1 truncates result list", 1, filtered.size());
            assertEquals("Reset Rig Pose ranked first", "custom.rig.reset", filtered.get(0).id());
            filtered.get(0).action().run();
            assertEquals("command action executed cleanly", 1, runCount.get());

            assertTrue("unregister removes targeted custom command", CommandRegistry.unregister("custom.rig.reset"));
            assertEquals("1 custom command remains", 1, CommandRegistry.getCustomCommands().size());
        } finally {
            CommandRegistry.clearCustom();
        }
    }

    @Test(timeout = 120000)
    public void studioCommandRecordNormalizesNullFieldsCleanly() throws Exception {
        BoneModel bone = TestFixtures.allocate(BoneModel.class);
        bone.name = "hip";
        StudioCommand cmd = new StudioCommand("bone.hip", null, "hip", null, null, null, () -> {});
        assertEquals("null category becomes empty", "", cmd.category());
        assertEquals("null subtitle becomes empty", "", cmd.subtitle());
        assertEquals("null shortcut becomes empty", "", cmd.shortcut());
        assertEquals("null searchText becomes empty", "", cmd.searchText());
        assertEquals("id preserved", "bone.hip", cmd.id());
        assertTrue("CATEGORY constants non-empty", !StudioCommand.CAT_VIEW.isEmpty() && !StudioCommand.CAT_PRESET.isEmpty());
    }

    @Test(timeout = 120000)
    public void headerAndNavigationContractsHold() throws Exception {
        File titleBarFile = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/titlebar/TitleBarPanel.java");
        assertNotNull("TitleBarPanel.java present", titleBarFile);
        String titleSrc = Files.readString(titleBarFile.toPath(), StandardCharsets.UTF_8);
        assertTrue("TitleBarPanel integrates StudioMenuBar", titleSrc.contains("new StudioMenuBar()"));
        assertTrue("TitleBarPanel includes commandPaletteButton", titleSrc.contains("commandPaletteButton"));
        assertTrue("TitleBarPanel includes presetSwitcherButton", titleSrc.contains("presetSwitcherButton"));
        assertFalse("TitleBarPanel does not construct plain Button with unregistered Button$ButtonStyle 'ghost'",
                titleSrc.contains("new Button(EditorGlobals.skin, UiStyleNames.BTN_GHOST)"));
        assertTrue("TitleBarPanel preserves logoImage and hoverSelectBox",
                titleSrc.contains("logoImage") && titleSrc.contains("hoverSelectBox"));

        File editorUiFile = findRepoFile("src/app/src/main/java/com/ownProject/rigflow/editor/ui/EditorUi.java");
        assertNotNull("EditorUi.java present", editorUiFile);
        String uiSrc = Files.readString(editorUiFile.toPath(), StandardCharsets.UTF_8);
        assertTrue("EditorUi binds Ctrl+K via Keys.K", uiSrc.contains("Keys.K") && uiSrc.contains("toggleCommandPalette()"));
        assertFalse("EditorUi no longer auto-shows arrowTooltipTable at startup", uiSrc.contains("arrowTooltipTable.show();"));
        assertFalse("EditorUi no longer auto-shows menuTooltip at startup", uiSrc.contains("menuTooltip.show();"));

        File hotkeysFile = findRepoFile("src/app/src/main/resources/input/hotkeys.txt");
        assertNotNull("hotkeys.txt present", hotkeysFile);
        String hotkeys = Files.readString(hotkeysFile.toPath(), StandardCharsets.UTF_8);
        assertFalse("hotkeys.txt golden contract not polluted with Command Palette", hotkeys.contains("Command Palette"));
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
