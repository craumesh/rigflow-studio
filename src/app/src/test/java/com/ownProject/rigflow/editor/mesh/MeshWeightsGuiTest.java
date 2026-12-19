package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.mesh.weights.WeightEditMode;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.mesh.weights.WeightsPanel;
import com.ownProject.rigflow.editor.mesh.weights.WeightsSelectionTool;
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
import java.util.ArrayList;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Mesh weights: a mesh made from an image, bound to two bones in the Weights view (Bind, click the bones, Bind),
 * the auto weights computed on binding, and the mesh deforming when a bone turns.
 * <p>
 * The image is 100x100 at about (0, 150), so the mesh's four vertices are its corners near y = 100 and y = 200. The
 * "lower" bone runs from the origin to (0, 100), the "upper" one from (0, 100) to (0, 200).
 */
public class MeshWeightsGuiTest {
    private static MeshAttachmentModel mesh(SkeletonModel skeleton) {
        return GuiApp.ui(() -> {
            for (Object a : skeleton.attachments) if (a instanceof MeshAttachmentModel) return (MeshAttachmentModel)a;
            return null;
        });
    }

    private static WeightVertex weights(MeshAttachmentModel mesh) {
        return (WeightVertex)mesh.weights;
    }

    /** World position of vertex i: the weighted sum of its position in each bound bone. */
    private static Vector2 world(MeshAttachmentModel mesh, int i) {
        return GuiApp.ui(() -> {
            WeightVertex wv = weights(mesh);
            WeightedVertexData v = (WeightedVertexData)wv.weights.get(i);
            float x = 0, y = 0;
            for (int b = 0; b < wv.bones.size; b++) {
                Bone bone = ((BoneModel)wv.bones.get(b)).runtimeBone;
                float lx = v.boneLocalPositions.get(b * 2), ly = v.boneLocalPositions.get(b * 2 + 1), w = v.floatItems.get(b);
                x += w * (bone.a * lx + bone.b * ly + bone.worldX);
                y += w * (bone.c * lx + bone.d * ly + bone.worldY);
            }
            return new Vector2(x, y);
        });
    }

    /** What a test of this class leaves, put away by leaveWeightsTest also after a failure. */
    private static final List<File> folders = new ArrayList<>();
    private static WeightsPanel openView;
    private static WeightEditMode modeAtStart;

    /**
     * Ends an interactive mode and closes the dialogs, closes the Weights view the test opened, puts the Weights mode (kept in the prefs)
     * back to what it was at the start, and makes a new project so the images folders can be deleted.
     */
    private static void leaveWeightsTest() throws Exception {
        Cleanup.run(GuiProjectFixture::cancelModeAndCloseDialogs, () -> {
            WeightsPanel panel = openView;
            openView = null;
            if (panel != null) GuiApp.closeView(panel);
        }, () -> {
            WeightEditMode mode = modeAtStart;
            modeAtStart = null;
            if (mode != null) GuiApp.ui(() -> {
                EditorGlobals.prefs.weightsMode = mode;
                WeightsPanel panel = EditorGlobals.ui.weightsPanel;
                if (panel != null) panel.modeSelectBox.setSelectedIndex(mode.ordinal() + 1);
                return null;
            });
        }, GuiApp::newProject, () -> {
            for (File folder : folders) TestFixtures.deleteRecursively(folder);
            folders.clear();
        });
    }

    private SkeletonModel skeleton;
    private MeshAttachmentModel mesh;
    private BoneModel lower, upper;
    private int vertexCount;
    /** Vertex positions before binding (world space). */
    private Vector2[] unbound;

    /** The image, its mesh, the two bones, and the mesh bound to them with auto weights (shared by the tests). */
    private void bindTwoBones() throws Exception {
        GuiApp.startEditing();
        modeAtStart = GuiApp.ui(() -> EditorGlobals.prefs.weightsMode);
        GuiApp.newProject();
        skeleton = GuiApp.skeleton();
        BoneModel root = GuiApp.ui(() -> (BoneModel)skeleton.bones.first());

        // An image dropped into the viewport, turned into a mesh.
        File images = Files.createTempDirectory("rigflow-weights").toFile();
        folders.add(images);
        BufferedImage box = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = box.createGraphics();
        g.setColor(new Color(60, 140, 220));
        g.fillRect(0, 0, 100, 100);
        g.dispose();
        ImageIO.write(box, "png", new File(images, "box.png"));
        GuiApp.selectInTree(root);
        GuiApp.click(GuiApp.label("Images"));
        GuiApp.replaceText(GuiApp.ui(() -> GuiApp.getField(EditorGlobals.tree.propertyPanels.imagesPropertyContainer, "textField")), images.getAbsolutePath());
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.expand("Images");
        GuiApp.waitFor("the box image in the tree", 10000, () -> GuiApp.label("box") != null);
        Label boxRow = GuiApp.label("box");
        GuiApp.drag(GuiApp.center(boxRow), GuiApp.ui(() -> GuiApp.world(0, 150)));
        GuiApp.waitFor("the region attachment", 10000, () -> skeleton.attachments.size == 1);
        AttachmentModel region = GuiApp.ui(() -> (AttachmentModel)skeleton.attachments.first());
        GuiApp.click(GuiApp.ui(() -> region.getItemTreeNode(false).getActor()));
        float[] corners = GuiApp.ui(() -> ((RegionAttachmentModel)region).worldVertices.clone());
        GuiApp.clickButton("Mesh");
        GuiApp.waitFor("the mesh", 10000, () -> mesh(skeleton) != null);
        mesh = mesh(skeleton);
        vertexCount = GuiApp.ui(() -> weights(mesh).weights.size);
        assertEquals("a quad", 4L, (long)vertexCount);
        // The mesh keeps the image's corners exactly (fractions included; they used to be cut to whole units, which
        // made this 100-wide image 99 wide).
        float[] meshVertices = GuiApp.ui(() -> mesh.vertices.toArray());
        assertEquals("mesh vertices", 8L, (long)meshVertices.length);
        for (int i = 0; i < 8; i++)
            assertTrue("vertex coordinate " + i + ": region " + corners[i] + ", mesh " + meshVertices[i], Math.abs(corners[i] - meshVertices[i]) < 0.01f);
        unbound = new Vector2[vertexCount]; // the slot's bone is the root at the origin: local = world
        for (int i = 0; i < vertexCount; i++) unbound[i] = new Vector2(meshVertices[i * 2], meshVertices[i * 2 + 1]);

        // Two bones: lower from the root's origin, upper continuing from the lower bone's tip.
        lower = GuiApp.createBone(root, 0, 100);
        GuiApp.selectInTree(lower);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.createButton));
        int bones = GuiApp.ui(() -> skeleton.bones.size);
        GuiApp.drag(GuiApp.ui(() -> GuiApp.world(0, 100)), GuiApp.ui(() -> GuiApp.world(0, 200)));
        GuiApp.waitFor("the upper bone", 5000, () -> skeleton.bones.size == bones + 1);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateButton));
        upper = GuiApp.ui(() -> (BoneModel)skeleton.bones.peek());
        assertSame("upper bone's parent", lower, GuiApp.ui(() -> upper.parent));
        assertTrue("upper starts at the lower tip", GuiApp.ui(() -> Math.abs(upper.getWorldY() - 100) < 1));

        // Weights view: select the mesh, Bind, click both bones, Bind again (auto weights are computed).
        GuiApp.click(GuiApp.ui(() -> mesh.getItemTreeNode(false).getActor()));
        GuiApp.choose(GuiApp.ui(() -> EditorGlobals.ui.titleBarPanel.hoverSelectBox), "Weights");
        GuiApp.waitFor("the Weights view", 5000, () -> EditorGlobals.ui.weightsPanel.bindButton.getStage() != null);
        openView = GuiApp.ui(() -> EditorGlobals.ui.weightsPanel);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.weightsPanel.bindButton));
        GuiApp.waitForMode("BindMeshBonesMode");
        for (float y : new float[]{40, 160}) {
            Vector2 at = GuiApp.ui(() -> GuiApp.world(0, y));
            GuiApp.moveTo(at.x, at.y);
            GuiApp.settle();
            GuiApp.click(at);
        }
        GuiApp.waitFor("both bones bound", 5000, () -> weights(mesh).bones.size == 2);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.weightsPanel.bindButton));
        GuiApp.waitFor("the auto weights", 60000, () -> !EditorGlobals.ui.isDialogOpen()
                && !EditorGlobals.editor.selectionMgr.getClass().getSimpleName().equals("BindMeshBonesMode"));
        GuiApp.settle();
        assertTrue("weighted", GuiApp.ui(() -> mesh.weighted));
        assertSame("first bone", lower, GuiApp.ui(() -> weights(mesh).bones.get(0)));
        assertSame("second bone", upper, GuiApp.ui(() -> weights(mesh).bones.get(1)));
    }

    @Test(timeout = 300000)
    public void bindAutoWeightAndDeform() throws Exception {
        Cleanup.run(this::bindAutoWeightAndDeformBody, MeshWeightsGuiTest::leaveWeightsTest);
    }

    private void bindAutoWeightAndDeformBody() throws Exception {
        bindTwoBones();

        Vector2[] before = new Vector2[vertexCount];
        for (int i = 0; i < vertexCount; i++) {
            int vi = i;
            before[i] = world(mesh, i);
            float[] w = GuiApp.ui(() -> ((WeightedVertexData)weights(mesh).weights.get(vi)).floatItems.toArray());
            assertTrue("weights of vertex " + i + " sum to 1: " + w[0] + " + " + w[1], Math.abs(w[0] + w[1] - 1) < 0.01f);
            if (before[i].y > 150) assertTrue("top vertex " + i + " follows the upper bone more: " + w[0] + " / " + w[1], w[1] > w[0]);
        }
        // Binding does not move anything: each weighted vertex is where it was before.
        for (int i = 0; i < vertexCount; i++) assertTrue("vertex " + i + " kept its place: " + unbound[i] + " -> " + before[i], before[i].dst(unbound[i]) < 0.01f);

        // Turn the upper bone to point along +x: the top of the mesh swings right much more than the bottom. The
        // toolbar's rotation field follows the axis setting (world by default: 0; local or parent: -90).
        GuiApp.selectInTree(upper);
        boolean worldAxis = GuiApp.ui(() -> EditorGlobals.prefs.axisType == com.ownProject.rigflow.editor.tool.AxisSpace.world);
        GuiApp.replaceText(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateField), worldAxis ? "0" : "-90");
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        GuiApp.waitFor("the upper bone to turn", 5000, () -> Math.abs(upper.getWorldRotationX()) < 1 || Math.abs(upper.getWorldRotationX() - 360) < 1);
        GuiApp.settle();
        float topMoved = 0, bottomMoved = Float.MAX_VALUE;
        for (int i = 0; i < vertexCount; i++) {
            float moved = world(mesh, i).dst(before[i]);
            if (before[i].y > 150) topMoved = Math.max(topMoved, moved);
            else bottomMoved = Math.min(bottomMoved, moved);
        }
        assertTrue("top moves far (" + topMoved + ") and more than the bottom (" + bottomMoved + ")", topMoved > 50 && topMoved > bottomMoved + 20);

        GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
        GuiApp.waitFor("undo to turn the bone back", 5000, () -> Math.abs(upper.getWorldRotationX() - 90) < 1);
        GuiApp.settle();
        for (int i = 0; i < vertexCount; i++) assertTrue("vertex " + i + " back", world(mesh, i).dst(before[i]) < 1);
        openView = null;
        GuiApp.closeView(GuiApp.ui(() -> EditorGlobals.ui.weightsPanel));
    }

    private float weight(int vertex, BoneModel bone) {
        return GuiApp.ui(() -> {
            WeightVertex wv = weights(mesh);
            return ((WeightedVertexData)wv.weights.get(vertex)).floatItems.get(wv.bones.indexOf(bone, true));
        });
    }

    private static void typeValue(com.ownProject.rigflow.editor.ui.widget.NumericSlider slider, String value) {
        GuiApp.replaceText(GuiApp.ui(() -> slider.textField), value);
        GuiApp.key(GLFW.GLFW_KEY_ENTER, 0);
        try {
            GuiApp.waitFor("slider value " + value, 5000, () -> Math.abs(slider.value - Float.parseFloat(value)) < 0.01f);
        } catch (AssertionError e) {
            throw new AssertionError(e.getMessage() + " (now " + GuiApp.ui(() -> slider.value)
                    + ", disabled " + GuiApp.ui(slider.slider::isDisabled) + ")", e);
        }
    }

    /** A brush stroke through a point: press below it, move up through it and a little past, release. */
    private static void stroke(Vector2 world) {
        Vector2 start = GuiApp.ui(() -> GuiApp.world(world.x, world.y - 15));
        GuiApp.moveTo(start.x, start.y);
        GuiApp.settle();
        GuiApp.mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        GuiApp.settle();
        for (float dy = -12; dy <= 6; dy += 3) {
            float y = dy;
            Vector2 at = GuiApp.ui(() -> GuiApp.world(world.x, world.y + y));
            GuiApp.moveTo(at.x, at.y);
            GuiApp.settle();
        }
        GuiApp.mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, false);
        GuiApp.settle();
    }

    /** Picks only this bone in the Weights view's bone list (a click on its row). */
    private static void pickBone(WeightsPanel panel, BoneModel bone) {
        int row = GuiApp.ui(() -> panel.bonesList.getItems().indexOf(bone, true));
        assertTrue("bone listed: " + GuiApp.ui(() -> panel.bonesList.getItems().toString()), row >= 0);
        float itemHeight = GuiApp.ui(panel.bonesList::getItemHeight);
        GuiApp.click(GuiApp.screen(panel.bonesList, GuiApp.ui(panel.bonesList::getWidth) / 2, GuiApp.ui(panel.bonesList::getHeight) - itemHeight * (row + 0.5f)));
        GuiApp.waitFor("only " + bone + " picked", 5000, () -> panel.bonesList.getSelection().size() == 1 && panel.bonesList.getSelection().contains(bone));
    }

    @Test(timeout = 300000)
    public void paintWeightsWithTheBrush() throws Exception {
        Cleanup.run(this::paintWeightsWithTheBrushBody, MeshWeightsGuiTest::leaveWeightsTest);
    }

    private void paintWeightsWithTheBrushBody() throws Exception {
        bindTwoBones();
        int corner = -1, other = -1; // the bottom-left vertex, and the bottom-right one far from the brush
        for (int i = 0; i < vertexCount; i++) {
            if (unbound[i].y < 150 && unbound[i].x < 0) corner = i;
            if (unbound[i].y < 150 && unbound[i].x > 0) other = i;
        }
        int c = corner, o = other;
        assertTrue("bottom vertices", c >= 0 && o >= 0);
        float[] autoWeights = {weight(c, lower), weight(c, upper), weight(o, lower), weight(o, upper)};

        // The Weights tool on the mesh, the upper bone picked in the Weights view, a 30-unit hard brush at full strength.
        GuiApp.click(GuiApp.ui(() -> mesh.getItemTreeNode(false).getActor()));
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.weightsButton));
        WeightsPanel panel = GuiApp.ui(() -> EditorGlobals.ui.weightsPanel);
        GuiApp.waitFor("the Weights tool", 5000, () -> EditorGlobals.editor.selectionMgr.selectionBox instanceof WeightsSelectionTool);
        pickBone(panel, upper);
        typeValue(panel.sizeSlider, "30");
        typeValue(panel.featherSlider, "0");
        Vector2 at = unbound[c];
        // The brush only moves weight between bound bones: a vertex all on the picked bone has nowhere to give
        // weight to, so it is left alone (adjustVertexWeights without the single-bone fallback). The auto weights
        // give the corner some of both bones, so start there. Strength is set after choosing a paint mode (Direct
        // has none).

        // Replace at 50%: half and half; the far vertex is outside the brush.
        GuiApp.choose(panel.modeSelectBox, "Replace");
        typeValue(panel.valueSlider, "50");
        stroke(at);
        assertTrue("replace: corner half upper (" + weight(c, upper) + ")", Math.abs(weight(c, upper) - 0.5f) < 0.01f);
        assertTrue("replace: sums to 1", Math.abs(weight(c, upper) + weight(c, lower) - 1) < 0.01f);
        assertTrue("replace: far vertex untouched", Math.abs(weight(o, upper) - autoWeights[3]) < 0.001f);

        // Remove at full strength: the upper half goes to the lower bone.
        GuiApp.choose(panel.modeSelectBox, "Remove");
        typeValue(panel.valueSlider, "100");
        stroke(at);
        assertTrue("remove: corner all lower (" + weight(c, lower) + " / " + weight(c, upper) + ")", Math.abs(weight(c, lower) - 1) < 0.01f && weight(c, upper) < 0.01f);

        // Add at full strength: all to the upper bone.
        GuiApp.choose(panel.modeSelectBox, "Add");
        typeValue(panel.valueSlider, "100");
        stroke(at);
        assertTrue("add: corner all upper (" + weight(c, upper) + ")", Math.abs(weight(c, upper) - 1) < 0.01f && weight(c, lower) < 0.01f);
        assertTrue("add: far vertex untouched", Math.abs(weight(o, upper) - autoWeights[3]) < 0.001f);

        // Remove now has nowhere to put the weight: nothing changes.
        GuiApp.choose(panel.modeSelectBox, "Remove");
        stroke(at);
        assertTrue("remove with nowhere to go: unchanged (" + weight(c, upper) + ")", Math.abs(weight(c, upper) - 1) < 0.01f);

        // Direct with the lower bone picked: dragging the corner up gives it lower-bone weight (taken from the upper).
        pickBone(panel, lower);
        GuiApp.choose(panel.modeSelectBox, "Direct");
        Vector2 vertex = GuiApp.ui(() -> GuiApp.world(at.x, at.y));
        GuiApp.moveTo(vertex.x, vertex.y);
        GuiApp.settle();
        GuiApp.drag(vertex, GuiApp.ui(() -> GuiApp.world(at.x, at.y + 60)));
        float direct = weight(c, lower);
        assertTrue("direct: dragging up adds weight (" + direct + ")", direct > 0.2f && direct <= 1);
        assertTrue("direct: still sums to 1", Math.abs(weight(c, upper) + weight(c, lower) - 1) < 0.01f);

        // Undo the strokes (replace, remove, add, direct; the no-op remove left nothing to undo): the auto weights come back.
        for (int i = 0; i < 4; i++) GuiApp.key(GLFW.GLFW_KEY_Z, GLFW.GLFW_MOD_CONTROL);
        GuiApp.waitFor("the auto weights back (" + weight(c, lower) + " / " + weight(c, upper) + " vs " + autoWeights[0] + " / " + autoWeights[1] + ")", 5000,
                () -> Math.abs(weight(c, upper) - autoWeights[1]) < 0.001f && Math.abs(weight(c, lower) - autoWeights[0]) < 0.001f);
        GuiApp.click(GuiApp.ui(() -> EditorGlobals.ui.mainToolbar.rotateButton));
        openView = null;
        GuiApp.closeView(panel);
    }
}
