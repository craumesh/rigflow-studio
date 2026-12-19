package com.ownProject.rigflow.editor.project.io;

import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.test.LoadScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.util.function.Function;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Loading a project whose validation removes something: every item that is validated is validated, also when an earlier item
 * removed itself from the list of items to validate (ProjectIO.removeWithWarning, called by validateLoaded while ProjectIO.readProject
 * goes through that list). The scene is {@link LoadScenes#wrongKeyGroups}: an empty timeline (removed while validating) first in the
 * first group, and every key in a group that is not its timeline's, so each timeline that is validated fixes its keys and warns
 * "Fixed group for animation key" once per key.
 * <p>
 * The same file is loaded three ways, and each must give:
 * <ul>
 * <li>the load works;</li>
 * <li>"Fixed group for animation key" once for each key of the timelines that have keys (N, counted in the project before it is
 * saved), so every timeline was validated;</li>
 * <li>no key in a group that is not its timeline's ({@link LoadScenes#keysInWrongGroup});</li>
 * <li>"Removed empty dopesheet timeline" once.</li>
 * </ul>
 * The ways: with the ProjectIO that is the editor's (EditorGlobals.editor.projectIO), with {@code new ProjectIO()} while the editor
 * has one, and with {@code new ProjectIO()} while the editor has none (as --headless).
 */
public class LoadValidationOrderTest {
    private static final String FIXED = "Fixed group for animation key";
    private static final String EMPTY = "Removed empty dopesheet timeline";

    /** Keys of the timelines that have keys, in all skeletons. */
    private static int keysInNonEmptyTimelines(Project project) {
        int count = 0;
        for (SkeletonModel skeleton : project.skeletons) {
            for (AnimationModel animation : skeleton.animations) {
                for (TimelineGroupModel group : animation.timelineGroups) {
                    for (TimelineModel timeline : group.timelines) count += timeline.keys.size;
                }
            }
        }
        return count;
    }

    private static void check(String what, Function<File, LoadScenes.Loaded> way) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-validation-order");
        try {
            TestFixtures.headless(() -> {
                Project scene = LoadScenes.wrongKeyGroups();
                int expectedKeys = keysInNonEmptyTimelines(scene);
                assertTrue("the scene has keys to fix", expectedKeys > 0);
                assertEquals("the scene before saving: keys in a wrong group", expectedKeys, LoadScenes.keysInWrongGroup(scene));
                File file = LoadScenes.save(scene, dir, "wrong-key-groups");

                LoadScenes.Loaded loaded = way.apply(file);
                loaded.assertLoaded(what);
                assertEquals(what + ": \"" + FIXED + "\" warnings (keys that were in the wrong group), warnings: " + loaded.warnings.size(),
                        expectedKeys, loaded.count(FIXED));
                assertEquals(what + ": keys still in a wrong group", 0, LoadScenes.keysInWrongGroup(loaded.project));
                assertEquals(what + ": \"" + EMPTY + "\" warnings", 1, loaded.count(EMPTY));
                return null;
            });
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 120000)
    public void editorProjectIO() throws Exception {
        check("with the editor's ProjectIO", LoadScenes::loadWithEditorIO);
    }

    @Test(timeout = 120000)
    public void ownProjectIOWhileTheEditorHasOne() throws Exception {
        check("with a ProjectIO of its own, the editor has one", file -> LoadScenes.loadWithOwnIO(file, new ProjectIO()));
    }

    @Test(timeout = 120000)
    public void ownProjectIOWithoutEditorProjectIO() throws Exception {
        check("with a ProjectIO of its own, the editor has none", file -> LoadScenes.loadWithOwnIO(file, null));
    }

    /**
     * The same file loaded the three ways gives the same list of warnings (compared as the lists of strings) and, saved again, the
     * same bytes (SHA-256 of the saved file).
     */
    @Test(timeout = 120000)
    public void everyWayGivesTheSameWarningsAndBytes() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-validation-order");
        try {
            TestFixtures.headless(() -> {
                File file = LoadScenes.save(LoadScenes.wrongKeyGroups(), dir, "wrong-key-groups");

                String[] names = {"editor-io", "own-io-editor-has-one", "own-io-editor-has-none"};
                LoadScenes.Loaded[] loaded = {
                        LoadScenes.loadWithEditorIO(file),
                        LoadScenes.loadWithOwnIO(file, new ProjectIO()),
                        LoadScenes.loadWithOwnIO(file, null)};
                String[] resavedSha = new String[loaded.length];
                for (int i = 0; i < loaded.length; i++) {
                    loaded[i].assertLoaded(names[i]);
                    File resaved = LoadScenes.save(loaded[i].project, dir, names[i] + "-resaved");
                    resavedSha[i] = LoadScenes.sha256(resaved);
                }
                assertTrue("the load gives warnings to compare", !loaded[0].warnings.isEmpty());
                for (int i = 1; i < loaded.length; i++) {
                    assertEquals(names[i] + ": the warnings are the editor-io ones", loaded[0].warnings, loaded[i].warnings);
                    assertEquals(names[i] + ": SHA-256 of the saved file is the editor-io one", resavedSha[0], resavedSha[i]);
                }
                return null;
            });
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }
}
