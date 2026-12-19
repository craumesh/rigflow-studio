package org.rigflow.editor.integration;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.hotkey.HotkeyManager;
import org.rigflow.editor.hotkey.HotkeyTooltip;
import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.test.Cleanup;
import org.rigflow.test.GuiApp;
import org.rigflow.test.Test;
import org.rigflow.test.TestRunner;
import org.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.rigflow.test.Assert.*;

/**
 * Verifies Korean packer output and legacy-encoded hotkey tooltips in the real editor:
 * <ul>
 * <li>the packer's debug log and error dialogs show Korean paths when System.out is a UTF-8 stream, as the launcher
 * makes it (LauncherErrorHandler.install); TexturePackingService encodes the packer output with prevOut.charset() and
 * decodes the dialog text with it</li>
 * <li>a hotkeys.txt saved in a legacy system charset (MS949) with a quoted non-ASCII key is read through
 * the same constructor the editor starts with, and the shortcut shows in a hotkey tooltip</li>
 * </ul>
 * Each case saves a screenshot to build/screenshots/locale-hotkey-*.png and checks the text the dialog or tooltip holds.
 */
public class LocaleAndHotkeyScreensGuiTest {
    private static final String KOREAN = "팔_왼쪽";

    /** System.out/err as the launcher sets them: a UTF-8 PrintStream over the previous stream. Returns what restores them. */
    private static Runnable launcherLikeOutput() {
        PrintStream out = System.out, err = System.err;
        System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
        return () -> {
            System.setOut(out);
            System.setErr(err);
        };
    }

    private static void writeImage(File file, Color color) throws Exception {
        BufferedImage image = new BufferedImage(24, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, 24, 16);
        g.dispose();
        assertTrue("write " + file, ImageIO.write(image, "png", file));
    }

    /** Packs input into output with the Texture Packer dialog, as a user does. */
    private static void pack(File input, File output, String packName) {
        GuiApp.menuItem("Texture Packer...");
        GuiApp.waitFor("the packer dialog", 10000, () -> EditorGlobals.ui.getTopDialog() != null
                && EditorGlobals.ui.getTopDialog().getClass().getSimpleName().equals("TexturePackerDialog"));
        Actor dialog = GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "inputDirField")), input.getAbsolutePath());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "outputDirField")), output.getAbsolutePath());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "packNameField")), packName);
        GuiApp.clickButton("Pack");
    }

    /** Waits for a MessageDetailsDialog with this (English) title and returns it. */
    private static EditorDialog waitForDetails(String title) {
        GuiApp.waitFor("the \"" + title + "\" dialog", 120000, () -> {
            EditorDialog top = EditorGlobals.ui.getTopDialog();
            return top != null && top.getClass().getSimpleName().equals("MessageDetailsDialog")
                    && top.getTitleLabel().getText().toString().equals(EditorGlobals.localize(title));
        });
        GuiApp.settle();
        return GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
    }

    /** The text of every label under the actor. */
    private static String labels(Actor root) {
        return GuiApp.ui(() -> {
            StringBuilder text = new StringBuilder();
            collectLabels(root, text);
            return text.toString();
        });
    }

    private static void collectLabels(Actor actor, StringBuilder text) {
        if (actor instanceof Label) text.append(((Label)actor).getText()).append('\n');
        if (actor instanceof Group) for (Actor child : ((Group)actor).getChildren()) collectLabels(child, text);
    }

    /**
     * Closes the open dialogs (hide, so that a dialog without an OK button does not end the cleanup with a 10 s wait), also after a failed
     * check. At most 10 rounds; a dialog still open after them is reported as a failure of the cleanup.
     */
    private static void closeDialogs() {
        for (int round = 0; round < 10 && GuiApp.ui(() -> EditorGlobals.ui.isDialogOpen()); round++) {
            GuiApp.ui(() -> {
                EditorDialog top = EditorGlobals.ui.getTopDialog();
                if (top != null) top.hide(null);
                return null;
            });
            GuiApp.settle();
        }
        assertFalse("a dialog is still open after the cleanup", GuiApp.ui(() -> EditorGlobals.ui.isDialogOpen()));
    }

    @Test(timeout = 300000)
    public void a_packingDebugLogShowsKoreanPaths() throws Exception {
        GuiApp.startEditing();
        File work = TestFixtures.tempDir("rigflow-screens-pack");
        Runnable restoreOutput = launcherLikeOutput();
        boolean debug = EditorGlobals.prefs.texturePacker.debug;
        Cleanup.run(() -> {
            File input = new File(work, "입력"), output = new File(work, "출력_" + KOREAN);
            assertTrue("folders", input.mkdirs() && output.mkdirs());
            writeImage(new File(input, KOREAN + ".png"), Color.RED);
            writeImage(new File(input, "오른쪽.png"), Color.BLUE);
            EditorGlobals.prefs.texturePacker.debug = true;
            pack(input, output, "스프라이트");
            EditorDialog dialog = waitForDetails("Packing Debug");
            File shot = GuiApp.screenshot("upgrade-packing-debug-log");
            String text = labels(dialog);
            System.out.println("  screenshot: " + shot.getAbsolutePath());
            String page = EditorGlobals.canonicalPath(new File(output, "스프라이트.png"));
            assertTrue("debug log dialog shows the Korean page path " + page + ":\n" + text, text.contains(page));
            assertFalse("debug log dialog has no replacement characters:\n" + text, text.contains("�"));
        }, LocaleAndHotkeyScreensGuiTest::closeDialogs, () -> EditorGlobals.prefs.texturePacker.debug = debug, restoreOutput::run,
                () -> TestFixtures.deleteRecursively(work));
    }

    @Test(timeout = 300000)
    public void b_packingErrorDialogShowsKoreanPath() throws Exception {
        GuiApp.startEditing();
        File work = TestFixtures.tempDir("rigflow-screens-pack-error");
        Runnable restoreOutput = launcherLikeOutput();
        Cleanup.run(() -> {
            File input = new File(work, "입력"), output = new File(work, "출력");
            assertTrue("folders", input.mkdirs() && output.mkdirs());
            writeImage(new File(input, KOREAN + ".png"), Color.RED);
            File broken = new File(input, "깨진_이미지.png");
            Files.write(broken.toPath(), "not an image\n".getBytes(StandardCharsets.UTF_8));
            pack(input, output, "sprites");
            EditorDialog dialog = waitForDetails("Error packing images");
            File shot = GuiApp.screenshot("upgrade-packing-error");
            String text = labels(dialog);
            System.out.println("  screenshot: " + shot.getAbsolutePath());
            assertTrue("error dialog names the broken image 깨진_이미지.png:\n" + text, text.contains("깨진_이미지.png"));
            assertFalse("error dialog has no replacement characters:\n" + text, text.contains("�"));
        }, LocaleAndHotkeyScreensGuiTest::closeDialogs, restoreOutput::run, () -> TestFixtures.deleteRecursively(work));
    }

    @Test(timeout = 300000)
    public void c_hotkeysSavedInTheSystemCharsetShowTheirKey() throws Exception {
        GuiApp.startEditing();
        Charset system = Charset.forName(System.getProperty("native.encoding"));
        char found = 0;
        for (char candidate : new char[]{'가', 'é', 'ü', 'ñ'}) {
            if (system.newEncoder().canEncode(candidate)) {
                found = candidate;
                break;
            }
        }
        if (found == 0) {
            throw new TestRunner.SkipException("native.encoding " + system.name() + " cannot encode any non-ASCII key");
        }
        final char key = found;
        try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(String.valueOf(key).getBytes(system)));
            throw new TestRunner.SkipException("the " + system.name() + " bytes of " + key + " are valid UTF-8, the fallback is not taken");
        } catch (CharacterCodingException expected) {
            // the legacy file is not UTF-8: HotkeyManager falls back to native.encoding
        }
        File userFile = EditorGlobals.getUserDataFile("hotkeys.txt");
        assertTrue("the editor wrote " + userFile, userFile.isFile());
        byte[] saved = Files.readAllBytes(userFile.toPath());
        HotkeyManager running = EditorGlobals.editor.hotkeyManager;
        Actor[] shown = new Actor[1];
        Cleanup.run(() -> {
            String text = new String(saved, StandardCharsets.UTF_8);
            List<String> lines = new ArrayList<>();
            boolean replaced = false;
            for (String line : text.split("\r?\n", -1)) {
                if (line.trim().startsWith("Settings:")) {
                    line = "Settings: F12, ctrl + '" + key + "'";
                    replaced = true;
                }
                lines.add(line);
            }
            assertTrue("hotkeys.txt has a Settings line:\n" + text, replaced);
            Files.write(userFile.toPath(), String.join(System.lineSeparator(), lines).getBytes(system));

            HotkeyManager loaded = GuiApp.ui(() -> new HotkeyManager());
            Array<String> shortcuts = GuiApp.ui(() -> loaded.getShortcuts("Settings"));
            System.out.println("  Settings shortcuts from the " + system.name() + " file: " + shortcuts);
            boolean hasKey = false;
            for (String s : shortcuts) hasKey |= s.indexOf(key) >= 0;
            assertTrue("the Settings shortcuts read from the " + system.name() + " file have " + key + ": " + shortcuts, hasKey);

            String tooltipText = GuiApp.ui(() -> {
                EditorGlobals.editor.hotkeyManager = loaded;
                HotkeyTooltip tooltip = new HotkeyTooltip(EditorGlobals.localize("Settings"), "Settings");
                Table table = GuiApp.getField(tooltip, "table");
                table.setPosition(40, EditorGlobals.stage.getHeight() / 2);
                EditorGlobals.stage.addActor(table);
                shown[0] = table;
                StringBuilder t = new StringBuilder();
                collectLabels(table, t);
                return t.toString();
            });
            GuiApp.settle();
            File shot = GuiApp.screenshot("upgrade-hotkey-tooltip");
            System.out.println("  screenshot: " + shot.getAbsolutePath());
            assertTrue("the hotkey tooltip shows " + key + ":\n" + tooltipText, tooltipText.indexOf(key) >= 0);
        }, () -> GuiApp.ui(() -> {
            if (shown[0] != null) shown[0].remove();
            EditorGlobals.editor.hotkeyManager = running;
            return null;
        }), () -> Files.write(userFile.toPath(), saved), GuiApp::settle);
    }
}
