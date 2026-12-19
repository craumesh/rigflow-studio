package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import com.ownProject.rigflow.editor.format.RigflowProjectFormat;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The error window of a project that does not open (MainMenu.openProject), recorded before ProjectIO changes: a window titled
 * "Error opening project" whose text depends on what failed and on the versionString of the editor's ProjectIO, the version text that the last load
 * read from a file. Four cases (English UI):
 * <ol>
 * <li>a file that is not a project (the container header is wrong);</li>
 * <li>a project whose header is right and whose payload is cut off (RigflowProjectFormat.unwrapPayload fails);</li>
 * <li>a project whose schema version is above the one this editor writes (200): ProjectIO.readProject refuses it before it reads the
 * version text, and the window is the plain one (MainMenu.openProject looks for the cause text "Unknown Rigflow project version",
 * which is not the text ProjectIO throws: "Unknown RigFlow project schema version"), so no "newer version" hint shows (the existing behavior);</li>
 * <li>a project that opens, then the cut-off file of case 2: the window shows the version text of the project that was opened
 * before, because the failing load never got to read one (the existing behavior, recorded as it is).</li>
 * </ol>
 * Cases 1 to 3 start with the versionString of the editor's ProjectIO at null, so that what an earlier test loaded does not decide the text; the value is
 * put back afterwards. Screenshots of the stage with the window open go to build/screenshots/open-project-failure-1.png to -4.png.
 */
public class OpenProjectFailureDialogGuiTest {
    private static final String TITLE = "Error opening project";
    private static final String SORRY = "Sorry, an error occurred while reading the project file.";
    private static final String PLAIN = SORRY;
    private static final String WITH_VERSION = SORRY + "\n\nProject version: 2.0.0\n\nRigflow version: 1.0.0";

    /** The text of every label under the actor, one entry per label. */
    private static List<String> labels(Actor root) {
        return GuiApp.ui(() -> {
            List<String> texts = new ArrayList<>();
            collectLabels(root, texts);
            return texts;
        });
    }

    private static void collectLabels(Actor actor, List<String> texts) {
        if (actor instanceof Label) texts.add(((Label)actor).getText().toString());
        if (actor instanceof Group) for (Actor child : ((Group)actor).getChildren()) collectLabels(child, texts);
    }

    /** Opens the file in the editor, which fails; checks the error window (title, text), leaves a screenshot, and closes it. */
    private static void openFails(File file, String message, String shotName) {
        assertFalse("opening " + file.getName() + " fails", GuiApp.ui(() -> EditorGlobals.ui.mainMenu.openProject(new FileHandle(file))));
        GuiApp.waitFor("the \"" + TITLE + "\" window", 30000, () -> EditorGlobals.ui.getTopDialog() instanceof MessageDetailsDialog);
        GuiApp.settle();
        EditorDialog dialog = GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        File shot = GuiApp.screenshot(shotName);
        System.out.println("  screenshot: " + shot.getAbsolutePath());
        assertEquals("title of the window", TITLE, GuiApp.ui(() -> dialog.getTitleLabel().getText().toString()));
        List<String> texts = labels(dialog);
        assertTrue("the window has the text \"" + message + "\"; its labels: " + texts, texts.contains(message));
        GuiProjectFixture.cancelModeAndCloseDialogs();
    }

    private static void writeVarInt(ByteArrayOutputStream out, int value) {
        while ((value & ~0x7F) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    /** The golden project cut off after its header and 10 bytes of the payload. */
    private static byte[] truncatedProject() throws Exception {
        byte[] golden = TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow");
        return Arrays.copyOf(golden, 20 + 10);
    }

    /** The golden project with its first varint (the schema version) replaced by 201, wrapped again. */
    private static byte[] newerSchemaProject() throws Exception {
        byte[] golden = TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow");
        RigflowProjectFormat.UnwrappedProject unwrapped = RigflowProjectFormat.unwrapPayload(golden);
        byte[] raw = unwrapped.rawPayload;
        int head = 0;
        while ((raw[head] & 0x80) != 0) head++;
        head++;
        ByteArrayOutputStream changed = new ByteArrayOutputStream();
        writeVarInt(changed, RigflowProjectFormat.SCHEMA_VERSION_CODE + 1);
        changed.write(raw, head, raw.length - head);
        return RigflowProjectFormat.wrapPayload(changed.toByteArray(), unwrapped.skeletonCount);
    }

    /** Runs the body in a new work folder, with the versionString of the editor's ProjectIO set to {@code start} first; the editor and the value are put back. */
    private static void run(String start, FolderBody body) throws Exception {
        GuiApp.startEditing();
        File dir = TestFixtures.tempDir("rigflow-open-failure");
        ProjectIO projectIO = EditorGlobals.editor.projectIO;
        String previous = projectIO.versionString;
        Cleanup.run(() -> {
            projectIO.versionString = start;
            body.run(dir);
        }, GuiProjectFixture::cancelModeAndCloseDialogs, GuiApp::newProject, () -> projectIO.versionString = previous,
                () -> TestFixtures.deleteRecursively(dir));
    }

    private interface FolderBody {
        void run(File dir) throws Exception;
    }

    @Test(timeout = 300000)
    public void a_notAProjectFile() throws Exception {
        run(null, dir -> {
            File file = new File(dir, "not-a-project.rigflow");
            Files.write(file.toPath(), "This is not a RigFlow project, only some text of more than twenty bytes.".getBytes(StandardCharsets.UTF_8));
            openFails(file, PLAIN, "open-project-failure-1");
        });
    }

    @Test(timeout = 300000)
    public void b_payloadCutOff() throws Exception {
        run(null, dir -> {
            File file = new File(dir, "cut-off.rigflow");
            Files.write(file.toPath(), truncatedProject());
            openFails(file, PLAIN, "open-project-failure-2");
        });
    }

    @Test(timeout = 300000)
    public void c_schemaVersionAboveTheEditors() throws Exception {
        run(null, dir -> {
            File file = new File(dir, "newer.rigflow");
            Files.write(file.toPath(), newerSchemaProject());
            openFails(file, PLAIN, "open-project-failure-3");
        });
    }

    @Test(timeout = 300000)
    public void d_versionTextOfTheProjectOpenedBeforeShowsInTheWindow() throws Exception {
        run(null, dir -> {
            File good = new File(dir, "good.rigflow");
            GuiApp.ui(() -> {
                TestFixtures.saveProject(TestFixtures.importFixture(new StringBuilder()), good);
                return null;
            });
            assertTrue("the project opens", GuiApp.ui(() -> EditorGlobals.ui.mainMenu.openProject(new FileHandle(good))));
            GuiApp.settle();
            assertFalse("opening the project shows no window", GuiApp.ui(() -> EditorGlobals.ui.isDialogOpen()));
            assertEquals("the version text that the load of the project left", "2.0.0", EditorGlobals.editor.projectIO.versionString);
            File file = new File(dir, "cut-off.rigflow");
            Files.write(file.toPath(), truncatedProject());
            openFails(file, WITH_VERSION, "open-project-failure-4");
        });
    }
}
