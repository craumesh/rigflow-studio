package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.cli.CliBatchSupport;
import com.ownProject.rigflow.editor.app.cli.EditorCommandLine;
import com.ownProject.rigflow.editor.app.cli.ExtendedCliCommand;
import com.ownProject.rigflow.editor.app.cli.HeadlessCommandRunner;
import com.ownProject.rigflow.editor.importer.layered.LayerNode;
import com.ownProject.rigflow.editor.importer.layered.PsdBinaryReader;
import com.ownProject.rigflow.editor.nla.MotionStudioPanel;
import com.ownProject.rigflow.editor.nla.NlaTrack;
import com.ownProject.rigflow.editor.physics.SpringPhysicsConfig;
import com.ownProject.rigflow.editor.physics.SpringPhysicsManager;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertTrue;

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
