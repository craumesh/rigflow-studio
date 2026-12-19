package com.ownProject.rigflow.editor.runtime.attachment;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.RigMath;

public class RegionAttachment extends Attachment {
    private TextureRegion region;
    public String path;
    public float x;
    public float y;
    public float scaleX = 1.0f;
    public float scaleY = 1.0f;
    public float rotation;
    public float width;
    public float height;
    public final float[] uvs = new float[8];
    private final float[] offset = new float[8];
    public final Color color = new Color(1.0f, 1.0f, 1.0f, 1.0f);

    public RegionAttachment(String name) {
        super(name);
    }

    public final void updateOffset() {
        float regionWidth = this.getWidth();
        float regionHeight = this.getHeight();
        float localX2 = regionWidth / 2.0f;
        float localY2 = regionHeight / 2.0f;
        float localX = -localX2;
        float localY = -localY2;
        if (this.region instanceof AtlasRegion) {
            AtlasRegion atlasRegion = (AtlasRegion)this.region;
            localX += atlasRegion.offsetX / atlasRegion.originalWidth * regionWidth;
            localY += atlasRegion.offsetY / atlasRegion.originalHeight * regionHeight;
            if (atlasRegion.rotate) {
                localX2 -= (atlasRegion.originalWidth - atlasRegion.offsetX - atlasRegion.packedHeight) / atlasRegion.originalWidth * regionWidth;
                localY2 -= (atlasRegion.originalHeight - atlasRegion.offsetY - atlasRegion.packedWidth) / atlasRegion.originalHeight * regionHeight;
            } else {
                localX2 -= (atlasRegion.originalWidth - atlasRegion.offsetX - atlasRegion.packedWidth) / atlasRegion.originalWidth * regionWidth;
                localY2 -= (atlasRegion.originalHeight - atlasRegion.offsetY - atlasRegion.packedHeight) / atlasRegion.originalHeight * regionHeight;
            }
        }
        float xTerm = this.scaleX;
        regionWidth = this.scaleY;
        localX *= xTerm;
        localY *= regionWidth;
        localX2 *= xTerm;
        localY2 *= regionWidth;
        regionWidth = this.rotation;
        regionHeight = (float)Math.cos((float)Math.PI / 180 * regionWidth);
        regionWidth = (float)Math.sin((float)Math.PI / 180 * regionWidth);
        xTerm = this.x;
        float posY = this.y;
        float localXCos = localX * regionHeight + xTerm;
        localX *= regionWidth;
        float localYCos = localY * regionHeight + posY;
        localY *= regionWidth;
        xTerm = localX2 * regionHeight + xTerm;
        localX2 *= regionWidth;
        regionHeight = localY2 * regionHeight + posY;
        regionWidth = localY2 * regionWidth;
        float[] offsets = this.offset;
        this.offset[0] = localXCos - localY;
        offsets[1] = localYCos + localX;
        offsets[2] = localXCos - regionWidth;
        offsets[3] = regionHeight + localX;
        offsets[4] = xTerm - regionWidth;
        offsets[5] = regionHeight + localX2;
        offsets[6] = xTerm - localY;
        offsets[7] = localYCos + localX2;
    }

    public final void setRegion(TextureRegion newRegion) {
        if (newRegion == null) {
            throw new IllegalArgumentException("region cannot be null.");
        }
        this.region = newRegion;
        float[] uvValues = this.uvs;
        if (newRegion instanceof AtlasRegion && ((AtlasRegion)newRegion).rotate) {
            uvValues[4] = newRegion.getU();
            uvValues[5] = newRegion.getV2();
            uvValues[6] = newRegion.getU();
            uvValues[7] = newRegion.getV();
            uvValues[0] = newRegion.getU2();
            uvValues[1] = newRegion.getV();
            uvValues[2] = newRegion.getU2();
            uvValues[3] = newRegion.getV2();
        } else {
            uvValues[2] = newRegion.getU();
            uvValues[3] = newRegion.getV2();
            uvValues[4] = newRegion.getU();
            uvValues[5] = newRegion.getV();
            uvValues[6] = newRegion.getU2();
            uvValues[7] = newRegion.getV();
            uvValues[0] = newRegion.getU2();
            uvValues[1] = newRegion.getV2();
        }
    }

    public final TextureRegion getRegion() {
        if (this.region == null) {
            throw new IllegalStateException("Region has not been set: " + this);
        }
        return this.region;
    }

    public final void computeWorldVertices(Bone bone, float[] worldVertices, int vertexOffset, int stride) {
        float[] vertexOffsets = this.offset;
        float worldX = bone.worldX;
        float worldY = bone.worldY;
        float a = bone.a;
        float b = bone.b;
        float c = bone.c;
        float d = bone.d;
        float offsetX = vertexOffsets[6];
        float offsetY = vertexOffsets[7];
        worldVertices[vertexOffset] = offsetX * a + offsetY * b + worldX;
        worldVertices[vertexOffset + 1] = offsetX * c + offsetY * d + worldY;
        offsetX = vertexOffsets[0];
        offsetY = vertexOffsets[1];
        worldVertices[vertexOffset += stride] = offsetX * a + offsetY * b + worldX;
        worldVertices[vertexOffset + 1] = offsetX * c + offsetY * d + worldY;
        offsetX = vertexOffsets[2];
        offsetY = vertexOffsets[3];
        worldVertices[vertexOffset += stride] = offsetX * a + offsetY * b + worldX;
        worldVertices[vertexOffset + 1] = offsetX * c + offsetY * d + worldY;
        offsetX = vertexOffsets[4];
        offsetY = vertexOffsets[5];
        worldVertices[vertexOffset += stride] = offsetX * a + offsetY * b + worldX;
        worldVertices[vertexOffset + 1] = offsetX * c + offsetY * d + worldY;
    }

    public float getWidth() {
        return this.width;
    }

    public float getHeight() {
        return this.height;
    }

    @Override
    public Attachment copy() {
        RegionAttachment copy = new RegionAttachment(this.name);
        copy.region = this.region;
        copy.path = this.path;
        copy.x = this.x;
        copy.y = this.y;
        copy.scaleX = this.scaleX;
        copy.scaleY = this.scaleY;
        copy.rotation = this.rotation;
        copy.width = this.width;
        copy.height = this.height;
        RigMath.copyArray(this.uvs, 0, copy.uvs, 0, 8);
        RigMath.copyArray(this.offset, 0, copy.offset, 0, 8);
        copy.color.set(this.color);
        return copy;
    }
}

