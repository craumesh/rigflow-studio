package com.ownProject.rigflow.test;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.importer.SkeletonDataImporter;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Projects made from the fixture skeleton (fixtures/skeleton/full-skeleton.json) whose loading cleans something up, and what loading
 * one gives: the project or the error, and the load warnings. Everything here needs {@link TestFixtures#headless}.
 * <ul>
 * <li>{@link #emptyTimeline}: an empty timeline first in the first group of the first animation; loading removes it while
 * validating (AnimationModel.validateLoaded, "Removed empty dopesheet timeline").</li>
 * <li>{@link #fewVertices}: the first mesh that is not a linked mesh keeps 2 vertices; loading removes it while normalizing
 * (SkeletonModel.normalizeLoaded, "Removed attachment (too few vertices)") and truncates its deform keys.</li>
 * <li>{@link #wrongKeyGroups}: the empty timeline of emptyTimeline, and every key points at a group that is not its
 * timeline's, so each timeline that is validated warns "Fixed group for animation key" once per key.</li>
 * <li>{@link #twoSkeletons}: the fixture imported twice ("skeleton" and "second"), the mesh of the second skeleton cut as in
 * fewVertices, so a warning made while normalizing is about a project with two skeletons.</li>
 * </ul>
 */
public final class LoadScenes {
    private LoadScenes() {
    }

    public static Project emptyTimeline() throws Exception {
        Project project = TestFixtures.importFixture(new StringBuilder());
        addEmptyTimeline(TestFixtures.skeleton(project));
        return project;
    }

    public static Project fewVertices() throws Exception {
        Project project = TestFixtures.importFixture(new StringBuilder());
        cutFirstMesh(TestFixtures.skeleton(project));
        return project;
    }

    public static Project wrongKeyGroups() throws Exception {
        Project project = TestFixtures.importFixture(new StringBuilder());
        SkeletonModel skeleton = TestFixtures.skeleton(project);
        TimelineGroupModel first = addEmptyTimeline(skeleton);
        TimelineGroupModel other = null;
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                if (group != first && other == null) other = group;
            }
        }
        assertNotNull("a second timeline group in the fixture", other);
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                for (TimelineModel timeline : group.timelines) {
                    for (AnimationKey key : timeline.keys) key.timelineGroupModel = group == first ? other : first;
                }
            }
        }
        return project;
    }

    public static Project twoSkeletons() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-load-scenes");
        try {
            File json = new File(dir, "full-skeleton.json");
            Files.write(json.toPath(), TestFixtures.resourceBytes(TestFixtures.FIXTURE));
            Project project = new Project();
            StringBuilder warnings = new StringBuilder();
            new SkeletonDataImporter().importSkeleton(project, new FileHandle(json), "skeleton", 1.0f, warnings);
            new SkeletonDataImporter().importSkeleton(project, new FileHandle(json), "second", 1.0f, warnings);
            assertEquals("skeletons", 2, project.skeletons.size);
            cutFirstMesh(project.skeletons.get(1));
            return project;
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static TimelineGroupModel addEmptyTimeline(SkeletonModel skeleton) {
        AnimationModel animation = skeleton.animations.first();
        TimelineGroupModel group = animation.timelineGroups.first();
        TimelineModel source = group.timelines.first();
        TimelineModel empty = new TimelineModel();
        empty.timelineGroup = group;
        empty.timelineClass = source.timelineClass;
        empty.slot = source.slot;
        group.timelines.insert(0, empty);
        return group;
    }

    private static void cutFirstMesh(SkeletonModel skeleton) {
        for (AttachmentModel attachment : skeleton.attachments) {
            if (attachment instanceof MeshAttachmentModel && !((MeshAttachmentModel)attachment).isLinkedMesh()) {
                ((MeshAttachmentModel)attachment).vertices = new FloatArray(new float[] {0, 0, 1, 1});
                return;
            }
        }
        fail("a mesh that is not a linked mesh in " + skeleton.name);
    }

    /** Keys whose group is not their timeline's group, in all skeletons. */
    public static int keysInWrongGroup(Project project) {
        int count = 0;
        for (SkeletonModel skeleton : project.skeletons) {
            for (AnimationModel animation : skeleton.animations) {
                for (TimelineGroupModel group : animation.timelineGroups) {
                    for (TimelineModel timeline : group.timelines) {
                        for (AnimationKey key : timeline.keys) {
                            if (key.timelineGroupModel != timeline.timelineGroup) count++;
                        }
                    }
                }
            }
        }
        return count;
    }

    public static File save(Project project, File dir, String name) throws Exception {
        File file = new File(dir, name + ".rigflow");
        TestFixtures.saveProject(project, file);
        return file;
    }

    /** What loading a file gave: the project and the warnings, or the error. */
    public static final class Loaded {
        public Project project;
        public Throwable error;
        public List<String> warnings = new ArrayList<>();

        public void assertLoaded(String what) {
            if (error != null) {
                Throwable root = error;
                while (root.getCause() != null) root = root.getCause();
                fail(what + ": loading failed: " + error + "\n  root: " + root + " at "
                        + (root.getStackTrace().length > 0 ? root.getStackTrace()[0] : "?"));
            }
        }

        public int count(String prefix) {
            int count = 0;
            for (String warning : warnings) if (warning.startsWith(prefix)) count++;
            return count;
        }
    }

    public static Loaded load(ProjectIO io, File file) {
        Loaded loaded = new Loaded();
        try {
            loaded.project = io.loadProject(new FileHandle(file));
        } catch (Throwable e) {
            loaded.error = e;
        }
        loaded.warnings = warnings(io);
        return loaded;
    }

    /**
     * Loads the file with a new ProjectIO that is also the editor's (EditorGlobals.editor.projectIO), as an editor window does,
     * and puts the editor's previous ProjectIO back. Needs {@link TestFixtures#headless}.
     */
    public static Loaded loadWithEditorIO(File file) {
        ProjectIO previous = EditorGlobals.editor.projectIO;
        ProjectIO io = new ProjectIO();
        EditorGlobals.editor.projectIO = io;
        try {
            return load(io, file);
        } finally {
            EditorGlobals.editor.projectIO = previous;
        }
    }

    /**
     * Loads the file with a new ProjectIO of its own while the editor has the ProjectIO given (null: none, as with --headless).
     * The editor's previous ProjectIO is put back. Needs {@link TestFixtures#headless}.
     */
    public static Loaded loadWithOwnIO(File file, ProjectIO editorIO) {
        ProjectIO previous = EditorGlobals.editor.projectIO;
        EditorGlobals.editor.projectIO = editorIO;
        try {
            return load(new ProjectIO(), file);
        } finally {
            EditorGlobals.editor.projectIO = previous;
        }
    }

    /**
     * The warnings of the last load: ProjectIO's field "warnings", read without clearing it, whether it belongs to the class
     * or to the instance.
     */
    @SuppressWarnings("unchecked")
    public static List<String> warnings(ProjectIO io) {
        try {
            Field field = ProjectIO.class.getDeclaredField("warnings");
            field.setAccessible(true);
            Array<String> warnings = (Array<String>)field.get(Modifier.isStatic(field.getModifiers()) ? null : io);
            List<String> list = new ArrayList<>();
            for (String warning : warnings) list.add(warning);
            return list;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("ProjectIO.warnings", e);
        }
    }

    public static String sha256(File file) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file.toPath()));
        StringBuilder text = new StringBuilder();
        for (byte b : digest) text.append(String.format("%02x", b));
        return text.toString();
    }
}
