package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Sort;
import com.ownProject.rigflow.editor.images.ImageFileInfo;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.packer.PackingMode;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;

public final class PerformanceProfiler {
    public static final Sort sort = new Sort();
    private static final ImageFileInfo imageInfo = new ImageFileInfo();
    public static boolean reportWarnings = true;

    private static String getSkeletonSuffix(SkeletonModel skeletonModel) {
        if (skeletonModel.project.skeletons.size > 1) {
            return " [" + skeletonModel.name + "]";
        }
        return "";
    }

    public static void appendWarnings(SkeletonModel skeletonModel, RigflowPackerSettings rigflowPackerSettings, StringBuilder stringBuilder) {
        if (rigflowPackerSettings != null && (!rigflowPackerSettings.currentProject || rigflowPackerSettings.packing == PackingMode.rectangles && (rigflowPackerSettings.stripWhitespaceX && !rigflowPackerSettings.stripWhitespaceY || !rigflowPackerSettings.stripWhitespaceX && rigflowPackerSettings.stripWhitespaceY))) {
            int attachmentCount = skeletonModel.attachments.size;
            for (int j = 0; j < attachmentCount; ++j) {
                AttachmentModel attachment = skeletonModel.attachments.get(j);
                if (attachment instanceof MeshAttachmentModel) {
                    stringBuilder.append("Texture atlas whitespace stripping may ruin mesh UVs." + PerformanceProfiler.getSkeletonSuffix(skeletonModel) + "\n");
                    break;
                }
            }
        }
        int slotCount = skeletonModel.slots.size;
        for (int j = 0; j < slotCount; ++j) {
            SlotModel slot = skeletonModel.slots.get(j);
            if (slot.visible || !slot.hasRenderableAttachment()) continue;
            stringBuilder.append("Slot is hidden: " + EditorGlobals.describeSlot(slot) + "\n");
        }
    }

    public static void updateImageSizes(SkeletonModel skeletonModel, StringBuilder stringBuilder) {
        String suffix = PerformanceProfiler.getSkeletonSuffix(skeletonModel);
        FileHandle file = AssetFolderTreeNode.resolveFolder(skeletonModel, skeletonModel.imagesPath);
        if (file == null) {
            stringBuilder.append("Images path not found: " + skeletonModel.imagesPath + suffix + "\n");
            return;
        }
        for (AttachmentModel item : skeletonModel.attachments) {
            if (item instanceof RegionAttachmentModel) {
                RegionAttachmentModel region = (RegionAttachmentModel)item;
                ImageFileInfo info = PerformanceProfiler.readImageInfo(region.slot, file, region.getResolvedImagePath(), region.imageLastModified, stringBuilder);
                if (info == null) continue;
                region.imageLastModified = info.lastModified;
                region.width = info.width;
                region.height = info.height;
            } else if (item instanceof MeshAttachmentModel) {
                MeshAttachmentModel mesh = (MeshAttachmentModel)item;
                ImageFileInfo info = PerformanceProfiler.readImageInfo(mesh.slot, file, mesh.getResolvedImagePath(), mesh.imageLastModified, stringBuilder);
                if (info == null) continue;
                mesh.imageLastModified = info.lastModified;
                mesh.x = info.width;
                mesh.y = info.height;
            }
        }
    }

    private static ImageFileInfo readImageInfo(SlotModel slotModel, FileHandle fileHandle, String imagePath, long previousModified, StringBuilder stringBuilder) {
        FileHandle file = fileHandle.child(imagePath + ".png");
        if (!file.exists()) {
            file = fileHandle.child(imagePath + ".jpg");
        }
        if (!file.exists()) {
            file = fileHandle.child(imagePath + ".jpeg");
        }
        if (!file.exists()) {
            file = fileHandle.child(imagePath);
        }
        if (!file.exists()) {
            if (reportWarnings) {
                stringBuilder.append("Image for slot " + EditorGlobals.describeSlot(slotModel) + " not found: " + imagePath + "\n");
            }
            return null;
        }
        if (EditorGlobals.isWindows && reportWarnings) {
            String canonicalPath = EditorGlobals.removeExtension(EditorGlobals.canonicalPath(file.file())).replace("\\", "/");
            if (!canonicalPath.endsWith(imagePath.replace("\\", "/"))) {
                stringBuilder.append("Image file for slot " + EditorGlobals.describeSlot(slotModel) + " has different case: " + imagePath + "\n");
            }
        }
        long lastModified = file.file().lastModified();
        if (previousModified == lastModified) {
            return null;
        }
        PerformanceProfiler.imageInfo.lastModified = lastModified;
        try {
            BufferedImage image = ImageIO.read(file.read());
            if (image == null) {
                stringBuilder.append("Image for slot " + EditorGlobals.describeSlot(slotModel) + " has unknown format: " + imagePath + "\n");
                return null;
            }
            PerformanceProfiler.imageInfo.width = image.getWidth();
            PerformanceProfiler.imageInfo.height = image.getHeight();
        }
        catch (IOException e) {
            stringBuilder.append("Error reading image for slot " + EditorGlobals.describeSlot(slotModel) + ": " + imagePath + "\n");
            return null;
        }
        return imageInfo;
    }

    public static boolean isNearlyEqual(float x, float y) {
        return Math.abs(x - y) < 1.0E-4f;
    }
}

