package org.rigflow.editor.app.cli;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.Editor;
import org.rigflow.editor.Prefs;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.export.ExportBinary;
import org.rigflow.editor.export.ExportJson;
import org.rigflow.editor.format.SkeletonBinaryExporter;
import org.rigflow.editor.format.SkeletonJsonExporter;
import org.rigflow.editor.importer.ImportSkeletonBinaryReader;
import org.rigflow.editor.importer.ImportSkeletonJsonReader;
import org.rigflow.editor.importer.SkeletonDataImporter;
import org.rigflow.editor.importer.SkeletonFileImporter;
import org.rigflow.editor.model.AnimationKey;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.TimelineGroupModel;
import org.rigflow.editor.model.TimelineModel;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectIO;
import org.rigflow.editor.runtime.SkeletonData;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.editor.runtime.attachment.NoAtlasAttachmentLoader;
import org.rigflow.test.ExportScenes;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;

import static org.rigflow.test.Assert.*;

/**
 * Tests for Commit 2B unified CLI batch execution ({@link CliBatchSupport}, {@link HeadlessCommandRunner},
 * {@link WindowedCommandRunner}) and multi-skeleton project import renaming in {@link SkeletonFileImporter}.
 */
public class CliBatchRunnerTest {
    @Test(timeout = 120000)
    public void canonicalCommandPollOrderMatchesAcrossRunners() throws Exception {
        TestFixtures.headless(() -> {
            File dir = TestFixtures.tempDir("rigflow-cli-poll");
            try {
                File jsonSettingsFile = new File(dir, "export-json.json");
                ExportJson jsonSettings = new ExportJson();
                jsonSettings.project = "in.rigflow";
                jsonSettings.output = "out-dir";
                synchronized (Prefs.lock) {
                    Files.write(jsonSettingsFile.toPath(), Prefs.json.toJson(jsonSettings, Object.class).getBytes(StandardCharsets.UTF_8));
                }

                // Intentionally interleave flags in reverse order (unpack, export, import, pack, info, clean)
                EditorCommandLine cli = new EditorCommandLine(new String[] {
                        "-i", dir.getAbsolutePath(), "-o", new File(dir, "unpack").getAbsolutePath(), "-c", new File(dir, "a.atlas").getAbsolutePath(),
                        "-i", new File(dir, "proj.rigflow").getAbsolutePath(), "-o", new File(dir, "exp").getAbsolutePath(), "-e", jsonSettingsFile.getAbsolutePath(),
                        "-i", new File(dir, "src.json").getAbsolutePath(), "-o", new File(dir, "dst.rigflow").getAbsolutePath(), "-r", "hero",
                        "-j", new File(dir, "proj.rigflow").getAbsolutePath(), "-i", dir.getAbsolutePath(), "-o", new File(dir, "pack").getAbsolutePath(), "-n", "atlas", "-p", "pack.json",
                        "-i", new File(dir, "info.rigflow").getAbsolutePath(),
                        "-m", "-i", new File(dir, "clean.rigflow").getAbsolutePath()
                });

                Object c1 = CliBatchSupport.pollNextCommand(cli);
                Object c2 = CliBatchSupport.pollNextCommand(cli);
                Object c3 = CliBatchSupport.pollNextCommand(cli);
                Object c4 = CliBatchSupport.pollNextCommand(cli);
                Object c5 = CliBatchSupport.pollNextCommand(cli);
                Object c6 = CliBatchSupport.pollNextCommand(cli);
                Object c7 = CliBatchSupport.pollNextCommand(cli);

                assertTrue("1st is CleanCommand, got " + c1, c1 instanceof CleanCommand);
                assertTrue("2nd is ProjectInfoCommand, got " + c2, c2 instanceof ProjectInfoCommand);
                assertTrue("3rd is ImportCommand, got " + c3, c3 instanceof ImportCommand);
                assertTrue("4th is ExportCommand, got " + c4, c4 instanceof ExportCommand);
                assertTrue("5th is PackCommand, got " + c5, c5 instanceof PackCommand);
                assertTrue("6th is UnpackCommand, got " + c6, c6 instanceof UnpackCommand);
                assertNull("queues empty after draining", c7);
            } finally {
                TestFixtures.deleteRecursively(dir);
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void resolveExportAndCleanInputsSortDeterministicallyAndRejectEmptyOrMissing() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-cli-resolve");
        try {
            File missing = new File(dir, "does-not-exist.rigflow");
            assertThrows("missing export input throws CliError", CliBatchSupport.CliError.class,
                    () -> CliBatchSupport.resolveExportInputs(new FileHandle(missing)));
            assertThrows("missing clean input throws CliError", CliBatchSupport.CliError.class,
                    () -> CliBatchSupport.resolveCleanInputs(new FileHandle(missing)));
            assertThrows("missing import input throws CliError", CliBatchSupport.CliError.class,
                    () -> CliBatchSupport.resolveImportInputs(new FileHandle(missing)));

            File emptyDir = new File(dir, "empty");
            assertTrue("mkdir empty", emptyDir.mkdirs());
            Files.write(new File(emptyDir, "notes.txt").toPath(), new byte[] {'x'});
            CliBatchSupport.CliError emptyErr = assertThrows("empty export dir throws CliError", CliBatchSupport.CliError.class,
                    () -> CliBatchSupport.resolveExportInputs(new FileHandle(emptyDir)));
            assertTrue("expected empty folder message: " + emptyErr.getMessage(),
                    emptyErr.getMessage().contains("No project, JSON, or binary files found"));

            File mixedDir = new File(dir, "mixed");
            assertTrue("mkdir mixed", mixedDir.mkdirs());
            for (String name : new String[] {"z.rigflow", "a.json", "m.rfb", "b.skel", "ignore.txt", "c.RIGFLOW"}) {
                Files.write(new File(mixedDir, name).toPath(), new byte[] {'a'});
            }

            Array<FileHandle> exportInputs = CliBatchSupport.resolveExportInputs(new FileHandle(mixedDir));
            assertEquals("export inputs size", 5, exportInputs.size);
            assertEquals("0", "a.json", exportInputs.get(0).name());
            assertEquals("1", "b.skel", exportInputs.get(1).name());
            assertEquals("2", "c.RIGFLOW", exportInputs.get(2).name());
            assertEquals("3", "m.rfb", exportInputs.get(3).name());
            assertEquals("4", "z.rigflow", exportInputs.get(4).name());

            Array<FileHandle> cleanInputs = CliBatchSupport.resolveCleanInputs(new FileHandle(mixedDir));
            assertEquals("clean inputs only .rigflow", 2, cleanInputs.size);
            assertEquals("clean 0", "c.RIGFLOW", cleanInputs.get(0).name());
            assertEquals("clean 1", "z.rigflow", cleanInputs.get(1).name());
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 120000)
    public void headlessImportThenExportPipelineAndCleanProject() throws Exception {
        TestFixtures.headless(() -> {
            File dir = TestFixtures.tempDir("rigflow-cli-pipeline");
            Editor editor = EditorGlobals.editor;
            SkeletonDataImporter prevImporter = editor.skeletonImporter;
            SkeletonJsonExporter prevJson = editor.jsonExporter;
            SkeletonBinaryExporter prevBin = editor.binaryExporter;
            ProjectIO prevIo = editor.projectIO;
            Project prevProject = editor.project;
            EditorCommandLine prevCli = EditorGlobals.commandLine;
            try {
                ProjectIO sentinelIo = new ProjectIO();
                setFinalField(editor, "skeletonImporter", new SkeletonDataImporter());
                editor.jsonExporter = new SkeletonJsonExporter();
                editor.binaryExporter = new SkeletonBinaryExporter();
                editor.projectIO = sentinelIo;

                // Write fixture skeleton JSON + export settings files
                File fixtureJson = new File(dir, "fixture-in.json");
                Files.write(fixtureJson.toPath(), TestFixtures.resourceBytes(TestFixtures.FIXTURE));

                File projectOut = new File(dir, "imported.rigflow");
                File exportOutDir = new File(dir, "exported");
                assertTrue("mkdir exportOutDir", exportOutDir.mkdirs());

                File jsonSettingsFile = new File(dir, "export-json.json");
                ExportJson ej = new ExportJson();
                ej.project = "placeholder";
                ej.output = "placeholder";
                ej.nonessential = true;
                ej.cleanUp = false;

                File binSettingsFile = new File(dir, "export-rfb.json");
                ExportBinary eb = new ExportBinary();
                eb.project = "placeholder";
                eb.output = "placeholder";
                eb.nonessential = true;
                eb.cleanUp = false;

                synchronized (Prefs.lock) {
                    Files.write(jsonSettingsFile.toPath(), Prefs.json.toJson(ej, Object.class).getBytes(StandardCharsets.UTF_8));
                    Files.write(binSettingsFile.toPath(), Prefs.json.toJson(eb, Object.class).getBytes(StandardCharsets.UTF_8));
                }

                // Queue export flags BEFORE import flag; canonical order must import into projectOut first, then export JSON + RFB
                EditorCommandLine pipelineCli = new EditorCommandLine(new String[] {
                        "-i", projectOut.getAbsolutePath(), "-o", exportOutDir.getAbsolutePath(), "-e", jsonSettingsFile.getAbsolutePath(),
                        "-i", projectOut.getAbsolutePath(), "-o", exportOutDir.getAbsolutePath(), "-e", binSettingsFile.getAbsolutePath(),
                        "-i", fixtureJson.getAbsolutePath(), "-o", projectOut.getAbsolutePath(), "-r", "hero_cli"
                });
                EditorGlobals.commandLine = pipelineCli;

                HeadlessCommandRunner.executeAll(pipelineCli);

                assertTrue("imported project exists", projectOut.isFile());
                File outJson = new File(exportOutDir, "hero_cli.json");
                File outRfb = new File(exportOutDir, "hero_cli.rfb");
                assertTrue("exported JSON exists: " + outJson, outJson.isFile());
                assertTrue("exported RFB exists: " + outRfb, outRfb.isFile());

                SkeletonData jd = new ImportSkeletonJsonReader(new NoAtlasAttachmentLoader()).readSkeletonData(new FileHandle(outJson));
                SkeletonData rd = new ImportSkeletonBinaryReader(new NoAtlasAttachmentLoader()).readSkeletonData(new FileHandle(outRfb));
                assertEquals("exported skeleton bone count agrees", jd.bones.size, rd.bones.size);
                assertNull("HeadlessCommandRunner clears editor.project after export", editor.project);

                // Verify cleanSingleProject removes redundant keys, saves project, and never replaces/mutates editor.projectIO
                Project dirtyProj = ExportScenes.fixture();
                TimelineModel rot = findRotateTimeline(dirtyProj.skeletons.first().animations.first());
                int beforeKeys = addRedundantMiddleKey(rot);
                File cleanFile = new File(dir, "dirty.rigflow");
                assertTrue("save dirty project", new ProjectIO().saveProject(dirtyProj, new FileHandle(cleanFile), true));

                int removed = CliBatchSupport.cleanSingleProject(new FileHandle(cleanFile), false, false);
                assertTrue("cleaned at least 1 key", removed >= 1);
                assertSame("editor.projectIO untouched by cleanSingleProject", sentinelIo, editor.projectIO);

                Project reloaded = new ProjectIO().loadProject(new FileHandle(cleanFile));
                TimelineModel reloadedRot = findRotateTimeline(reloaded.skeletons.first().animations.first());
                assertEquals("reloaded rotate timeline key count reduced by 1", beforeKeys - 1, reloadedRot.keys.size);
            } finally {
                EditorGlobals.commandLine = prevCli;
                setFinalField(editor, "skeletonImporter", prevImporter);
                editor.jsonExporter = prevJson;
                editor.binaryExporter = prevBin;
                editor.projectIO = prevIo;
                editor.project = prevProject;
                TestFixtures.deleteRecursively(dir);
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void multiSkeletonProjectImportRenamesCollidingSkeletons() throws Exception {
        TestFixtures.headless(() -> {
            File dir = TestFixtures.tempDir("rigflow-multi-import");
            Editor editor = EditorGlobals.editor;
            SkeletonDataImporter prevImporter = editor.skeletonImporter;
            ProjectIO prevIo = editor.projectIO;
            try {
                setFinalField(editor, "skeletonImporter", new SkeletonDataImporter());
                editor.projectIO = new ProjectIO();

                // Source project has 2 skeletons: "hero" and "pet"
                Project src = ExportScenes.fixture();
                SkeletonModel heroSrc = src.skeletons.first();
                heroSrc.name = "hero";
                SkeletonModel petSrc = new SkeletonModel(heroSrc, src);
                petSrc.name = "pet";
                src.skeletons.add(petSrc);

                // Destination project already has "hero"
                Project dst = ExportScenes.fixture();
                dst.skeletons.first().name = "hero";

                File srcFile = new File(dir, "source.rigflow");
                File dstFile = new File(dir, "dest.rigflow");
                assertTrue("save source project", new ProjectIO().saveProject(src, new FileHandle(srcFile), true));
                assertTrue("save dest project", new ProjectIO().saveProject(dst, new FileHandle(dstFile), true));

                ImportCommand cmd = new ImportCommand();
                cmd.inputPath = srcFile.getAbsolutePath();
                cmd.outputPath = dstFile.getAbsolutePath();
                SkeletonFileImporter.runImportThrowing(cmd);

                Project merged = new ProjectIO().loadProject(new FileHandle(dstFile));
                assertEquals("merged project has 3 skeletons", 3, merged.skeletons.size);
                Set<String> names = new HashSet<>();
                for (SkeletonModel s : merged.skeletons) {
                    names.add(s.name);
                }
                assertEquals("all 3 skeleton names are unique: " + names, 3, names.size());
                assertTrue("keeps original hero", names.contains("hero"));
                assertTrue("imports pet", names.contains("pet"));
            } finally {
                setFinalField(editor, "skeletonImporter", prevImporter);
                editor.projectIO = prevIo;
                TestFixtures.deleteRecursively(dir);
            }
            return null;
        });
    }

    @Test(timeout = 30000)
    public void toolArgsAppliesRegardlessOfOrderAroundRunToolAndRunWorkflow() {
        EditorCommandLine afterOrder = new EditorCommandLine(new String[] {
                "--run-tool", "project.create", "--tool-args", "{\"name\":\"HeroAfter\",\"fps\":60}"
        });
        assertTrue("headless", afterOrder.headless);
        assertEquals("extended command count", 1, afterOrder.extendedCommands.size);
        assertEquals("RUN_TOOL target", "project.create", afterOrder.extendedCommands.first().targetPath);
        assertEquals("tool-args after --run-tool", "{\"name\":\"HeroAfter\",\"fps\":60}", afterOrder.extendedCommands.first().extraArg);

        EditorCommandLine beforeOrder = new EditorCommandLine(new String[] {
                "--tool-args", "{\"name\":\"HeroBefore\",\"fps\":24}", "--run-tool", "project.create"
        });
        assertEquals("tool-args before --run-tool", "{\"name\":\"HeroBefore\",\"fps\":24}", beforeOrder.extendedCommands.first().extraArg);

        EditorCommandLine workflowAfter = new EditorCommandLine(new String[] {
                "--run-workflow", "audio_to_lipsync_puppet", "--tool-args", "{\"outInp\":\"custom.inp\"}"
        });
        assertEquals("RUN_WORKFLOW target", "audio_to_lipsync_puppet", workflowAfter.extendedCommands.first().targetPath);
        assertEquals("tool-args after --run-workflow", "{\"outInp\":\"custom.inp\"}", workflowAfter.extendedCommands.first().extraArg);
    }

    private static TimelineModel findRotateTimeline(AnimationModel anim) {
        for (TimelineGroupModel group : anim.timelineGroups) {
            for (TimelineModel tl : group.timelines) {
                if (tl.timelineClass == RotateTimeline.class) return tl;
            }
        }
        fail("RotateTimeline not found in " + anim.name);
        return null;
    }

    private static int addRedundantMiddleKey(TimelineModel rot) {
        rot.keys.clear();
        AnimationKey k0 = new AnimationKey(rot);
        k0.time = 0.0f;
        k0.setAngle(45.0f);
        AnimationKey k1 = new AnimationKey(rot);
        k1.time = 5.0f;
        k1.setAngle(45.0f);
        AnimationKey k2 = new AnimationKey(rot);
        k2.time = 10.0f;
        k2.setAngle(45.0f);
        AnimationKey k3 = new AnimationKey(rot);
        k3.time = 15.0f;
        k3.setAngle(90.0f);
        rot.keys.addAll(k0, k1, k2, k3);
        return rot.keys.size;
    }

    private static void setFinalField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
