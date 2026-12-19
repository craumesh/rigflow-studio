package com.ownProject.rigflow.editor.project.io;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.test.LoadScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Loading a project whose clean-up warns, as the --headless command line does: there is no editor ProjectIO
 * (EditorGlobals.editor.projectIO is set only by Editor.create(), which the headless start does not run), and the project is
 * loaded by a ProjectIO of its own (HeadlessCommandRunner, SkeletonFileImporter.loadProjectOrSkeleton). The load must not
 * fail, and gives the warnings that loading with the editor's ProjectIO gives.
 */
public class HeadlessProjectLoadTest {
    private interface Scene {
        Project make() throws Exception;
    }

    private static void check(String name, Scene scene) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-headless-load");
        try {
            TestFixtures.headless(() -> {
                assertNull("the headless editor has no ProjectIO, as with --headless", EditorGlobals.editor.projectIO);
                File file = LoadScenes.save(scene.make(), dir, name);
                LoadScenes.Loaded withEditor;
                ProjectIO editorIO = new ProjectIO();
                EditorGlobals.editor.projectIO = editorIO;
                try {
                    withEditor = LoadScenes.load(editorIO, file);
                } finally {
                    EditorGlobals.editor.projectIO = null;
                }
                withEditor.assertLoaded(name + " with the editor's ProjectIO");
                assertFalse(name + ": loading warns", withEditor.warnings.isEmpty());

                LoadScenes.Loaded headless = LoadScenes.load(new ProjectIO(), file);
                headless.assertLoaded(name + " without an editor ProjectIO");
                assertEquals(name + ": warnings without an editor ProjectIO", String.join("\n", withEditor.warnings),
                        String.join("\n", headless.warnings));
                return null;
            });
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** Removed while validating: AnimationModel.validateLoaded. */
    @Test(timeout = 120000)
    public void emptyTimeline() throws Exception {
        check("empty-timeline", LoadScenes::emptyTimeline);
    }

    /** Removed while normalizing: SkeletonModel.normalizeLoaded. */
    @Test(timeout = 120000)
    public void meshWithTooFewVertices() throws Exception {
        check("few-vertices", LoadScenes::fewVertices);
    }

    /** A warning made while normalizing, in a project with two skeletons (the skeleton name is part of the warning). */
    @Test(timeout = 120000)
    public void twoSkeletons() throws Exception {
        check("two-skeletons", LoadScenes::twoSkeletons);
    }
}
