package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.GuiProjectFixture;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Texture Packer and Texture Unpacker from the main menu: pack a folder of images into an atlas, then unpack the
 * atlas again and compare the images.
 */
public class TexturePackerGuiTest {
    private static final String[] NAMES = {"red", "green", "blue"};
    private static final int[][] SIZES = {{40, 30}, {64, 20}, {16, 48}};

    private static void waitForDialogsToClose(String what) {
        GuiApp.waitFor(what, 120000, () -> !EditorGlobals.ui.isDialogOpen());
        GuiApp.settle();
    }

    /** What a test of this class leaves, also after a failure: a packer or unpacker dialog, and the work folder. */
    private static void leave(File work) throws Exception {
        Cleanup.run(GuiProjectFixture::cancelModeAndCloseDialogs, () -> TestFixtures.deleteRecursively(work));
    }

    /**
     * Writes the three images into work/input and packs them with the Texture Packer dialog into work/atlas (sprites.atlas and its page).
     * Both tests start from this, so neither depends on the other having run.
     */
    private static File packFolderWithTheDialog(File work) throws Exception {
        File input = new File(work, "input"), output = new File(work, "atlas");
        assertTrue("folders", input.mkdirs() && output.mkdirs());
        Color[] colors = {Color.RED, Color.GREEN, Color.BLUE};
        for (int i = 0; i < NAMES.length; i++) {
            BufferedImage image = new BufferedImage(SIZES[i][0], SIZES[i][1], BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setColor(colors[i]);
            g.fillRect(0, 0, SIZES[i][0], SIZES[i][1]);
            g.dispose();
            ImageIO.write(image, "png", new File(input, NAMES[i] + ".png"));
        }

        GuiApp.menuItem("Texture Packer...");
        GuiApp.waitFor("the packer dialog", 10000, () -> EditorGlobals.ui.getTopDialog() != null
                && EditorGlobals.ui.getTopDialog().getClass().getSimpleName().equals("TexturePackerDialog"));
        Actor dialog = GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "inputDirField")), input.getAbsolutePath());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "outputDirField")), output.getAbsolutePath());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "packNameField")), "sprites");
        GuiApp.clickButton("Pack");
        GuiApp.waitFor("the atlas", 120000, () -> new File(output, "sprites.atlas").length() > 0);
        waitForDialogsToClose("packing to finish");
        return output;
    }

    @Test(timeout = 300000)
    public void a_packFolderIntoAtlas() throws Exception {
        GuiApp.startEditing();
        File work = Files.createTempDirectory("rigflow-pack").toFile();
        Cleanup.run(() -> packFolderIntoAtlas(work), () -> leave(work));
    }

    private static void packFolderIntoAtlas(File work) throws Exception {
        File output = packFolderWithTheDialog(work);
        String atlas = new String(Files.readAllBytes(new File(output, "sprites.atlas").toPath()), StandardCharsets.UTF_8);
        for (String name : NAMES) assertTrue("atlas lists " + name + ":\n" + atlas, atlas.contains("\n" + name + "\n") || atlas.contains("\n" + name + "\r\n"));
        File[] pages = output.listFiles((d, n) -> n.endsWith(".png"));
        assertTrue("atlas page image: " + Arrays.toString(output.list()), pages != null && pages.length >= 1);
        assertNotNull("page decodes", ImageIO.read(pages[0]));
    }

    @Test(timeout = 300000)
    public void b_unpackAtlasIntoImages() throws Exception {
        GuiApp.startEditing();
        File work = Files.createTempDirectory("rigflow-pack").toFile();
        Cleanup.run(() -> unpackAtlasIntoImages(work), () -> leave(work));
    }

    private static void unpackAtlasIntoImages(File work) throws Exception {
        File atlas = new File(packFolderWithTheDialog(work), "sprites.atlas"), output = new File(work, "unpacked");
        assertTrue("atlas made by the packer", atlas.isFile());
        assertTrue("output folder", output.mkdirs() || output.isDirectory());

        GuiApp.menuItem("Texture Unpacker...");
        GuiApp.waitFor("the unpacker dialog", 10000, () -> EditorGlobals.ui.getTopDialog() != null
                && EditorGlobals.ui.getTopDialog().getClass().getSimpleName().equals("TextureUnpackerDialog"));
        Actor dialog = GuiApp.ui(() -> EditorGlobals.ui.getTopDialog());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "atlasFileField")), atlas.getAbsolutePath());
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(dialog, "outputDirField")), output.getAbsolutePath());
        GuiApp.clickButton("Unpack");
        GuiApp.waitFor("the unpacked images", 120000, () -> {
            File[] files = output.listFiles((d, n) -> n.endsWith(".png"));
            return files != null && files.length == NAMES.length;
        });
        waitForDialogsToClose("unpacking to finish");
        Color[] colors = {Color.RED, Color.GREEN, Color.BLUE};
        for (int i = 0; i < NAMES.length; i++) {
            File f = new File(output, NAMES[i] + ".png");
            BufferedImage image = ImageIO.read(f);
            assertNotNull(f.getName() + " decodes", image);
            assertEquals(NAMES[i] + " width", SIZES[i][0], image.getWidth());
            assertEquals(NAMES[i] + " height", SIZES[i][1], image.getHeight());
            assertEquals(NAMES[i] + " colour", colors[i].getRGB(), image.getRGB(image.getWidth() / 2, image.getHeight() / 2));
        }
    }
}
