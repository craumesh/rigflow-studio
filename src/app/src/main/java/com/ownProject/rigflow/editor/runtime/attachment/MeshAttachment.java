package com.ownProject.rigflow.editor.runtime.attachment;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.ownProject.rigflow.editor.runtime.RigMath;

public class MeshAttachment extends VertexAttachment {
    private TextureRegion region;
    public String path;
    public float[] regionUVs;
    public float[] uvs;
    public short[] triangles;
    public final Color color = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    public int hullLength;
    public MeshAttachment parentMesh;
    public short[] edges;
    public float width;
    public float height;

    public MeshAttachment(String name) {
        super(name);
    }

    public final void setRegion(TextureRegion newRegion) {
        if (newRegion == null) {
            throw new IllegalArgumentException("region cannot be null.");
        }
        this.region = newRegion;
    }

    public final TextureRegion getRegion() {
        if (this.region == null) {
            throw new IllegalStateException("Region has not been set: " + this);
        }
        return this.region;
    }

    public final void updateUVs() {
        float[] sourceUvs = this.regionUVs;
        if (this.uvs == null || this.uvs.length != sourceUvs.length) {
            this.uvs = new float[sourceUvs.length];
        }
        float[] targetUvs = this.uvs;
        int length = targetUvs.length;
        float uvWidth;
        float v;
        float u;
        float uvHeight;
        if (this.region instanceof AtlasRegion) {
            TextureRegion currentRegion = this.region;
            u = currentRegion.getU();
            currentRegion = this.region;
            v = currentRegion.getV();
            AtlasRegion textureAtlasRegion = (AtlasRegion)this.region;
            uvWidth = textureAtlasRegion.getTexture().getWidth();
            uvHeight = textureAtlasRegion.getTexture().getHeight();
            switch (textureAtlasRegion.degrees) {
                case 90:
                    u -= (textureAtlasRegion.originalHeight - textureAtlasRegion.offsetY - textureAtlasRegion.packedWidth) / uvWidth;
                    v -= (textureAtlasRegion.originalWidth - textureAtlasRegion.offsetX - textureAtlasRegion.packedHeight) / uvHeight;
                    uvWidth = textureAtlasRegion.originalHeight / uvWidth;
                    uvHeight = textureAtlasRegion.originalWidth / uvHeight;
                    for (int j = 0; j < length; j += 2) {
                        targetUvs[j] = u + sourceUvs[j + 1] * uvWidth;
                        targetUvs[j + 1] = v + (1.0f - sourceUvs[j]) * uvHeight;
                    }
                    return;
                case 180:
                    u -= (textureAtlasRegion.originalWidth - textureAtlasRegion.offsetX - textureAtlasRegion.packedWidth) / uvWidth;
                    v -= textureAtlasRegion.offsetY / uvHeight;
                    uvWidth = textureAtlasRegion.originalWidth / uvWidth;
                    uvHeight = textureAtlasRegion.originalHeight / uvHeight;
                    for (int j = 0; j < length; j += 2) {
                        targetUvs[j] = u + (1.0f - sourceUvs[j]) * uvWidth;
                        targetUvs[j + 1] = v + (1.0f - sourceUvs[j + 1]) * uvHeight;
                    }
                    return;
                case 270:
                    u -= textureAtlasRegion.offsetY / uvWidth;
                    v -= textureAtlasRegion.offsetX / uvHeight;
                    uvWidth = textureAtlasRegion.originalHeight / uvWidth;
                    uvHeight = textureAtlasRegion.originalWidth / uvHeight;
                    for (int j = 0; j < length; j += 2) {
                        targetUvs[j] = u + (1.0f - sourceUvs[j + 1]) * uvWidth;
                        targetUvs[j + 1] = v + sourceUvs[j] * uvHeight;
                    }
                    return;
            }
            u -= textureAtlasRegion.offsetX / uvWidth;
            v -= (textureAtlasRegion.originalHeight - textureAtlasRegion.offsetY - textureAtlasRegion.packedHeight) / uvHeight;
            uvWidth = textureAtlasRegion.originalWidth / uvWidth;
            uvHeight = textureAtlasRegion.originalHeight / uvHeight;
        } else if (this.region == null) {
            v = 0.0f;
            u = 0.0f;
            uvHeight = 1.0f;
            uvWidth = 1.0f;
        } else {
            TextureRegion plainRegion = this.region;
            u = plainRegion.getU();
            plainRegion = this.region;
            v = plainRegion.getV();
            plainRegion = this.region;
            uvWidth = plainRegion.getU2() - u;
            plainRegion = this.region;
            uvHeight = plainRegion.getV2() - v;
        }
        for (int j = 0; j < length; j += 2) {
            targetUvs[j] = u + sourceUvs[j] * uvWidth;
            targetUvs[j + 1] = v + sourceUvs[j + 1] * uvHeight;
        }
    }

    public final void setParentMesh(MeshAttachment parent) {
        this.parentMesh = parent;
        if (parent != null) {
            this.bones = parent.bones;
            this.vertices = parent.vertices;
            this.regionUVs = parent.regionUVs;
            this.triangles = parent.triangles;
            this.hullLength = parent.hullLength;
            this.worldVerticesLength = parent.worldVerticesLength;
            this.edges = parent.edges;
            this.width = parent.width;
            this.height = parent.height;
        }
    }

    @Override
    public Attachment copy() {
        if (this.parentMesh != null) {
            MeshAttachment linkedCopy = new MeshAttachment(this.name);
            linkedCopy.region = this.region;
            linkedCopy.path = this.path;
            linkedCopy.color.set(this.color);
            linkedCopy.deformAttachment = this.deformAttachment;
            linkedCopy.setParentMesh(this.parentMesh != null ? this.parentMesh : this);
            linkedCopy.updateUVs();
            return linkedCopy;
        }
        MeshAttachment copy = new MeshAttachment(this.name);
        copy.region = this.region;
        copy.path = this.path;
        copy.color.set(this.color);
        this.copyTo(copy);
        copy.regionUVs = new float[this.regionUVs.length];
        RigMath.copyArray(this.regionUVs, 0, copy.regionUVs, 0, this.regionUVs.length);
        copy.uvs = new float[this.uvs.length];
        RigMath.copyArray(this.uvs, 0, copy.uvs, 0, this.uvs.length);
        copy.triangles = new short[this.triangles.length];
        RigMath.copyArray(this.triangles, 0, copy.triangles, 0, this.triangles.length);
        copy.hullLength = this.hullLength;
        if (this.edges != null) {
            copy.edges = new short[this.edges.length];
            RigMath.copyArray(this.edges, 0, copy.edges, 0, this.edges.length);
        }
        copy.width = this.width;
        copy.height = this.height;
        return copy;
    }
}

