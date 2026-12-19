package com.ownProject.rigflow.editor.ui.studio;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.inspector.InspectorPanel;
import com.ownProject.rigflow.editor.ui.inspector.InspectorPanel.SelectionDescriptor;
import com.ownProject.rigflow.editor.ui.inspector.InspectorSection;
import com.ownProject.rigflow.editor.ui.inspector.InspectorSectionRegistry;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless tests for Studio Workspace: Java 25 {@link StudioEventBus} reactivity, 3-column
 * {@link WorkspaceLayoutPreset} column math, {@link InspectorSectionRegistry},
 * {@link InspectorPanel#describeSelection}, and {@link EditorView#inspector} skin icons.
 */
public class StudioWorkspaceTest {

    @Test(timeout = 120000)
    public void studioEventBusDispatchesTypedJava25EventsAndUnsubscribesCleanly() {
        try {
            StudioEventBus.clear();
            AtomicInteger selectionCount = new AtomicInteger();
            AtomicBoolean lastAnimateMode = new AtomicBoolean(false);
            AtomicInteger modeEvents = new AtomicInteger();

            StudioEventBus.Subscription selSub = StudioEventBus.subscribe(
                    StudioEvent.SelectionChanged.class,
                    ev -> selectionCount.set(ev.selectionCount()));
            StudioEventBus.Subscription modeSub = StudioEventBus.subscribe(
                    StudioEvent.ModeChanged.class,
                    ev -> {
                        modeEvents.incrementAndGet();
                        lastAnimateMode.set(ev.animateMode());
                    });

            StudioEventBus.publish(new StudioEvent.SelectionChanged(null, 3, null));
            assertEquals("selection event delivered count", 3, selectionCount.get());
            assertEquals("mode subscriber unaffected by selection event", 0, modeEvents.get());

            StudioEventBus.publish(new StudioEvent.ModeChanged(true));
            assertEquals("mode event delivered", 1, modeEvents.get());
            assertTrue("animateMode true delivered", lastAnimateMode.get());

            selSub.close();
            StudioEventBus.publish(new StudioEvent.SelectionChanged(null, 9, null));
            assertEquals("closed subscription no longer receives events", 3, selectionCount.get());

            modeSub.close();
        } finally {
            StudioEventBus.clear();
        }
    }

    @Test(timeout = 120000)
    public void workspacePresetsComputeBalancedThreeColumnWidths() {
        for (float width : new float[]{933.0f, 1280.0f, 1920.0f}) {
            for (WorkspaceLayoutPreset preset : WorkspaceLayoutPreset.values()) {
                StudioLayoutBuilder.ColumnWidths cols = StudioLayoutBuilder.computeColumnWidths(width, preset);
                float sum = cols.leftWidth() + cols.centerWidth() + cols.rightWidth();
                assertTrue("3-column sum matches width for " + preset + " (got " + sum + ")",
                        Math.abs(width - sum) < 0.01f);
                assertTrue("left outliner column >= 150px at " + width + " (" + preset + ")",
                        cols.leftWidth() >= 150.0f);
                assertTrue("center viewport column >= 380px at " + width + " (" + preset + ")",
                        cols.centerWidth() >= 380.0f);
                assertTrue("right inspector column >= 190px at " + width + " (" + preset + ")",
                        cols.rightWidth() >= 190.0f);
            }
        }
        assertSame("lookup by id matches ANIMATION",
                WorkspaceLayoutPreset.ANIMATION, WorkspaceLayoutPreset.findById("animation"));
        assertSame("unknown id falls back to STUDIO_3COL",
                WorkspaceLayoutPreset.STUDIO_3COL, WorkspaceLayoutPreset.findById("nonexistent"));
    }

    @Test(timeout = 120000)
    public void inspectorSectionRegistryFiltersOrdersAndUnregisters() throws Exception {
        try {
            InspectorSectionRegistry.clear();
            InspectorSectionRegistry.register(new InspectorSection(
                    "bone-late", "Constraints Summary", 20,
                    sel -> sel instanceof BoneModel, sel -> new Actor()));
            InspectorSectionRegistry.register(new InspectorSection(
                    "bone-early", "Kinematics", 10,
                    sel -> sel instanceof BoneModel, sel -> new Actor()));
            InspectorSectionRegistry.register(new InspectorSection(
                    "slot-only", "Slot Blending", 5,
                    sel -> sel instanceof SlotModel, sel -> new Actor()));

            BoneModel bone = TestFixtures.allocate(BoneModel.class);
            List<InspectorSection> boneMatches = InspectorSectionRegistry.matchingSections(bone);
            assertEquals("bone matches 2 sections", 2, boneMatches.size());
            assertEquals("order 10 precedes order 20", "bone-early", boneMatches.get(0).id());
            assertEquals("second section matches", "bone-late", boneMatches.get(1).id());

            assertEquals("null selection matches 0 sections", 0,
                    InspectorSectionRegistry.matchingSections(null).size());
            assertTrue("unregister removes targeted section",
                    InspectorSectionRegistry.unregister("bone-early"));
            assertEquals("one bone section left after unregister", 1,
                    InspectorSectionRegistry.matchingSections(bone).size());
        } finally {
            InspectorSectionRegistry.clear();
        }
    }

    @Test(timeout = 120000)
    public void inspectorSelectionBadgeDescribesModelsCorrectly() throws Exception {
        SelectionDescriptor empty = InspectorPanel.describeSelection(null, 0);
        assertEquals("empty badge", "WORKSPACE", empty.badge());
        assertEquals("empty title", "No Selection", empty.title());

        SelectionDescriptor multi = InspectorPanel.describeSelection(null, 4);
        assertEquals("multi badge", "MULTI", multi.badge());
        assertEquals("multi title", "4 Selected", multi.title());

        BoneModel bone = TestFixtures.allocate(BoneModel.class);
        bone.name = "hero_arm";
        SelectionDescriptor boneDesc = InspectorPanel.describeSelection(bone, 1);
        assertEquals("bone badge", "BONE", boneDesc.badge());
        assertEquals("bone title", "hero_arm", boneDesc.title());

        SlotModel slot = TestFixtures.allocate(SlotModel.class);
        slot.name = "cape";
        assertEquals("slot badge", "SLOT", InspectorPanel.describeSelection(slot, 1).badge());

        RegionAttachmentModel region = TestFixtures.allocate(RegionAttachmentModel.class);
        region.name = "sword";
        assertEquals("region badge", "REGION", InspectorPanel.describeSelection(region, 1).badge());

        SkeletonModel skel = TestFixtures.allocate(SkeletonModel.class);
        skel.name = "boss";
        assertEquals("skeleton badge", "SKELETON", InspectorPanel.describeSelection(skel, 1).badge());

        AnimationModel anim = TestFixtures.allocate(AnimationModel.class);
        anim.name = "walk";
        assertEquals("animation badge", "ANIM", InspectorPanel.describeSelection(anim, 1).badge());

        IkConstraintModel ik = TestFixtures.allocate(IkConstraintModel.class);
        ik.name = "arm_ik";
        assertEquals("ik badge", "IK", InspectorPanel.describeSelection(ik, 1).badge());
    }

    @Test(timeout = 120000)
    public void inspectorViewAndAtlasIconsRegisteredCleanly() throws Exception {
        assertSame("ViewRegistry resolves Inspector", EditorView.inspector, ViewRegistry.findByName("Inspector"));
        assertTrue("Inspector in BOTH mode", ViewRegistry.viewsForMode(false).contains(EditorView.inspector, true));

        Map<String, int[]> bounds = new HashMap<>();
        try (InputStream is = StudioWorkspaceTest.class.getResourceAsStream("/skin/skin.atlas")) {
            assertNotNull("skin.atlas resource present", is);
            List<String> lines = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList();
            String current = null;
            for (String raw : lines) {
                String t = raw.trim();
                if (t.isEmpty() || t.endsWith(".png")) {
                    current = null;
                    continue;
                }
                if (!raw.startsWith(" ") && !t.contains(":")) {
                    current = t;
                } else if (raw.startsWith(" ") && current != null && t.startsWith("bounds:")) {
                    String[] p = t.substring(7).split(",");
                    bounds.put(current, new int[]{
                            Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()),
                            Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim())
                    });
                }
            }
        }

        int[] active = bounds.get("icon-tabInspector");
        int[] inactive = bounds.get("icon-tabInspector-inactive");
        assertNotNull("icon-tabInspector exists in skin.atlas", active);
        assertNotNull("icon-tabInspector-inactive exists in skin.atlas", inactive);

        try (InputStream png = StudioWorkspaceTest.class.getResourceAsStream("/skin/skin.png")) {
            BufferedImage img = ImageIO.read(png);
            assertTrue("icon-tabInspector has opaque pixels", maxAlpha(img, active) > 200);
            assertTrue("icon-tabInspector-inactive has visible pixels", maxAlpha(img, inactive) > 100);
        }
    }

    private static int maxAlpha(BufferedImage img, int[] rect) {
        int max = 0;
        for (int y = rect[1]; y < rect[1] + rect[3]; y++) {
            for (int x = rect[0]; x < rect[0] + rect[2]; x++) {
                int a = (img.getRGB(x, y) >>> 24) & 0xFF;
                if (a > max) max = a;
            }
        }
        return max;
    }
}
