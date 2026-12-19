package com.ownProject.rigflow.editor.importer.layered;

import com.ownProject.rigflow.editor.compositing.ExtendedBlendMode;
import com.ownProject.rigflow.editor.compositing.SlotCompositingManager;
import com.ownProject.rigflow.editor.compositing.SlotCompositingProfile;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * Converts a parsed {@link LayeredDocument} (PSD or Krita KRA) into exported PNG assets,
 * grouped bones, slots, region attachments, and automatic clipping-mask / extended-blend profiles.
 */
public final class LayeredSkeletonBuilder {
    public record ImportReport(int layersImported, int pngsWritten, int maskLinksCreated, int groupsCreated) {}

    private LayeredSkeletonBuilder() {
    }

    public static ImportReport importToProject(
            LayeredDocument doc,
            Path exportImagesDir,
            SkeletonModel targetSkeleton,
            boolean autoLinkClippingMasks) throws IOException {
        if (doc == null || targetSkeleton == null) {
            return new ImportReport(0, 0, 0, 0);
        }
        if (exportImagesDir != null) {
            Files.createDirectories(exportImagesDir);
        }
        BoneModel rootBone = targetSkeleton.bones.notEmpty() ? targetSkeleton.bones.first() : null;
        if (rootBone == null) {
            return new ImportReport(0, 0, 0, 0);
        }
        if (exportImagesDir != null) {
            targetSkeleton.imagesPath = exportImagesDir.toAbsolutePath().normalize().toString();
        }

        Map<String, BoneModel> groupBones = new HashMap<>();
        groupBones.put("", rootBone);
        Set<String> usedStems = new HashSet<>();

        int layersImported = 0;
        int pngsWritten = 0;
        int maskLinksCreated = 0;
        int groupsCreated = 0;
        String lastBaseSlotName = null;
        String lastBaseGroup = null;
        float halfW = doc.canvasWidth() * 0.5f;
        float canvasH = doc.canvasHeight();

        for (LayerNode layer : doc.layers()) {
            if (layer.isGroup()) {
                String fullPath = layer.groupPath().isEmpty()
                        ? layer.name()
                        : (layer.groupPath() + "/" + layer.name());
                if (!groupBones.containsKey(fullPath)) {
                    BoneModel parent = resolveOrCreateGroupBone(targetSkeleton, rootBone, groupBones, layer.groupPath());
                    BoneModel groupBone = new BoneModel();
                    groupBone.skeleton = targetSkeleton;
                    groupBone.name = uniqueName(sanitize(layer.name()), targetSkeleton);
                    groupBone.parent = parent;
                    groupBone.transformMode = TransformMode.normal;
                    groupBone.setupScaleX = 1.0f;
                    groupBone.setupScaleY = 1.0f;
                    targetSkeleton.bones.add(groupBone);
                    groupBones.put(fullPath, groupBone);
                    groupsCreated++;
                }
                continue;
            }
            if (!layer.hasPixels()) {
                continue;
            }

            BoneModel parentBone = resolveOrCreateGroupBone(targetSkeleton, rootBone, groupBones, layer.groupPath());
            String baseStem = sanitize(layer.name());
            String stem = baseStem;
            int suffix = 2;
            while (!usedStems.add(stem.toLowerCase(Locale.ROOT))) {
                stem = baseStem + "_" + suffix++;
            }

            if (exportImagesDir != null) {
                Path pngPath = exportImagesDir.resolve(stem + ".png");
                writeRgbaPng(layer.rgbaPixels(), layer.width(), layer.height(), pngPath);
                pngsWritten++;
            }

            ExtendedBlendMode extBlend = ExtendedBlendMode.fromPsdKey(layer.blendModeKey());
            SlotModel slot = new SlotModel();
            slot.skeleton = targetSkeleton;
            slot.bone = parentBone;
            slot.name = stem;
            slot.blendMode = extBlend.legacyFallback;
            slot.setupColor.set(1.0f, 1.0f, 1.0f, layer.opacity());
            slot.animateColor.set(slot.setupColor);
            targetSkeleton.slots.add(slot);
            if (targetSkeleton.drawOrder != null) {
                targetSkeleton.drawOrder.add(slot);
            }

            RegionAttachmentModel region = new RegionAttachmentModel();
            region.slot = slot;
            region.name = stem;
            region.imagePath = stem;
            region.width = layer.width();
            region.height = layer.height();
            // Convert PSD top-left origin to RigFlow bottom-center world coords.
            region.x = (layer.left() + layer.width() * 0.5f) - halfW;
            region.y = canvasH - (layer.top() + layer.height() * 0.5f);
            region.scaleX = 1.0f;
            region.scaleY = 1.0f;
            region.color.set(1.0f, 1.0f, 1.0f, 1.0f);
            slot.animateAttachment = region;
            slot.activeAttachment = region;
            targetSkeleton.attachments.add(region);

            boolean linkedMask = autoLinkClippingMasks
                    && layer.clippingMask()
                    && lastBaseSlotName != null
                    && layer.groupPath().equals(lastBaseGroup);
            if (linkedMask || extBlend.isExtended()) {
                List<String> maskList = linkedMask ? List.of(lastBaseSlotName) : List.of();
                SlotCompositingManager.setProfile(new SlotCompositingProfile(
                        targetSkeleton.name == null ? "" : targetSkeleton.name,
                        slot.name,
                        extBlend,
                        maskList,
                        false,
                        "",
                        0.0f,
                        "",
                        0.0f));
                if (linkedMask) {
                    maskLinksCreated++;
                }
            }
            if (!layer.clippingMask()) {
                lastBaseSlotName = slot.name;
                lastBaseGroup = layer.groupPath();
            }
            layersImported++;
        }
        return new ImportReport(layersImported, pngsWritten, maskLinksCreated, groupsCreated);
    }

    private static BoneModel resolveOrCreateGroupBone(
            SkeletonModel skeleton,
            BoneModel rootBone,
            Map<String, BoneModel> groupBones,
            String groupPath) {
        if (groupPath == null || groupPath.isBlank()) {
            return rootBone;
        }
        BoneModel existing = groupBones.get(groupPath);
        if (existing != null) {
            return existing;
        }
        int slash = groupPath.lastIndexOf('/');
        String parentPath = slash >= 0 ? groupPath.substring(0, slash) : "";
        String leaf = slash >= 0 ? groupPath.substring(slash + 1) : groupPath;
        BoneModel parent = resolveOrCreateGroupBone(skeleton, rootBone, groupBones, parentPath);
        BoneModel bone = new BoneModel();
        bone.skeleton = skeleton;
        bone.name = uniqueName(sanitize(leaf), skeleton);
        bone.parent = parent;
        bone.transformMode = TransformMode.normal;
        bone.setupScaleX = 1.0f;
        bone.setupScaleY = 1.0f;
        skeleton.bones.add(bone);
        groupBones.put(groupPath, bone);
        return bone;
    }

    private static void writeRgbaPng(byte[] rgba, int width, int height, Path outFile) throws IOException {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int pxCount = width * height;
        int[] argb = new int[pxCount];
        for (int i = 0; i < pxCount; i++) {
            int o = i * 4;
            int r = rgba[o] & 0xFF;
            int g = rgba[o + 1] & 0xFF;
            int b = rgba[o + 2] & 0xFF;
            int a = rgba[o + 3] & 0xFF;
            argb[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
        img.setRGB(0, 0, width, height, argb, 0, width);
        ImageIO.write(img, "png", outFile.toFile());
    }

    private static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "layer";
        }
        String cleaned = raw.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        return cleaned.isEmpty() ? "layer" : cleaned;
    }

    private static String uniqueName(String base, SkeletonModel skel) {
        String candidate = base;
        int idx = 2;
        while (skel.findBone(candidate) != null) {
            candidate = base + "_" + idx++;
        }
        return candidate;
    }
}
