package org.rigflow.editor.project.io;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.files.RecentPathType;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.test.Cleanup;
import org.rigflow.test.GuiApp;
import org.rigflow.test.GuiProjectFixture;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertTrue;

/** A project saved without the places of weighted vertices on their bones opens in the real editor. */
public final class MissingWeightPositionsGuiTest {
    @Test(timeout = 60000)
    public void theEditorOpensTheProjectAndDrawsTheMeshInPlace() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        Path ws = Files.createTempDirectory("rigflow-positions-gui");
        File file = ws.resolve("made.rigflow").toFile();
        Cleanup.run(() -> {
            AgentSession session = MissingWeightPositionsTest.session(ws);
            SkeletonModel made = session.ensureActiveSkeleton("made");
            float[] before = MissingWeightPositionsTest.vertices(made);
            MissingWeightPositionsTest.removePositions(made);
            HeadTurnScenes.call(session, "project.save", "{\"path\":\"made.rigflow\"}");

            FileHandle handle = new FileHandle(file);
            assertTrue("the project opens", GuiApp.ui(() -> {
                if (!EditorGlobals.ui.mainMenu.openProject(handle)) return false;
                EditorGlobals.ui.mainMenu.finishProjectLoad(handle, true, true);
                return true;
            }));
            GuiApp.settle();
            GuiApp.checkErrors();
            SkeletonModel opened = GuiApp.skeleton();
            assertEquals("skeleton", "made", opened.name);
            assertTrue("the opened skeleton is another object", opened != made);
            float[] shown = GuiApp.ui(() -> MissingWeightPositionsTest.mesh(opened).worldVertices.toArray());
            MissingWeightPositionsTest.assertSame("in the editor", before, shown);
        }, GuiProjectFixture::cancelModeAndCloseDialogs,
                GuiApp::newProject,
                () -> GuiProjectFixture.forgetRecent(RecentPathType.projectFile, false, file),
                () -> TestFixtures.deleteRecursively(ws.toFile()),
                GuiApp::checkErrors);
    }
}
