package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.CallbackMessageDialog;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.UnsavedCancelDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.GuiProjectFixture.Backend;
import com.ownProject.rigflow.test.GuiProjectFixture.Recents;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies the "after save" task of the main menu (what to do once the project is saved:
 * exit, new project, open another) stays in MainMenu.afterSaveTask when the Save As that took it from the menu ends in
 * a cancel, so the next ordinary Save runs it (the editor exits or replaces the project after a plain Save). A Save As that
 * fails with false loses the task and leaves the new file path in the project.
 * <p>
 * The tests put a counting Runnable into afterSaveTask as the unsaved-changes dialogs do and use the real buttons
 * (saveProjectAsButton, saveProjectButton). The native file dialog is replaced by {@link GuiProjectFixture.Backend}.
 * <ul>
 * <li>(a) the task is armed, Save As is cancelled (in the file browse dialog; and in the native dialog), then the ordinary Save
 * runs: the task must not run;</li>
 * <li>(b) the task is armed, the ordinary Save ends at the Newer Version Warning with Cancel, then Save again and Save
 * in the warning: the task must not run;</li>
 * <li>(c) the task is armed, a Save As onto an existing file that cannot be written fails (false): the project's file path, the
 * skeleton's images and audio paths and both state hashes are what they were, and the Save As that opens again and succeeds runs
 * the task exactly once.</li>
 * </ul>
 */
public class AfterSaveTaskGuiTest {
    /** A project saved to dir/orig/proj.rigflow (with images and audio folders next to it), a backend that answers for the file dialog, empty recent lists. */
    private static final class Scene implements AutoCloseable {
        final File dir;
        final File orig;
        final File projectFile;
        final AtomicInteger afterSave = new AtomicInteger();
        Backend backend;
        Recents recents;

        Scene() throws IOException {
            GuiApp.startEditing();
            GuiProjectFixture.requireThrowawayUserData();
            GuiApp.newProject();
            dir = TestFixtures.tempDir("rigflow-after-save");
            orig = new File(dir, "orig");
            projectFile = new File(orig, "proj.rigflow");
            try {
                assertTrue("images folder", new File(orig, "images").mkdirs());
                assertTrue("audio folder", new File(orig, "audio").mkdirs());
                GuiApp.ui(() -> {
                    SkeletonModel skeleton = (SkeletonModel)EditorGlobals.editor.project.skeletons.first();
                    skeleton.imagesPath = "images";
                    skeleton.audioPath = "audio";
                    return null;
                });
                GuiProjectFixture.saveCurrentProjectTo(projectFile);
                backend = GuiProjectFixture.installBackend();
                recents = GuiProjectFixture.emptyRecents();
            } catch (Throwable t) {
                try {
                    close();
                } catch (Throwable c) {
                    t.addSuppressed(c);
                }
                throw t;
            }
        }

        void armAfterSaveTask() {
            GuiApp.ui(() -> {
                EditorGlobals.ui.mainMenu.afterSaveTask = afterSave::incrementAndGet;
                return null;
            });
        }

        void toggleSaveAs() {
            GuiApp.ui(() -> {
                EditorGlobals.ui.mainMenu.saveProjectAsButton.toggle();
                return null;
            });
        }

        void toggleSave() {
            GuiApp.ui(() -> {
                EditorGlobals.ui.mainMenu.saveProjectButton.toggle();
                return null;
            });
        }

        /** The ordinary Save of a project that has a file, to its end (project clean, no dialog open). */
        void saveAndWait() {
            toggleSave();
            GuiApp.waitFor("the ordinary Save to finish", 30000, () -> UndoManager.isClean() && !EditorGlobals.ui.isDialogOpen());
            GuiApp.settle();
        }

        @Override
        public void close() {
            try {
                Cleanup.run(
                        () -> GuiApp.ui(() -> {
                            EditorGlobals.ui.mainMenu.afterSaveTask = null;
                            for (int i = 0; i < 6 && EditorGlobals.ui.getTopDialog() != null; i++) EditorGlobals.ui.getTopDialog().hide(null);
                            return null;
                        }),
                        () -> { if (recents != null) recents.close(); },
                        () -> { if (backend != null) backend.close(); },
                        GuiApp::newProject,
                        () -> TestFixtures.deleteRecursively(dir));
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    /** (a) Save As cancelled in the file browse dialog, then the ordinary Save. */
    @Test(timeout = 300000)
    public void saveAsDialogCancelDropsTheTask() throws Exception {
        try (Scene s = new Scene()) {
            s.recents.add(s.projectFile); // a recent project file, so that Save As shows its own window first
            GuiProjectFixture.edit("a-edited");
            s.armAfterSaveTask();
            s.toggleSaveAs();
            GuiApp.waitFor("the Save As dialog", 20000, GuiProjectFixture::browseDialogIsOnTop);
            GuiApp.clickButton("Cancel");
            GuiApp.waitFor("the Save As dialog to close", 20000, () -> !EditorGlobals.ui.isDialogOpen());
            assertEquals("calls of the native dialog", 0, s.backend.calls.get());
            assertFalse("the project is still modified after the cancel", GuiApp.ui(UndoManager::isClean));

            s.saveAndWait();
            assertEquals("runs of the after-save task: Save As cancelled in its dialog, then the ordinary Save", 0, s.afterSave.get());
        }
    }

    /** (a) the same with the cancel in the native dialog (empty recent lists: Save As goes straight to the native dialog). */
    @Test(timeout = 300000)
    public void nativeDialogCancelDropsTheTask() throws Exception {
        try (Scene s = new Scene()) {
            GuiProjectFixture.edit("a2-edited");
            s.armAfterSaveTask();
            s.backend.answer = null;
            int before = s.backend.calls.get();
            s.toggleSaveAs();
            GuiProjectFixture.reachNativeDialog(s.backend, before);
            GuiApp.waitFor("no dialog after the native dialog was cancelled", 20000, () -> !EditorGlobals.ui.isDialogOpen());
            assertFalse("the project is still modified after the cancel", GuiApp.ui(UndoManager::isClean));

            s.saveAndWait();
            assertEquals("runs of the after-save task: Save As cancelled in the native dialog, then the ordinary Save", 0, s.afterSave.get());
        }
    }

    /** (b) the ordinary Save cancelled at the Newer Version Warning, then Save again and Save in the warning. */
    @Test(timeout = 300000)
    public void newerVersionWarningCancelDropsTheTask() throws Exception {
        try (Scene s = new Scene()) {
            GuiProjectFixture.edit("b-edited");
            GuiApp.ui(() -> {
                EditorGlobals.editor.project.lastExportPath = "0.9.0"; // a project last saved by an older version: Save asks first
                return null;
            });
            s.armAfterSaveTask();
            s.toggleSave();
            GuiApp.waitFor("the Newer Version Warning", 20000, () -> EditorGlobals.ui.getTopDialog() instanceof UnsavedCancelDialog && !EditorGlobals.ui.getTopDialog().hasActions());
            GuiApp.clickButton("Cancel");
            GuiApp.waitFor("the warning to close", 20000, () -> !EditorGlobals.ui.isDialogOpen());
            assertFalse("the project is still modified after the cancel", GuiApp.ui(UndoManager::isClean));
            assertEquals("runs of the after-save task right after the cancel", 0, s.afterSave.get());

            s.toggleSave();
            GuiApp.waitFor("the Newer Version Warning again", 20000, () -> EditorGlobals.ui.getTopDialog() instanceof UnsavedCancelDialog && !EditorGlobals.ui.getTopDialog().hasActions());
            GuiApp.clickButton("Save");
            GuiApp.waitFor("the Save to finish", 30000, () -> UndoManager.isClean() && !EditorGlobals.ui.isDialogOpen());
            GuiApp.settle();
            assertEquals("runs of the after-save task: Newer Version Warning cancelled, then Save", 0, s.afterSave.get());
        }
    }

    /**
     * (c) A Save As onto an existing read-only file fails (the editor's save returns false). Nothing of the project may point at the new
     * file afterwards and the task must still be there for the Save As that opens again.
     */
    @Test(timeout = 300000)
    public void failedSaveAsRestoresThePathsAndRunsTheTaskOnceAfterTheRetry() throws Exception {
        try (Scene s = new Scene()) {
            File dest = new File(s.dir, "dest");
            assertTrue("destination folder", dest.mkdirs());
            File target = new File(dest, "target.rigflow");
            s.recents.add(s.projectFile); // a recent project file: Save As shows its own window and the Browse button leads to the native dialog (an empty list is the M5b case)
            try {
                Files.copy(s.projectFile.toPath(), target.toPath());
                assertTrue("the target is made read-only", target.setReadOnly());
                try {
                    new FileOutputStream(target).close();
                    fail("premise: the read-only target must not open for writing");
                } catch (IOException expected) {
                    // the editor's save cannot write it either
                }
                GuiProjectFixture.edit("c-edited");
                s.armAfterSaveTask();
                s.backend.answer = new FileHandle(target);

                String filePath = GuiApp.ui(() -> EditorGlobals.editor.project.filePath);
                String imagesPath = GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).imagesPath);
                String audioPath = GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).audioPath);
                long backedUp = GuiApp.ui(() -> EditorGlobals.editor.project.backedUpStateHash);
                long lastChecked = GuiApp.ui(() -> EditorGlobals.editor.project.lastCheckedStateHash);
                assertFalse("premise: the state hash differs from the backed up one, so a backup would update the hashes", backedUp == GuiProjectFixture.stateHash());
                assertEquals("premise: the project is at the original file", s.projectFile.getAbsolutePath(), filePath);

                // 1. Save As onto the read-only file, overwrite confirmed: the save fails
                int before = s.backend.calls.get();
                s.toggleSaveAs();
                GuiProjectFixture.reachNativeDialog(s.backend, before);
                GuiApp.clickButton("Overwrite");
                GuiApp.waitFor("the error dialog of the failed save", 30000, () -> EditorGlobals.ui.getTopDialog() instanceof CallbackMessageDialog
                        && !EditorGlobals.ui.getTopDialog().hasActions());
                hideHints(); // the editor's hint tooltips would cover the project name in the title bar
                GuiApp.screenshot("after-save-c-error");
                List<String> problems = new ArrayList<>();
                check(problems, "project file path", filePath, GuiApp.ui(() -> EditorGlobals.editor.project.filePath));
                check(problems, "images path", imagesPath, GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).imagesPath));
                check(problems, "audio path", audioPath, GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).audioPath));
                check(problems, "backedUpStateHash", backedUp, GuiApp.ui(() -> EditorGlobals.editor.project.backedUpStateHash));
                check(problems, "lastCheckedStateHash", lastChecked, GuiApp.ui(() -> EditorGlobals.editor.project.lastCheckedStateHash));

                // 2. the retry: the error dialog's OK opens Save As again; the target can be written now
                assertTrue("the target is writable again", target.setWritable(true));
                before = s.backend.calls.get();
                GuiApp.clickButton("OK");
                GuiApp.waitFor("the Save As dialog again", 20000, GuiProjectFixture::browseDialogIsOnTop);
                GuiApp.settle();
                hideHints(); // the editor's hint tooltips would cover the project name in the title bar
                GuiApp.screenshot("after-save-c-reopened");
                GuiProjectFixture.reachNativeDialog(s.backend, before);
                GuiApp.clickButton("Overwrite");
                GuiApp.waitFor("the second Save As to finish", 30000, () -> UndoManager.isClean() && !EditorGlobals.ui.isDialogOpen());
                GuiApp.settle();
                hideHints(); // the editor's hint tooltips would cover the project name in the title bar
                GuiApp.screenshot("after-save-c-retried");
                check(problems, "runs of the after-save task after the retry", 1, s.afterSave.get());
                assertEquals("a failed Save As, then the retry that succeeds: what differs from the expected state", "", String.join("; ", problems));
            } finally {
                target.setWritable(true); // a read-only file cannot be deleted with the temporary folder
            }
        }
    }

    private static void hideHints() {
        GuiApp.moveTo(450, 450);
        GuiApp.ui(() -> {
            EditorGlobals.ui.arrowTooltipTable.hide(true);
            EditorGlobals.ui.menuTooltip.hide(true);
            return null;
        });
        GuiApp.settle();
    }

    private static void check(List<String> problems, String what, Object expected, Object actual) {
        if (!expected.equals(actual)) problems.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }
}
