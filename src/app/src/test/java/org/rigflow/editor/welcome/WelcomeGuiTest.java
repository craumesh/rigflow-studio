package org.rigflow.editor.welcome;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.files.RecentPathType;
import org.rigflow.editor.utils.RecentPaths;
import org.rigflow.test.Cleanup;
import org.rigflow.test.GuiApp;
import org.rigflow.test.GuiProjectFixture;
import org.rigflow.test.Test;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import org.lwjgl.glfw.GLFW;

import java.io.File;

import static org.rigflow.test.Assert.*;

/**
 * Startup of the real editor (toolbar buttons used to throw from libGDX 1.14's Button constructor) and the welcome
 * screen: its layout (Start actions, Recent list, no tips/news/learn/changelog panels), the narrow layout, the
 * "Show at startup" checkbox, a Start action, and typing into the filter field and closing with Escape (key code 111
 * in libGDX 1.14). Other GUI tests close the welcome screen, so later tests show it again first. Screenshots of both
 * layouts are written to build/screenshots.
 */
public class WelcomeGuiTest {
    @Test(timeout = 180000)
    public void aStartsWithTheWelcomeScreen() {
        GuiApp.start();
        // showCount, not hasBeenShown: that goes back to false after a later showing's animation (other tests may run first).
        assertTrue("welcome screen shown on a fresh profile", GuiApp.ui(() -> EditorGlobals.ui.welcomeScreen.showCount >= 1));
        assertNotNull("toolbar built", GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.createButton));
    }

    private static WelcomeScreen show() {
        GuiApp.start();
        WelcomeScreen welcome = GuiApp.ui(() -> EditorGlobals.ui.welcomeScreen);
        // Showing rebuilds the recent list, so close it first if it is still open (from startup).
        GuiApp.ui(() -> {
            welcome.hideWelcome(false, null);
            com.badlogic.gdx.Gdx.graphics.requestRendering(); // as the click that does this in the editor (its animation runs in frames)
            return null;
        });
        GuiApp.waitFor("the welcome screen to close", 10000, () -> !welcome.showing && welcome.getStage() == null);
        GuiApp.ui(() -> {
            welcome.showWelcome();
            com.badlogic.gdx.Gdx.graphics.requestRendering(); // as the click that does this in the editor (its animation runs in frames)
            return null;
        });
        GuiApp.waitFor("the welcome screen", 10000, () -> welcome.showing && welcome.getStage() != null);
        GuiApp.settle();
        return welcome;
    }

    @Test(timeout = 60000)
    public void bLayoutHasStartAndRecentOnly() throws Exception {
        GuiApp.start();
        GuiProjectFixture.requireThrowawayUserData(); // the file and the recent list entry below go into user.home and the editor's user data
        // A recent project so the list is not empty.
        File project = new File(System.getProperty("user.home"), "projects/Sample Character.rigflow");
        Cleanup.run(() -> layoutHasStartAndRecentOnly(project), () -> GuiProjectFixture.forgetRecent(RecentPathType.projectFile, false, project),
                () -> {
                    project.delete();
                    project.getParentFile().delete(); // only when it is empty
                });
    }

    private static void layoutHasStartAndRecentOnly(File project) throws Exception {
        project.getParentFile().mkdirs();
        project.createNewFile();
        GuiApp.ui(() -> {
            RecentPaths.addRecentPath(RecentPathType.projectFile, false, project.getAbsolutePath(), false);
            return null;
        });
        WelcomeScreen welcome = show();
        for (String text : new String[]{"Start", "Recent"})
            assertNotNull("section " + text, GuiApp.label(text));
        for (String text : new String[]{"New Project#startcaps", "Open Project...", "Import Project...", "Import Data..."}) {
            String shown = EditorGlobals.localize(text);
            assertEquals("Start action " + shown, 1, (int)GuiApp.ui(() -> GuiApp.visibleActors(a -> a instanceof WelcomeActionButton
                    && shown.contentEquals(((WelcomeActionButton)a).getText())).size()));
        }
        for (String gone : new String[]{"Tips", "News", "Learn", "Changelog"})
            assertNull("no " + gone + " section", GuiApp.label(gone));
        assertFalse("wide layout", GuiApp.ui(welcome::isNarrowLayout));
        GuiApp.screenshot("welcome");
        assertTrue("recent file listed", GuiApp.ui(() -> !GuiApp.visibleActors(a -> a instanceof Label
                && ((Label)a).getText().toString().contains("Sample Character")).isEmpty()));

        // Narrow: the actions move into a row above the recent list.
        GuiApp.ui(() -> {
            welcome.setFillParent(false);
            welcome.setSize(640.0f, EditorGlobals.stage.getHeight());
            welcome.validate();
            return null;
        });
        GuiApp.settle();
        try {
            assertTrue("narrow layout", GuiApp.ui(welcome::isNarrowLayout));
            Actor first = GuiApp.ui(() -> GuiApp.visibleActors(a -> a instanceof WelcomeActionButton).get(0));
            Actor last = GuiApp.ui(() -> {
                java.util.List<Actor> all = GuiApp.visibleActors(a -> a instanceof WelcomeActionButton);
                return all.get(all.size() - 1);
            });
            assertTrue("actions in one row", Math.abs(GuiApp.center(first).y - GuiApp.center(last).y) <= 1.0f);
            assertTrue("actions above the recent list", GuiApp.center(first).y < GuiApp.center(welcome.welcomeRecentProjectsPanel).y);
            GuiApp.screenshot("welcome-narrow");
        } finally {
            GuiApp.ui(() -> {
                welcome.setFillParent(true);
                welcome.invalidateHierarchy();
                return null;
            });
            GuiApp.settle();
        }
        assertFalse("wide again", GuiApp.ui(welcome::isNarrowLayout));
    }

    @Test(timeout = 60000)
    public void cShowAtStartupCheckbox() throws Exception {
        show();
        boolean showAtStartupWas = GuiApp.ui(() -> EditorGlobals.advancedPrefs.showWelcome);
        Cleanup.run(WelcomeGuiTest::showAtStartupCheckbox, () -> GuiApp.ui(() -> {
            EditorGlobals.advancedPrefs.showWelcome = showAtStartupWas;
            return null;
        }));
    }

    private static void showAtStartupCheckbox() {
        assertTrue("on by default", GuiApp.ui(() -> EditorGlobals.advancedPrefs.showWelcome));
        GuiApp.clickButton("Show at startup");
        assertFalse("turned off", GuiApp.ui(() -> EditorGlobals.advancedPrefs.showWelcome));
        GuiApp.clickButton("Show at startup");
        assertTrue("turned on again", GuiApp.ui(() -> EditorGlobals.advancedPrefs.showWelcome));
    }

    @Test(timeout = 60000)
    public void dNewProjectActionClosesTheScreen() {
        WelcomeScreen welcome = show();
        String text = EditorGlobals.localize("New Project#startcaps");
        Actor action = GuiApp.ui(() -> GuiApp.visibleActors(a -> a instanceof WelcomeActionButton
                && text.contentEquals(((WelcomeActionButton)a).getText())).get(0));
        // Earlier tests may leave unsaved changes; then the editor asks about them first.
        boolean unsaved = GuiApp.ui(() -> !org.rigflow.editor.undo.UndoManager.isClean());
        GuiApp.click(action);
        GuiApp.waitFor("the welcome screen to close", 10000, () -> !welcome.showing);
        if (unsaved)
            GuiApp.clickButton("Discard Changes");
        GuiApp.waitFor("no dialog left open", 10000, () -> EditorGlobals.ui.getTopDialog() == null);
    }

    @Test(timeout = 60000)
    public void eTypingInTheFilterAndEscapeClosesIt() {
        WelcomeScreen welcome = show();
        org.rigflow.editor.ui.widget.EditorTextField field = GuiApp.ui(() -> welcome.welcomeRecentProjectsPanel.fileBrowser.textField);
        GuiApp.click(field);
        GuiApp.type("ab");
        assertEquals("filter text", "ab", GuiApp.ui(() -> field.getText()));
        GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
        assertEquals("backspace", "a", GuiApp.ui(() -> field.getText()));
        GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
        GuiApp.waitFor("the welcome screen to close", 10000, () -> !welcome.showing);
    }

    @Test(timeout = 60000)
    public void fTopMenuBarDisabledOnWelcomeAndTogglesCleanlyInEditor() throws Exception {
        WelcomeScreen welcome = show();
        org.rigflow.editor.ui.titlebar.StudioMenuBar menuBar = GuiApp.ui(() -> EditorGlobals.ui.titleBarPanel.studioMenuBar);
        com.badlogic.gdx.scenes.scene2d.ui.TextButton fileBtn = (com.badlogic.gdx.scenes.scene2d.ui.TextButton) GuiApp.getField(menuBar, "fileButton");
        com.badlogic.gdx.scenes.scene2d.ui.TextButton editBtn = (com.badlogic.gdx.scenes.scene2d.ui.TextButton) GuiApp.getField(menuBar, "editButton");
        com.badlogic.gdx.scenes.scene2d.ui.TextButton rigBtn = (com.badlogic.gdx.scenes.scene2d.ui.TextButton) GuiApp.getField(menuBar, "rigButton");
        com.badlogic.gdx.scenes.scene2d.ui.TextButton viewBtn = (com.badlogic.gdx.scenes.scene2d.ui.TextButton) GuiApp.getField(menuBar, "viewButton");

        // 1. On Welcome screen: File/Edit/Rig/View are disabled and clicking them must not leave checked highlights or open menus.
        assertTrue("file disabled on welcome", GuiApp.ui(fileBtn::isDisabled));
        assertTrue("view disabled on welcome", GuiApp.ui(viewBtn::isDisabled));
        GuiApp.click(fileBtn);
        GuiApp.click(editBtn);
        GuiApp.click(rigBtn);
        GuiApp.click(viewBtn);
        assertFalse("menu bar stays closed on welcome", GuiApp.ui(menuBar::isMenuOpen));
        assertFalse("file not stuck checked on welcome", GuiApp.ui(fileBtn::isChecked));
        assertFalse("edit not stuck checked on welcome", GuiApp.ui(editBtn::isChecked));
        assertFalse("rig not stuck checked on welcome", GuiApp.ui(rigBtn::isChecked));
        assertFalse("view not stuck checked on welcome", GuiApp.ui(viewBtn::isChecked));

        // 2. Close Welcome screen and verify toggle open/close by clicking the same menu button again.
        GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
        GuiApp.waitFor("the welcome screen to close", 10000, () -> !welcome.showing && welcome.getStage() == null);
        GuiApp.settle();
        assertFalse("view enabled in editor", GuiApp.ui(viewBtn::isDisabled));

        GuiApp.click(viewBtn);
        assertTrue("view menu opens on first click", GuiApp.ui(menuBar::isMenuOpen));
        assertTrue("view button checked while open", GuiApp.ui(viewBtn::isChecked));

        // Clicking View a second time must close the dropdown and clear the checked state.
        GuiApp.click(viewBtn);
        assertFalse("view menu closes on second click", GuiApp.ui(menuBar::isMenuOpen));
        assertFalse("view button unchecked after closing", GuiApp.ui(viewBtn::isChecked));

        // Opening File, switching to Edit on hover, then dismissing with Escape.
        GuiApp.click(fileBtn);
        assertTrue("file menu opens", GuiApp.ui(menuBar::isMenuOpen));
        assertTrue("file checked", GuiApp.ui(fileBtn::isChecked));
        com.badlogic.gdx.math.Vector2 editCenter = GuiApp.center(editBtn);
        GuiApp.moveTo(editCenter.x, editCenter.y);
        GuiApp.settle();
        assertTrue("edit checked after hover switch", GuiApp.ui(editBtn::isChecked));
        assertFalse("file unchecked after hover switch", GuiApp.ui(fileBtn::isChecked));
        GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0);
        GuiApp.settle();
        assertFalse("menu closes on Escape", GuiApp.ui(menuBar::isMenuOpen));
        assertFalse("edit unchecked after Escape", GuiApp.ui(editBtn::isChecked));
    }
}
