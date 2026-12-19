package com.ownProject.rigflow.editor.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Timer;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.DenyWrite;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies automatic project backups: EditorUi's automatic backup copies the project file from the disk as
 * the first backup of a project (name-1-) and skips the backup of the edited state that cycle; the next cycle copies the disk file
 * again (name-2-). The edited state is saved only from the third cycle on. It also ignores a save that returns false: it writes
 * "Automatic backup complete." and remembers the state as checked, so it never tries that state again.
 * <p>
 * The timer is not waited for: the test runs the Timer.Task (EditorUi.autoBackupTask) itself, one run per cycle, on the render thread.
 * The files are told apart by name: <code>name-N-1.0.0.rigflow</code> is a copy of the project file on the disk, <code>name-N-auto-M-1.0.0.rigflow</code> a
 * save of the edited state. The backups go to the throwaway user data folder of the GUI tests.
 * <ul>
 * <li>cycle 1 (no numbered backup yet, project edited): one disk copy and one auto backup, and the auto backup holds the edit;</li>
 * <li>cycle 2 (edited again): still one disk copy, a second auto backup;</li>
 * <li>cycle 2 with the backup folder refusing new files (an ACL entry denies adding files), then cycle 3 with the folder open again:
 * cycle 2 does not log "Automatic backup complete.", the project's lastCheckedStateHash is what it was before the cycle, and cycle 3
 * writes the auto backup of the state cycle 2 could not save.</li>
 * </ul>
 */
public class AutoBackupGuiTest {
    private static final class Scene implements AutoCloseable {
        final File dir;
        final String name;
        final File projectFile;
        String originalSkeletonName;
        Timer.Task autoBackupTask;
        Float savedAutoBackup;

        Scene() throws Exception {
            GuiApp.startEditing();
            GuiProjectFixture.requireThrowawayUserData();
            GuiApp.newProject();
            dir = TestFixtures.tempDir("rigflow-autobackup");
            name = "autobackup" + System.nanoTime();
            projectFile = new File(dir, name + ".rigflow");
            try {
                GuiProjectFixture.saveCurrentProjectTo(projectFile);
                originalSkeletonName = GuiApp.ui(() -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).name);
                autoBackupTask = GuiApp.getField(EditorGlobals.ui, "autoBackupTask");
                savedAutoBackup = GuiApp.ui(() -> {
                    float previous = EditorGlobals.advancedPrefs.autoBackup;
                    EditorGlobals.advancedPrefs.autoBackup = 15.0f; // the cycle does nothing when the automatic backup is off
                    return previous;
                });
            } catch (Throwable t) {
                try {
                    close();
                } catch (Throwable c) {
                    t.addSuppressed(c);
                }
                throw t;
            }
        }

        /** One timer run of the automatic backup; returns what it wrote to System.out. */
        String cycle() {
            return GuiApp.ui(() -> {
                PrintStream previous = System.out;
                ByteArrayOutputStream captured = new ByteArrayOutputStream();
                System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
                try {
                    autoBackupTask.run();
                } finally {
                    System.setOut(previous);
                }
                return new String(captured.toByteArray(), StandardCharsets.UTF_8);
            });
        }

        File backupDir() {
            return EditorGlobals.getUserDataFile("backup");
        }

        File[] diskCopies() {
            return backups("^" + Pattern.quote(name) + "-\\d+-1\\.0\\.0\\.rigflow$");
        }

        File[] autoBackups() {
            return backups("^" + Pattern.quote(name) + "-\\d+-auto-\\d+-1\\.0\\.0\\.rigflow$");
        }

        private File[] backups(String regex) {
            File[] found = backupDir().listFiles((d, n) -> n.matches(regex));
            if (found == null) return new File[0];
            java.util.Arrays.sort(found);
            return found;
        }

        String describe() {
            return "disk copies " + diskCopies().length + ", auto backups " + autoBackups().length;
        }

        /** The skeleton name inside a backup file: tells the saved state from the edited one. */
        String skeletonNameIn(File file) {
            return GuiApp.ui(() -> {
                Project project = new ProjectIO().loadProject(new FileHandle(file));
                return ((SkeletonModel)project.skeletons.first()).name;
            });
        }

        @Override
        public void close() {
            try {
                Cleanup.run(
                        () -> { if (autoBackupTask != null) autoBackupTask.cancel(); }, // the cycle schedules the next timer run
                        () -> {
                            if (savedAutoBackup != null) GuiApp.ui(() -> {
                                EditorGlobals.advancedPrefs.autoBackup = savedAutoBackup;
                                return null;
                            });
                        },
                        GuiApp::newProject,
                        () -> { for (File f : diskCopies()) f.delete(); },
                        () -> { for (File f : autoBackups()) f.delete(); },
                        () -> TestFixtures.deleteRecursively(dir));
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Test(timeout = 300000)
    public void firstCycleWritesTheDiskCopyAndTheEditedState() throws Exception {
        try (Scene s = new Scene()) {
            GuiProjectFixture.edit("m5a-edit-1");
            String first = s.cycle();
            assertTrue("first cycle logged Automatic backup complete: " + first, first.contains("Automatic backup complete."));
            File[] auto = s.autoBackups();
            File[] disk = s.diskCopies();
            assertEquals("backups of the project after the first cycle (the auto backup holds the edit, the disk copy the saved state)",
                    "disk copies 1, auto backups 1; skeleton name in the auto backup m5a-edit-1; skeleton name in the disk copy " + s.originalSkeletonName,
                    s.describe() + "; skeleton name in the auto backup " + (auto.length == 0 ? "(none)" : s.skeletonNameIn(auto[0]))
                            + "; skeleton name in the disk copy " + (disk.length == 0 ? "(none)" : s.skeletonNameIn(disk[0])));
        }
    }

    @Test(timeout = 300000)
    public void secondCycleAddsAnAutoBackupAndNoDiskCopy() throws Exception {
        try (Scene s = new Scene()) {
            GuiProjectFixture.edit("m5a-edit-1");
            s.cycle();
            GuiProjectFixture.edit("m5a-edit-2");
            s.cycle();
            assertEquals("backups of the project after the second cycle", "disk copies 1, auto backups 2", s.describe());
        }
    }

    @Test(timeout = 300000)
    public void failedAutoBackupIsTriedAgainInTheNextCycle() throws Exception {
        try (Scene s = new Scene()) {
            GuiProjectFixture.edit("m5a-edit-1");
            String first = s.cycle();
            assertTrue("first cycle logged Automatic backup complete: " + first, first.contains("Automatic backup complete."));
            long checkedBeforeSecondCycle = GuiApp.ui(() -> EditorGlobals.editor.project.lastCheckedStateHash);
            GuiProjectFixture.edit("m5a-edit-2");
            assertFalse("the second edit changed the state the project was last checked at", checkedBeforeSecondCycle == GuiProjectFixture.stateHash());

            String second;
            try (DenyWrite ignored = DenyWrite.deny(s.backupDir())) {
                second = s.cycle();
            }
            long checkedAfterSecondCycle = GuiApp.ui(() -> EditorGlobals.editor.project.lastCheckedStateHash);
            String completeLogged = String.valueOf(second.contains("Automatic backup complete."));
            String restored = String.valueOf(checkedAfterSecondCycle == checkedBeforeSecondCycle);
            s.cycle(); // the third cycle, the backup folder is open again
            assertEquals("a second cycle that cannot write, then a third one",
                    "complete logged in the second cycle false; lastCheckedStateHash back to its value before the cycle true; after the third cycle disk copies 1, auto backups 2",
                    "complete logged in the second cycle " + completeLogged + "; lastCheckedStateHash back to its value before the cycle " + restored
                            + "; after the third cycle " + s.describe());
        }
    }
}
