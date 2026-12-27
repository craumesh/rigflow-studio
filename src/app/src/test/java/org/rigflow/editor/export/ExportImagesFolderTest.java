package org.rigflow.editor.export;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.export.inochi2d.Inochi2DExporter;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertTrue;

/**
 * glTF and Inochi2D exports hold the pictures of an opened project, found from the folder of the project file and not
 * from the folder that the program was started from. A picture that is not found is left out without an error.
 */
public final class ExportImagesFolderTest {
    private static final String IMAGE = "import.image_attachment";
    private static final String MESH = "mesh.generate_smart_mesh";
    private static final String GLB = "glb";
    private static final String GLTF = "gltf";
    private static final String INP = "inochi2d_inp";
    private static final int COLOR = 0xFFC01040;
    private static final int OTHER_COLOR = 0xFFE0C000;

    private static void writePicture(Path file, int argb) throws Exception {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) image.setRGB(x, y, argb);
        }
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "PNG", file.toFile());
    }

    /**
     * A new project with one attachment, not saved.
     *
     * @param folder the images folder, or null for the folder that the tool picks
     */
    private static AgentSession created(Path ws, String tool, Path folder, String picture) {
        AgentSession session = new AgentSession(ws);
        HeadTurnScenes.call(session, "project.create", "{\"name\":\"avatar\"}");
        if (folder != null) skeleton(session).imagesPath = folder.toString();
        HeadTurnScenes.call(session, tool, "{\"slot\":\"part\",\"imagePath\":\"" + picture + "\",\"width\":64,\"height\":64}");
        return session;
    }

    /** The project of {@link #created}, saved in the folder proj of the workspace and opened in a new session. */
    private static AgentSession opened(Path ws, String tool, Path folder, String picture) {
        AgentSession session = created(ws, tool, folder, picture);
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

    /** The PNG files inside an export of the session's skeleton. */
    private static List<byte[]> exportedPictures(AgentSession session, Path ws, String format) throws Exception {
        HeadTurnScenes.call(session, "export.asset", "{\"format\":\"" + format + "\",\"outputPath\":\"out." + format + "\"}");
        byte[] file = Files.readAllBytes(ws.resolve("out." + format));
        return switch (format) {
            case GLB -> glbPictures(file);
            case GLTF -> gltfPictures(new String(file, StandardCharsets.UTF_8));
            case INP -> inpPictures(file);
            default -> throw new AssertionError("no reader for " + format);
        };
    }

    private static List<byte[]> glbPictures(byte[] glb) {
        int jsonLen = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN).getInt(12);
        JsonValue root = new JsonReader().parse(new String(glb, 20, jsonLen, StandardCharsets.UTF_8).trim());
        int binStart = 20 + jsonLen + 8;
        List<byte[]> pictures = new ArrayList<>();
        JsonValue images = root.get("images");
        if (images == null) return pictures;
        for (JsonValue image : images) {
            JsonValue view = root.get("bufferViews").get(image.getInt("bufferView"));
            int from = binStart + view.getInt("byteOffset", 0);
            pictures.add(Arrays.copyOfRange(glb, from, from + view.getInt("byteLength")));
        }
        return pictures;
    }

    private static List<byte[]> gltfPictures(String json) {
        String prefix = "data:image/png;base64,";
        List<byte[]> pictures = new ArrayList<>();
        JsonValue images = new JsonReader().parse(json).get("images");
        if (images == null) return pictures;
        for (JsonValue image : images) {
            String uri = image.getString("uri");
            assertTrue("the image is a data URI", uri.startsWith(prefix));
            pictures.add(Base64.getDecoder().decode(uri.substring(prefix.length())));
        }
        return pictures;
    }

    private static List<byte[]> inpPictures(byte[] inp) {
        ByteBuffer in = ByteBuffer.wrap(inp).order(ByteOrder.BIG_ENDIAN);
        int textures = 12 + in.getInt(8);
        assertTrue("TEX_SECT follows the JSON", Arrays.equals(
                Inochi2DExporter.MAGIC_TEX_SECT, Arrays.copyOfRange(inp, textures, textures + 8)));
        in.position(textures + 8);
        int count = in.getInt();
        List<byte[]> pictures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            byte[] png = new byte[in.getInt()];
            assertEquals("texture format", Inochi2DExporter.TEX_FORMAT_PNG, in.get());
            in.get(png);
            pictures.add(png);
        }
        return pictures;
    }

    /** The export holds one picture: the given file, which is filled with the given opaque color. */
    private static void assertHolds(String what, AgentSession session, Path ws, String format, Path picture, int argb) throws Exception {
        List<byte[]> pictures = exportedPictures(session, ws, format);
        assertEquals("pictures in the " + format + " " + what, 1, pictures.size());
        if (!format.equals(INP)) {
            assertTrue("the picture in the " + format + " is the file " + picture + " " + what,
                    Arrays.equals(Files.readAllBytes(picture), pictures.get(0)));
            return;
        }
        // Textures are written again with premultiplied alpha, which leaves an opaque color as it is.
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(pictures.get(0)));
        assertNotNull("the texture is a readable picture " + what, image);
        assertEquals("middle of the texture " + what, Integer.toHexString(argb),
                Integer.toHexString(image.getRGB(image.getWidth() / 2, image.getHeight() / 2)));
    }

    private static void checkOpenedProject(String format, String tool) throws Exception {
        HeadTurnScenes.isolated(ws -> {
            Path picture = ws.resolve("proj/art/pic.png");
            writePicture(picture, COLOR);
            AgentSession session = opened(ws, tool, null, "proj/art/pic.png");
            assertRelativeFolder(session, "art");
            assertHolds("with " + tool, session, ws, format, picture, COLOR);
        });
    }

    private static void checkNextToTheProjectFile(String format) throws Exception {
        HeadTurnScenes.isolated(ws -> {
            Path picture = ws.resolve("proj/pic.png");
            writePicture(picture, COLOR);
            AgentSession session = opened(ws, IMAGE, null, "proj/pic.png");
            assertEquals("images folder", "", skeleton(session).imagesPath);
            assertHolds("next to the project", session, ws, format, picture, COLOR);
        });
    }

    private static void checkOrder(String format) throws Exception {
        HeadTurnScenes.isolated(ws -> {
            // The same relative name in both folders. In the working folder it is in the build output.
            Path other = Files.createTempDirectory(Files.createDirectories(Path.of("build")), "export-images-");
            try {
                String name = other.toString().replace('\\', '/') + "/pic.png";
                Path art = ws.resolve("proj/art");
                writePicture(art.resolve(name), COLOR);
                writePicture(Path.of(name), OTHER_COLOR);
                AgentSession session = opened(ws, IMAGE, art, "proj/art/" + name);
                assertRelativeFolder(session, "art");
                assertHolds("with both pictures", session, ws, format, art.resolve(name), COLOR);
                // The other picture would be exported if it came first.
                Files.delete(art.resolve(name));
                assertHolds("without the project's picture", session, ws, format, Path.of(name), OTHER_COLOR);
            } finally {
                TestFixtures.deleteRecursively(other.toFile());
            }
        });
    }

    @Test(timeout = 60000)
    public void aGlbHoldsTheRegionPictureOfAnOpenedProject() throws Exception {
        checkOpenedProject(GLB, IMAGE);
    }

    @Test(timeout = 60000)
    public void aGlbHoldsTheMeshPictureOfAnOpenedProject() throws Exception {
        checkOpenedProject(GLB, MESH);
    }

    @Test(timeout = 60000)
    public void aGltfHoldsTheRegionPictureOfAnOpenedProject() throws Exception {
        checkOpenedProject(GLTF, IMAGE);
    }

    @Test(timeout = 60000)
    public void aGltfHoldsTheMeshPictureOfAnOpenedProject() throws Exception {
        checkOpenedProject(GLTF, MESH);
    }

    @Test(timeout = 60000)
    public void anInpHoldsTheRegionPictureOfAnOpenedProject() throws Exception {
        checkOpenedProject(INP, IMAGE);
    }

    @Test(timeout = 60000)
    public void anInpHoldsTheMeshPictureOfAnOpenedProject() throws Exception {
        checkOpenedProject(INP, MESH);
    }

    @Test(timeout = 60000)
    public void aGlbHoldsAPictureNextToTheProjectFile() throws Exception {
        checkNextToTheProjectFile(GLB);
    }

    @Test(timeout = 60000)
    public void anInpHoldsAPictureNextToTheProjectFile() throws Exception {
        checkNextToTheProjectFile(INP);
    }

    @Test(timeout = 60000)
    public void inAGlbAPictureOfTheProjectComesBeforeOneInTheWorkingFolder() throws Exception {
        checkOrder(GLB);
    }

    @Test(timeout = 60000)
    public void inAnInpAPictureOfTheProjectComesBeforeOneInTheWorkingFolder() throws Exception {
        checkOrder(INP);
    }

    @Test(timeout = 60000)
    public void aProjectThatWasNeverSavedKeepsItsPictures() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            Path picture = ws.resolve("proj/art/pic.png");
            writePicture(picture, COLOR);
            AgentSession session = created(ws, IMAGE, picture.getParent(), "proj/art/pic.png");
            assertTrue("the images folder is absolute", Path.of(skeleton(session).imagesPath).isAbsolute());
            for (String format : List.of(GLB, GLTF, INP)) {
                assertHolds("of a new project", session, ws, format, picture, COLOR);
            }
        });
    }
}
