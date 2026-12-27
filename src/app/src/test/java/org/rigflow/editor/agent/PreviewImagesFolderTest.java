package org.rigflow.editor.agent;

import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertTrue;

/**
 * Previews and gifs find the pictures of an opened project from the folder of the project file, not from the folder that
 * the program was started from. Without its picture an attachment is drawn as a blue box or a green mesh.
 */
public final class PreviewImagesFolderTest {
    private static final String IMAGE = "import.image_attachment";
    private static final String MESH = "mesh.generate_smart_mesh";
    private static final int COLOR = 0xFFC01040;
    private static final int OTHER_COLOR = 0xFFE0C000;
    private static final String VIEW = "\"width\":64,\"height\":64,\"viewBounds\":[-16,-16,16,16]";

    private static void writePicture(Path file, int argb) throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) image.setRGB(x, y, argb);
        }
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "PNG", file.toFile());
    }

    /**
     * A project in the folder proj of the workspace with one attachment, saved and opened in a new session.
     *
     * @param folder the images folder, or null for the folder that the tool picks
     */
    private static AgentSession opened(Path ws, String tool, Path folder, String picture) {
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"avatar\"}");
        if (folder != null) skeleton(session).imagesPath = folder.toString();
        HeadTurnScenes.call(session, tool, "{\"slot\":\"part\",\"imagePath\":\"" + picture + "\",\"width\":64,\"height\":64}");
        HeadTurnScenes.call(session, "puppet.init_vtuber_params", "{}");
        HeadTurnScenes.call(session, "project.save", "{\"path\":\"proj/saved.rigflow\"}");
        AgentSession later = new AgentSession(ws);
        HeadTurnScenes.call(later, "project.open", "{\"path\":\"proj/saved.rigflow\"}");
        assertTrue("the opened skeleton is another object", skeleton(later) != skeleton(session));
        return later;
    }

    private static SkeletonModel skeleton(AgentSession session) {
        return session.ensureActiveSkeleton("avatar");
    }

    /** Without this the pictures are found from any folder, and the tests show nothing. */
    private static void assertRelativeFolder(AgentSession session, String wanted) {
        String folder = skeleton(session).imagesPath;
        assertFalse("the images folder is relative: " + folder, Path.of(folder).isAbsolute());
        assertEquals("images folder", wanted, Path.of(folder).normalize().toString());
    }

    private static int previewMiddle(AgentSession session, Path ws) throws Exception {
        HeadTurnScenes.call(session, "render.preview_snapshot", "{\"outputPath\":\"preview.png\",\"drawGrid\":false,\"drawBones\":false,"
                + "\"showWarpGrid\":false," + VIEW + "}");
        return ImageIO.read(ws.resolve("preview.png").toFile()).getRGB(32, 32);
    }

    private static void assertColor(String what, int wanted, int shown) {
        assertEquals(what, Integer.toHexString(wanted), Integer.toHexString(shown));
    }

    @Test(timeout = 60000)
    public void aPreviewShowsThePicturesOfAnOpenedProject() throws Exception {
        for (String tool : List.of(IMAGE, MESH)) {
            HeadTurnScenes.isolated(ws -> {
                writePicture(ws.resolve("proj/art/pic.png"), COLOR);
                AgentSession session = opened(ws, tool, null, "proj/art/pic.png");
                assertRelativeFolder(session, "art");
                assertColor("middle of the preview with " + tool, COLOR, previewMiddle(session, ws));
            });
        }
    }

    @Test(timeout = 60000)
    public void aGifShowsThePicturesOfAnOpenedProject() throws Exception {
        for (String tool : List.of(IMAGE, MESH)) {
            HeadTurnScenes.isolated(ws -> {
                writePicture(ws.resolve("proj/art/pic.png"), COLOR);
                AgentSession session = opened(ws, tool, null, "proj/art/pic.png");
                assertRelativeFolder(session, "art");
                HeadTurnScenes.call(session, "export.asset", "{\"format\":\"gif\",\"outputPath\":\"out.gif\",\"frameCount\":2,\"dither\":0,"
                        + "\"puppetTrack\":[{\"t\":0,\"params\":{\"ParamAngleX\":0}},{\"t\":1,\"params\":{\"ParamAngleX\":0}}]," + VIEW + "}");
                int shown = ImageIO.read(ws.resolve("out.gif").toFile()).getRGB(32, 32); // the first frame
                // The palette of a gif may move a color a little.
                for (int shift = 0; shift <= 24; shift += 8) {
                    int off = Math.abs((shown >>> shift & 0xFF) - (COLOR >>> shift & 0xFF));
                    assertTrue("middle of the first frame with " + tool + ": " + Integer.toHexString(shown), off <= 8);
                }
            });
        }
    }

    @Test(timeout = 60000)
    public void picturesNextToTheProjectFileAreFound() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            writePicture(ws.resolve("proj/pic.png"), COLOR);
            AgentSession session = opened(ws, IMAGE, null, "proj/pic.png");
            assertEquals("images folder", "", skeleton(session).imagesPath);
            assertColor("middle of the preview", COLOR, previewMiddle(session, ws));
        });
    }

    @Test(timeout = 60000)
    public void aPictureOfTheProjectComesBeforeOneInTheWorkingFolder() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            // The same relative name in both folders. In the working folder it is in the build output.
            Path other = Files.createTempDirectory(Files.createDirectories(Path.of("build")), "preview-images-");
            try {
                String name = other.toString().replace('\\', '/') + "/pic.png";
                Path art = ws.resolve("proj/art");
                writePicture(art.resolve(name), COLOR);
                writePicture(Path.of(name), OTHER_COLOR);
                AgentSession session = opened(ws, IMAGE, art, "proj/art/" + name);
                assertRelativeFolder(session, "art");
                assertColor("middle of the preview", COLOR, previewMiddle(session, ws));
                // The other picture would be shown if it came first.
                Files.delete(art.resolve(name));
                assertColor("middle of the preview without the project's picture", OTHER_COLOR, previewMiddle(session, ws));
            } finally {
                TestFixtures.deleteRecursively(other.toFile());
            }
        });
    }
}
