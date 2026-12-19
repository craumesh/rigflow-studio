package com.ownProject.rigflow.editor;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.export.ui.ExportDialog;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.filebrowser.FilePathField;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * One editing session through real input, step by step (methods run in name order):
 * images folder and drag and drop, mesh conversion and Trace, animation keys and playback, save and reopen,
 * and PNG / GIF / AVI / MOV export (the last ones render through frame buffers and write the files).
 */
public class EditorWorkflowGuiTest {
    private static File workDir;
    private static File projectFile;

    private static File work() throws Exception {
        if (workDir == null) workDir = Files.createTempDirectory("rigflow-gui").toFile();
        return workDir;
    }

    private static SkeletonModel skeleton() {
        return GuiApp.ui(() -> (SkeletonModel)EditorGlobals.editor.project.skeletons.first());
    }

    private static BoneModel root() {
        return GuiApp.ui(() -> (BoneModel)skeleton().bones.first());
    }

    private static AttachmentModel attachment() {
        return GuiApp.ui(() -> skeleton().attachments.size == 0 ? null : (AttachmentModel)skeleton().attachments.first());
    }

    /** The tree node whose row actor is the given actor. */
    private static com.badlogic.gdx.scenes.scene2d.ui.Tree.Node nodeOf(com.badlogic.gdx.utils.Array<?> nodes, Actor actor) {
        for (Object o : nodes) {
            com.badlogic.gdx.scenes.scene2d.ui.Tree.Node n = (com.badlogic.gdx.scenes.scene2d.ui.Tree.Node)o;
            if (n.getActor() == actor) return n;
            com.badlogic.gdx.scenes.scene2d.ui.Tree.Node c = nodeOf(n.getChildren(), actor);
            if (c != null) return c;
        }
        return null;
    }

    /** Marks the project as saved so commands that discard it do not ask first. */
    private static void markClean() {
        GuiApp.ui(() -> {
            UndoManager.markClean();
            EditorGlobals.editor.project.backedUpStateHash = UndoManager.getStateHash();
            EditorGlobals.editor.project.lastCheckedStateHash = UndoManager.getStateHash();
            return null;
        });
    }

    private static void newProject() {
        markClean();
        GuiApp.key(GLFW.GLFW_KEY_N, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT);
        GuiApp.waitFor("a new project", 10000, () -> EditorGlobals.editor.project.skeletons.size == 1
                && ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).bones.size == 1
                && ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).attachments.size == 0);
        GuiApp.settle();
    }

    private static void setFrame(int frame) {
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.ui.dopesheet, "currentFrameField")), String.valueOf(frame));
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("frame " + frame, 5000, () -> (int)EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame == frame);
    }

    private static float rootRotation() {
        return GuiApp.ui(() -> root().getActiveRotation());
    }

    private static void setAnimateMode(boolean animate) {
        if (GuiApp.ui(() -> EditorGlobals.editor.animateMode) != animate) GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.topBar.setupButton));
        GuiApp.waitFor(animate ? "animate mode" : "setup mode", 5000, () -> EditorGlobals.editor.animateMode == animate);
        GuiApp.settle();
    }

    @Test(timeout = 180000)
    public void a_newProject() {
        GuiApp.startEditing();
        setAnimateMode(false);
        newProject();
    }

    @Test(timeout = 180000)
    public void b_imagesFolderAndDragImageIntoViewport() throws Exception {
        GuiApp.startEditing();
        File images = new File(work(), "images");
        assertTrue("images folder", images.mkdirs() || images.isDirectory());
        BufferedImage head = new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = head.createGraphics();
        g.setColor(new Color(230, 120, 60));
        g.fillOval(5, 5, 110, 110);
        g.dispose();
        ImageIO.write(head, "png", new File(images, "head.png"));

        GuiApp.click(GuiApp.label("Images"));
        Actor pathField = GuiApp.ui(() -> GuiApp.getField(EditorGlobals.tree.propertyPanels.imagesPropertyContainer, "textField"));
        GuiApp.replaceText(pathField, images.getAbsolutePath());
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        // Expand the Images folder (what a click on its arrow does).
        Label imagesRow = GuiApp.label("Images");
        GuiApp.ui(() -> {
            com.badlogic.gdx.scenes.scene2d.ui.Tree.Node node = nodeOf(EditorGlobals.tree.selectionHistory.getRootNodes(), imagesRow);
            assertNotNull("Images tree node", node);
            node.setExpanded(true);
            return null;
        });
        GuiApp.waitFor("the head image in the tree", 10000, () -> GuiApp.label("head") != null);
        Label headRow = GuiApp.label("head");
        Vector2 from = GuiApp.center(headRow);
        Vector2 to = GuiApp.ui(() -> new Vector2(EditorGlobals.editor.worldToScreen(0, 150)));
        GuiApp.drag(from, to);
        GuiApp.waitFor("a region attachment", 10000, () -> skeleton().attachments.size == 1);
        assertTrue("region attachment", GuiApp.ui(() -> attachment() instanceof RegionAttachmentModel));
        assertEquals("one slot", 1L, (long)GuiApp.ui(() -> skeleton().slots.size));
    }

    @Test(timeout = 180000)
    public void c_meshAndTrace() {
        GuiApp.startEditing();
        AttachmentModel region = attachment();
        assertNotNull("attachment from the previous step", region);
        GuiApp.click(GuiApp.ui(() -> region.getItemTreeNode(false).getActor()));
        GuiApp.clickButton("Mesh");
        GuiApp.waitFor("the mesh attachment", 10000, () -> attachment() instanceof MeshAttachmentModel);
        int before = GuiApp.ui(() -> ((MeshAttachmentModel)attachment()).hullLength);
        GuiApp.clickButton("Edit Mesh");
        GuiApp.clickButton("Trace");
        Button ok = GuiApp.button("OK");
        GuiApp.waitFor("the trace to finish", 30000, () -> !ok.isDisabled());
        GuiApp.click(ok);
        GuiApp.key(GLFW.GLFW_KEY_ESCAPE, 0); // leave Edit Mesh
        GuiApp.settle();
        int after = GuiApp.ui(() -> ((MeshAttachmentModel)attachment()).hullLength);
        assertTrue("traced hull has more vertices (" + before + " -> " + after + ")", after > before);
    }

    @Test(timeout = 180000)
    public void d_animationKeysInterpolate() {
        GuiApp.startEditing();
        setAnimateMode(true);
        GuiApp.click(GuiApp.ui(() -> root().getItemTreeNode(false).getActor()));
        setFrame(0);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateKeyButton));
        setFrame(30);
        GuiApp.replaceText(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateField), "90");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateKeyButton));
        setFrame(15);
        float r = rootRotation();
        assertTrue("rotation halfway between the keys: " + r, Math.abs(r - 45) < 0.5f);
    }

    @Test(timeout = 180000)
    public void e_playback() {
        GuiApp.startEditing();
        setAnimateMode(true);
        setFrame(0);
        Button play = GuiApp.ui(() -> EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton);
        GuiApp.click(play);
        GuiApp.waitFor("playback to advance", 10000, () -> EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame > 5);
        assertTrue("playing", GuiApp.ui(() -> EditorGlobals.editor.isPlayingAnimation()));
        GuiApp.click(play);
        GuiApp.waitFor("playback to stop", 5000, () -> !EditorGlobals.editor.isPlayingAnimation());
        setAnimateMode(false);
    }

    @Test(timeout = 180000)
    public void f_saveAndReopen() throws Exception {
        GuiApp.startEditing();
        projectFile = new File(work(), "workflow.rigflow");
        Files.write(projectFile.toPath(), new byte[0]);
        int hull = GuiApp.ui(() -> ((MeshAttachmentModel)attachment()).hullLength);
        GuiApp.ui(() -> {
            EditorGlobals.editor.project.setFilePath(projectFile.getAbsolutePath());
            return null;
        });
        GuiApp.key(GLFW.GLFW_KEY_S, GLFW.GLFW_MOD_CONTROL); // the project has a file, so Ctrl+S saves without a file dialog
        // A project that was never saved has no editor version yet, so the editor warns before writing it.
        GuiApp.waitFor("the save or the version warning", 20000, () -> projectFile.length() > 0
                || EditorGlobals.ui.getTopDialog() != null && EditorGlobals.ui.getTopDialog().getClass().getSimpleName().equals("UnsavedCancelDialog"));
        if (projectFile.length() == 0) GuiApp.clickButton("Save");
        GuiApp.waitFor("the project file", 20000, () -> projectFile.length() > 0 && UndoManager.isClean() && EditorGlobals.ui.getTopDialog() == null);
        newProject();
        GuiApp.ui(() -> EditorGlobals.ui.mainMenu.openProject(new FileHandle(projectFile)));
        GuiApp.waitFor("the reopened project", 20000, () -> ((SkeletonModel)EditorGlobals.editor.project.skeletons.first()).attachments.size == 1);
        GuiApp.settle();
        assertTrue("mesh restored", GuiApp.ui(() -> attachment() instanceof MeshAttachmentModel));
        assertEquals("traced hull restored", hull, (long)GuiApp.ui(() -> ((MeshAttachmentModel)attachment()).hullLength));
        setAnimateMode(true);
        setFrame(15);
        assertTrue("animation restored: " + rootRotation(), Math.abs(rootRotation() - 45) < 0.5f);
        setFrame(0);
        setAnimateMode(false);
    }

    // ------------------------------------------------------------------ export

    /** The frame count of the image export the last export() started, from the settings of the dialog (-1 for a format that is not an image export). */
    private static int expectedFrames;

    private static File[] export(String format, String outputName) throws Exception {
        File dir = new File(work(), "export-" + format.toLowerCase());
        assertTrue("output folder", dir.mkdirs() || dir.isDirectory());
        ExportDialog dialog = GuiApp.ui(() -> EditorGlobals.ui.mainMenu.getExportDialog());
        GuiApp.key(GLFW.GLFW_KEY_E, GLFW.GLFW_MOD_CONTROL);
        try {
            GuiApp.waitFor("the export dialog", 10000, () -> dialog.getStage() != null);
        } catch (AssertionError e) {
            System.out.println("Export dialog did not open. Top dialog: " + GuiApp.ui(() -> String.valueOf(EditorGlobals.ui.getTopDialog()))
                    + ", visible dialogs: " + GuiApp.ui(() -> GuiApp.visibleActors(a -> a instanceof com.badlogic.gdx.scenes.scene2d.ui.Dialog)));
            throw e;
        }
        GuiApp.settle();
        GuiApp.clickButton(format);
        // Switching panels resizes and moves the dialog with actions; click only once it has stopped.
        GuiApp.waitFor("the export dialog to settle", 10000, () -> !dialog.hasActions());
        GuiApp.settle();
        Button openAfter = GuiApp.ui(() -> GuiApp.getField(dialog, "openAfterExportCheckBox"));
        if (GuiApp.ui(openAfter::isChecked)) GuiApp.click(openAfter); // never launch a viewer from a test
        FilePathField output = GuiApp.ui(() -> {
            java.util.List<Actor> fields = GuiApp.visibleActors(a -> a instanceof FilePathField && a.isDescendantOf(dialog));
            assertEquals(format + ": one output path field", 1L, (long)fields.size());
            return (FilePathField)fields.get(0);
        });
        GuiApp.replaceText(output.textField, new File(dir, outputName).getAbsolutePath());
        GuiApp.waitFor("the export dialog to settle", 10000, () -> !dialog.hasActions());
        // The number of frames the settings of the dialog export (an image export writes one file per frame for PNG).
        expectedFrames = GuiApp.ui(() -> {
            ExportSettings settings = dialog.getSelectedPanel().buildExportSettings();
            return settings instanceof ExportImage ? new ImageExportOperation((ExportImage)settings, false, 0).frameCount : -1;
        });
        GuiApp.clickButton("Export");
        String[] unexpected = {null};
        try {
            GuiApp.waitFor(format + " export to finish", 120000, () -> {
                unexpected[0] = unexpectedMessage();
                File[] files = dir.listFiles();
                return unexpected[0] != null || dialog.getStage() == null && !EditorGlobals.ui.isDialogOpen() && files != null && files.length > 0;
            });
        } catch (AssertionError e) {
            System.out.println(format + " export did not finish. Files: " + Arrays.toString(dir.listFiles()) + ", export dialog shown: "
                    + GuiApp.ui(() -> dialog.getStage() != null) + ", top dialog: " + GuiApp.ui(() -> String.valueOf(EditorGlobals.ui.getTopDialog()))
                    + ", visible buttons: " + GuiApp.ui(() -> {
                        StringBuilder b = new StringBuilder();
                        for (Actor a : GuiApp.visibleActors(x -> GuiApp.buttonText(x) != null && x.isDescendantOf(dialog)))
                            b.append(GuiApp.buttonText(a)).append(((Button)a).isDisabled() ? "(disabled)" : "").append(((Button)a).isChecked() ? "(checked)" : "").append(", ");
                        return b.toString();
                    }) + " output field: " + GuiApp.ui(() -> {
                        StringBuilder b = new StringBuilder();
                        for (Actor a : GuiApp.visibleActors(x -> x instanceof FilePathField && x.isDescendantOf(dialog)))
                            b.append(((FilePathField)a).textField.getText()).append("; ");
                        return b.toString();
                    }));
            throw e;
        }
        assertNull(format + " export showed an error or an unexpected message", unexpected[0]);
        // Wait until no dialog has been open for a while (completion messages appear after the files).
        long[] quietSince = {System.currentTimeMillis()};
        GuiApp.waitFor(format + " export to settle", 30000, () -> {
            unexpected[0] = unexpectedMessage();
            if (unexpected[0] != null) return true;
            if (EditorGlobals.ui.isDialogOpen() || EditorGlobals.ui.getTopDialog() != null) quietSince[0] = System.currentTimeMillis();
            return System.currentTimeMillis() - quietSince[0] > 1500;
        });
        assertNull(format + " export showed an error or an unexpected message", unexpected[0]);
        File[] files = dir.listFiles();
        Arrays.sort(files);
        return files;
    }

    /**
     * Closes the one message dialog a finished export may show, the warnings window (RunExportTask: the completion itself is only a
     * toast), and returns null. Any other message dialog (the error windows of RunExportTask and ExportDialog: "Error exporting",
     * "Unable to write file", "Export failed", "Unable to export") is closed too but returned as "[title: text]", so that the test fails
     * with what the editor said. Must be called on the render thread.
     */
    private static String unexpectedMessage() {
        StringBuilder unexpected = new StringBuilder();
        String warningsTitle = EditorGlobals.localize("Export warnings");
        for (Actor a : GuiApp.visibleActors(x -> "OK".equals(GuiApp.buttonText(x)))) {
            Dialog d = null;
            for (Actor p = a; p != null; p = p.getParent())
                if (p instanceof Dialog) d = (Dialog)p;
            if (d == null || d instanceof ExportDialog) continue;
            String title = d.getTitleLabel().getText().toString();
            if (title.equals(warningsTitle)) {
                d.hide(null);
                continue;
            }
            StringBuilder text = new StringBuilder();
            collectLabels(d, text);
            unexpected.append('[').append(title).append(": ").append(text).append("] ");
            d.hide(null); // closed too, so that one failure does not leave a window in the way of the next steps
        }
        return unexpected.length() == 0 ? null : unexpected.toString();
    }

    private static void collectLabels(Actor actor, StringBuilder text) {
        if (actor instanceof Label) text.append(((Label)actor).getText()).append(" / ");
        if (actor instanceof Group) for (Actor child : ((Group)actor).getChildren()) collectLabels(child, text);
    }

    private static byte[] head(File f, int n) throws Exception {
        byte[] all = Files.readAllBytes(f.toPath());
        return Arrays.copyOf(all, Math.min(n, all.length));
    }

    private static boolean contains(byte[] data, String text) {
        return new String(data, java.nio.charset.StandardCharsets.ISO_8859_1).contains(text);
    }

    @Test(timeout = 300000)
    public void g_exportPngFrames() throws Exception {
        GuiApp.startEditing();
        File[] files = export("PNG", "frame");
        assertTrue("the animation has several frames: " + expectedFrames, expectedFrames > 5);
        assertEquals("one PNG per frame of the export settings: " + Arrays.toString(files), (long)expectedFrames, (long)files.length);
        for (File f : files) {
            assertTrue(f.getName() + " is a PNG", f.getName().endsWith(".png") && contains(head(f, 8), "PNG"));
            BufferedImage image = ImageIO.read(f);
            assertNotNull(f.getName() + " decodes", image);
        }
        BufferedImage first = ImageIO.read(files[0]);
        boolean drawn = false;
        for (int y = 0; y < first.getHeight() && !drawn; y++)
            for (int x = 0; x < first.getWidth() && !drawn; x++) drawn = (first.getRGB(x, y) >>> 24) > 0;
        assertTrue("the image is rendered into the frame", drawn);
    }

    @Test(timeout = 300000)
    public void h_exportGif() throws Exception {
        GuiApp.startEditing();
        File[] files = export("GIF", "anim.gif");
        assertEquals("one file", 1L, (long)files.length);
        assertTrue("GIF header", contains(head(files[0], 6), "GIF8"));
        javax.imageio.ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        reader.setInput(ImageIO.createImageInputStream(files[0]));
        assertTrue("animated", reader.getNumImages(true) > 5);
    }

    @Test(timeout = 300000)
    public void i_exportAvi() throws Exception {
        GuiApp.startEditing();
        File[] files = export("AVI", "anim.avi");
        assertEquals("one file", 1L, (long)files.length);
        byte[] h = head(files[0], 12);
        assertTrue("RIFF AVI", contains(h, "RIFF") && contains(h, "AVI "));
        assertTrue("has frames", files[0].length() > 10000);
    }

    @Test(timeout = 300000)
    public void j_exportMov() throws Exception {
        GuiApp.startEditing();
        Cleanup.run(EditorWorkflowGuiTest::exportMov, EditorWorkflowGuiTest::leaveWorkflow);
    }

    /**
     * The last step of the session: the dialogs it left are closed, a new project replaces the one that uses the images folder and the project
     * file, and the work folder (images, project file, exported frames, GIF, AVI, MOV) is deleted.
     */
    private static void leaveWorkflow() throws Exception {
        Cleanup.run(GuiProjectFixture::cancelModeAndCloseDialogs, GuiApp::newProject, () -> {
            File dir = workDir;
            workDir = null;
            projectFile = null;
            if (dir != null) TestFixtures.deleteRecursively(dir);
        });
    }

    private static void exportMov() throws Exception {
        File[] files = export("MOV", "anim.mov");
        assertEquals("one file", 1L, (long)files.length);
        byte[] all = Files.readAllBytes(files[0].toPath());
        assertTrue("QuickTime atoms", contains(all, "moov") && contains(all, "mdat"));
        assertTrue("has frames", files[0].length() > 10000);
    }
}
