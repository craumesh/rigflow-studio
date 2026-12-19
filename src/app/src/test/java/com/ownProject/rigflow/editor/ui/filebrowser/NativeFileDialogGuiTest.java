package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.importer.ImportDataDialog;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.Win32;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The native Windows file dialog (LWJGL nfd, 64-bit Java) behind the Import Data dialog's browse button: cancelling it, then
 * choosing a file in it, and importing that file into a new project.
 * <p>
 * The dialog is modal and runs on the editor's render thread, so while it is open the test must not wait on that
 * thread ({@code GuiApp.ui}, {@code settle}); it finds the dialog and fills it in through user32 instead
 * ({@link Win32}), from the test thread. The dialog shows on the desktop for a moment even though the editor's own
 * window is hidden.
 */
public class NativeFileDialogGuiTest {
    private static final String JSON = "{ \"skeleton\": { \"hash\": \"test\", \"width\": 100, \"height\": 100, \"images\": \"\" },\n"
            + "\"bones\": [ { \"name\": \"root\" }, { \"name\": \"arm\", \"parent\": \"root\", \"length\": 40 } ] }\n";

    /** Clicks the browse button without waiting for frames afterwards (the native dialog blocks them). */
    private static void pressBrowse(Actor browse) {
        // The previous native dialog's dimmer blocks all input until it has faded out.
        GuiApp.waitFor("the dimmer of the last dialog to go", 10000, () -> GuiApp.visibleActors(
                a -> a instanceof com.ownProject.rigflow.editor.ui.dialog.NativeFileDialogOverlay).isEmpty());
        Vector2 at = GuiApp.center(browse);
        GuiApp.moveTo(at.x, at.y);
        GuiApp.settle();
        GuiApp.mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        GuiApp.settle();
        GuiApp.mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, false);
    }

    /** Native dialog overlays on the stage whose dialog has not returned yet (it may still be about to open). */
    private static int pendingOverlays() throws ReflectiveOperationException {
        int pending = 0;
        for (Actor a : GuiApp.visibleActors(a -> a instanceof com.ownProject.rigflow.editor.ui.dialog.NativeFileDialogOverlay))
            if (!(Boolean)GuiApp.getField(a, "isDialogClosed")) pending++;
        return pending;
    }

    interface Step {
        void run() throws Exception;
    }

    /** How many native dialogs the last cleanup closed (it throws the test's failure, so this is not its return value). */
    private static volatile int lastCleanupClosed;

    /**
     * Closes every native dialog of this process while the editor-side cleanup runs and until no overlay waits for a
     * dialog any more: a dialog the editor shows only later (its overlay posts it to the next frame, then to the AWT
     * queue) would otherwise block the render thread during the next tests and stay on the user's screen. A dialog
     * without Cancel (the save dialog's "replace?" question) is closed with its last button. A failure of this cleanup
     * is attached to the test's own failure instead of replacing it.
     */

    private static void closeNativeDialogs(Throwable failure, Step editorCleanup) throws Exception {
        java.util.concurrent.atomic.AtomicBoolean cleaning = new java.util.concurrent.atomic.AtomicBoolean(true);
        java.util.concurrent.atomic.AtomicReference<Throwable> closerError = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicInteger closed = new java.util.concurrent.atomic.AtomicInteger();
        Thread closer = new Thread(() -> {
            while (cleaning.get()) {
                try {
                    int open = Win32.ownDialogs().size();
                    if (open > 0) {
                        Win32.closeOwnDialogs(10000);
                        closed.addAndGet(open);
                    }
                    closerError.set(null);
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    return;
                } catch (Throwable t) {
                    closerError.set(t); // tried again next round; reported below if a dialog is still open at the end
                }
            }
        }, "native-dialog-closer");
        closer.setDaemon(true);
        closer.start();
        try {
            editorCleanup.run();
            // As long as the test itself waits for a native dialog to appear (Win32.waitForOwnDialog(20000)).
            GuiApp.waitFor("no native dialog overlay waiting for its dialog", 20000, () -> pendingOverlays() == 0);
            GuiApp.settle();
        } catch (Throwable t) {
            failure = combine(failure, t);
        } finally {
            cleaning.set(false);
            closer.join(15000);
            lastCleanupClosed = closed.get();
        }
        if (!Win32.ownDialogs().isEmpty()) {
            AssertionError left = new AssertionError("native dialogs still open after the cleanup\n" + Win32.describeOwnTopWindows());
            if (closerError.get() != null) left.initCause(closerError.get());
            failure = combine(failure, left);
        }
        if (failure instanceof Exception) throw (Exception)failure;
        if (failure instanceof Error) throw (Error)failure;
        if (failure != null) throw new RuntimeException(failure);
    }

    private static Throwable combine(Throwable first, Throwable next) {
        if (first == null) return next;
        first.addSuppressed(next);
        return first;
    }

    private static boolean sameFilePath(String actualPath, File expected) {
        if (actualPath == null || actualPath.isEmpty() || expected == null) return false;
        File actual = new File(actualPath);
        try {
            if (actual.exists() && expected.exists()) return Files.isSameFile(actual.toPath(), expected.toPath());
        } catch (java.io.IOException ignored) {
        }
        String normActual = canonicalOrNormalized(actual);
        String normExpected = canonicalOrNormalized(expected);
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows")
                ? normActual.equalsIgnoreCase(normExpected) : normActual.equals(normExpected);
    }

    private static String canonicalOrNormalized(File file) {
        try {
            if (file.exists()) return file.toPath().toRealPath().toString();
            File parent = file.getAbsoluteFile().getParentFile();
            if (parent != null && parent.exists()) return parent.toPath().toRealPath().resolve(file.getName()).toString();
        } catch (java.io.IOException ignored) {
        }
        try {
            return file.getCanonicalPath();
        } catch (java.io.IOException e) {
            return file.getAbsolutePath();
        }
    }

    /** nfd has no title parameter; the editor sets its title on the dialog window just after it appears. */
    private static void assertDialogTitle(long dialog, String expected) throws InterruptedException {
        for (long end = System.currentTimeMillis() + 3000; !expected.equals(Win32.title(dialog)) && System.currentTimeMillis() < end; ) Thread.sleep(50);
        assertEquals("dialog title", expected, Win32.title(dialog));
    }

    @Test(timeout = 300000)
    public void browseCancelThenChooseAFile() throws Exception {
        if (!"windows".equals(System.getProperty("os.name").toLowerCase().split(" ")[0]))
            throw new com.ownProject.rigflow.test.TestRunner.SkipException("the native dialog is Windows only");
        GuiApp.startEditing();
        assertTrue("the Windows dialog backend is nfd", GuiApp.ui(() -> EditorGlobals.ui.xFileDialog.backend instanceof NfdFileDialog));
        GuiApp.newProject();
        File file = new File(Files.createTempDirectory("rigflow-native").toFile(), "picked.json");
        Files.write(file.toPath(), JSON.getBytes(StandardCharsets.UTF_8));
        assertTrue("project unchanged (new project)", GuiApp.ui(com.ownProject.rigflow.editor.undo.UndoManager::isClean));

        Throwable failure = null;
        try {
            importThroughTheNativeDialog(file);
        } catch (Throwable t) {
            failure = t;
        }
        // Leave no native dialog behind for the next test, also one the editor shows only later.
        closeNativeDialogs(failure, () -> {
            GuiApp.ui(() -> {
                for (int i = 0; i < 5 && EditorGlobals.ui.getTopDialog() != null; i++) EditorGlobals.ui.getTopDialog().hide(null);
                return null;
            });
            GuiApp.settle();
            com.ownProject.rigflow.test.GuiProjectFixture.forgetRecent(com.ownProject.rigflow.editor.files.RecentPathType.importDataFile, false, file);
            com.ownProject.rigflow.test.TestFixtures.deleteRecursively(file.getParentFile());
        });
    }

    private static void importThroughTheNativeDialog(File file) throws Exception {
        GuiApp.menuItem("Import Data...");
        GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog
                && !EditorGlobals.ui.getTopDialog().hasActions());
        ImportDataDialog dialog = (ImportDataDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        if (!GuiApp.ui(dialog.fileRadio::isChecked)) GuiApp.click(dialog.fileRadio);
        // Clear the path (an earlier import may have left its file there).
        GuiApp.replaceText(dialog.filePathField, "");
        GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
        assertEquals("cleared path", "", GuiApp.ui(() -> dialog.filePathField.getText()));
        ImageButton browse = browseButtonOf(dialog);
        assertNotNull("the browse button", browse);
        assertTrue("project unchanged (import dialog open)", GuiApp.ui(com.ownProject.rigflow.editor.undo.UndoManager::isClean));

        // 1. Cancel: the path stays empty.
        pressBrowse(browse);
        long native1 = Win32.waitForOwnDialog(20000);
        assertTrue("a file dialog: " + Win32.title(native1), Win32.dialogItem(native1, Win32.FILE_NAME_COMBO) != 0);
        // The title is the browser title ImportDataBrowseListener gives the FileBrowseDialog (FileBrowserNativeDialog passes it on to nfd).
        assertDialogTitle(native1, "JSON or binary file");
        Win32.clickButton(native1, Win32.IDCANCEL);
        Win32.waitUntilClosed(native1, 10000);
        GuiApp.waitFor("the cancelled dialog's callback", 10000, () -> pendingOverlays() == 0);
        GuiApp.settle();
        assertEquals("path after cancel", "", GuiApp.ui(() -> dialog.filePathField.getText()));
        assertTrue("project unchanged (after cancel)", GuiApp.ui(com.ownProject.rigflow.editor.undo.UndoManager::isClean));

        // 2. Type the file's full path into the file name box and press Open.
        pressBrowse(browse);
        long native2 = Win32.waitForOwnDialog(20000);
        // The dialog fills in its controls just after the window appears.
        long nameBox = 0;
        for (long end = System.currentTimeMillis() + 10000; nameBox == 0 && System.currentTimeMillis() < end; Thread.sleep(100)) {
            long combo = Win32.dialogItem(native2, Win32.FILE_NAME_COMBO);
            nameBox = combo != 0 ? Win32.findDescendant(combo, "Edit") : 0;
        }
        assertTrue("the file name box in " + Win32.describe(native2, 6), nameBox != 0);
        assertDialogTitle(native2, "JSON or binary file");
        Win32.setText(nameBox, file.getAbsolutePath());
        assertEquals("typed name", file.getAbsolutePath(), Win32.text(nameBox));
        Win32.clickButton(native2, Win32.IDOK);
        Win32.waitUntilClosed(native2, 10000);
        GuiApp.waitFor("the chosen path", 10000, () -> sameFilePath(dialog.filePathField.getText(), file));
        assertEquals("skeleton name from the file", "picked", GuiApp.ui(() -> dialog.skeletonNameField.getText()));
        // The chosen path is remembered in the project's recent paths, so the project now counts as modified.
        assertFalse("project marked modified by the remembered path", GuiApp.ui(com.ownProject.rigflow.editor.undo.UndoManager::isClean));

        // The chosen file imports.
        // "New project" is checked, so the editor first asks about the current project's changes.
        GuiApp.clickButton("Import");
        GuiApp.waitFor("the unsaved changes question", 10000, () -> GuiApp.button("Discard Changes") != null);
        GuiApp.clickButton("Discard Changes");
        GuiApp.waitFor("the imported skeleton", 60000, () -> !EditorGlobals.ui.isDialogOpen()
                && "picked".equals(((SkeletonModel)EditorGlobals.editor.project.skeletons.peek()).name));
        assertEquals("bones", 2L, (long)GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.peek()).bones.size));
    }

    private static javax.swing.JFileChooser findChooser(java.awt.Container c) {
        for (java.awt.Component child : c.getComponents()) {
            if (child instanceof javax.swing.JFileChooser) return (javax.swing.JFileChooser)child;
            if (child instanceof java.awt.Container) {
                javax.swing.JFileChooser inner = findChooser((java.awt.Container)child);
                if (inner != null) return inner;
            }
        }
        return null;
    }

    private static javax.swing.JFileChooser visibleChooser() {
        for (java.awt.Window w : java.awt.Window.getWindows())
            if (w.isVisible()) {
                javax.swing.JFileChooser chooser = findChooser(w);
                if (chooser != null) return chooser;
            }
        return null;
    }

    /**
     * The cleanup after a failure: a test that fails right after pressing Browse, before the native dialog is up. The
     * dialog opens during the cleanup; the cleanup closes it, waits for its overlay, keeps the test's own failure and
     * leaves the editor responsive.
     */
    @Test(timeout = 300000)
    public void cleanupClosesADialogThatOpensAfterAFailure() throws Exception {
        if (!"windows".equals(System.getProperty("os.name").toLowerCase().split(" ")[0]))
            throw new com.ownProject.rigflow.test.TestRunner.SkipException("the native dialog is Windows only");
        GuiApp.startEditing();
        GuiApp.newProject();
        GuiApp.menuItem("Import Data...");
        GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog
                && !EditorGlobals.ui.getTopDialog().hasActions());
        ImportDataDialog dialog = (ImportDataDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        if (!GuiApp.ui(dialog.fileRadio::isChecked)) GuiApp.click(dialog.fileRadio);
        ImageButton browse = browseButtonOf(dialog);
        assertNotNull("the browse button", browse);
        assertTrue("no native dialog before the click", Win32.ownDialogs().isEmpty());

        AssertionError planned = new AssertionError("planned failure right after pressing Browse");
        pressBrowse(browse);
        Throwable thrown = null;
        try {
            closeNativeDialogs(planned, () -> {
                GuiApp.ui(() -> {
                    for (int i = 0; i < 5 && EditorGlobals.ui.getTopDialog() != null; i++) EditorGlobals.ui.getTopDialog().hide(null);
                    return null;
                });
                GuiApp.settle();
            });
        } catch (Throwable t) {
            thrown = t;
        }
        assertTrue("the test's own failure comes out of the cleanup: " + thrown, thrown == planned);
        assertTrue("the dialog opened during the cleanup and was closed by it (closed " + lastCleanupClosed + ")", lastCleanupClosed >= 1);
        assertEquals("cleanup failures attached to it: " + java.util.Arrays.toString(planned.getSuppressed()), 0L, (long)planned.getSuppressed().length);
        assertTrue("no native dialog open\n" + Win32.describeOwnTopWindows(), Win32.ownDialogs().isEmpty());
        assertEquals("overlays still waiting for a dialog", 0L, (long)GuiApp.ui(NativeFileDialogGuiTest::pendingOverlays));
        assertTrue("the editor still answers and shows no dialog", GuiApp.ui(() -> EditorGlobals.ui.getTopDialog() == null));
    }

    private static ImageButton browseButtonOf(ImportDataDialog dialog) {
        return GuiApp.ui(() -> {
            for (Actor a : GuiApp.visibleActors(a -> a.isDescendantOf(dialog)))
                for (EventListener l : a.getListeners())
                    if (l.getClass().getSimpleName().equals("ImportDataBrowseListener")) return GuiApp.getField(l, "browseButton");
            return null;
        });
    }

    /**
     * The folder picker (nfd): the "+" of the welcome screen's Recent folders opens it; the folder typed into it and
     * confirmed becomes a favorite in the list.
     */
    @Test(timeout = 300000)
    public void pickAFavoriteFolder() throws Exception {
        if (!"windows".equals(System.getProperty("os.name").toLowerCase().split(" ")[0]))
            throw new com.ownProject.rigflow.test.TestRunner.SkipException("the native dialog is Windows only");
        GuiApp.startEditing();
        File folder = Files.createTempDirectory("rigflow-favorite").toFile();
        com.ownProject.rigflow.editor.welcome.WelcomeScreen welcome = GuiApp.ui(() -> EditorGlobals.ui.welcomeScreen);
        GuiApp.ui(() -> {
            welcome.showWelcome();
            com.badlogic.gdx.Gdx.graphics.requestRendering(); // as the click that does this in the editor (its animation runs in frames)
            return null;
        });
        // Wait for the opening animation (it scales the screen) so the button is where it will stay.
        try {
            GuiApp.waitFor("the welcome screen", 10000, () -> welcome.showing && welcome.getStage() != null && welcome.getActions().size == 0);
        } catch (AssertionError notShown) {
            // Diagnostic output if welcome screen is still busy: say what the welcome screen was doing.
            throw new AssertionError(notShown.getMessage() + "\n" + GuiApp.ui(() -> "showing " + welcome.showing + ", on stage "
                    + (welcome.getStage() != null) + ", actions " + welcome.getActions() + ", visible " + welcome.isVisible()
                    + ", top dialog " + EditorGlobals.ui.getTopDialog() + ", dialog open " + EditorGlobals.ui.isDialogOpen()), notShown);
        }
        GuiApp.settle();
        Throwable failure = null;
        try {
            FileBrowser browser = GuiApp.ui(() -> GuiApp.getField(welcome.welcomeRecentProjectsPanel, "fileBrowser"));
            ImageButton add = GuiApp.ui(() -> GuiApp.getField(browser, "addFavoriteButton"));
            pressBrowse(add);
            long dialog = Win32.waitForOwnDialog(20000);
            long nameBox = 0;
            for (long end = System.currentTimeMillis() + 10000; nameBox == 0 && System.currentTimeMillis() < end; Thread.sleep(100)) {
                // The folder picker's name box is a plain Edit (the file dialog's sits in a combo box).
                nameBox = Win32.findDescendant(dialog, "Edit");
            }
            assertTrue("the folder box in " + Win32.describe(dialog, 6), nameBox != 0);
            assertDialogTitle(dialog, "Add Favorite Folder");
            Win32.setText(nameBox, folder.getAbsolutePath());
            // Select Folder with a typed path first takes the picker into that folder; pressed again it picks it.
            boolean closed = false;
            for (int press = 0; press < 3 && !closed; press++) {
                Win32.clickButton(dialog, Win32.IDOK);
                try {
                    Win32.waitUntilClosed(dialog, 3000);
                    closed = true;
                } catch (AssertionError stillOpen) {
                }
            }
            assertTrue("the folder picker closed", closed);
            GuiApp.waitFor("the folder in the recent folders", 10000, () -> GuiApp.label(folder.getName()) != null);
        } catch (Throwable t) {
            failure = t;
        }
        // Leave no native dialog behind for the next test, also one the editor shows only later.
        closeNativeDialogs(failure, () -> {
            GuiApp.ui(() -> {
                welcome.hideWelcome(false, null);
                com.badlogic.gdx.Gdx.graphics.requestRendering(); // as the click that does this in the editor (its animation runs in frames)
                return null;
            });
            GuiApp.waitFor("the welcome screen to close", 10000, () -> !welcome.showing);
            com.ownProject.rigflow.test.GuiProjectFixture.forgetRecent(com.ownProject.rigflow.editor.files.RecentPathType.dirs, true, folder);
            com.ownProject.rigflow.test.TestFixtures.deleteRecursively(folder);
        });
    }

    /**
     * The save dialog (nfd): Save Project As, Browse, a new file name typed into the dialog and Save. The project is
     * written there (the .rigflow extension added) and becomes the open project.
     */
    @Test(timeout = 300000)
    public void saveProjectAsThroughTheSaveDialog() throws Exception {
        if (!"windows".equals(System.getProperty("os.name").toLowerCase().split(" ")[0]))
            throw new com.ownProject.rigflow.test.TestRunner.SkipException("the native dialog is Windows only");
        GuiApp.startEditing();
        GuiApp.newProject();
        File folder = Files.createTempDirectory("rigflow-save").toFile();
        // A recent project, so Save As first shows the editor's own browse dialog (with nothing recent it would open the
        // native dialog at once, while the test is still waiting on the render thread).
        File recent = new File(folder, "recent.rigflow");
        Files.write(recent.toPath(), new byte[]{0});
        GuiApp.ui(() -> {
            com.ownProject.rigflow.editor.utils.RecentPaths.addRecentPath(com.ownProject.rigflow.editor.files.RecentPathType.projectFile, false,
                    recent.getAbsolutePath(), false);
            return null;
        });
        File target = new File(folder, "saved by dialog");
        File expected = new File(folder, "saved by dialog.rigflow");
        Throwable failure = null;
        try {
            GuiApp.menuItem("Save Project As...");
            GuiApp.waitFor("the save browse dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof FileBrowseDialog
                    && !EditorGlobals.ui.getTopDialog().hasActions());
            pressBrowse(GuiApp.button("Browse"));
            long dialog = Win32.waitForOwnDialog(20000);
            long nameBox = 0;
            for (long end = System.currentTimeMillis() + 10000; nameBox == 0 && System.currentTimeMillis() < end; Thread.sleep(100)) {
                // The save dialog's file name box sits in the DirectUI panel (no control ID): the dialog's first Edit.
                nameBox = Win32.findDescendant(dialog, "Edit");
            }
            assertTrue("the file name box in " + Win32.describe(dialog, 6), nameBox != 0);
            assertDialogTitle(dialog, "Save Project");
            // Typed, not set: the save dialog ignores WM_SETTEXT and would save under its default name ("recent").
            Win32.typeText(nameBox, target.getAbsolutePath());
            assertEquals("typed name", target.getAbsolutePath(), Win32.text(nameBox));
            Win32.clickButton(dialog, Win32.IDOK);
            Win32.waitUntilClosed(dialog, 10000);
            GuiApp.waitFor("the project saved to " + expected, 30000, () -> expected.isFile() && expected.length() > 0
                    && sameFilePath(EditorGlobals.editor.project.filePath, expected));
            assertTrue("saved project counts as unchanged", GuiApp.ui(com.ownProject.rigflow.editor.undo.UndoManager::isClean));
            assertNotNull("the saved file loads as a project", GuiApp.ui(() ->
                    EditorGlobals.editor.projectIO.loadProject(new com.badlogic.gdx.files.FileHandle(expected))));
        } catch (Throwable t) {
            failure = t;
        }
        // Leave no native dialog behind for the next test, also one the editor shows only later.
        closeNativeDialogs(failure, () -> {
            GuiApp.ui(() -> {
                if (EditorGlobals.ui.getTopDialog() instanceof FileBrowseDialog) EditorGlobals.ui.getTopDialog().hide();
                return null;
            });
            GuiApp.settle();
            com.ownProject.rigflow.test.TestFixtures.deleteRecursively(folder);
        });
    }

    /**
     * The Java backends macOS and Linux use, run here on Windows (their OS-specific parts, the macOS sheet and the
     * GTK dialog, need those systems): the Linux one opens AWT's FileDialog for files and Swing's JFileChooser for
     * folders. The test swaps it in for the Windows backend.
     */
    @Test(timeout = 300000)
    public void linuxBackendFileAndFolder() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        File dir = Files.createTempDirectory("rigflow-backend").toFile();
        File file = new File(dir, "awt.json");
        Files.write(file.toPath(), JSON.getBytes(StandardCharsets.UTF_8));
        File folder = new File(dir, "skeletons");
        assertTrue("folder", folder.mkdir());
        net.tomahawk.XFileDialog xfd = GuiApp.ui(() -> EditorGlobals.ui.xFileDialog);
        FileDialogBackend windowsBackend = GuiApp.ui(() -> xfd.backend);
        GuiApp.ui(() -> xfd.backend = new AwtSwingFileDialogBackend());
        Throwable failure = null;
        try {
            GuiApp.menuItem("Import Data...");
            GuiApp.waitFor("the import dialog", 10000, () -> EditorGlobals.ui.getTopDialog() instanceof ImportDataDialog
                    && !EditorGlobals.ui.getTopDialog().hasActions());
            ImportDataDialog dialog = (ImportDataDialog)GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
            ImageButton browse = browseButtonOf(dialog);
            assertNotNull("the browse button", browse);

            // A file: AWT's FileDialog (on Windows a common file dialog, driven like the native one).
            if (!GuiApp.ui(dialog.fileRadio::isChecked)) GuiApp.click(dialog.fileRadio);
            GuiApp.replaceText(dialog.filePathField, "");
            GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
            pressBrowse(browse);
            long awt = Win32.waitForOwnDialog(20000);
            long nameBox = 0;
            for (long end = System.currentTimeMillis() + 10000; nameBox == 0 && System.currentTimeMillis() < end; Thread.sleep(100)) {
                long combo = Win32.dialogItem(awt, Win32.FILE_NAME_COMBO);
                nameBox = combo != 0 ? Win32.findDescendant(combo, "Edit") : Win32.dialogItem(awt, 0x0480);
            }
            assertTrue("the file name box in " + Win32.describe(awt, 4), nameBox != 0);
            String prefilled = Win32.text(nameBox);
            Win32.setText(nameBox, file.getAbsolutePath());
            Win32.clickButton(awt, Win32.IDOK);
            Win32.waitUntilClosed(awt, 10000);
            GuiApp.waitFor("the chosen file (the name box had \"" + prefilled + "\")", 10000,
                    () -> sameFilePath(dialog.filePathField.getText(), file));

            // A folder: Swing's JFileChooser.
            GuiApp.click(dialog.folderRadio);
            GuiApp.waitFor("folder mode", 5000, () -> dialog.folderRadio.isChecked());
            GuiApp.replaceText(dialog.folderPathField, "");
            GuiApp.key(GLFW.GLFW_KEY_BACKSPACE, 0);
            pressBrowse(browse);
            long end = System.currentTimeMillis() + 20000;
            while (visibleChooser() == null) {
                if (System.currentTimeMillis() > end) throw new AssertionError("no JFileChooser appeared");
                Thread.sleep(100);
            }
            javax.swing.JFileChooser chooser = visibleChooser();
            assertEquals("folders only", (long)javax.swing.JFileChooser.DIRECTORIES_ONLY, (long)chooser.getFileSelectionMode());
            GuiApp.ui(() -> {
                chooser.setSelectedFile(folder);
                chooser.approveSelection();
                return null;
            });
            GuiApp.waitFor("the chosen folder", 10000, () -> sameFilePath(dialog.folderPathField.getText(), folder));
        } catch (Throwable t) {
            failure = t;
        }
        // Leave no native dialog behind for the next test, also one the editor shows only later.
        closeNativeDialogs(failure, () -> {
            GuiApp.ui(() -> xfd.backend = windowsBackend);
            GuiApp.ui(() -> {
                javax.swing.JFileChooser left = visibleChooser();
                if (left != null) left.cancelSelection();
                for (int i = 0; i < 5 && EditorGlobals.ui.getTopDialog() != null; i++) EditorGlobals.ui.getTopDialog().hide(null);
                return null;
            });
            GuiApp.settle();
            com.ownProject.rigflow.test.TestFixtures.deleteRecursively(dir);
        });
    }
}
