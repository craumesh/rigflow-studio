package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.graphics.g2d.TwoColorPolygonBatch;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.ClippingAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.SkeletonAttachment;

public final class SkeletonRenderer {
    private static final short[] QUAD_TRIANGLES = new short[]{0, 1, 2, 2, 3, 0};
    private final FloatArray vertexBuffer = new FloatArray(32);
    private final SkeletonClipping skeletonClipping = new SkeletonClipping();

    public void draw(Batch gdxBatch, Skeleton skeleton) {
        if (gdxBatch instanceof TwoColorPolygonBatch) {
            this.drawTwoColorBatch((TwoColorPolygonBatch)gdxBatch, skeleton);
            return;
        }
        if (gdxBatch instanceof PolygonSpriteBatch) {
            this.drawPolygonBatch((PolygonSpriteBatch)gdxBatch, skeleton);
            return;
        }
        if (gdxBatch == null) {
            throw new IllegalArgumentException("batch cannot be null.");
        }
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        BlendMode blendMode = null;
        float[] vertices = this.vertexBuffer.items;
        Color skeletonColor = skeleton.color;
        float r = skeletonColor.r;
        float g = skeletonColor.g;
        float b = skeletonColor.b;
        float a = skeletonColor.a;
        Array<Slot> drawOrder = skeleton.drawOrder;
        int slotCount = drawOrder.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = drawOrder.get(j);
            if (!slot.bone.active) continue;
            Attachment attachment = slot.attachment;
            if (attachment instanceof RegionAttachment) {
                RegionAttachment regionAttachment = (RegionAttachment)attachment;
                regionAttachment.computeWorldVertices(slot.bone, vertices, 0, 5);
                Color attachmentColor = regionAttachment.color;
                Color slotColor = slot.color;
                float alpha = a * slotColor.a * attachmentColor.a * 255.0f;
                BlendMode slotBlendMode = slot.slotData.blendMode;
                if (slotBlendMode != blendMode) {
                    blendMode = slotBlendMode;
                    gdxBatch.setBlendFunction(blendMode.getSource(false), blendMode.dest);
                }
                int packedColor = (int)alpha << 24 | (int)(b * slotColor.b * attachmentColor.b * 255.0f) << 16 | (int)(g * slotColor.g * attachmentColor.g * 255.0f) << 8 | (int)(r * slotColor.r * attachmentColor.r * 255.0f);
                float colorBits = Float.intBitsToFloat(packedColor & 0xFEFFFFFF);
                float[] uvs = regionAttachment.uvs;
                int uvIndex = 0;
                int vertexIndex = 2;
                while (uvIndex < 8) {
                    vertices[vertexIndex] = colorBits;
                    vertices[vertexIndex + 1] = uvs[uvIndex];
                    vertices[vertexIndex + 2] = uvs[uvIndex + 1];
                    uvIndex += 2;
                    vertexIndex += 5;
                }
                TextureRegion region = regionAttachment.getRegion();
                gdxBatch.draw(region.getTexture(), vertices, 0, 20);
            } else {
                if (attachment instanceof ClippingAttachment) {
                    this.skeletonClipping.clipStart(slot, (ClippingAttachment)attachment);
                    continue;
                }
                if (attachment instanceof MeshAttachment) {
                    throw new RuntimeException(gdxBatch.getClass().getSimpleName() + " cannot render meshes, PolygonSpriteBatch or TwoColorPolygonBatch is required.");
                }
                if (attachment instanceof SkeletonAttachment) {
                    SkeletonAttachment skeletonAttachment = (SkeletonAttachment)attachment;
                    Skeleton childSkeleton = skeletonAttachment.skeleton;
                    if (childSkeleton != null) {
                        this.draw(gdxBatch, childSkeleton);
                    }
                }
            }
            this.skeletonClipping.clipEndAtSlot(slot);
        }
        this.skeletonClipping.clipEnd();
    }

    private void drawPolygonBatch(PolygonSpriteBatch batch, Skeleton skeleton) {
        if (batch == null) {
            throw new IllegalArgumentException("batch cannot be null.");
        }
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        BlendMode blendMode = null;
        int verticesLength = 0;
        float[] vertices = null;
        float[] uvs = null;
        short[] triangles = null;
        Color attachmentColor = null;
        Color skeletonColor = skeleton.color;
        float r = skeletonColor.r;
        float g = skeletonColor.g;
        float b = skeletonColor.b;
        float a = skeletonColor.a;
        Array<Slot> drawOrder = skeleton.drawOrder;
        int slotCount = drawOrder.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = drawOrder.get(j);
            if (!slot.bone.active) continue;
            Texture texture = null;
            int vertexSize = this.skeletonClipping.isClipping() ? 2 : 5;
            Attachment attachment = slot.attachment;
            if (attachment instanceof RegionAttachment) {
                RegionAttachment regionAttachment = (RegionAttachment)attachment;
                verticesLength = vertexSize << 2;
                vertices = this.vertexBuffer.items;
                regionAttachment.computeWorldVertices(slot.bone, vertices, 0, vertexSize);
                triangles = QUAD_TRIANGLES;
                TextureRegion region = regionAttachment.getRegion();
                texture = region.getTexture();
                uvs = regionAttachment.uvs;
                attachmentColor = regionAttachment.color;
            } else if (attachment instanceof MeshAttachment) {
                MeshAttachment meshAttachment = (MeshAttachment)attachment;
                int worldVerticesLength = meshAttachment.worldVerticesLength;
                verticesLength = (worldVerticesLength >> 1) * vertexSize;
                vertices = this.vertexBuffer.setSize(verticesLength);
                meshAttachment.computeWorldVertices(slot, 0, worldVerticesLength, vertices, 0, vertexSize);
                triangles = meshAttachment.triangles;
                TextureRegion region = meshAttachment.getRegion();
                texture = region.getTexture();
                uvs = meshAttachment.uvs;
                attachmentColor = meshAttachment.color;
            } else {
                if (attachment instanceof ClippingAttachment) {
                    ClippingAttachment clippingAttachment = (ClippingAttachment)attachment;
                    this.skeletonClipping.clipStart(slot, clippingAttachment);
                    continue;
                }
                if (attachment instanceof SkeletonAttachment) {
                    SkeletonAttachment skeletonAttachment = (SkeletonAttachment)attachment;
                    Skeleton childSkeleton = skeletonAttachment.skeleton;
                    if (childSkeleton != null) {
                        this.drawPolygonBatch(batch, childSkeleton);
                    }
                }
            }
            if (texture != null) {
                Color color = slot.color;
                float alpha = a * color.a * attachmentColor.a * 255.0f;
                BlendMode slotBlendMode = slot.slotData.blendMode;
                if (slotBlendMode != blendMode) {
                    blendMode = slotBlendMode;
                    batch.setBlendFunction(blendMode.getSource(false), blendMode.dest);
                }
                int packedColor = (int)alpha << 24 | (int)(b * color.b * attachmentColor.b * 255.0f) << 16 | (int)(g * color.g * attachmentColor.g * 255.0f) << 8 | (int)(r * color.r * attachmentColor.r * 255.0f);
                float colorBits = Float.intBitsToFloat(packedColor & 0xFEFFFFFF);
                if (this.skeletonClipping.isClipping()) {
                    this.skeletonClipping.clipTriangles(vertices, triangles, triangles.length, uvs, colorBits, 0.0f, false);
                    FloatArray clippedVertices = this.skeletonClipping.clippedVertices;
                    ShortArray clippedTriangles = this.skeletonClipping.clippedTriangles;
                    batch.draw(texture, clippedVertices.items, 0, clippedVertices.size, clippedTriangles.items, 0, clippedTriangles.size);
                } else {
                    int vertexIndex = 2;
                    int uvIndex = 0;
                    while (vertexIndex < verticesLength) {
                        vertices[vertexIndex] = colorBits;
                        vertices[vertexIndex + 1] = uvs[uvIndex];
                        vertices[vertexIndex + 2] = uvs[uvIndex + 1];
                        vertexIndex += 5;
                        uvIndex += 2;
                    }
                    batch.draw(texture, vertices, 0, verticesLength, triangles, 0, triangles.length);
                }
            }
            this.skeletonClipping.clipEndAtSlot(slot);
        }
        this.skeletonClipping.clipEnd();
    }

    public void drawTwoColorBatch(TwoColorPolygonBatch batch, Skeleton skeleton) {
        if (batch == null) {
            throw new IllegalArgumentException("batch cannot be null.");
        }
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        batch.setPremultipliedAlpha(false);
        BlendMode blendMode = null;
        int verticesLength = 0;
        float[] vertices = null;
        float[] uvs = null;
        short[] triangles = null;
        Color attachmentColor = null;
        Color skeletonColor = skeleton.color;
        float r = skeletonColor.r;
        float g = skeletonColor.g;
        float b = skeletonColor.b;
        float a = skeletonColor.a;
        Array<Slot> drawOrder = skeleton.drawOrder;
        int slotCount = drawOrder.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = drawOrder.get(j);
            if (!slot.bone.active) continue;
            Texture texture = null;
            int vertexSize = this.skeletonClipping.isClipping() ? 2 : 6;
            Attachment attachment = slot.attachment;
            if (attachment instanceof RegionAttachment) {
                RegionAttachment regionAttachment = (RegionAttachment)attachment;
                verticesLength = vertexSize << 2;
                vertices = this.vertexBuffer.items;
                regionAttachment.computeWorldVertices(slot.bone, vertices, 0, vertexSize);
                triangles = QUAD_TRIANGLES;
                TextureRegion region = regionAttachment.getRegion();
                texture = region.getTexture();
                uvs = regionAttachment.uvs;
                attachmentColor = regionAttachment.color;
            } else if (attachment instanceof MeshAttachment) {
                MeshAttachment meshAttachment = (MeshAttachment)attachment;
                int worldVerticesLength = meshAttachment.worldVerticesLength;
                verticesLength = (worldVerticesLength >> 1) * vertexSize;
                vertices = this.vertexBuffer.setSize(verticesLength);
                meshAttachment.computeWorldVertices(slot, 0, worldVerticesLength, vertices, 0, vertexSize);
                triangles = meshAttachment.triangles;
                TextureRegion region = meshAttachment.getRegion();
                texture = region.getTexture();
                uvs = meshAttachment.uvs;
                attachmentColor = meshAttachment.color;
            } else {
                if (attachment instanceof ClippingAttachment) {
                    ClippingAttachment clippingAttachment = (ClippingAttachment)attachment;
                    this.skeletonClipping.clipStart(slot, clippingAttachment);
                    continue;
                }
                if (attachment instanceof SkeletonAttachment) {
                    SkeletonAttachment skeletonAttachment = (SkeletonAttachment)attachment;
                    Skeleton childSkeleton = skeletonAttachment.skeleton;
                    if (childSkeleton != null) {
                        this.drawTwoColorBatch(batch, childSkeleton);
                    }
                }
            }
            if (texture != null) {
                Color color = slot.color;
                float alpha = a * color.a * attachmentColor.a * 255.0f;
                BlendMode slotBlendMode = slot.slotData.blendMode;
                if (slotBlendMode != blendMode) {
                    blendMode = slotBlendMode;
                    batch.setBlendFunction(blendMode.getSource(false), blendMode.dest);
                }
                float red = r * attachmentColor.r * 255.0f;
                float green = g * attachmentColor.g * 255.0f;
                float blue = b * attachmentColor.b * 255.0f;
                int packedColor = (int)alpha << 24 | (int)(blue * color.b) << 16 | (int)(green * color.g) << 8 | (int)(red * color.r);
                float lightColorBits = Float.intBitsToFloat(packedColor & 0xFEFFFFFF);
                Color darkColor = slot.darkColor;
                float darkBits = darkColor != null
                    ? Float.intBitsToFloat(((int)(blue * darkColor.b) << 16 | (int)(green * darkColor.g) << 8 | (int)(red * darkColor.r)) & 0xFEFFFFFF)
                    : blue;
                if (this.skeletonClipping.isClipping()) {
                    this.skeletonClipping.clipTriangles(vertices, triangles, triangles.length, uvs, lightColorBits, darkBits, true);
                    FloatArray clippedVertices = this.skeletonClipping.clippedVertices;
                    ShortArray clippedTriangles = this.skeletonClipping.clippedTriangles;
                    batch.draw(texture, clippedVertices.items, 0, clippedVertices.size, clippedTriangles.items, 0, clippedTriangles.size);
                } else {
                    int vertexIndex = 2;
                    int uvIndex = 0;
                    while (vertexIndex < verticesLength) {
                        vertices[vertexIndex] = lightColorBits;
                        vertices[vertexIndex + 1] = darkBits;
                        vertices[vertexIndex + 2] = uvs[uvIndex];
                        vertices[vertexIndex + 3] = uvs[uvIndex + 1];
                        vertexIndex += 6;
                        uvIndex += 2;
                    }
                    batch.draw(texture, vertices, 0, verticesLength, triangles, 0, triangles.length);
                }
            }
            this.skeletonClipping.clipEndAtSlot(slot);
        }
        this.skeletonClipping.clipEnd();
    }
}

