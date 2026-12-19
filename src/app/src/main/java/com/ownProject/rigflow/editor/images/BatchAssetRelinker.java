package com.ownProject.rigflow.editor.images;

import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Deterministically scans an asset folder tree and relinks moved or renamed region/mesh
 * attachment image paths (exact stem &gt; basename &gt; normalized alphanumeric match).
 */
public final class BatchAssetRelinker {
    private static final Set<String> SUPPORTED_EXT = Set.of("png", "jpg", "jpeg", "webp", "psd", "kra");

    public record RelinkReport(int scanned, int relinked, int unresolved, Map<String, String> remappedPaths) {}

    private BatchAssetRelinker() {
    }

    public static RelinkReport relinkMissingAttachments(SkeletonModel skeleton, Path imagesRoot, boolean applyChanges) throws IOException {
        if (skeleton == null || skeleton.attachments == null || imagesRoot == null || !Files.isDirectory(imagesRoot)) {
            return new RelinkReport(0, 0, 0, Map.of());
        }
        Map<String, String> byStemLower = new LinkedHashMap<>();
        Map<String, String> byBaseLower = new LinkedHashMap<>();
        Map<String, String> byAlnum = new LinkedHashMap<>();

        Path root = imagesRoot.toAbsolutePath().normalize();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                String rel = root.relativize(file).toString().replace('\\', '/');
                String ext = extensionOf(rel);
                if (!SUPPORTED_EXT.contains(ext)) {
                    return FileVisitResult.CONTINUE;
                }
                String stem = stripExtension(rel);
                String base = stripExtension(file.getFileName().toString());
                byStemLower.putIfAbsent(stem.toLowerCase(Locale.ROOT), stem);
                byBaseLower.putIfAbsent(base.toLowerCase(Locale.ROOT), stem);
                byAlnum.putIfAbsent(normalizeAlnum(base), stem);
                return FileVisitResult.CONTINUE;
            }
        });

        int scanned = 0;
        int relinked = 0;
        int unresolved = 0;
        Map<String, String> remapped = new LinkedHashMap<>();

        for (int i = 0; i < skeleton.attachments.size; i++) {
            AttachmentModel att = skeleton.attachments.get(i);
            if (!(att instanceof RegionAttachmentModel) && !(att instanceof MeshAttachmentModel)) {
                continue;
            }
            scanned++;
            String currentPath = extractPath(att);
            if (currentPath == null || currentPath.isBlank()) {
                currentPath = att.name;
            }
            if (currentPath == null || currentPath.isBlank()) {
                unresolved++;
                continue;
            }
            String normalizedCurrent = stripExtension(currentPath.replace('\\', '/'));
            if (existsWithAnySupportedExt(root, normalizedCurrent)) {
                continue;
            }
            String match = byStemLower.get(normalizedCurrent.toLowerCase(Locale.ROOT));
            if (match == null) {
                String base = baseName(normalizedCurrent);
                match = byBaseLower.get(base.toLowerCase(Locale.ROOT));
                if (match == null) {
                    match = byAlnum.get(normalizeAlnum(base));
                }
            }
            if (match != null) {
                remapped.put(currentPath, match);
                relinked++;
                if (applyChanges) {
                    assignPath(att, match);
                }
            } else {
                unresolved++;
            }
        }
        return new RelinkReport(scanned, relinked, unresolved, remapped);
    }

    private static boolean existsWithAnySupportedExt(Path root, String stem) {
        for (String ext : SUPPORTED_EXT) {
            Path p = root.resolve(stem + "." + ext);
            if (Files.isRegularFile(p)) {
                return true;
            }
        }
        return Files.isRegularFile(root.resolve(stem));
    }

    private static String extractPath(AttachmentModel att) {
        if (att instanceof RegionAttachmentModel r) {
            return r.imagePath;
        }
        if (att instanceof MeshAttachmentModel m) {
            return m.imagePath;
        }
        return null;
    }

    private static void assignPath(AttachmentModel att, String newPath) {
        if (att instanceof RegionAttachmentModel r) {
            r.imagePath = newPath;
        } else if (att instanceof MeshAttachmentModel m) {
            m.imagePath = newPath;
        }
    }

    private static String baseName(String path) {
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 && dot < name.length() - 1 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        int slash = name.lastIndexOf('/');
        return (dot > slash && dot > 0) ? name.substring(0, dot) : name;
    }

    private static String normalizeAlnum(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = Character.toLowerCase(raw.charAt(i));
            if (Character.isLetterOrDigit(ch)) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
}
