package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.packer.polygon.PolygonPacker;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.io.File;
import java.io.IOException;

public final class EditorTexturePacker extends TexturePacker {
    public final RigflowPackerSettings packerSettings;
    public final UnstableOrderedMap<String, FloatArray> polygonsByName;
    private UnstableOrderedMap<String, String> canonicalPathsByName = new UnstableOrderedMap<>();
    public SkeletonModel skeletonModel;

    public EditorTexturePacker(File file, RigflowPackerSettings rigflowPackerSettings, UnstableOrderedMap<String, FloatArray> polygonsByName) {
        super(file, rigflowPackerSettings);
        this.packerSettings = rigflowPackerSettings;
        this.polygonsByName = polygonsByName;
    }

    @Override
    protected ImageProcessor newImageProcessor(RigflowPackerSettings rigflowPackerSettings) {
        return new PackerAlphaProcessor(this, rigflowPackerSettings, rigflowPackerSettings);
    }

    @Override
    public void addImage(File file) {
        try {
            String rootDir = this.rootDir;
            String canonicalPath = file.getCanonicalPath();
            String relativePath = canonicalPath.replace('\\', '/');
            if (relativePath.startsWith(rootDir)) {
                relativePath = relativePath.substring(rootDir.length());
                if (relativePath.startsWith("/")) {
                    relativePath = relativePath.substring(1);
                }
            }
            String existingPath = this.canonicalPathsByName.get(relativePath);
            if (existingPath != null) {
                if (existingPath.equals(canonicalPath)) {
                    return;
                }
                throw new RuntimeException("Multiple input images have the name: " + relativePath);
            }
            this.canonicalPathsByName.put(relativePath, canonicalPath);
        }
        catch (IOException ignored) {
            // no canonical path: add the image without the duplicate name check
        }
        super.addImage(file);
    }

    @Override
    public void pack(File file, String packFileName) {
        if (this.packerSettings.packing == PackingMode.polygons) {
            this.setPacker(new PolygonPacker(this));
        }
        super.pack(file, packFileName);
    }
}

