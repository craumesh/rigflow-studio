package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.LoadScenes;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The window that opening a project with load warnings shows (MainMenu.openProject, showWarnings of the editor's ProjectIO), recorded before ProjectIO
 * changes: a MessageDetailsDialog titled "Project warnings" with a line of its own and the warnings as its details. The project is
 * {@link LoadScenes#twoSkeletons}: its second skeleton ("second") has a mesh with two vertices, which loading removes while
 * normalizing, so the warning says which skeleton it is about. The expected text was taken from the editor as it was before the
 * change (English UI). A screenshot of the stage with the dialog open goes to build/screenshots/project-warnings-two-skeletons.png.
 */
public class ProjectWarningsDialogGuiTest {
    private static final String TITLE = "Project warnings";
    private static final String MESSAGE = "The project was loaded with the following warnings:";
    private static final String DETAILS = "Removed attachment (too few vertices): [mesh: badge, skeleton: second, slot: arm_slot]\n"
            + "Deform keys truncated: [timeline: deform, mesh: [mesh: badge, slot: arm_slot], animation: walk, skeleton: second]\n"
            + "Deform keys truncated: [timeline: deform, mesh: [mesh: badge, slot: arm_slot], animation: walk, skeleton: second]\n"
            + "Deform keys truncated: [timeline: deform, mesh: [mesh: badge, slot: arm_slot], animation: walk, skeleton: second]";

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

    @Test(timeout = 300000)
    public void warningsOfAProjectWithTwoSkeletons() throws Exception {
        GuiApp.startEditing();
        File dir = TestFixtures.tempDir("rigflow-warnings-dialog");
        Cleanup.run(() -> {
            File file = GuiApp.ui(() -> LoadScenes.save(LoadScenes.twoSkeletons(), dir, "two-skeletons"));
            assertTrue("the project is opened", GuiApp.ui(() -> EditorGlobals.ui.mainMenu.openProject(new FileHandle(file))));
            GuiApp.waitFor("the \"" + TITLE + "\" dialog", 30000, () -> {
                EditorDialog top = EditorGlobals.ui.getTopDialog();
                return top != null && top.getClass().getSimpleName().equals("MessageDetailsDialog");
            });
            GuiApp.settle();
            EditorDialog dialog = GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
            File shot = GuiApp.screenshot("project-warnings-two-skeletons");
            System.out.println("  screenshot: " + shot.getAbsolutePath());

            assertEquals("title of the dialog", TITLE, GuiApp.ui(() -> dialog.getTitleLabel().getText().toString()));
            List<String> texts = labels(dialog);
            assertTrue("the dialog has the line \"" + MESSAGE + "\"; its labels: " + texts, texts.contains(MESSAGE));
            assertTrue("the dialog has the warnings as one text:\n" + DETAILS + "\nits labels: " + texts, texts.contains(DETAILS));
            assertTrue("the details name the second skeleton in the warning made while normalizing",
                    DETAILS.split("\n")[0].contains("skeleton: second"));
        }, GuiProjectFixture::cancelModeAndCloseDialogs, GuiApp::newProject, () -> TestFixtures.deleteRecursively(dir));
    }
}

