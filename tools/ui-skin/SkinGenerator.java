import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generates src/app/src/main/resources/skin/skin.png and skin.atlas from pure-Java 25 vector chrome,
 * vector icons, preserved non-UI sprites (fonts, cursors, bone-* icons), and verbatim tail pages.
 */
public final class SkinGenerator {
    private static final Set<String> ICON_CHROME_NAMES = Set.of(
            "button-dot-checked", "button-dot-disabled", "button-dot-over", "button-dot-up",
            "button-eye", "button-key",
            "button-paneMenu-up", "button-paneMenu-over", "button-paneMenu-down",
            "button-paneNewAnimation", "button-paneNewSkin", "button-paneSettings",
            "button-setup", "button-animate"
    );

    private record MetaRow(String name, int x, int y, int w, int h, String split, String pad, String offsets) {
        static MetaRow parse(String line) {
            String[] p = line.split("\t", -1);
            if (p.length < 8) {
                throw new IllegalStateException("Malformed row: " + line);
            }
            return new MetaRow(
                    p[0],
                    Integer.parseInt(p[1]),
                    Integer.parseInt(p[2]),
                    Integer.parseInt(p[3]),
                    Integer.parseInt(p[4]),
                    p[5].equals("-") ? null : p[5],
                    p[6].equals("-") ? null : p[6],
                    p[7].equals("-") ? null : p[7]
            );
        }
    }

    private record PackedPage(BufferedImage image, List<String> atlasLines, int width, int height) {}

    public static void main(String[] args) throws Exception {
        Path root = args.length > 0 ? Paths.get(args[0]) : Paths.get("").toAbsolutePath();
        Path preservedDir = root.resolve("tools/ui-skin/preserved");
        Path skinDir = root.resolve("src/app/src/main/resources/skin");

        List<MetaRow> legacyRows = readMeta(preservedDir.resolve("legacy-regions.txt"));
        List<MetaRow> preservedRows = readMeta(preservedDir.resolve("preserved.manifest"));
        BufferedImage preservedImg = ImageIO.read(preservedDir.resolve("preserved.png").toFile());
        List<ViewportAssetRenderer.TailRegionSpec> tailSpecs =
                ViewportAssetRenderer.parseTailSpecs(preservedDir.resolve("tail-pages.atlas"));

        Map<String, MetaRow> legacyMap = new LinkedHashMap<>();
        for (MetaRow row : legacyRows) {
            legacyMap.put(row.name(), row);
        }

        Map<String, ChromeRenderer.GeneratedRegion> generated = new LinkedHashMap<>();
        Set<String> preservedNames = new HashSet<>();
        List<MetaRow> uiBoneRows = new ArrayList<>();

        // 1. Copy preserved non-UI sprites (fonts, cursors, envelope, 1px line) while replacing bone-* with procedural vectors
        for (MetaRow row : preservedRows) {
            preservedNames.add(row.name());
            if (row.name().startsWith("bone-")) {
                uiBoneRows.add(row);
                continue;
            }
            BufferedImage crop = new BufferedImage(row.w(), row.h(), BufferedImage.TYPE_INT_ARGB);
            int[] pixels = preservedImg.getRGB(row.x(), row.y(), row.w(), row.h(), null, 0, row.w());
            crop.setRGB(0, 0, row.w(), row.h(), pixels, 0, row.w());
            putUnique(generated, new ChromeRenderer.GeneratedRegion(row.name(), crop, row.split(), row.pad(), row.offsets()));
        }
        for (MetaRow row : uiBoneRows) {
            ChromeRenderer.GeneratedRegion boneUi =
                    ViewportAssetRenderer.renderUiBoneIcon(row.name(), row.w(), row.h(), row.offsets());
            assertHasOpaquePixels(boneUi);
            putUnique(generated, boneUi);
        }

        SkinPalette palette = SkinPalette.obsidian();

        // 2. Render vector chrome + extensible modern UI regions
        ChromeRenderer chromeRenderer = new ChromeRenderer(palette);
        for (ChromeRenderer.GeneratedRegion reg : chromeRenderer.renderAll()) {
            if (!preservedNames.contains(reg.name)) {
                putUnique(generated, reg);
            }
        }

        // 3. Render vector icons & icon buttons
        List<VectorIconRenderer.IconSpec> iconSpecs = new ArrayList<>();
        for (MetaRow row : legacyRows) {
            if (preservedNames.contains(row.name())) continue;
            if (row.name().startsWith("icon-") || ICON_CHROME_NAMES.contains(row.name())) {
                iconSpecs.add(new VectorIconRenderer.IconSpec(row.name(), row.w(), row.h(), row.offsets()));
            }
        }
        VectorIconRenderer iconRenderer = new VectorIconRenderer(palette);
        for (ChromeRenderer.GeneratedRegion reg : iconRenderer.renderAll(iconSpecs)) {
            putUnique(generated, reg);
        }

        // 4. Verify all 627 legacy regions exist & font/split invariants hold
        verifyAll(legacyMap, preservedRows, generated);

        // 5. Pack skin.png
        PackedPage page1 = packAtlasPage("skin.png", List.of(), generated.values(), 2048, 2);
        Path outPngPath = skinDir.resolve("skin.png");
        if (!ImageIO.write(page1.image(), "PNG", outPngPath.toFile())) {
            throw new IOException("Failed to write " + outPngPath);
        }

        // 6. Generate 100% pure vector premultiplied viewport pages (skin2.png & skin3.png)
        Map<String, ChromeRenderer.GeneratedRegion> skin2Regions = new LinkedHashMap<>();
        ChromeRenderer.GeneratedRegion dashedRegion = null;
        for (ViewportAssetRenderer.TailRegionSpec spec : tailSpecs) {
            ChromeRenderer.GeneratedRegion region = ViewportAssetRenderer.renderViewportRegion(spec);
            assertHasOpaquePixels(region);
            if ("skin2.png".equals(spec.page())) {
                putUnique(skin2Regions, region);
            } else if ("skin3.png".equals(spec.page())) {
                dashedRegion = region;
            }
        }
        if (dashedRegion == null) {
            throw new IllegalStateException("Missing line/line-dashed spec for skin3.png");
        }
        PackedPage page2 = packAtlasPage("skin2.png", List.of("filter: Linear, Linear"), skin2Regions.values(), 2048, 2);
        Path outPng2Path = skinDir.resolve("skin2.png");
        if (!ImageIO.write(page2.image(), "PNG", outPng2Path.toFile())) {
            throw new IOException("Failed to write " + outPng2Path);
        }
        Path outPng3Path = skinDir.resolve("skin3.png");
        if (!ImageIO.write(dashedRegion.image, "PNG", outPng3Path.toFile())) {
            throw new IOException("Failed to write " + outPng3Path);
        }

        List<String> atlasLines = new ArrayList<>(page1.atlasLines().size() + page2.atlasLines().size() + 16);
        atlasLines.add("");
        atlasLines.addAll(page1.atlasLines());
        atlasLines.add("");
        atlasLines.addAll(page2.atlasLines());
        atlasLines.add("");
        atlasLines.add("skin3.png");
        atlasLines.add("size: " + dashedRegion.image.getWidth() + ", " + dashedRegion.image.getHeight());
        atlasLines.add("repeat: x");
        atlasLines.add(dashedRegion.name);
        atlasLines.add("  bounds: 0, 0, " + dashedRegion.image.getWidth() + ", " + dashedRegion.image.getHeight());
        Files.write(skinDir.resolve("skin.atlas"), atlasLines, StandardCharsets.UTF_8);

        System.out.printf("Generated skin.png (%dx%d, %d regions), skin2.png (%dx%d, %d regions), skin3.png (%dx%d)%n",
                page1.width(), page1.height(), generated.size(),
                page2.width(), page2.height(), skin2Regions.size(),
                dashedRegion.image.getWidth(), dashedRegion.image.getHeight());
    }

    private static PackedPage packAtlasPage(
            String pageFileName,
            List<String> headerOptions,
            Iterable<ChromeRenderer.GeneratedRegion> regions,
            int sheetWidth,
            int gutter) {
        List<ChromeRenderer.GeneratedRegion> packOrder = new ArrayList<>();
        for (ChromeRenderer.GeneratedRegion r : regions) {
            packOrder.add(r);
        }
        packOrder.sort(Comparator.comparingInt((ChromeRenderer.GeneratedRegion r) -> -r.image.getHeight())
                .thenComparingInt(r -> -r.image.getWidth())
                .thenComparing(r -> r.name));

        int curX = gutter;
        int curY = gutter;
        int shelfH = 0;
        Map<String, int[]> coords = new HashMap<>(packOrder.size() * 2);
        for (ChromeRenderer.GeneratedRegion r : packOrder) {
            int rw = r.image.getWidth();
            int rh = r.image.getHeight();
            if (curX + rw + gutter > sheetWidth) {
                curX = gutter;
                curY += shelfH + gutter;
                shelfH = 0;
            }
            coords.put(r.name, new int[]{curX, curY});
            curX += rw + gutter;
            if (rh > shelfH) {
                shelfH = rh;
            }
        }
        int sheetHeight = curY + shelfH + gutter;
        BufferedImage outPng = new BufferedImage(sheetWidth, sheetHeight, BufferedImage.TYPE_INT_ARGB);
        for (ChromeRenderer.GeneratedRegion r : packOrder) {
            int[] pos = coords.get(r.name);
            int rw = r.image.getWidth();
            int rh = r.image.getHeight();
            int[] pixels = r.image.getRGB(0, 0, rw, rh, null, 0, rw);
            outPng.setRGB(pos[0], pos[1], rw, rh, pixels, 0, rw);
        }

        List<ChromeRenderer.GeneratedRegion> atlasOrder = new ArrayList<>(packOrder);
        atlasOrder.sort(Comparator.comparing(r -> r.name));

        List<String> lines = new ArrayList<>(atlasOrder.size() * 3 + headerOptions.size() + 3);
        lines.add(pageFileName);
        lines.add("size: " + sheetWidth + ", " + sheetHeight);
        lines.addAll(headerOptions);
        for (ChromeRenderer.GeneratedRegion r : atlasOrder) {
            int[] pos = coords.get(r.name);
            lines.add(r.name);
            lines.add("  bounds: " + pos[0] + ", " + pos[1] + ", " + r.image.getWidth() + ", " + r.image.getHeight());
            if (r.split != null && !r.split.isEmpty()) {
                lines.add("  split: " + r.split);
            }
            if (r.pad != null && !r.pad.isEmpty()) {
                lines.add("  pad: " + r.pad);
            }
            if (r.offsets != null && !r.offsets.isEmpty()) {
                lines.add("  offsets: " + r.offsets);
            }
        }
        return new PackedPage(outPng, lines, sheetWidth, sheetHeight);
    }

    private static void assertHasOpaquePixels(ChromeRenderer.GeneratedRegion reg) {
        int w = reg.image.getWidth();
        int h = reg.image.getHeight();
        int[] px = reg.image.getRGB(0, 0, w, h, null, 0, w);
        for (int argb : px) {
            if (((argb >>> 24) & 0xFF) > 0) {
                return;
            }
        }
        throw new IllegalStateException("Procedural region rendered empty pixels: " + reg.name);
    }

    private static List<MetaRow> readMeta(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        List<MetaRow> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            if (!line.isBlank()) {
                out.add(MetaRow.parse(line));
            }
        }
        return out;
    }

    private static void putUnique(Map<String, ChromeRenderer.GeneratedRegion> map, ChromeRenderer.GeneratedRegion region) {
        if (map.containsKey(region.name)) {
            throw new IllegalStateException("Duplicate region name: " + region.name);
        }
        map.put(region.name, region);
    }

    private static void verifyAll(Map<String, MetaRow> legacyMap,
                                  List<MetaRow> preservedRows,
                                  Map<String, ChromeRenderer.GeneratedRegion> generated) {
        List<String> missing = new ArrayList<>();
        for (String name : legacyMap.keySet()) {
            if (!generated.containsKey(name)) {
                missing.add(name);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing " + missing.size() + " legacy regions: " + missing);
        }
        for (MetaRow row : preservedRows) {
            if (row.name().startsWith("font-noto-")) {
                ChromeRenderer.GeneratedRegion g = generated.get(row.name());
                if (g.image.getWidth() != row.w() || g.image.getHeight() != row.h()
                        || !String.valueOf(row.offsets()).equals(String.valueOf(g.offsets))) {
                    throw new IllegalStateException("Font region altered: " + row.name());
                }
            }
        }
        for (ChromeRenderer.GeneratedRegion r : generated.values()) {
            if (r.split != null) {
                String[] parts = r.split.split(",");
                int sl = Integer.parseInt(parts[0].trim());
                int sr = Integer.parseInt(parts[1].trim());
                int st = Integer.parseInt(parts[2].trim());
                int sb = Integer.parseInt(parts[3].trim());
                if (sl < 0 || sr < 0 || st < 0 || sb < 0 || sl + sr > r.image.getWidth() || st + sb > r.image.getHeight()) {
                    throw new IllegalStateException("Invalid split bounds on " + r.name + ": " + r.split
                            + " for " + r.image.getWidth() + "x" + r.image.getHeight());
                }
            }
        }
    }
}
