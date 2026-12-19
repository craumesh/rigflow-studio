package com.ownProject.rigflow.test;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.FileDialogBackend;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;

import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Pieces shared by the GUI tests that save a project through the real editor (Save, Save As, the automatic backup): a file dialog
 * backend that answers from the test instead of opening the operating system's dialog, recent lists that can be swapped
 * for empty ones, and project edits and saves through the editor's own model and undo code. Everything here that touches
 * the editor runs on the render thread through {@link GuiApp#ui}.
 */
public final class GuiProjectFixture {
    private GuiProjectFixture() {
    }

    /**
     * The GUI tests that use this class write backups and recent lists into the editor's user data folder. GUI tests run with a throwaway user.home
     * (build/gui-test-home, see ./build.sh gui-test); anything else is somebody's real folder and the test stops.
     */
    public static void requireThrowawayUserData() {
        String folder = EditorGlobals.getUserDataFile("backup").getAbsolutePath().replace('\\', '/');
        // A regression unit names its own throwaway user.home (Regress gives -Drigflow.test.throwawayHome); ./build.sh gui-test uses build/gui-test-home.
        String given = System.getProperty("rigflow.test.throwawayHome");
        if (given != null) {
            String home = new java.io.File(given).getAbsolutePath().replace('\\', '/');
            if (!home.endsWith("/")) home += "/";
            assertTrue("the user data folder is the throwaway one of this regression unit (" + home + "), not " + folder,
                    folder.toLowerCase(java.util.Locale.ROOT).startsWith(home.toLowerCase(java.util.Locale.ROOT)));
            return;
        }
        assertTrue("the user data folder is the throwaway one of the GUI tests (build/gui-test-home), not " + folder, folder.contains("/gui-test-home/"));
    }

    // ------------------------------------------------------------------ the native file dialog

    /** Takes the place of the operating system's file dialog: counts its calls and answers with {@link #answer} (null is "cancelled"). */
    public static final class Backend implements FileDialogBackend, AutoCloseable {
        public volatile FileHandle answer;
        public final AtomicInteger calls = new AtomicInteger();
        FileDialogBackend original;

        @Override
        public FileHandle showDialog(int dialogMode, boolean directoriesOnly) {
            calls.incrementAndGet();
            return answer;
        }

        @Override
        public void setTitle(String title) {
        }

        @Override
        public void setFilter(String description, String[] extensions) {
        }

        @Override
        public void setPath(String path) {
        }

        @Override
        public void clearFilters() {
        }

        @Override
        public void close() {
            GuiApp.ui(() -> {
                EditorGlobals.ui.xFileDialog.backend = original;
                return null;
            });
        }
    }

    public static Backend installBackend() {
        return GuiApp.ui(() -> {
            Backend backend = new Backend();
            backend.original = EditorGlobals.ui.xFileDialog.backend;
            EditorGlobals.ui.xFileDialog.backend = backend;
            return backend;
        });
    }

    /**
     * Waits for a Save As that was just started: either the native dialog is called at once (the recent lists are empty, so the file
     * browse dialog is skipped), or the file browse dialog opens and its Browse button is pressed to reach the native dialog.
     */
    public static void reachNativeDialog(Backend backend, int callsBefore) {
        GuiApp.waitFor("the native file dialog or the file browse dialog", 30000, () -> backend.calls.get() > callsBefore || browseDialogIsOnTop());
        if (backend.calls.get() == callsBefore) {
            GuiApp.clickButton("Browse");
            GuiApp.waitFor("the native file dialog after Browse", 20000, () -> backend.calls.get() > callsBefore);
        }
    }

    public static boolean browseDialogIsOnTop() {
        return EditorGlobals.ui.getTopDialog() instanceof FileBrowseDialog && !EditorGlobals.ui.getTopDialog().hasActions();
    }

    // ------------------------------------------------------------------ recent lists

    /** The recent file and folder lists of the editor and of the current project, put aside and replaced by empty ones until closed. */
    public static final class Recents implements AutoCloseable {
        private final UnstableOrderedMap files, dirs;
        private final Project project;
        private final ObjectMap projectFiles, projectDirs;

        private Recents() {
            files = EditorGlobals.editor.prefsRecent.recentFiles;
            dirs = EditorGlobals.editor.prefsRecent.recentDirs;
            project = EditorGlobals.editor.project;
            projectFiles = project.recentFilesByType;
            projectDirs = project.recentDirsByType;
        }

        /** Adds a project file to the (otherwise empty) recent lists, which makes the file browse dialog show up instead of the native dialog. */
        public void add(File projectFile) {
            GuiApp.ui(() -> {
                RecentPaths.addRecentPath(RecentPathType.projectFile, false, projectFile.getAbsolutePath(), false);
                return null;
            });
        }

        @Override
        public void close() {
            GuiApp.ui(() -> {
                EditorGlobals.editor.prefsRecent.recentFiles = files;
                EditorGlobals.editor.prefsRecent.recentDirs = dirs;
                project.recentFilesByType = projectFiles;
                project.recentDirsByType = projectDirs;
                return null;
            });
        }
    }

    /**
     * Takes the files (or folders) out of the editor's and the project's recent lists of this type, and the parent folders the editor
     * recorded with the files: what a test leaves in them when it drives a dialog that records the path it was given (Import Data
     * records importDataFile and importDataFolder). Works without the files being there.
     */
    public static void forgetRecent(RecentPathType type, boolean isDirectory, File... paths) {
        GuiApp.ui(() -> {
            for (File path : paths) {
                String abs = path.getAbsolutePath();
                RecentPaths.removeRecentPath(type, isDirectory, abs);
                try {
                    String canonical = path.getCanonicalPath();
                    if (!canonical.equals(abs)) RecentPaths.removeRecentPath(type, isDirectory, canonical);
                } catch (java.io.IOException ignored) {
                }
            }
            return null;
        });
    }

    public static Recents emptyRecents() {
        return GuiApp.ui(() -> {
            Recents recents = new Recents();
            EditorGlobals.editor.prefsRecent.recentFiles = new UnstableOrderedMap();
            EditorGlobals.editor.prefsRecent.recentDirs = new UnstableOrderedMap();
            recents.project.recentFilesByType = new ObjectMap();
            recents.project.recentDirsByType = new ObjectMap();
            return recents;
        });
    }

    // ------------------------------------------------------------------ what a failed test leaves open

    /**
     * Ends the interactive mode the editor is in (Editor.cancelMode, what Escape or a right click does: the New IK Constraint, Bind Bones and
     * Edit Path modes close their own dialogs) and closes the dialogs that are still open, at most 6 rounds. Fails when one is still open.
     */
    public static void cancelModeAndCloseDialogs() {
        GuiApp.ui(() -> {
            EditorGlobals.editor.cancelMode();
            return null;
        });
        GuiApp.settle();
        for (int round = 0; round < 6 && GuiApp.ui(() -> EditorGlobals.ui.isDialogOpen()); round++) {
            GuiApp.ui(() -> {
                if (EditorGlobals.ui.getTopDialog() != null) EditorGlobals.ui.getTopDialog().hide(null);
                return null;
            });
            GuiApp.settle();
        }
        assertFalse("a dialog is still open after the cleanup", GuiApp.ui(() -> EditorGlobals.ui.isDialogOpen()));
    }

    // ------------------------------------------------------------------ the project

    /**
     * Saves the editor's current (new) project to the file, as the editor's Save does for an existing file: the project's path is set,
     * the bytes are written through the editor's own ProjectIO, and the project is marked clean with both state hashes at the
     * state that was saved.
     */
    public static void saveCurrentProjectTo(File file) {
        file.getParentFile().mkdirs();
        boolean saved = GuiApp.ui(() -> {
            Project project = EditorGlobals.editor.project;
            project.setFilePath(file.getAbsolutePath());
            boolean ok = EditorGlobals.editor.projectIO.saveProject(project, new FileHandle(file), false);
            UndoManager.markClean();
            EditorGlobals.ui.titleBarPanel.setProjectTitle(file.getName().replaceFirst("\\.[^.]*$", "")); // what the title bar shows for a project that was saved to this file
            project.backedUpStateHash = UndoManager.getStateHash();
            project.lastCheckedStateHash = UndoManager.getStateHash();
            return ok;
        });
        assertTrue("the project is saved to " + file, saved);
        assertTrue("the project file exists: " + file, file.isFile());
    }

    /** A recorded change of the first skeleton's name: the project becomes modified and the undo state hash changes. */
    public static void edit(String skeletonName) {
        long before = stateHash();
        GuiApp.ui(() -> {
            SkeletonModel skeleton = (SkeletonModel)EditorGlobals.editor.project.skeletons.first();
            UndoManager.beginGroup();
            UndoManager.record(skeleton);
            skeleton.name = skeletonName;
            UndoManager.commitGroup();
            return null;
        });
        assertFalse("the edit changed the undo state hash", before == stateHash());
        assertFalse("the project is modified after the edit", GuiApp.ui(UndoManager::isClean));
    }

    public static long stateHash() {
        return GuiApp.ui(UndoManager::getStateHash);
    }

    /** Waits until the editor has no dialog open and no progress is running (a save has finished). */
    public static void waitForNoDialog(String what) {
        GuiApp.waitFor(what, 30000, () -> !EditorGlobals.ui.isDialogOpen());
        GuiApp.settle();
    }
}
