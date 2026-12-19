package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.GuiProjectFixture.Backend;
import com.ownProject.rigflow.test.GuiProjectFixture.Recents;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies Save As with empty recent lists: when the recent file and folder lists are empty, FileBrowseDialog skips its own
 * window and opens the native file dialog at once (isAutoBrowse). The file chosen there goes to onNativeFileChosen,
 * which does nothing in that case, so Save As returns without saving. The native dialog's result also arrives on the AWT
 * event thread, so the work that follows has to be handed over to the render thread.
 * <p>
 * Wanted: with empty recent lists, Save As saves the project to the chosen file; and a file chosen in the native dialog of an
 * auto-browse dialog reaches onFileChosen, on the render thread, also when the native dialog's callback comes from another thread.
 * The native dialog is replaced by {@link GuiProjectFixture.Backend}.
 */
public class SaveAsEmptyRecentGuiTest {
    @Test(timeout = 300000)
    public void saveAsWithEmptyRecentListsSavesTheProject() throws Exception {
        GuiApp.startEditing();
        GuiProjectFixture.requireThrowawayUserData();
        GuiApp.newProject();
        File dir = TestFixtures.tempDir("rigflow-saveas-recent");
        File target = new File(dir, "m5b-saved.rigflow");
        try (Backend backend = GuiProjectFixture.installBackend(); Recents recents = GuiProjectFixture.emptyRecents()) {
            backend.answer = new FileHandle(target);
            GuiProjectFixture.edit("m5b-edited");
            GuiApp.ui(() -> {
                EditorGlobals.ui.mainMenu.saveProjectAsButton.toggle();
                return null;
            });
            GuiApp.waitFor("the native dialog", 20000, () -> backend.calls.get() > 0);
            String outcome = "saved";
            try {
                GuiApp.waitFor("the project to be saved", 15000, () -> target.isFile() && UndoManager.isClean() && !EditorGlobals.ui.isDialogOpen());
            } catch (AssertionError timedOut) {
                outcome = "not saved within 15 s: " + target.isFile() + " file, clean " + GuiApp.ui(UndoManager::isClean);
            }
            GuiApp.waitFor("the progress dialog to be gone", 10000, () -> GuiApp.visibleActors(a -> a instanceof com.ownProject.rigflow.editor.project.ProgressActionDialog).isEmpty());
            for (int i = 0; i < 12; i++) GuiApp.settle(); // frames for the toast to slide in (it stays for seconds)
            GuiApp.screenshot("audit-m5b-saved"); // for the screen check: toast and title bar right after the save
            assertEquals("Save As with empty recent lists, file chosen in the native dialog", "saved", outcome);
            assertEquals("the project's file path after Save As", target.getAbsolutePath(), GuiApp.ui(() -> EditorGlobals.editor.project.filePath));
        } finally {
            GuiApp.ui(() -> {
                for (int i = 0; i < 6 && EditorGlobals.ui.getTopDialog() != null; i++) EditorGlobals.ui.getTopDialog().hide(null);
                return null;
            });
            GuiApp.newProject();
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 300000)
    public void fileChosenFromAnotherThreadReachesOnFileChosenOnTheRenderThread() throws Exception {
        GuiApp.startEditing();
        GuiProjectFixture.requireThrowawayUserData();
        File dir = TestFixtures.tempDir("rigflow-saveas-recent");
        File chosen = new File(dir, "chosen.rigflow");
        AtomicInteger chosenCalls = new AtomicInteger();
        AtomicReference<Thread> chosenOn = new AtomicReference<>();
        try (Backend backend = GuiProjectFixture.installBackend(); Recents recents = GuiProjectFixture.emptyRecents()) {
            backend.answer = null; // the dialog opens the native dialog when it is created; this one is cancelled
            FileBrowseDialog dialog = GuiApp.ui(() -> new FileBrowseDialog("Save Project", null, "Rigflow Project", new String[]{"rigflow"},
                    RecentPathType.projectFile, null, false, false, null, false) {
                @Override
                protected FileHandle acceptFile(FileHandle file) {
                    return file;
                }

                @Override
                protected void onFileChosen(FileHandle file) {
                    chosenCalls.incrementAndGet();
                    chosenOn.set(Thread.currentThread());
                }
            });
            GuiApp.waitFor("the native dialog", 20000, () -> backend.calls.get() > 0);
            GuiApp.settle();
            assertTrue("empty recent lists make the dialog skip its window", GuiApp.<Boolean>getField(dialog, "isAutoBrowse"));

            // what the native dialog does when its result arrives on another thread than the render thread
            Thread callback = new Thread(() -> dialog.fileBrowser.onNativeFileChosen(new FileHandle(chosen)), "native-dialog-callback");
            callback.start();
            callback.join(10000);
            long end = System.currentTimeMillis() + 10000;
            while (chosenCalls.get() == 0 && System.currentTimeMillis() < end) {
                GuiApp.settle();
            }
            Thread renderThread = GuiApp.ui(() -> EditorGlobals.editor.mainThread);
            assertEquals("onFileChosen calls and the thread they ran on after a file was chosen in the native dialog",
                    "1 call, on the render thread", chosenCalls.get() + " call" + (chosenCalls.get() == 1 ? "" : "s")
                            + (chosenCalls.get() == 0 ? "" : chosenOn.get() == renderThread ? ", on the render thread" : ", on " + chosenOn.get()));
        } finally {
            GuiApp.ui(() -> {
                for (int i = 0; i < 6 && EditorGlobals.ui.getTopDialog() != null; i++) EditorGlobals.ui.getTopDialog().hide(null);
                return null;
            });
            TestFixtures.deleteRecursively(dir);
        }
    }
}
