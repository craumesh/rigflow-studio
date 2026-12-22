package org.rigflow.editor.agent;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.files.RecentPathType;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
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
import java.util.ArrayList;
import java.util.List;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertTrue;

/** A project made by tools opens in the real editor, with its meshes and pictures. */
public final class AgentAttachmentOpenGuiTest {
    @Test(timeout = 60000)
    public void aProjectMadeByToolsOpensInTheEditor() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        Path ws = Files.createTempDirectory("rigflow-attachments-gui");
        File file = ws.resolve("made.rigflow").toFile();
        Cleanup.run(() -> {
            assertFalse("this is not the main thread", EditorGlobals.editor.mainThread == Thread.currentThread());
            AgentAttachmentSaveTest.writeImage(ws.resolve("art/in.png"));
            Files.writeString(ws.resolve("shape.svg"), "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\">"
                    + "<path id=\"tri\" d=\"M10 10 L60 10 L35 60 Z\" fill=\"#f00\"/></svg>");
            AgentSession session = new AgentSession(ws);
            HeadTurnScenes.call(session, "project.create", "{\"name\":\"made\"}");
            HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"low\",\"parent\":\"root\",\"x\":5,\"y\":10,\"rotation\":90,\"length\":20}");
            HeadTurnScenes.call(session, "bone.upsert", "{\"name\":\"high\",\"parent\":\"low\",\"x\":20,\"rotation\":-30,\"length\":20}");
            HeadTurnScenes.call(session, "mesh.generate_smart_mesh", "{\"slot\":\"part\",\"imagePath\":\"art/in.png\"}");
            HeadTurnScenes.call(session, "weights.auto_bind", "{\"slot\":\"part\"}");
            HeadTurnScenes.call(session, "import.image_attachment",
                    "{\"slot\":\"photo\",\"bone\":\"high\",\"imagePath\":\"art/in.png\",\"width\":48,\"height\":36}");
            HeadTurnScenes.call(session, "import.svg", "{\"path\":\"shape.svg\"}");
            HeadTurnScenes.call(session, "project.save", "{\"path\":\"made.rigflow\"}");

            FileHandle handle = new FileHandle(file);
            assertTrue("the project opens", GuiApp.ui(() -> {
                if (!EditorGlobals.ui.mainMenu.openProject(handle)) return false;
                EditorGlobals.ui.mainMenu.finishProjectLoad(handle, true, true);
                return true;
            }));
            GuiApp.settle();
            SkeletonModel opened = GuiApp.skeleton();
            assertEquals("skeleton", "made", opened.name);
            assertEquals("attachments", List.of("part: part_mesh", "photo: photo", "svg_tri: tri"), GuiApp.ui(() -> {
                List<String> out = new ArrayList<>();
                for (AttachmentModel a : opened.attachments) out.add(a.slot.name + ": " + a.name);
                out.sort(null);
                return out;
            }));
            MeshAttachmentModel mesh = (MeshAttachmentModel) opened.findSlot("part").activeAttachment;
            assertEquals("bones of the mesh", 3, mesh.weights.bones.size);
            RegionAttachmentModel image = (RegionAttachmentModel) opened.findSlot("photo").activeAttachment;
            GuiApp.waitFor("the pictures", 10000, () -> mesh.imageFileItem != null && image.imageFileItem != null);
            GuiApp.checkErrors();
        }, GuiProjectFixture::cancelModeAndCloseDialogs,
                GuiApp::newProject,
                () -> GuiProjectFixture.forgetRecent(RecentPathType.projectFile, false, file),
                () -> TestFixtures.deleteRecursively(ws.toFile()),
                GuiApp::checkErrors);
    }
}
