package com.ownProject.rigflow.editor.project.io;

import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.test.LoadScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * What the two ways of loading a project give, recorded before ProjectIO changes: the load warnings and the file that saving the
 * loaded project writes. The way (a) loads with the ProjectIO that is also the editor's (EditorGlobals.editor.projectIO); the way
 * (b) loads with {@code new ProjectIO()} while the editor has a ProjectIO (so the load is not the --headless one, which has no
 * editor ProjectIO: see HeadlessProjectLoadTest).
 * <p>
 * The projects: the baseline golden project (loading it warns of nothing) and the scenes emptyTimeline, fewVertices and
 * twoSkeletons of {@link LoadScenes}. Per project and way: the number of warnings, the SHA-256 of the warnings joined with "\n"
 * (UTF-8), and the SHA-256 of the file that the loaded project is saved to. The expected values were taken from the code as it was
 * before the change, with the scenes saved by the same code; they do not depend on the folder the files are in (the test was
 * run with different folder names and gave the same values).
 * <p>
 * The warnings of the way (b) for twoSkeletons differed from the way (a)'s before ProjectIO kept the load state per instance
 * (warnings, version and skeleton count were static): the warning made while normalizing had the name of the second skeleton in
 * it with the way (a) and had not with the way (b) (EditorGlobals.shouldShowSkeletonName read the editor's ProjectIO). Since
 * ProjectIO keeps the load state per instance they are the same, and the test asserts that. Their value before that change (the
 * other three lines were the same as the way (a)'s):
 * <pre>
 * Removed attachment (too few vertices): [mesh: badge, slot: arm_slot]
 * </pre>
 * and the way (a)'s is
 * <pre>
 * Removed attachment (too few vertices): [mesh: badge, skeleton: second, slot: arm_slot]
 * </pre>
 */
public class LoadPathComparisonTest {
    private interface Scene {
        Project make() throws Exception;
    }

    /** What loading gave: number of warnings, SHA-256 of the warnings joined with "\n" (null: not asserted), SHA-256 of the file the project was saved to. */
    private static final class Expected {
        final int warningCount;
        final String warningsSha;
        final String resavedSha;

        Expected(int warningCount, String warningsSha, String resavedSha) {
            this.warningCount = warningCount;
            this.warningsSha = warningsSha;
            this.resavedSha = resavedSha;
        }
    }

    private static final String NO_WARNINGS_SHA = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"; // SHA-256 of ""

    /** The golden project and the empty-timeline scene are saved to the same bytes after loading (loading removes the empty timeline). */
    private static final String RESAVED_GOLDEN_SHA = "8392d7440deb56d05f953fee6b7129201259bd2bbb2bda4992e8ff55032c284c";

    private static String sha256(byte[] bytes) throws Exception {
        StringBuilder text = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) text.append(String.format("%02x", b));
        return text.toString();
    }

    private static void check(String way, String name, LoadScenes.Loaded loaded, File dir, Expected expected) throws Exception {
        loaded.assertLoaded(name + " " + way);
        String warnings = String.join("\n", loaded.warnings);
        assertEquals(name + " " + way + ": number of warnings:\n" + warnings, expected.warningCount, loaded.warnings.size());
        if (expected.warningsSha != null) {
            assertEquals(name + " " + way + ": SHA-256 of the warnings:\n" + warnings, expected.warningsSha, sha256(warnings.getBytes(StandardCharsets.UTF_8)));
        }
        File resaved = new File(dir, name + "-" + way + "-resaved.rigflow");
        TestFixtures.saveProject(loaded.project, resaved);
        assertEquals(name + " " + way + ": SHA-256 of the saved file", expected.resavedSha, LoadScenes.sha256(resaved));
    }

    private static void run(String name, File file, File dir, Expected a, Expected b) throws Exception {
        TestFixtures.headless(() -> {
            LoadScenes.Loaded viaEditorIO = LoadScenes.loadWithEditorIO(file);
            LoadScenes.Loaded viaOwnIO = LoadScenes.loadWithOwnIO(file, new ProjectIO());
            check("editor-io", name, viaEditorIO, dir, a);
            check("own-io", name, viaOwnIO, dir, b);
            assertEquals(name + ": the warnings of the way (b) are the way (a)'s", viaEditorIO.warnings, viaOwnIO.warnings);
            return null;
        });
    }

    private static void scene(String name, Scene scene, Expected a, Expected b) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-load-paths");
        try {
            File file = TestFixtures.headless(() -> LoadScenes.save(scene.make(), dir, name));
            run(name, file, dir, a, b);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 120000)
    public void goldenProject() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-load-paths");
        try {
            File file = new File(dir, "golden.rigflow");
            Files.write(file.toPath(), TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow"));
            Expected same = new Expected(0, NO_WARNINGS_SHA, RESAVED_GOLDEN_SHA);
            run("golden", file, dir, same, same);
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 120000)
    public void emptyTimeline() throws Exception {
        Expected same = new Expected(1, "e01c6ca798773694182d7c139170a68227998967a1924624cdcbca7f064a5ee7", RESAVED_GOLDEN_SHA);
        scene("empty-timeline", LoadScenes::emptyTimeline, same, same);
    }

    @Test(timeout = 120000)
    public void meshWithTooFewVertices() throws Exception {
        Expected same = new Expected(4, "b8059022018c98faea3ea6906460f31ec0796f30c0c6f40eabb4fe98a1c26f23",
                "5bae853252832b29fa5fe180dc253882ba9c1f02ddf42dd98293dd09270ae151");
        scene("few-vertices", LoadScenes::fewVertices, same, same);
    }

    @Test(timeout = 120000)
    public void twoSkeletons() throws Exception {
        String resaved = "fee3f7b2f2c397faf0505baabc0e18ba1782f2d251a205f61d2f6ad97b657863";
        Expected a = new Expected(4, "ded79ed5c00421a1cda79696abea80e3c2637c5ba077558e9a038f7e269087b7", resaved);
        // The warnings of the way (b) are the way (a)'s (see the class comment): the same SHA-256, and the same list (see run).
        Expected b = new Expected(4, a.warningsSha, resaved);
        scene("two-skeletons", LoadScenes::twoSkeletons, a, b);
    }
}
