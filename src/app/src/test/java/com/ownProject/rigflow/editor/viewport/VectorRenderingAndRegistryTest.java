package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.ActionContextFlags;
import com.ownProject.rigflow.editor.hotkey.HotkeyCategory;
import com.ownProject.rigflow.editor.ui.command.CommandRegistry;
import com.ownProject.rigflow.editor.ui.command.StudioCommand;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceMode;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceModeDescriptor;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import com.ownProject.rigflow.editor.viewport.shader.BoneSdfShader;
import com.ownProject.rigflow.editor.viewport.shader.ViewportGridShader;
import com.ownProject.rigflow.test.Test;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Headless tests for vector viewport rendering and view registry:
 * GLSL SDF shader contracts, 100% pure vector premultiplied viewport sprite pages,
 * and dynamic runtime ViewRegistry / WorkspaceModeDescriptor extensibility.
 */
public class VectorRenderingAndRegistryTest {
    private record AtlasRegion(String page, int x, int y, int w, int h, String split) {}

    @Test(timeout = 120000)
    public void sdfShaderSourcesValidateGlslContracts() {
        String[] boneReq = {
                "a_position", "a_color", "a_texCoord0", "u_projTrans",
                "u_texture", "u_mode", "u_size", "u_pixelSize",
                "texture2D(u_texture, v_texCoords)", "gl_FragColor", "sdSegment"
        };
        String boneCombined = BoneSdfShader.VERTEX_SHADER + "\n" + BoneSdfShader.FRAGMENT_SHADER;
        for (String token : boneReq) {
            assertTrue("BoneSdfShader declares " + token, boneCombined.contains(token));
        }
        assertFalse("BoneSdfShader avoids unsupported fwidth extension", boneCombined.contains("fwidth("));

        String[] gridReq = {
                "a_position", "a_texCoord0", "u_projTrans",
                "u_texture", "u_origin", "u_gridStep", "u_gridType", "u_gridColor", "u_drawAxes", "u_alpha",
                "texture2D(u_texture, v_texCoords)", "gl_FragColor"
        };
        String gridCombined = ViewportGridShader.VERTEX_SHADER + "\n" + ViewportGridShader.FRAGMENT_SHADER;
        for (String token : gridReq) {
            assertTrue("ViewportGridShader declares " + token, gridCombined.contains(token));
        }
        assertFalse("ViewportGridShader avoids unsupported fwidth extension", gridCombined.contains("fwidth("));
    }

    @Test(timeout = 120000)
    public void pureVectorViewportAtlasPagesAreCompleteAndPremultiplied() throws Exception {
        Map<String, AtlasRegion> actual = parseAtlasFromClasspath();
        assertTrue("skin2.png present in skin.atlas", actual.values().stream().anyMatch(r -> "skin2.png".equals(r.page())));
        assertTrue("skin3.png present in skin.atlas", actual.values().stream().anyMatch(r -> "skin3.png".equals(r.page())));

        try (InputStream s2 = VectorRenderingAndRegistryTest.class.getResourceAsStream("/skin/skin2.png");
             InputStream s3 = VectorRenderingAndRegistryTest.class.getResourceAsStream("/skin/skin3.png")) {
            assertNotNull("skin2.png resource exists", s2);
            assertNotNull("skin3.png resource exists", s3);
            BufferedImage img2 = ImageIO.read(s2);
            BufferedImage img3 = ImageIO.read(s3);
            assertNotNull("skin2.png decodes cleanly", img2);
            assertNotNull("skin3.png decodes cleanly", img3);

            assertPremultiplied("skin2.png", img2);
            assertPremultiplied("skin3.png", img3);

            int skin2Count = 0;
            for (Map.Entry<String, AtlasRegion> e : actual.entrySet()) {
                AtlasRegion r = e.getValue();
                if ("skin2.png".equals(r.page())) {
                    skin2Count++;
                    assertRegionNonEmpty(e.getKey(), r, img2);
                } else if ("skin3.png".equals(r.page())) {
                    assertRegionNonEmpty(e.getKey(), r, img3);
                }
            }
            assertTrue("skin2.png contains all vector editor regions (>=137)", skin2Count >= 137);
            AtlasRegion line = actual.get("editor/line");
            assertNotNull("editor/line exists", line);
            assertEquals("editor/line split preserved", "0, 0, 9, 9", line.split());
            AtlasRegion scaleTool = actual.get("editor/tool-scale");
            assertNotNull("editor/tool-scale exists", scaleTool);
            assertEquals("editor/tool-scale split preserved", "0, 27, 4, 43", scaleTool.split());
            AtlasRegion dashed = actual.get("line/line-dashed");
            assertNotNull("line/line-dashed exists", dashed);
            assertEquals("line/line-dashed width", 63, dashed.w());
            assertEquals("line/line-dashed height", 21, dashed.h());
        }

        File tailManifest = findRepoFile("tools/ui-skin/preserved/tail-pages.atlas");
        if (tailManifest != null) {
            List<String> lines = Files.readAllLines(tailManifest.toPath(), StandardCharsets.UTF_8);
            for (String raw : lines) {
                String trimmed = raw.trim();
                if (trimmed.isEmpty() || raw.startsWith(" ") || trimmed.endsWith(".png") || trimmed.contains(":")) {
                    continue;
                }
                assertTrue("skin.atlas preserves region from tail-pages.atlas: " + trimmed, actual.containsKey(trimmed));
            }
        }
    }

    @Test(timeout = 120000)
    public void dynamicViewAndModeRegistryWorksWithoutBreakingLegacyContract() {
        WorkspaceModeDescriptor customMode = new WorkspaceModeDescriptor(
                "physics-test", "Physics Lab", ActionContextFlags.ANIMATE, true);
        WorkspaceViewDescriptor customView = new WorkspaceViewDescriptor(
                "rigflow.test.waveView", "Wave Monitor", "physics-test", HotkeyCategory.tools, Actor::new);
        WorkspaceViewDescriptor sharedView = new WorkspaceViewDescriptor(
                "rigflow.test.sharedView", "Shared Notes", "both", HotkeyCategory.tools, Actor::new);

        try {
            assertNotNull("built-in setup mode exists", ViewRegistry.findMode("setup"));
            assertNotNull("built-in animate mode exists", ViewRegistry.findMode("animate"));
            assertFalse("cannot unregister built-in mode", ViewRegistry.unregisterMode("setup"));

            ViewRegistry.registerMode(customMode);
            assertEquals("custom mode found", customMode, ViewRegistry.findMode("physics-test"));

            ViewRegistry.registerDynamicView(customView);
            ViewRegistry.registerDynamicView(sharedView);
            assertEquals("dynamic view found by id", customView, ViewRegistry.findDynamicView("rigflow.test.waveView"));
            assertEquals("dynamic view found by display name", customView, ViewRegistry.findDynamicView("Wave Monitor"));
            assertEquals("findDescriptor resolves built-in", EditorView.inspector.itemName,
                    ViewRegistry.findDescriptor("Inspector").displayName());
            assertEquals("findDescriptor resolves dynamic", "Wave Monitor",
                    ViewRegistry.findDescriptor("rigflow.test.waveView").displayName());

            List<WorkspaceViewDescriptor> setupDyn = ViewRegistry.dynamicViewsForMode("setup");
            assertEquals("setup mode sees only shared dynamic view", 1, setupDyn.size());
            assertEquals("shared view id matches", sharedView.id(), setupDyn.get(0).id());

            List<WorkspaceViewDescriptor> physicsDyn = ViewRegistry.dynamicViewsForMode("physics-test");
            assertEquals("custom mode sees both custom and shared dynamic views", 2, physicsDyn.size());

            List<StudioCommand> live = CommandRegistry.collectLiveCommands();
            assertTrue("CommandRegistry indexes dynamic views",
                    live.stream().anyMatch(c -> "view.dynamic.rigflow.test.waveView".equals(c.id())));

            // Legacy contracts remain strictly intact
            assertSame("legacy findByName works", EditorView.dopesheet, ViewRegistry.findByName("dOpEsHeEt"));
            Array<EditorView> setupViews = ViewRegistry.viewsForMode(false);
            assertEquals("legacy setup view count unchanged", 10, setupViews.size);
            for (int i = 0; i < setupViews.size; i++) {
                assertEquals("legacy setup views remain BOTH mode", WorkspaceMode.BOTH, setupViews.get(i).mode);
            }

            assertTrue("unregister dynamic view succeeds", ViewRegistry.unregisterDynamicView(customView.id()));
            assertNull("unregistered view removed", ViewRegistry.findDynamicView(customView.id()));
            assertTrue("unregister custom mode succeeds", ViewRegistry.unregisterMode(customMode.id()));
            assertNull("unregistered mode removed", ViewRegistry.findMode(customMode.id()));
        } finally {
            ViewRegistry.unregisterDynamicView(customView.id());
            ViewRegistry.unregisterDynamicView(sharedView.id());
            ViewRegistry.unregisterMode(customMode.id());
        }
    }

    private static void assertPremultiplied(String page, BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < px.length; i++) {
            int argb = px[i];
            int a = (argb >>> 24) & 0xFF;
            int r = (argb >>> 16) & 0xFF;
            int g = (argb >>> 8) & 0xFF;
            int b = argb & 0xFF;
            if (r > a || g > a || b > a) {
                fail(page + " pixel " + (i % w) + "," + (i / w) + " violates premultiplied alpha: rgba=" + r + "," + g + "," + b + "," + a);
            }
        }
    }

    private static void assertRegionNonEmpty(String name, AtlasRegion r, BufferedImage img) {
        assertTrue("region bounds inside page for " + name,
                r.x() >= 0 && r.y() >= 0 && r.w() > 0 && r.h() > 0
                        && r.x() + r.w() <= img.getWidth() && r.y() + r.h() <= img.getHeight());
        int[] px = img.getRGB(r.x(), r.y(), r.w(), r.h(), null, 0, r.w());
        for (int argb : px) {
            if (((argb >>> 24) & 0xFF) > 0) {
                return;
            }
        }
        fail("region has zero visible alpha pixels: " + name);
    }

    private static Map<String, AtlasRegion> parseAtlasFromClasspath() throws Exception {
        Map<String, AtlasRegion> regions = new LinkedHashMap<>();
        Map<String, int[]> pageSizes = new HashMap<>();
        try (InputStream is = VectorRenderingAndRegistryTest.class.getResourceAsStream("/skin/skin.atlas")) {
            assertNotNull("skin.atlas resource present", is);
            List<String> lines = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList();
            String page = null;
            String name = null;
            int x = 0, y = 0, w = 0, h = 0;
            String split = null;
            for (String raw : lines) {
                String trimmed = raw.trim();
                if (trimmed.isEmpty()) continue;
                if (trimmed.endsWith(".png")) {
                    if (name != null) {
                        regions.put(name, new AtlasRegion(page, x, y, w, h, split));
                        name = null;
                        split = null;
                    }
                    page = trimmed;
                    continue;
                }
                if (trimmed.startsWith("size:") && page != null) {
                    String[] dims = trimmed.substring(5).split(",");
                    pageSizes.put(page, new int[]{Integer.parseInt(dims[0].trim()), Integer.parseInt(dims[1].trim())});
                    continue;
                }
                if (trimmed.startsWith("filter:") || trimmed.startsWith("repeat:") || trimmed.startsWith("format:")) {
                    continue;
                }
                if (!raw.startsWith(" ") && !trimmed.contains(":")) {
                    if (name != null) {
                        regions.put(name, new AtlasRegion(page, x, y, w, h, split));
                        split = null;
                    }
                    name = trimmed;
                } else if (raw.startsWith(" ") && name != null) {
                    int colon = trimmed.indexOf(':');
                    if (colon > 0) {
                        String key = trimmed.substring(0, colon).trim();
                        String val = trimmed.substring(colon + 1).trim();
                        if ("bounds".equals(key)) {
                            String[] parts = val.split(",");
                            x = Integer.parseInt(parts[0].trim());
                            y = Integer.parseInt(parts[1].trim());
                            w = Integer.parseInt(parts[2].trim());
                            h = Integer.parseInt(parts[3].trim());
                        } else if ("split".equals(key)) {
                            split = val;
                        }
                    }
                }
            }
            if (name != null) {
                regions.put(name, new AtlasRegion(page, x, y, w, h, split));
            }
        }
        assertTrue("skin.png size header parsed", pageSizes.containsKey("skin.png"));
        assertTrue("skin2.png size header parsed", pageSizes.containsKey("skin2.png"));
        assertTrue("skin3.png size header parsed", pageSizes.containsKey("skin3.png"));
        return regions;
    }

    private static File findRepoFile(String relativePath) {
        File dir = new File("").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, relativePath);
            if (candidate.isFile()) {
                return candidate;
            }
            dir = dir.getParentFile();
        }
        return null;
    }
}
