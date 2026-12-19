package com.ownProject.rigflow.test;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonWriter;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.cli.EditorCommandLine;
import com.ownProject.rigflow.editor.format.SkeletonBinaryExporter;
import com.ownProject.rigflow.editor.format.SkeletonJsonExporter;
import com.ownProject.rigflow.editor.importer.SkeletonDataImporter;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.undo.UndoManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Map;
import java.util.TreeMap;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Shared fixtures for headless and integration tests (editor/integration): a headless editor environment that is put
 * back afterwards, the hand-written skeleton fixture (resources/fixtures/skeleton/full-skeleton.json), project save and load,
 * skeleton export to JSON and .rfb, and the golden files (resources/fixtures/golden).
 * <p>
 * Golden files are recorded with {@code RIGFLOW_CAPTURE_GOLDENS=<folder>}: each test then writes its golden into that
 * folder instead of comparing. See {@code ProjectRoundTripTest} for the command.
 */
public final class TestFixtures {
    public static final String CAPTURE_ENV = "RIGFLOW_CAPTURE_GOLDENS";
    public static final String FIXTURE = "/fixtures/skeleton/full-skeleton.json";
    public static final String GOLDEN_DIR = "/fixtures/golden/";

    private TestFixtures() {
    }

    public interface Body<T> {
        T run() throws Exception;
    }

    /**
     * Runs the body with a headless editor (EditorGlobals.commandLine with headless=true, an Editor without UI flagged
     * headless, undo recording off) and puts those globals back afterwards, so other tests see what they saw before.
     */
    public static synchronized <T> T headless(Body<T> body) throws Exception {
        EditorCommandLine previousCommandLine = EditorGlobals.commandLine;
        Editor previousEditor = EditorGlobals.editor;
        boolean previousHeadlessFlag = previousEditor != null && previousEditor.headlessFlag;
        EditorCommandLine commandLine = new EditorCommandLine(new String[0]);
        commandLine.headless = true;
        EditorGlobals.commandLine = commandLine;
        Headless.editor(); // creates the Editor (headlessFlag = true) only when there is none
        EditorGlobals.editor.headlessFlag = true;
        boolean previousUndoDisabled = UndoManager.isDisabled();
        UndoManager.setDisabled(true); // as Editor does when it starts headless: no undo records, no project history
        try {
            return body.run();
        } finally {
            UndoManager.setDisabled(previousUndoDisabled);
            if (previousEditor == null) EditorGlobals.editor = null;
            else previousEditor.headlessFlag = previousHeadlessFlag;
            EditorGlobals.commandLine = previousCommandLine;
        }
    }

    /** An instance of the class without running its constructor (all fields null/0), as Headless.editor() does for Editor. */
    @SuppressWarnings("unchecked")
    public static <T> T allocate(Class<T> type) throws Exception {
        java.lang.reflect.Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        return (T)((sun.misc.Unsafe)unsafeField.get(null)).allocateInstance(type);
    }

    // ------------------------------------------------------------------ files

    public static File tempDir(String prefix) throws IOException {
        return Files.createTempDirectory(prefix).toFile();
    }

    public static void deleteRecursively(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        file.delete();
    }

    public static byte[] resourceBytes(String path) throws IOException {
        InputStream in = TestFixtures.class.getResourceAsStream(path);
        assertNotNull("test resource " + path, in);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    // ------------------------------------------------------------------ golden files

    /** The folder named by RIGFLOW_CAPTURE_GOLDENS, or null when the tests compare against the committed goldens. */
    public static File captureDir() {
        String value = System.getenv(CAPTURE_ENV);
        if (value == null || value.isEmpty()) return null;
        File dir = new File(value);
        dir.mkdirs();
        return dir;
    }

    public static void captureGolden(String name, byte[] bytes) throws IOException {
        File out = new File(captureDir(), name);
        Files.write(out.toPath(), bytes);
        System.out.println("  captured golden " + out.getAbsolutePath() + " (" + bytes.length + " bytes)");
    }

    /** The committed golden file; a missing golden fails the test (it never skips). */
    public static byte[] golden(String name) throws IOException {
        InputStream in = TestFixtures.class.getResourceAsStream(GOLDEN_DIR + name);
        if (in == null) {
            fail("golden file missing: src/app/src/test/resources" + GOLDEN_DIR + name + " (record it with " + CAPTURE_ENV + "=<folder>)");
        }
        in.close();
        return resourceBytes(GOLDEN_DIR + name);
    }

    // ------------------------------------------------------------------ the fixture skeleton

    /** Imports resources/fixtures/skeleton/full-skeleton.json into a new project (no default skeleton). Needs {@link #headless}. */
    public static Project importFixture(StringBuilder warnings) throws Exception {
        File dir = tempDir("rigflow-test-fixture");
        try {
            File json = new File(dir, "full-skeleton.json");
            Files.write(json.toPath(), resourceBytes(FIXTURE));
            Project project = new Project();
            new SkeletonDataImporter().importSkeleton(project, new FileHandle(json), "skeleton", 1.0f, warnings);
            return project;
        } finally {
            deleteRecursively(dir);
        }
    }

    public static SkeletonModel skeleton(Project project) {
        assertEquals("skeletons in the project", 1, project.skeletons.size);
        return project.skeletons.first();
    }

    /** The model after import, as the fixture file describes it. Counts what a hand-written file put in. */
    public static void assertFixtureComplete(String what, SkeletonModel s) {
        assertEquals(what + ": skeleton name", "skeleton", s.name);
        assertEquals(what + ": project fps", 24, (long)s.project.fps);
        assertEquals(what + ": bones", 11, s.bones.size);
        assertNotNull(what + ": Korean bone name", s.findBone("손목"));
        assertEquals(what + ": bone depth of the Korean bone (손목 < arm_lower < arm_upper < spine < hip < root)", 5, depth(s.findBone("손목")));
        assertEquals(what + ": slots", 6, s.slots.size);
        assertEquals(what + ": IK constraints", 1, s.ikConstraints.size);
        assertEquals(what + ": transform constraints", 1, s.transformConstraints.size);
        assertEquals(what + ": path constraints", 1, s.pathConstraints.size);
        assertEquals(what + ": constraints in order", 3, s.constraints.size);
        assertEquals(what + ": skins besides default", 1, s.skins.size);
        assertEquals(what + ": events", 3, s.events.size);
        assertEquals(what + ": animations", 2, s.animations.size);

        int regions = 0, meshes = 0, weightedMeshes = 0, boundingBoxes = 0, paths = 0, placeholders = 0, other = 0;
        int maxWeightBones = 0;
        for (AttachmentModel a : s.attachments) {
            if (a instanceof RegionAttachmentModel) regions++;
            else if (a instanceof MeshAttachmentModel) {
                meshes++;
                MeshAttachmentModel mesh = (MeshAttachmentModel)a;
                if (mesh.weighted) {
                    weightedMeshes++;
                    maxWeightBones = Math.max(maxWeightBones, mesh.weights.bones.size);
                }
            } else if (a instanceof BoundingBoxAttachmentModel) boundingBoxes++;
            else if (a instanceof PathAttachmentModel) paths++;
            else if (a instanceof SkinPlaceholderModel) placeholders++;
            else other++;
        }
        assertEquals(what + ": region attachments (body, arm, arm2, body-alt)", 4, regions);
        assertEquals(what + ": mesh attachments (cloth, badge)", 2, meshes);
        assertEquals(what + ": weighted meshes", 1, weightedMeshes);
        assertEquals(what + ": bones weighting the mesh", 2, maxWeightBones);
        assertEquals(what + ": bounding boxes", 1, boundingBoxes);
        assertEquals(what + ": path attachments", 1, paths);
        assertEquals(what + ": skin placeholders", 1, placeholders);
        assertEquals(what + ": other attachments", 0, other);

        // timelines of both animations by runtime class: "<class>=<timelines>/<keys>"
        Map<String, int[]> timelines = new TreeMap<>();
        for (AnimationModel animation : s.animations)
            for (TimelineGroupModel group : animation.timelineGroups)
                for (TimelineModel timeline : group.timelines) {
                    int[] counts = timelines.get(timeline.timelineClass.getSimpleName());
                    if (counts == null) timelines.put(timeline.timelineClass.getSimpleName(), counts = new int[2]);
                    counts[0]++;
                    counts[1] += timeline.keys.size;
                }
        StringBuilder actual = new StringBuilder();
        for (Map.Entry<String, int[]> e : timelines.entrySet()) actual.append(e.getKey()).append('=').append(e.getValue()[0]).append('/').append(e.getValue()[1]).append(' ');
        assertEquals(what + ": timelines/keys by type, both animations", EXPECTED_TIMELINES, actual.toString().trim());
    }

    /** Timelines and keys per type over both animations, worked out from the fixture file by hand. */
    private static final String EXPECTED_TIMELINES = "AttachmentTimeline=1/4 DeformTimeline=3/9 DrawOrderTimeline=1/2 EventTimeline=3/4 "
            + "IkConstraintTimeline=2/5 PathConstraintMixTimeline=1/2 PathConstraintPositionTimeline=1/2 RotateTimeline=4/14 ScaleTimeline=1/3 "
            + "ShearTimeline=1/2 TransformConstraintTimeline=1/2 TranslateTimeline=2/5 TwoColorTimeline=3/7";

    private static int depth(com.ownProject.rigflow.editor.model.BoneModel bone) {
        int d = 0;
        for (com.ownProject.rigflow.editor.model.BoneModel b = bone; b.parent != null; b = b.parent) d++;
        return d;
    }

    // ------------------------------------------------------------------ save, load, export

    public static void saveProject(Project project, File file) throws IOException {
        assertTrue("project saved: " + file, new ProjectIO().saveProject(project, new FileHandle(file), false));
    }

    public static Project loadProject(File file) throws Exception {
        return new ProjectIO().loadProject(new FileHandle(file));
    }

    /** The skeleton exported as JSON (compact, non-pretty), as bytes. */
    public static byte[] exportJson(SkeletonModel skeleton, boolean nonessential, boolean cleanUp) throws IOException {
        File file = File.createTempFile("rigflow-export", ".json");
        try {
            StringBuilder report = new StringBuilder();
            new SkeletonJsonExporter().exportSkeleton(skeleton, new FileHandle(file), JsonWriter.OutputType.json, false, nonessential, cleanUp, report);
            return Files.readAllBytes(file.toPath());
        } finally {
            file.delete();
        }
    }

    /** The skeleton exported to the binary (.rfb) format, as bytes. */
    public static byte[] exportRfb(SkeletonModel skeleton, boolean nonessential, boolean cleanUp) throws IOException {
        File file = File.createTempFile("rigflow-export", ".rfb");
        try {
            StringBuilder report = new StringBuilder();
            SkeletonBinaryExporter.INSTANCE.exportTo(skeleton, new FileHandle(file), nonessential, cleanUp, report);
            return Files.readAllBytes(file.toPath());
        } finally {
            file.delete();
        }
    }
}
