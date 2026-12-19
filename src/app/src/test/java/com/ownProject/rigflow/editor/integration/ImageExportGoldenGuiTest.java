package com.ownProject.rigflow.editor.integration;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.GoldenCompare;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Golden image export regression test: the editor draws and
 * exports the current frame as PNG (ImageExportOperation, ExportPng: GL frame buffer, bone and attachment transforms,
 * PNG encoder) and the picture is compared pixel by pixel with the reference golden
 * (resources/fixtures/golden/frame.png): same size, and at most 0.1% of the pixels more than 2 off in a channel. The
 * scene is built so that the sampling has to interpolate: a gradient image with feathered (semi-transparent) edges,
 * rotated by an angle that is no multiple of 90 degrees on a rotated bone and scaled unevenly.
 * <p>
 * The test also checks that the golden is a picture of something: at least 5% of its pixels differ from the background.
 * <p>
 * The golden file is stored under src/app/src/test/resources/fixtures/golden/. To record it again, check that commit out as a worktree and follow the instructions in this comment there
 * (RIGFLOW_CAPTURE_GOLDENS=<folder> with TEST_FILTER=ImageExportGoldenGuiTest ./build.sh gui-test, then copy frame.png
 * to src/app/src/test/resources/fixtures/golden/). With RIGFLOW_CAPTURE_GOLDENS set the test writes frame.png instead of
 * comparing and is counted as SKIP, not as a pass; without it a missing golden fails the test. A gui-test run without
 * TEST_FILTER also runs NativeFileDialogGuiTest, which shows a real file dialog on the user's screen for a moment.
 */
public class ImageExportGoldenGuiTest {
    private static final String GOLDEN = "frame.png";
    private static final com.badlogic.gdx.graphics.Color BACKGROUND = new com.badlogic.gdx.graphics.Color(0.2f, 0.4f, 0.6f, 1.0f);

    /**
     * 96x64, red from left to right, green from top to bottom, blue the rest, inside an ellipse whose outer fifth fades
     * out to transparent. Only +, -, *, / and sqrt (exact in IEEE arithmetic) are used, so every JVM draws the same pixels.
     */
    static BufferedImage sprite() {
        int w = 96, h = 64;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                double dx = (x + 0.5 - w / 2.0) / (w / 2.0), dy = (y + 0.5 - h / 2.0) / (h / 2.0);
                double d = Math.sqrt(dx * dx + dy * dy);
                int alpha = d >= 1.0 ? 0 : d <= 0.8 ? 255 : (int)((1.0 - d) / 0.2 * 255.0 + 0.5);
                int r = x * 255 / (w - 1), g = y * 255 / (h - 1), b = 255 - (r + g) / 2;
                image.setRGB(x, y, alpha << 24 | r << 16 | g << 8 | b);
            }
        return image;
    }

    @Test(timeout = 300000)
    public void exportedCurrentFrameMatchesTheGolden() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        File dir = TestFixtures.tempDir("rigflow-test-frame");
        try {
            // The image goes in through the editor's own paths: an images folder, then dragged from the tree into the viewport.
            File images = new File(dir, "images");
            assertTrue("images folder", images.mkdirs());
            assertTrue("sprite written", ImageIO.write(sprite(), "png", new File(images, "sprite.png")));
            SkeletonModel skeleton = GuiApp.skeleton();
            GuiApp.click(GuiApp.label("Images"));
            GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.tree.propertyPanels.imagesPropertyContainer, "textField")), images.getAbsolutePath());
            GuiApp.key(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0);
            GuiApp.expand("Images");
            GuiApp.waitFor("the sprite image in the tree", 10000, () -> GuiApp.label("sprite") != null);
            GuiApp.drag(GuiApp.center(GuiApp.label("sprite")), GuiApp.ui(() -> GuiApp.world(0, 150)));
            GuiApp.waitFor("the attachment from sprite", 10000, () -> skeleton.attachments.size == 1);

            // Where the picture lands is not the point (it depends on the window); fix the transforms: a rotated root bone,
            // and the attachment rotated by 23.7 degrees and scaled unevenly, so that every pixel is an interpolation.
            GuiApp.ui(() -> {
                BoneModel root = skeleton.bones.first();
                root.setupRotation = root.animateRotation = 11.3f;
                RegionAttachmentModel region = (RegionAttachmentModel)skeleton.attachments.first();
                region.setLocalTransform(0.0f, 60.0f, 23.7f, 1.35f, 0.85f);
                region.updateAttachment();
                EditorGlobals.editor.updateSkeleton(skeleton);
                return null;
            });
            GuiApp.settle();

            File output = new File(dir, "frame.png");
            ExportPng settings = new ExportPng();
            settings.output = output.getAbsolutePath();
            settings.exportType = "current";
            settings.skeletonType = ExportScopeType.all;
            settings.animationType = ExportScopeType.current;
            settings.skinType = ExportScopeType.current;
            settings.renderImages = true;
            settings.renderBones = false;
            settings.renderOthers = false;
            settings.linearFiltering = true;
            settings.msaa = 0;
            settings.scale = 100.0f;
            settings.background = new com.badlogic.gdx.graphics.Color(BACKGROUND);
            settings.fps = 30.0f;
            settings.compression = 5;
            ImageExportOperation operation = GuiApp.ui(() -> new ImageExportOperation(settings, false, 0));
            operation.runExport(new StringBuilder()); // on this (background) thread; the frame is rendered on the render thread
            GuiApp.checkErrors();
            assertTrue("frame written: " + output, output.isFile() && output.length() > 0);
            byte[] actual = Files.readAllBytes(output.toPath());
            int background = com.badlogic.gdx.graphics.Color.argb8888(BACKGROUND);

            if (TestFixtures.captureDir() != null) {
                double share = GoldenCompare.nonBackgroundShare(actual, background);
                assertTrue("the recorded frame shows something: " + share, share >= 0.05);
                TestFixtures.captureGolden(GOLDEN, actual);
                throw new TestRunner.SkipException("captured " + GOLDEN + ", not compared"); // a recording run compares nothing, so it must not count as a pass
            }
            byte[] golden = TestFixtures.golden(GOLDEN);
            double share = GoldenCompare.nonBackgroundShare(golden, background);
            assertTrue("the golden frame is not an empty picture: " + String.format("%.1f%%", share * 100) + " of its pixels differ from the background (need 5%)", share >= 0.05);
            String diff = GoldenCompare.diffImage(golden, actual);
            if (diff != null) {
                File saved = new File(System.getProperty("rigflow.screenshots", "build/screenshots"), "upgrade-frame-actual.png");
                saved.getParentFile().mkdirs();
                Files.write(saved.toPath(), actual);
                fail("exported frame vs " + GOLDEN + ": " + diff + " (actual picture saved to " + saved.getAbsolutePath() + ")");
            }
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }
}
