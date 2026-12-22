package org.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.app.cli.CliBatchSupport;
import org.rigflow.editor.app.cli.EditorCommandLine;
import org.rigflow.editor.app.cli.ExtendedCliCommand;
import org.rigflow.editor.app.cli.HeadlessCommandRunner;
import org.rigflow.editor.importer.layered.LayerNode;
import org.rigflow.editor.importer.layered.PsdBinaryReader;
import org.rigflow.editor.nla.MotionStudioPanel;
import org.rigflow.editor.nla.NlaTrack;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for persistence, file dialogs, and CLI commands:
 * ProjectSidecarStore empty-no-op / full round-trip / per-project isolation, snapshot undo/redo,
 * ProjectIO companion sidecar persistence, extended CLI flags parsing, and headless batch execution.
 */
public final class PersistenceFileDialogsAndCliTest {

    @Test(timeout = 120000)
    public void sidecarStoreSkipsEmptySavesRoundTripsAllManagersAndIsolatesProjects() throws Exception {
        ProjectSidecarStore.clearAllManagers();
        assertFalse("empty managers report no active sidecar data", ProjectSidecarStore.hasActiveSidecarData());

        Path tmp = Files.createTempDirectory("rigflow-sidecar-empty");
        try {
            FileHandle fakeProj = new FileHandle(tmp.resolve("legacy.rigflow").toFile());
            assertFalse("saveSidecarFor is a no-op when empty", ProjectSidecarStore.saveSidecarFor(fakeProj));
            assertFalse("no companion file created for legacy project",
                    Files.exists(ProjectSidecarStore.sidecarFileFor(fakeProj).file().toPath()));

            // Populate sidecars for project A
            Project projA = new Project();
            Project projB = new Project();
            ProjectSidecarStore.activateProject(projA);
            SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                    "hair_a", "Hair A", "skel", List.of("root"), SpringPhysicsConfig.Preset.HAIR_SILKY));
            PuppetRigManager.initializeStandardVtuberRig();
            MotionStudioPanel.sequencer().addTrack(new NlaTrack("t1", "Base"));
            assertTrue("active sidecar data detected", ProjectSidecarStore.hasActiveSidecarData());
            assertTrue("sidecar written when populated", ProjectSidecarStore.saveSidecarFor(fakeProj));
            assertTrue("companion sidecar exists",
                    Files.exists(ProjectSidecarStore.sidecarFileFor(fakeProj).file().toPath()));

            // Switch to project B -> clean slate
            ProjectSidecarStore.activateProject(projB);
            assertFalse("project B starts with clean sidecars", ProjectSidecarStore.hasActiveSidecarData());

            // Switch back to project A -> isolated state restored
            ProjectSidecarStore.activateProject(projA);
            assertEquals("project A physics restored", 1, SpringPhysicsManager.all().size());
            assertEquals("project A puppet params restored", 16, PuppetRigManager.allParameters().size());

            // Clear and reload from disk
            ProjectSidecarStore.clearAllManagers();
            assertFalse("cleared managers", ProjectSidecarStore.hasActiveSidecarData());
            assertTrue("loaded companion sidecar", ProjectSidecarStore.loadSidecarFor(fakeProj));
            assertEquals("reloaded physics count", 1, SpringPhysicsManager.all().size());
            assertEquals("reloaded NLA track count", 1, MotionStudioPanel.sequencer().tracks().size());
        } finally {
            ProjectSidecarStore.activateProject(null);
            ProjectSidecarStore.clearAllManagers();
            TestFixtures.deleteRecursively(tmp.toFile());
        }
    }

    @Test(timeout = 120000)
    public void sidecarSnapshotUndoAndRedoWorkCleanly() {
        ProjectSidecarStore.activateProject(new Project());
        assertFalse("initially cannot undo", ProjectSidecarStore.canUndo());

        ProjectSidecarStore.runUndoable("Init VTuber Params", PuppetRigManager::initializeStandardVtuberRig);
        assertEquals("16 params after mutation", 16, PuppetRigManager.allParameters().size());
        assertTrue("can undo after mutation", ProjectSidecarStore.canUndo());

        assertTrue("undo succeeded", ProjectSidecarStore.undo());
        assertEquals("0 params after undo", 0, PuppetRigManager.allParameters().size());
        assertTrue("can redo after undo", ProjectSidecarStore.canRedo());

        assertTrue("redo succeeded", ProjectSidecarStore.redo());
        assertEquals("16 params after redo", 16, PuppetRigManager.allParameters().size());
        ProjectSidecarStore.activateProject(null);
        ProjectSidecarStore.clearAllManagers();
    }

    @Test(timeout = 120000)
    public void projectIoSidecarCompanionLeavesLegacyFilesUntouched() throws Exception {
        ProjectSidecarStore.clearAllManagers();
        TestFixtures.headless(() -> {
            Path tmp = Files.createTempDirectory("rigflow-pio-sidecar");
            try {
                FileHandle projFile = new FileHandle(tmp.resolve("sample.rigflow").toFile());
                Files.write(projFile.file().toPath(), TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow"));
                // Verify no companion file exists -> loadSidecarFor returns false safely
                assertFalse("no companion file initially", ProjectSidecarStore.loadSidecarFor(projFile));
                // Now populate sidecar, save, verify sidecar exists alongside sample.rigflow
                SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                        "cape", "Cape", "skel", List.of("root"), SpringPhysicsConfig.Preset.RIBBON_CAPE));
                assertTrue("saved companion sidecar", ProjectSidecarStore.saveSidecarFor(projFile));
                assertTrue("sidecar path uses .sidecar.json suffix",
                        ProjectSidecarStore.sidecarFileFor(projFile).name().equals("sample.rigflow.sidecar.json"));

                // Even with sidecar data active for projA, saving an unrelated fresh Project must NOT emit a .sidecar.json
                Project owner = new Project();
                ProjectSidecarStore.activateProject(owner);
                SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                        "hair_owner", "Hair", "skel", List.of("root"), SpringPhysicsConfig.Preset.HAIR_SILKY));
                Project unrelated = new Project();
                unrelated.addSkeleton("unrelated");
                FileHandle unrelatedFile = new FileHandle(tmp.resolve("unrelated.rigflow").toFile());
                assertTrue("unrelated project saved", new ProjectIO().saveProject(unrelated, unrelatedFile, false));
                assertFalse("unrelated project has no leaked sidecar",
                        Files.exists(ProjectSidecarStore.sidecarFileFor(unrelatedFile).file().toPath()));
            } finally {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(tmp.toFile());
            }
            return null;
        });
    }

    private interface SidecarBody {
        void run(FileHandle file, Path sidecar) throws Exception;
    }

    /** Runs the body headless with the path of a project file in a temporary folder, and empty managers before and after. */
    private static void withProjectFile(SidecarBody body) throws Exception {
        TestFixtures.headless(() -> {
            Path tmp = Files.createTempDirectory("rigflow-sidecar-save");
            try {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                FileHandle file = new FileHandle(tmp.resolve("same.rigflow").toFile());
                body.run(file, ProjectSidecarStore.sidecarFileFor(file).file().toPath());
            } finally {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(tmp.toFile());
            }
            return null;
        });
    }

    /** A new project that owns the managers. */
    private static Project activeProject(String skeleton) {
        Project project = new Project();
        project.addSkeleton(skeleton);
        ProjectSidecarStore.activateProject(project);
        return project;
    }

    private static void addSidecarData() {
        SpringPhysicsManager.addOrUpdate(SpringPhysicsConfig.fromPreset(
                "hair", "Hair", "skel", List.of("root"), SpringPhysicsConfig.Preset.HAIR_SILKY));
        PuppetRigManager.initializeStandardVtuberRig();
        MotionStudioPanel.sequencer().addTrack(new NlaTrack("t1", "Base"));
    }

    /** How many physics configurations, parameters, and tracks are active. */
    private static List<Integer> sidecarCounts() {
        return List.of(SpringPhysicsManager.all().size(), PuppetRigManager.allParameters().size(), MotionStudioPanel.sequencer().tracks().size());
    }

    private static final List<Integer> NO_DATA = List.of(0, 0, 0);

    private static void save(String what, Project project, FileHandle file) throws Exception {
        assertTrue(what + ": project saved", new ProjectIO().saveProject(project, file, false));
    }

    private static Path backupOf(Path sidecar) {
        return sidecar.resolveSibling(sidecar.getFileName() + ".bak");
    }

    private static void assertBytes(String what, byte[] expected, Path file) throws Exception {
        assertTrue(what + ": " + file.getFileName() + " is there", Files.isRegularFile(file));
        assertTrue(what + ": " + file.getFileName() + " has the same bytes", Arrays.equals(expected, Files.readAllBytes(file)));
    }

    /** Saving as the editor does leaves the old sidecar alone; setting it aside renames it. */
    private static void assertSetAside(String what, Project project, FileHandle file, Path sidecar) throws Exception {
        byte[] old = Files.readAllBytes(sidecar);
        Files.writeString(backupOf(sidecar), "an earlier backup");
        save(what, project, file);
        assertBytes(what + ", saved", old, sidecar);

        assertEquals(what + ": new name", backupOf(sidecar), ProjectSidecarStore.setStaleSidecarAside(project, file));
        assertTrue(what + ": no sidecar", Files.notExists(sidecar));
        assertBytes(what + ", set aside", old, backupOf(sidecar));
        new ProjectIO().loadProject(file);
        assertEquals(what + ": data after opening", NO_DATA, sidecarCounts());

        assertTrue(what + ": nothing to rename without a file", ProjectSidecarStore.setStaleSidecarAside(project, file) == null);
        assertBytes(what + ", called again", old, backupOf(sidecar));
    }

    private static void assertNotSetAside(String what, Project project, FileHandle file, Path sidecar) throws Exception {
        byte[] old = Files.readAllBytes(sidecar);
        assertTrue(what + ": nothing is renamed", ProjectSidecarStore.setStaleSidecarAside(project, file) == null);
        assertBytes(what, old, sidecar);
    }

    @Test(timeout = 120000)
    public void theSidecarOfAnotherProjectIsSetAsideOnlyWhenAsked() throws Exception {
        withProjectFile((file, sidecar) -> {
            Project a = activeProject("a");
            addSidecarData();
            List<Integer> counts = sidecarCounts();
            assertTrue("there is data: " + counts, counts.stream().allMatch(n -> n > 0));
            save("a", a, file);
            assertTrue("a is active", ProjectSidecarStore.isSidecarOwnedBy(a));
            assertNotSetAside("a with active data", a, file, sidecar);
            assertTrue("no backup", Files.notExists(backupOf(sidecar)));

            Project b = activeProject("b");
            assertEquals("data of b", NO_DATA, sidecarCounts());
            assertSetAside("b", b, file, sidecar);

            assertFalse("the data of a is set aside", ProjectSidecarStore.isSidecarOwnedBy(a));
            save("a again", a, file);
            assertNotSetAside("a with data that is set aside", a, file, sidecar);
            assertEquals("opened skeleton", "a", new ProjectIO().loadProject(file).skeletons.first().name);
            assertEquals("data after opening a", counts, sidecarCounts());
        });
    }

    @Test(timeout = 120000)
    public void theSidecarOfAProjectWithoutItsDataIsSetAsideOnlyWhenAsked() throws Exception {
        withProjectFile((file, sidecar) -> {
            Project project = activeProject("a");
            addSidecarData();
            save("with data", project, file);
            ProjectSidecarStore.clearAllManagers();
            assertSetAside("without data", project, file, sidecar);
        });
    }

    @Test(timeout = 120000)
    public void savingNeverRemovesASidecarThatCannotBeRead() throws Exception {
        withProjectFile((file, sidecar) -> {
            Project project = activeProject("a");
            addSidecarData();
            save("whole", project, file);
            byte[] whole = Files.readAllBytes(sidecar);
            byte[] half = Arrays.copyOf(whole, whole.length / 2);
            Files.write(sidecar, half);

            Project opened = new ProjectIO().loadProject(file);
            assertEquals("data of the broken sidecar", NO_DATA, sidecarCounts());
            save("unchanged", opened, file);
            assertBytes("unchanged", half, sidecar);

            ProjectSidecarStore.claimFor(opened);
            addSidecarData();
            FileHandle other = new FileHandle(file.file().toPath().resolveSibling("other.rigflow").toFile());
            save("new data under another name", opened, other);
            assertTrue("sidecar under the other name", Files.isRegularFile(ProjectSidecarStore.sidecarFileFor(other).file().toPath()));
            assertBytes("new data under another name", half, sidecar);

            ProjectSidecarStore.clearAllManagers();
            save("without data under the first name", opened, file);
            assertBytes("without data under the first name", half, sidecar);
        });
    }

    @Test(timeout = 120000)
    public void aSidecarThatCannotBeWrittenIsReported() throws Exception {
        withProjectFile((file, sidecar) -> {
            Project project = activeProject("a");
            Path inside = Files.createDirectories(sidecar).resolve("inside.txt");
            Files.writeString(inside, "kept");
            ProjectIO io = new ProjectIO();
            assertTrue("project without data saved", io.saveProject(project, file, false));
            assertTrue("there is no sidecar to write without data", io.sidecarSaved);

            addSidecarData();
            assertTrue("project saved", io.saveProject(project, file, false));
            assertTrue("project file", Files.isRegularFile(file.file().toPath()));
            assertFalse("sidecar saved", io.sidecarSaved);
            assertEquals("file in the folder", "kept", Files.readString(inside));

            Files.delete(inside);
            Files.delete(sidecar);
            assertTrue("project saved again", io.saveProject(project, file, false));
            assertTrue("sidecar saved again", io.sidecarSaved);
            assertTrue("there is a sidecar", Files.isRegularFile(sidecar));
        });
    }

    @Test(timeout = 120000)
    public void editorCommandLineParsesExtendedAutomationAndMcpFlags() {
        EditorCommandLine cli = new EditorCommandLine(new String[] {
            "--import-psd", "char.psd",
            "--import-svg", "emblem.svg",
            "--export-gltf", "out.glb",
            "--export-inochi", "out.inp",
            "--save-bundle", "proj.rigflow-proj",
            "--mcp",
            "--mcp-http", "8765",
            "--tool-args", "{\"name\":\"walk\"}",
            "--run-tool", "animation.upsert",
            "--run-workflow", "recipe.json",
            "--export-tool-schemas", "schemas"
        });
        assertTrue("headless mode active", cli.headless);
        assertTrue("hasExtendedCommands true", cli.hasExtendedCommands);
        assertEquals("10 extended CLI commands queued", 10, cli.extendedCommands.size);

        ExtendedCliCommand first = (ExtendedCliCommand) CliBatchSupport.pollNextCommand(cli);
        assertEquals("first command is IMPORT_PSD", ExtendedCliCommand.Kind.IMPORT_PSD, first.kind);
        assertEquals("psd input path preserved", "char.psd", first.inputPath);
    }

    @Test(timeout = 120000)
    public void headlessCommandRunnerExecutesPsdGltfInochiAndBundlePipeline() throws Exception {
        ProjectSidecarStore.clearAllManagers();
        TestFixtures.headless(() -> {
            Path tmp = Files.createTempDirectory("rigflow-ext-cli");
            try {
                // Create minimal 2x2 PSD file
                byte[] rgba = new byte[2 * 2 * 4];
                rgba[3] = (byte) 255;
                byte[] psdBytes = PsdBinaryReader.writeMinimalPsd(2, 2,
                        List.of(new LayerNode("head", "", 0, 0, 2, 2, 1.0f, true, "norm", false, false, rgba)),
                        false);
                Path psd = tmp.resolve("hero.psd");
                Files.write(psd, psdBytes);
                Path glb = tmp.resolve("hero.glb");
                Path inp = tmp.resolve("hero.inp");
                Path bundle = tmp.resolve("hero.rigflow-proj");
                Path svg = tmp.resolve("box.svg");
                Files.writeString(svg, "<svg><rect x=\"0\" y=\"0\" width=\"20\" height=\"10\"/></svg>");

                EditorGlobals.editor.project = new Project();
                EditorCommandLine cli = new EditorCommandLine(new String[] {
                    "--import-psd", psd.toString(),
                    "--import-svg", svg.toString(),
                    "--export-gltf", glb.toString(),
                    "--export-inochi", inp.toString(),
                    "--save-bundle", bundle.toString()
                });
                Object cmd;
                while ((cmd = CliBatchSupport.pollNextCommand(cli)) != null) {
                    if (cmd instanceof ExtendedCliCommand ext) {
                        var m = HeadlessCommandRunner.class.getDeclaredMethod("runExtendedCommand", ExtendedCliCommand.class);
                        m.setAccessible(true);
                        m.invoke(null, ext);
                    }
                }
                assertTrue("GLB written", Files.exists(glb) && Files.size(glb) > 20);
                assertTrue("INP written", Files.exists(inp) && Files.size(inp) > 20);
                assertTrue("split bundle manifest written", Files.exists(bundle.resolve("manifest.json")));
                assertTrue("SVG mesh added to skeleton", EditorGlobals.editor.project.skeletons.first().slots.size >= 2);
            } finally {
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(tmp.toFile());
            }
            return null;
        });
    }
}
