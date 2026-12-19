package com.ownProject.rigflow.editor.integration;

import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.GoldenCompare;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Project serialization and export round-trip test: a project with every kind
 * of skeleton data (resources/fixtures/skeleton/full-skeleton.json) is saved with ProjectIO (Kryo, reflectasm) and loaded again,
 * and the skeleton is exported to JSON and to .rfb. The exports of the original and of the loaded project must be
 * equal, and both must equal the baseline goldens (resources/fixtures/golden). The baseline project file (baseline-project.rigflow) must load cleanly.
 * <p>
 * JSON is compared as a tree with numbers compared as floats, .rfb by inflated chunks (GoldenCompare).
 * <p>
 * Golden baseline files are stored under src/app/src/test/resources/fixtures/golden/ and may be recaptured with RIGFLOW_CAPTURE_GOLDENS=<dir>.
 * To record them again on this branch: RIGFLOW_CAPTURE_GOLDENS=<folder> with TEST_FILTER=ProjectRoundTripTest ./build.sh test,
 * then copy the files to src/app/src/test/resources/fixtures/golden/. With RIGFLOW_CAPTURE_GOLDENS set, the golden tests write
 * baseline-project.rigflow, full-skeleton.export.json and full-skeleton.rfb instead of comparing with them and are counted as
 * SKIP, not as a pass; the round trip test still runs. Without it, a missing golden fails the test.
 */
public class ProjectRoundTripTest {
    private static final String GOLDEN_PROJECT = "baseline-project.rigflow";
    private static final String GOLDEN_JSON = "full-skeleton.export.json";
    private static final String GOLDEN_RFB = "full-skeleton.rfb";

    @Test(timeout = 120000)
    public void fixtureImportsWithEveryKindOfData() throws Exception {
        TestFixtures.headless(() -> {
            StringBuilder warnings = new StringBuilder();
            Project project = TestFixtures.importFixture(warnings);
            assertEquals("import warnings", "", warnings.toString());
            TestFixtures.assertFixtureComplete("imported fixture", TestFixtures.skeleton(project));
            return null;
        });
    }

    /** Save and load, then export both: JSON and .rfb, with and without nonessential data and key clean-up. */
    @Test(timeout = 180000)
    public void savedAndLoadedProjectExportsLikeTheOriginal() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-test-roundtrip");
        try {
            TestFixtures.headless(() -> {
                File file = new File(dir, "roundtrip.rigflow");
                {
                    Project original = TestFixtures.importFixture(new StringBuilder());
                    TestFixtures.saveProject(original, file);
                    assertTrue("project file written", file.length() > 0);
                }
                for (boolean nonessential : new boolean[]{true, false}) {
                    for (boolean cleanUp : new boolean[]{false, true}) {
                        String options = "nonessential=" + nonessential + ", cleanUp=" + cleanUp;
                        // fresh models for every pair: an export sorts bones and constraints in the model it exports
                        SkeletonModel original = TestFixtures.skeleton(TestFixtures.importFixture(new StringBuilder()));
                        Project loadedProject = TestFixtures.loadProject(file);
                        SkeletonModel loaded = TestFixtures.skeleton(loadedProject);
                        TestFixtures.assertFixtureComplete("loaded project (" + options + ")", loaded);
                        String json = GoldenCompare.diffJson(TestFixtures.exportJson(original, nonessential, cleanUp), TestFixtures.exportJson(loaded, nonessential, cleanUp));
                        assertTrue("JSON of the loaded project vs the original (" + options + "): " + json, json == null);
                        original = TestFixtures.skeleton(TestFixtures.importFixture(new StringBuilder()));
                        loaded = TestFixtures.skeleton(TestFixtures.loadProject(file));
                        String rfb = GoldenCompare.diffRfb(TestFixtures.exportRfb(original, nonessential, cleanUp), TestFixtures.exportRfb(loaded, nonessential, cleanUp));
                        assertTrue(".rfb of the loaded project vs the original (" + options + "): " + rfb, rfb == null);
                    }
                }
                return null;
            });
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** The baseline project file loads, retains all data, and exports identically to the golden exports. */
    @Test(timeout = 120000)
    public void baselineProjectFileLoadsAndExportsLikeTheGolden() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-test-golden-project");
        try {
            TestFixtures.headless(() -> {
                if (TestFixtures.captureDir() != null) { // recording: write the project the importer builds now
                    File file = new File(dir, GOLDEN_PROJECT);
                    TestFixtures.saveProject(TestFixtures.importFixture(new StringBuilder()), file);
                    TestFixtures.captureGolden(GOLDEN_PROJECT, Files.readAllBytes(file.toPath()));
                    throw new TestRunner.SkipException("captured " + GOLDEN_PROJECT + ", not compared"); // a recording run compares nothing, so it must not count as a pass
                }
                File file = new File(dir, GOLDEN_PROJECT);
                Files.write(file.toPath(), TestFixtures.golden(GOLDEN_PROJECT));
                byte[] expectedJson = TestFixtures.golden(GOLDEN_JSON), expectedRfb = TestFixtures.golden(GOLDEN_RFB);
                SkeletonModel loaded = TestFixtures.skeleton(TestFixtures.loadProject(file));
                TestFixtures.assertFixtureComplete("baseline project", loaded);
                String json = GoldenCompare.diffJson(expectedJson, TestFixtures.exportJson(loaded, true, false));
                assertTrue("JSON export of the baseline project vs " + GOLDEN_JSON + ": " + json, json == null);
                loaded = TestFixtures.skeleton(TestFixtures.loadProject(file));
                String rfb = GoldenCompare.diffRfb(expectedRfb, TestFixtures.exportRfb(loaded, true, false));
                assertTrue(".rfb export of the baseline project vs " + GOLDEN_RFB + ": " + rfb, rfb == null);
                return null;
            });
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** What the importer builds from the fixture file now exports like the golden exports. */
    @Test(timeout = 120000)
    public void importedFixtureExportsLikeTheGolden() throws Exception {
        TestFixtures.headless(() -> {
            SkeletonModel skeleton = TestFixtures.skeleton(TestFixtures.importFixture(new StringBuilder()));
            byte[] json = TestFixtures.exportJson(skeleton, true, false);
            if (TestFixtures.captureDir() != null) {
                TestFixtures.captureGolden(GOLDEN_JSON, json);
                TestFixtures.captureGolden(GOLDEN_RFB, TestFixtures.exportRfb(TestFixtures.skeleton(TestFixtures.importFixture(new StringBuilder())), true, false));
                throw new TestRunner.SkipException("captured " + GOLDEN_JSON + ", " + GOLDEN_RFB + ", not compared"); // a recording run compares nothing, so it must not count as a pass
            }
            String jsonDiff = GoldenCompare.diffJson(TestFixtures.golden(GOLDEN_JSON), json);
            assertTrue("JSON export of the imported fixture vs " + GOLDEN_JSON + ": " + jsonDiff, jsonDiff == null);
            skeleton = TestFixtures.skeleton(TestFixtures.importFixture(new StringBuilder()));
            String rfbDiff = GoldenCompare.diffRfb(TestFixtures.golden(GOLDEN_RFB), TestFixtures.exportRfb(skeleton, true, false));
            assertTrue(".rfb export of the imported fixture vs " + GOLDEN_RFB + ": " + rfbDiff, rfbDiff == null);
            return null;
        });
    }
}
