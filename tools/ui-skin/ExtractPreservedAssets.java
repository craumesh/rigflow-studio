import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Extracts non-UI legacy assets (bitmap fonts, cursors, bone icons, envelope, colorchooser, line)
 * and verbatim tail pages (skin2.png, skin3.png) from the original skin.png / skin.atlas before regeneration.
 */
public final class ExtractPreservedAssets {
    private static final class RegionEntry {
        final String name;
        final int x, y, w, h;
        final String split;
        final String pad;
        final String offsets;

        RegionEntry(String name, int x, int y, int w, int h, String split, String pad, String offsets) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.split = split == null ? "-" : split;
            this.pad = pad == null ? "-" : pad;
            this.offsets = offsets == null ? "-" : offsets;
        }
    }

    private static boolean isPreservedName(String name) {
        return name.startsWith("font-noto-")
                || name.startsWith("cursor-")
                || name.startsWith("bone-")
                || name.startsWith("envelope")
                || name.startsWith("colorchooser-")
                || name.equals("line");
    }

    public static void main(String[] args) throws Exception {
        Path root = args.length > 0 ? Paths.get(args[0]) : Paths.get("").toAbsolutePath();
        Path skinDir = root.resolve("src/app/src/main/resources/skin");
        Path outDir = root.resolve("tools/ui-skin/preserved");
        Files.createDirectories(outDir);

        Path atlasPath = skinDir.resolve("skin.atlas");
        Path pngPath = skinDir.resolve("skin.png");
        BufferedImage srcImage = ImageIO.read(pngPath.toFile());
        if (srcImage == null) {
            throw new IOException("Failed to read " + pngPath);
        }

        List<String> lines = Files.readAllLines(atlasPath, StandardCharsets.UTF_8);
        int skin2Start = -1;
        boolean inSkin1 = false;
        String curName = null;
        String bounds = null, split = null, pad = null, offsets = null;
        List<RegionEntry> skin1Regions = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            String raw = lines.get(i);
            String trimmed = raw.trim();
            if (trimmed.equals("skin.png")) {
                inSkin1 = true;
                continue;
            }
            if (trimmed.equals("skin2.png")) {
                if (curName != null) {
                    skin1Regions.add(buildEntry(curName, bounds, split, pad, offsets));
                    curName = null;
                }
                skin2Start = i;
                break;
            }
            if (!inSkin1 || trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.startsWith("size:") || trimmed.startsWith("filter:") || trimmed.startsWith("repeat:") || trimmed.startsWith("format:")) {
                continue;
            }
            if (!raw.startsWith(" ") && !trimmed.contains(":")) {
                if (curName != null) {
                    skin1Regions.add(buildEntry(curName, bounds, split, pad, offsets));
                }
                curName = trimmed;
                bounds = split = pad = offsets = null;
            } else if (raw.startsWith(" ") && curName != null) {
                int colon = trimmed.indexOf(':');
                String key = trimmed.substring(0, colon).trim();
                String val = trimmed.substring(colon + 1).trim();
                switch (key) {
                    case "bounds" -> bounds = val;
                    case "split" -> split = val;
                    case "pad" -> pad = val;
                    case "offsets" -> offsets = val;
                    default -> throw new IllegalStateException("Unexpected property " + key + " on " + curName);
                }
            }
        }
        if (skin2Start < 0) {
            throw new IllegalStateException("Did not find skin2.png in " + atlasPath);
        }

        // Write legacy-regions.txt
        List<String> legacyOut = new ArrayList<>(skin1Regions.size());
        List<RegionEntry> preserved = new ArrayList<>();
        for (RegionEntry entry : skin1Regions) {
            legacyOut.add(String.join("\t",
                    entry.name,
                    Integer.toString(entry.x),
                    Integer.toString(entry.y),
                    Integer.toString(entry.w),
                    Integer.toString(entry.h),
                    entry.split,
                    entry.pad,
                    entry.offsets));
            if (isPreservedName(entry.name)) {
                preserved.add(entry);
            }
        }
        Files.write(outDir.resolve("legacy-regions.txt"), legacyOut, StandardCharsets.UTF_8);

        // Write tail-pages.atlas verbatim from skin2.png onward
        List<String> tailLines = lines.subList(skin2Start, lines.size());
        Files.write(outDir.resolve("tail-pages.atlas"), tailLines, StandardCharsets.UTF_8);

        // Shelf-pack preserved sprites into preserved.png + preserved.manifest
        List<RegionEntry> sorted = new ArrayList<>(preserved);
        sorted.sort(Comparator.comparingInt((RegionEntry r) -> -r.h).thenComparing(r -> r.name));
        int sheetWidth = 1024;
        int spacing = 2;
        int curX = spacing;
        int curY = spacing;
        int shelfH = 0;
        List<int[]> placements = new ArrayList<>(sorted.size());
        for (RegionEntry r : sorted) {
            if (curX + r.w + spacing > sheetWidth) {
                curX = spacing;
                curY += shelfH + spacing;
                shelfH = 0;
            }
            placements.add(new int[]{curX, curY});
            curX += r.w + spacing;
            if (r.h > shelfH) {
                shelfH = r.h;
            }
        }
        int sheetHeight = curY + shelfH + spacing;
        BufferedImage dst = new BufferedImage(sheetWidth, sheetHeight, BufferedImage.TYPE_INT_ARGB);
        List<String> manifest = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            RegionEntry r = sorted.get(i);
            int[] pos = placements.get(i);
            int dx = pos[0];
            int dy = pos[1];
            int[] pixels = srcImage.getRGB(r.x, r.y, r.w, r.h, null, 0, r.w);
            dst.setRGB(dx, dy, r.w, r.h, pixels, 0, r.w);
            manifest.add(String.join("\t",
                    r.name,
                    Integer.toString(dx),
                    Integer.toString(dy),
                    Integer.toString(r.w),
                    Integer.toString(r.h),
                    r.split,
                    r.pad,
                    r.offsets));
        }
        ImageIO.write(dst, "PNG", outDir.resolve("preserved.png").toFile());
        Files.write(outDir.resolve("preserved.manifest"), manifest, StandardCharsets.UTF_8);

        System.out.printf("Extracted %d legacy regions (%d preserved -> preserved.png %dx%d), tail-pages lines: %d%n",
                skin1Regions.size(), preserved.size(), sheetWidth, sheetHeight, tailLines.size());
    }

    private static RegionEntry buildEntry(String name, String bounds, String split, String pad, String offsets) {
        if (bounds == null) {
            throw new IllegalStateException("Missing bounds on " + name);
        }
        String[] parts = bounds.split(",");
        return new RegionEntry(
                name,
                Integer.parseInt(parts[0].trim()),
                Integer.parseInt(parts[1].trim()),
                Integer.parseInt(parts[2].trim()),
                Integer.parseInt(parts[3].trim()),
                split,
                pad,
                offsets
        );
    }
}
