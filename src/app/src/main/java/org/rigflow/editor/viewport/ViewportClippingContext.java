package org.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ShortArray;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.graphics.MultisampleFrameBuffer;
import org.rigflow.editor.graphics.g2d.TwoColorPolygonBatch;
import org.rigflow.editor.mesh.MeshEditMode;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.EditorSlot;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.path.PolygonEditMode;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.model.AttachmentModelSource;
import org.rigflow.editor.runtime.BlendMode;
import org.rigflow.editor.runtime.Bone;
import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.SkeletonClipping;
import org.rigflow.editor.runtime.Slot;
import org.rigflow.editor.runtime.attachment.Attachment;
import org.rigflow.editor.runtime.attachment.ClippingAttachment;
import org.rigflow.editor.runtime.attachment.MeshAttachment;
import org.rigflow.editor.runtime.attachment.RegionAttachment;
import org.rigflow.editor.runtime.attachment.SkeletonAttachment;

public final class ViewportClippingContext {
    public static final short[] QUAD_TRIANGLES = new short[]{0, 1, 2, 2, 3, 0};
    private TwoColorPolygonBatch twoColorPolygonBatch;
    public final SkeletonClipping skeletonClipping = new SkeletonClipping();
    public final FloatArray vertices = new FloatArray(32);
    private final Vector2 boundsSize = new Vector2();
    private final Vector2 boundsOffset = new Vector2();
    private MultisampleFrameBuffer multisampleFrameBuffer;
    public boolean collectStats;
    private int activeClipPolygons;
    public int clippingCount;
    public int clippedTrianglesCount;

    public ViewportClippingContext() {
        this.twoColorPolygonBatch = EditorGlobals.viewport.twoColorPolygonBatch;
    }

    public void resetStats() {
        this.collectStats = true;
        this.clippingCount = 0;
        this.clippedTrianglesCount = 0;
    }

    public void drawAttachmentOutline(Color color, EditorSlot editorSlot, Attachment attachment, float thickness) {
        this.twoColorPolygonBatch.begin();
        if (attachment instanceof RegionAttachment) {
            RegionAttachment regionAttachment = (RegionAttachment)attachment;
            float worldScaleX = editorSlot.bone.getWorldScaleX();
            float worldScaleY = editorSlot.bone.getWorldScaleY();
            thickness /= Math.min(Math.abs(regionAttachment.scaleX) * worldScaleX, Math.abs(regionAttachment.scaleY) * worldScaleY);
        } else if (attachment instanceof MeshAttachment) {
            float worldScaleX = editorSlot.bone.getWorldScaleX();
            float worldScaleY = editorSlot.bone.getWorldScaleY();
            thickness /= Math.min(worldScaleX, worldScaleY);
        }
        this.twoColorPolygonBatch.setShader(EditorGlobals.editor.outlineShader.outlineEdgeShader);
        EditorGlobals.editor.outlineShader.outlineEdgeShader.setUniformf("u_thickness", thickness);
        EditorGlobals.editor.outlineShader.outlineEdgeShader.setUniformf("u_color", color);
        this.drawAttachmentWithShader(EditorGlobals.editor.outlineShader.outlineEdgeShader, EditorGlobals.advancedPrefs.linearFiltering, editorSlot, attachment);
        this.twoColorPolygonBatch.setShader((ShaderProgram)null);
        this.twoColorPolygonBatch.end();
    }

    public void drawSkeletonSilhouetteOutline(Color color, Skeleton skeleton, float thickness) {
        Gdx.gl.glClearStencil(0);
        Gdx.gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_STENCIL_TEST);
        Gdx.gl.glStencilFunc(GL20.GL_ALWAYS, 1, 65535);
        Gdx.gl.glStencilOp(GL20.GL_REPLACE, GL20.GL_REPLACE, GL20.GL_REPLACE);
        Gdx.gl.glColorMask(false, false, false, false);
        this.twoColorPolygonBatch.setShader(EditorGlobals.editor.outlineShader.thresholdShader);
        this.twoColorPolygonBatch.begin();
        EditorGlobals.editor.outlineShader.thresholdShader.setUniformf("u_threshold", 0.9f);
        this.drawSkeletonWithShader(skeleton, EditorGlobals.editor.outlineShader.thresholdShader, false);
        Gdx.gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
        Gdx.gl.glStencilFunc(GL20.GL_NOTEQUAL, 1, 65535);
        Gdx.gl.glColorMask(true, true, true, true);
        this.twoColorPolygonBatch.setShader(EditorGlobals.editor.outlineShader.outlineEdgeShader);
        EditorGlobals.editor.outlineShader.outlineEdgeShader.setUniformf("u_thickness", thickness);
        EditorGlobals.editor.outlineShader.outlineEdgeShader.setUniformf("u_color", color);
        this.drawSkeletonWithShader(skeleton, EditorGlobals.editor.outlineShader.outlineEdgeShader, EditorGlobals.advancedPrefs.linearFiltering);
        this.twoColorPolygonBatch.end();
        Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
    }

    public void drawSkeletonXrayOutline(Color color, Skeleton skeleton, float thickness) {
        this.twoColorPolygonBatch.setShader(EditorGlobals.editor.outlineShader.outlineEdgeShader);
        this.twoColorPolygonBatch.begin();
        EditorGlobals.editor.outlineShader.outlineEdgeShader.setUniformf("u_thickness", thickness);
        EditorGlobals.editor.outlineShader.outlineEdgeShader.setUniformf("u_color", color);
        this.drawSkeletonWithShader(skeleton, EditorGlobals.editor.outlineShader.outlineEdgeShader, EditorGlobals.advancedPrefs.linearFiltering);
        this.twoColorPolygonBatch.end();
    }

    public void drawSkeletonSolidFill(Color color, Skeleton skeleton, float alphaThreshold) {
        Gdx.gl.glClearStencil(0);
        Gdx.gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_STENCIL_TEST);
        Gdx.gl.glStencilFunc(GL20.GL_ALWAYS, 1, 65535);
        Gdx.gl.glStencilOp(GL20.GL_REPLACE, GL20.GL_REPLACE, GL20.GL_REPLACE);
        Gdx.gl.glColorMask(false, false, false, false);
        this.twoColorPolygonBatch.setShader(EditorGlobals.editor.outlineShader.thresholdShader);
        this.twoColorPolygonBatch.begin();
        EditorGlobals.editor.outlineShader.thresholdShader.setUniformf("u_threshold", alphaThreshold);
        this.drawSkeletonWithShader(skeleton, EditorGlobals.editor.outlineShader.thresholdShader, EditorGlobals.advancedPrefs.linearFiltering);
        this.twoColorPolygonBatch.end();
        Gdx.gl.glColorMask(true, true, true, true);
        Gdx.gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
        Gdx.gl.glStencilFunc(GL20.GL_EQUAL, 1, 65535);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        ShapeRenderer shapeRenderer = EditorGlobals.viewport.shapeRenderer;
        shapeRenderer.setColor(color);
        float minX = Integer.MAX_VALUE;
        float minY = Integer.MAX_VALUE;
        float maxX = Integer.MIN_VALUE;
        float maxY = Integer.MIN_VALUE;
        int slotCount = skeleton.slots.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = (Slot)skeleton.slots.get(j);
            Attachment attachment = slot.attachment;
            if (attachment == null) continue;
            float[] worldVertices = null;
            int vertexCount = 0;
            if (attachment instanceof RegionAttachment) {
                if (slot.color.a == 0.0f) continue;
                RegionAttachment regionAttachment = (RegionAttachment)attachment;
                vertexCount = 8;
                worldVertices = this.vertices.items;
                regionAttachment.computeWorldVertices(slot.bone, worldVertices, 0, 2);
            } else if (attachment instanceof MeshAttachment) {
                if (slot.color.a == 0.0f) continue;
                MeshAttachment meshAttachment = (MeshAttachment)attachment;
                vertexCount = meshAttachment.worldVerticesLength;
                worldVertices = this.vertices.setSize(vertexCount);
                meshAttachment.computeWorldVertices(slot, 0, meshAttachment.worldVerticesLength, worldVertices, 0, 2);
            }
            if (worldVertices == null) continue;
            for (int k = 0; k < vertexCount; k += 2) {
                float vertexX = worldVertices[k];
                float vertexY = worldVertices[k + 1];
                minX = Math.min(minX, vertexX);
                minY = Math.min(minY, vertexY);
                maxX = Math.max(maxX, vertexX);
                maxY = Math.max(maxY, vertexY);
            }
        }
        shapeRenderer.begin(ShapeType.Filled);
        shapeRenderer.rect(minX, minY, maxX - minX, maxY - minY);
        shapeRenderer.end();
        Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
    }

    private void drawSkeletonWithShader(Skeleton skeleton, ShaderProgram shader, boolean linearFilter) {
        Array<Slot> drawOrder = skeleton.drawOrder;
        int slotCount = drawOrder.size;
        for (int j = 0; j < slotCount; ++j) {
            EditorSlot editorSlot = (EditorSlot)drawOrder.get(j);
            Attachment attachment = editorSlot.attachment;
            if (!(attachment instanceof RegionAttachment) && !(attachment instanceof MeshAttachment)) continue;
            this.drawAttachmentWithShader(shader, linearFilter, editorSlot, attachment);
        }
        this.twoColorPolygonBatch.setShader((ShaderProgram)null);
    }

    /** Bends world vertices with the slot's warp deformers, which belong to one project at a time. */
    public static void applyWarps(EditorSlot slot, float[] worldVertices, int vertexCount, int stride) {
        if (WarpDeformerManager.isEmpty()) return;
        SkeletonModel model = slot.slotModel.skeleton;
        if (!ProjectSidecarStore.isSidecarOwnedBy(model.project)) return;
        Skeleton skeleton = slot.bone.skeleton;
        WarpDeformerManager.applyToSlotVertices(model.name, slot.slotModel.name, worldVertices, 0, vertexCount, stride, name -> {
            Bone bone = skeleton.findBone(name);
            return bone == null ? null : new float[] { bone.a, bone.b, bone.c, bone.d, bone.worldX, bone.worldY };
        });
    }

    private void drawAttachmentWithShader(ShaderProgram shader, boolean linearFilter, EditorSlot editorSlot, Attachment attachment) {
        int vertexFloatCount = 0;
        Color tintColor = EditorGlobals.tempColorMain;
        Texture texture;
        short[] triangles;
        float[] floatArray;
        float[] uvs;
        if (attachment instanceof RegionAttachment) {
            RegionAttachment regionAttachment = (RegionAttachment)attachment;
            vertexFloatCount = 24;
            floatArray = this.vertices.setSize(vertexFloatCount);
            regionAttachment.computeWorldVertices(editorSlot.bone, floatArray, 0, 6);
            applyWarps(editorSlot, floatArray, 4, 6);
            triangles = QUAD_TRIANGLES;
            TextureRegion region = regionAttachment.getRegion();
            texture = region.getTexture();
            uvs = regionAttachment.uvs;
            tintColor.set(regionAttachment.color);
        } else if (attachment instanceof MeshAttachment) {
            MeshAttachment meshAttachment = (MeshAttachment)attachment;
            int worldVerticesLength = meshAttachment.worldVerticesLength;
            vertexFloatCount = worldVerticesLength * 3;
            floatArray = this.vertices.setSize(vertexFloatCount);
            meshAttachment.computeWorldVertices(editorSlot, 0, worldVerticesLength, floatArray, 0, 6);
            applyWarps(editorSlot, floatArray, worldVerticesLength >> 1, 6);
            triangles = meshAttachment.triangles;
            TextureRegion region = meshAttachment.getRegion();
            texture = region.getTexture();
            uvs = meshAttachment.uvs;
            tintColor.set(meshAttachment.color);
        } else {
            throw new RuntimeException();
        }
        if (texture == null) {
            return;
        }
        Texture.TextureFilter textureFilter = null;
        TextureFilter desiredFilter = linearFilter ? TextureFilter.Linear : TextureFilter.Nearest;
        if (texture.getMagFilter() != desiredFilter) {
            textureFilter = texture.getMagFilter();
            TextureFilter filter = desiredFilter;
            texture.setFilter(filter, filter);
        }
        if (shader != EditorGlobals.editor.outlineShader.solidShader) {
            shader.setUniform2fv("u_textureSize", new float[]{texture.getWidth(), texture.getHeight()}, 0, 2);
        }
        Skeleton skeleton = editorSlot.bone.skeleton;
        tintColor.mul(skeleton.color);
        Slot slot = editorSlot;
        Color slotColor = slot.color;
        float alphaByte = slotColor.a * tintColor.a * 255.0f;
        float scaledAlpha = alphaByte * EditorGlobals.editor.project.fadeInAlpha;
        int lightColorBits = (int)scaledAlpha << 24 | (int)(slotColor.b * tintColor.b * alphaByte) << 16 | (int)(slotColor.g * tintColor.g * alphaByte) << 8 | (int)(slotColor.r * tintColor.r * alphaByte);
        float lightColorFloat = Float.intBitsToFloat(lightColorBits & 0xFEFFFFFF);
        Color darkColor;
        if (editorSlot.slotModel.hasDarkColor) {
            darkColor = editorSlot.darkColor;
        } else {
            darkColor = Color.BLACK;
        }
        Color darkTint = darkColor;
        int darkColorBits = (int)(darkColor.b * tintColor.b * alphaByte) << 16 | (int)(darkTint.g * tintColor.g * alphaByte) << 8 | (int)(darkTint.r * tintColor.r * alphaByte);
        float darkColorFloat = Float.intBitsToFloat(darkColorBits & 0xFEFFFFFF);
        int vertexIndex = 2;
        int uvIndex = 0;
        while (vertexIndex < vertexFloatCount) {
            floatArray[vertexIndex] = lightColorFloat;
            floatArray[vertexIndex + 1] = darkColorFloat;
            floatArray[vertexIndex + 2] = uvs[uvIndex];
            floatArray[vertexIndex + 3] = uvs[uvIndex + 1];
            vertexIndex += 6;
            uvIndex += 2;
        }
        this.twoColorPolygonBatch.draw(texture, floatArray, 0, vertexFloatCount, triangles, 0, triangles.length);
        if (shader != EditorGlobals.editor.outlineShader.solidShader || textureFilter != null) {
            this.twoColorPolygonBatch.flush();
            if (textureFilter != null) {
                texture.setFilter(TextureFilter.Nearest, textureFilter);
            }
        }
    }

    public void drawSkeleton(Skeleton skeleton, Attachment onlyAttachment, boolean forExport) {
        float fboOffsetX = 0.0f;
        float fboOffsetY = 0.0f;
        if (!forExport && EditorGlobals.advancedPrefs.pixelGrid) {
            skeleton.getBounds(this.boundsOffset, this.boundsSize, this.vertices);
            fboOffsetX = -this.boundsOffset.x + 1.0f;
            fboOffsetY = -this.boundsOffset.y + 1.0f;
            float fboWidth = EditorGlobals.ceilSnap(this.boundsSize.x);
            float fboHeight = EditorGlobals.ceilSnap(this.boundsSize.y);
            float rawOffsetX = fboOffsetX;
            fboWidth += EditorGlobals.ceilSnap(rawOffsetX - (float)Math.floor(rawOffsetX));
            float rawOffsetY = fboOffsetY;
            fboHeight += EditorGlobals.ceilSnap(rawOffsetY - (float)Math.floor(rawOffsetY));
            fboOffsetX = (float)Math.floor(fboOffsetX);
            fboOffsetY = (float)Math.floor(fboOffsetY);
            boolean frameBufferFits = false;
            if (this.multisampleFrameBuffer != null) {
                if (this.multisampleFrameBuffer.width >= fboWidth) {
                    frameBufferFits = !(this.multisampleFrameBuffer.height < fboHeight);
                }
            }
            if (!frameBufferFits) {
                int minFboWidth = 1024;
                int minFboHeight = 1024;
                if (this.multisampleFrameBuffer != null) {
                    minFboWidth = Math.max(this.multisampleFrameBuffer.width, 1024);
                    minFboHeight = Math.max(this.multisampleFrameBuffer.height, 1024);
                    this.multisampleFrameBuffer.dispose();
                }
                this.multisampleFrameBuffer = new MultisampleFrameBuffer(Format.RGBA8888, MathUtils.clamp((int)fboWidth, minFboWidth, 2048), MathUtils.clamp((int)fboHeight, minFboHeight, 2048), EditorGlobals.advancedPrefs.msaa, false);
            }
            Texture fboTexture = this.multisampleFrameBuffer.getColorBufferTexture();
            TextureFilter filter = EditorGlobals.advancedPrefs.linearFiltering ? TextureFilter.Linear : TextureFilter.Nearest;
            if (fboTexture.getMinFilter() != filter || fboTexture.getMagFilter() != filter) {
                fboTexture.setFilter(filter, filter);
            }
            this.twoColorPolygonBatch.transformMatrix.idt().translate(fboOffsetX, fboOffsetY, 0.0f);
            TwoColorPolygonBatch fboBatch = this.twoColorPolygonBatch;
            MultisampleFrameBuffer frameBuffer = this.multisampleFrameBuffer;
            MultisampleFrameBuffer multisampleFrameBuffer = this.multisampleFrameBuffer;
            fboBatch.projectionMatrix.setToOrtho2D(0.0f, 0.0f, frameBuffer.width, multisampleFrameBuffer.height);
            this.multisampleFrameBuffer.bind();
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
            Gdx.gl.glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        }
        boolean isMeshEditMode = !EditorGlobals.viewport.isSecondaryViewport && EditorGlobals.editor.selectionMgr instanceof MeshEditMode;
        boolean shouldDimMesh = isMeshEditMode && MeshEditMode.meshEditDialog.meshEditToolbar.dimCheckBox.isChecked();
        boolean shouldIsolateMesh = isMeshEditMode && MeshEditMode.meshEditDialog.meshEditToolbar.isolateCheckBox.isChecked();
        this.twoColorPolygonBatch.begin();
        BlendMode currentBlendMode = null;
        int vertexFloatCount = 0;
        float[] worldVertices = null;
        short[] triangles = null;
        float[] uvs = null;
        Color tintColor = EditorGlobals.tempColorMain;
        boolean hasCompositing = !org.rigflow.editor.compositing.SlotCompositingManager.isEmpty();
        Array<Slot> drawOrder = skeleton.drawOrder;
        int slotCount = drawOrder.size;
        for (int j = 0; j < slotCount; ++j) {
            Slot slot = drawOrder.get(j);
            Texture texture = null;
            int vertexStride = this.skeletonClipping.isClipping() ? 2 : 6;
            Attachment attachmentObj = slot.attachment;
            AttachmentModel attachmentModel = attachmentObj == null ? null : ((AttachmentModelSource)attachmentObj).getAttachmentModel();
            if (forExport && attachmentObj != null && !attachmentModel.exportEnabled || shouldIsolateMesh && attachmentObj != null && attachmentModel != MeshEditMode.meshEditDialog.meshAttachmentModel) continue;
            if (onlyAttachment == null || attachmentObj == onlyAttachment) {
                if (attachmentObj instanceof RegionAttachment) {
                    if (slot.color.a != 0.0f) {
                        RegionAttachment regionAttachment = (RegionAttachment)attachmentObj;
                        vertexFloatCount = vertexStride << 2;
                        worldVertices = this.vertices.setSize(vertexFloatCount);
                        regionAttachment.computeWorldVertices(slot.bone, worldVertices, 0, vertexStride);
                        applyWarps((EditorSlot)slot, worldVertices, 4, vertexStride);
                        triangles = QUAD_TRIANGLES;
                        TextureRegion region = regionAttachment.getRegion();
                        texture = region.getTexture();
                        uvs = regionAttachment.uvs;
                        tintColor.set(regionAttachment.color);
                    }
                } else if (attachmentObj instanceof MeshAttachment) {
                    if (slot.color.a != 0.0f) {
                        MeshAttachment meshAttachment = (MeshAttachment)attachmentObj;
                        int worldVerticesLength = meshAttachment.worldVerticesLength;
                        vertexFloatCount = worldVerticesLength * (vertexStride >> 1);
                        worldVertices = this.vertices.setSize(vertexFloatCount);
                        meshAttachment.computeWorldVertices(slot, 0, worldVerticesLength, worldVertices, 0, vertexStride);
                        applyWarps((EditorSlot)slot, worldVertices, worldVerticesLength >> 1, vertexStride);
                        triangles = meshAttachment.triangles;
                        TextureRegion region = meshAttachment.getRegion();
                        texture = region.getTexture();
                        uvs = meshAttachment.uvs;
                        tintColor.set(meshAttachment.color);
                        if (shouldDimMesh && attachmentModel == MeshEditMode.meshEditDialog.meshAttachmentModel) {
                            tintColor.mul(0.3f, 0.3f, 0.3f, 1.0f);
                        }
                    }
                } else {
                    if (attachmentObj instanceof ClippingAttachment) {
                        ClippingAttachment clippingAttachment = (ClippingAttachment)attachmentObj;
                        if (clippingAttachment.worldVerticesLength < 6 || EditorGlobals.editor.selectionMgr instanceof PolygonEditMode) continue;
                        this.activeClipPolygons = this.skeletonClipping.clipStart(slot, clippingAttachment);
                        if (!this.collectStats) continue;
                        this.clippingCount += this.activeClipPolygons;
                        continue;
                    }
                    if (attachmentObj instanceof SkeletonAttachment) {
                        SkeletonAttachment skeletonAttachment = (SkeletonAttachment)attachmentObj;
                        Skeleton childSkeleton = skeletonAttachment.skeleton;
                        if (childSkeleton == null) continue;
                        Bone slotBone = slot.bone;
                        Bone childRootBone = childSkeleton.getRootBone();
                        float savedScaleX = childRootBone.scaleX;
                        float savedScaleY = childRootBone.scaleY;
                        float savedRotation = childRootBone.rotation;
                        childSkeleton.x = slotBone.worldX;
                        childSkeleton.y = slotBone.worldY;
                        childRootBone.rotation = savedRotation + slotBone.getWorldRotationX();
                        childSkeleton.updateWorldTransform();
                        this.twoColorPolygonBatch.end();
                        this.drawSkeleton(childSkeleton, (Attachment)null, forExport);
                        this.twoColorPolygonBatch.begin();
                        childSkeleton.x = 0.0f;
                        childSkeleton.y = 0.0f;
                        childRootBone.scaleX = savedScaleX;
                        childRootBone.scaleY = savedScaleY;
                        childRootBone.rotation = savedRotation;
                        childSkeleton.updateWorldTransform();
                    }
                }
                if (texture != null) {
                    Skeleton boneSkeleton = slot.bone.skeleton;
                    tintColor.mul(boneSkeleton.color);
                    Color color = slot.color;
                    float alphaByte = color.a * tintColor.a * 255.0f;
                    float scaledAlpha = alphaByte * EditorGlobals.editor.project.fadeInAlpha;
                    int lightColorBits = (int)scaledAlpha << 24 | (int)(color.b * tintColor.b * alphaByte) << 16 | (int)(color.g * tintColor.g * alphaByte) << 8 | (int)(color.r * tintColor.r * alphaByte);
                    float lightColorFloat = Float.intBitsToFloat(lightColorBits & 0xFEFFFFFF);
                    Color darkColor;
                    if (((EditorSlot)slot).slotModel.hasDarkColor) {
                        darkColor = slot.darkColor;
                    } else {
                        darkColor = Color.BLACK;
                    }
                    Color darkTint = darkColor;
                    int darkColorBits = (int)(darkColor.b * tintColor.b * alphaByte) << 16 | (int)(darkTint.g * tintColor.g * alphaByte) << 8 | (int)(darkTint.r * tintColor.r * alphaByte);
                    float darkColorFloat = Float.intBitsToFloat(darkColorBits & 0xFEFFFFFF);
                    boolean isPlaceholderTex = texture == EditorGlobals.ui.missingTexture || texture == EditorGlobals.ui.loadingTexture || texture == EditorGlobals.ui.placeholderTexture;
                    if (isPlaceholderTex) {
                        if (texture.getMinFilter() != TextureFilter.Linear || texture.getMagFilter() != TextureFilter.Linear) {
                            TextureFilter linearFilter = TextureFilter.Linear;
                            texture.setFilter(linearFilter, linearFilter);
                        }
                        float alpha = Interpolation.pow2In.apply(slot.bone.skeleton.color.a);
                        lightColorFloat = EditorGlobals.tempColor(alpha, alpha, alpha, alpha).toFloatBits();
                        darkColorFloat = Color.BLACK.toFloatBits();
                    }
                    org.rigflow.editor.compositing.SlotCompositingProfile compProfile =
                            (hasCompositing && !isPlaceholderTex)
                                    ? org.rigflow.editor.compositing.SlotCompositingManager.getProfile(
                                            boneSkeleton.toString(), slot.slotData.name)
                                    : null;
                    boolean appliedStencilMask = false;
                    if (compProfile != null && compProfile.hasMask()) {
                        java.util.List<Slot> maskSlots = org.rigflow.editor.compositing.SlotCompositingManager.resolveMaskSlots(skeleton, compProfile);
                        if (!maskSlots.isEmpty()) {
                            this.twoColorPolygonBatch.flush();
                            Gdx.gl.glClearStencil(0);
                            Gdx.gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
                            Gdx.gl.glEnable(GL20.GL_STENCIL_TEST);
                            Gdx.gl.glStencilFunc(GL20.GL_ALWAYS, 1, 0xFF);
                            Gdx.gl.glStencilOp(GL20.GL_REPLACE, GL20.GL_REPLACE, GL20.GL_REPLACE);
                            Gdx.gl.glColorMask(false, false, false, false);
                            ShaderProgram thresholdShader = EditorGlobals.editor.outlineShader.thresholdShader;
                            this.twoColorPolygonBatch.setShader(thresholdShader);
                            thresholdShader.setUniformf("u_threshold", 0.1f);
                            for (int mIdx = 0; mIdx < maskSlots.size(); ++mIdx) {
                                Slot mSlot = maskSlots.get(mIdx);
                                this.drawAttachmentWithShader(thresholdShader, EditorGlobals.advancedPrefs.linearFiltering, (EditorSlot)mSlot, mSlot.attachment);
                            }
                            this.twoColorPolygonBatch.flush();
                            this.twoColorPolygonBatch.setShader((ShaderProgram)null);
                            Gdx.gl.glColorMask(true, true, true, true);
                            Gdx.gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
                            Gdx.gl.glStencilFunc(compProfile.invertMask() ? GL20.GL_NOTEQUAL : GL20.GL_EQUAL, 1, 0xFF);
                            appliedStencilMask = true;
                        }
                    }
                    try {
                        if (compProfile != null && compProfile.hasExtendedBlend()) {
                            this.twoColorPolygonBatch.flush();
                            currentBlendMode = null;
                            compProfile.blendMode().applyGlBlend(true);
                        } else {
                            BlendMode blendMode;
                            if (isPlaceholderTex) {
                                blendMode = BlendMode.normal;
                            } else {
                                blendMode = slot.slotData.blendMode;
                            }
                            if (blendMode != currentBlendMode) {
                                this.twoColorPolygonBatch.flush();
                                currentBlendMode = blendMode;
                                Gdx.gl.glBlendFunc(blendMode.getSource(true), blendMode.dest);
                            }
                        }
                        if (this.skeletonClipping.isClipping()) {
                            if (this.collectStats) {
                                this.clippedTrianglesCount += triangles.length / 3 * this.activeClipPolygons;
                            }
                            this.skeletonClipping.clipTriangles(worldVertices, triangles, triangles.length, uvs, lightColorFloat, darkColorFloat, true);
                            FloatArray clippedVerts = this.skeletonClipping.clippedVertices;
                            ShortArray clippedTriangles = this.skeletonClipping.clippedTriangles;
                            this.twoColorPolygonBatch.draw(texture, clippedVerts.items, 0, clippedVerts.size, clippedTriangles.items, 0, clippedTriangles.size);
                        } else {
                            int vertexIndex = 2;
                            int uvIndex = 0;
                            while (vertexIndex < vertexFloatCount) {
                                worldVertices[vertexIndex] = lightColorFloat;
                                worldVertices[vertexIndex + 1] = darkColorFloat;
                                worldVertices[vertexIndex + 2] = uvs[uvIndex];
                                worldVertices[vertexIndex + 3] = uvs[uvIndex + 1];
                                vertexIndex += 6;
                                uvIndex += 2;
                            }
                            this.twoColorPolygonBatch.draw(texture, worldVertices, 0, vertexFloatCount, triangles, 0, triangles.length);
                        }
                    } finally {
                        if (appliedStencilMask) {
                            this.twoColorPolygonBatch.flush();
                            Gdx.gl.glColorMask(true, true, true, true);
                            Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
                        }
                    }
                }
            }
            this.skeletonClipping.clipEndAtSlot(slot);
        }
        this.skeletonClipping.clipEnd();
        this.twoColorPolygonBatch.end();
        if (!forExport && EditorGlobals.advancedPrefs.pixelGrid) {
            LineRenderer lineRenderer = EditorGlobals.viewport.lineRenderer;
            this.twoColorPolygonBatch.setTransformMatrix(lineRenderer.getTransformMatrix());
            LineRenderer viewportLineRenderer = EditorGlobals.viewport.lineRenderer;
            this.twoColorPolygonBatch.setProjectionMatrix(viewportLineRenderer.getProjectionMatrix());
            this.multisampleFrameBuffer.resolveBuffer();
            if (ScissorStack.peekScissors() != null) {
                Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
            }
            Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
            this.twoColorPolygonBatch.begin();
            MultisampleFrameBuffer fboForHeight = this.multisampleFrameBuffer;
            MultisampleFrameBuffer fboForWidth = this.multisampleFrameBuffer;
            MultisampleFrameBuffer multisampleFrameBuffer = this.multisampleFrameBuffer;
            this.twoColorPolygonBatch.draw(this.multisampleFrameBuffer.getColorBufferTexture(), -fboOffsetX, -fboOffsetY + fboForHeight.height, fboForWidth.width, -multisampleFrameBuffer.height);
            this.twoColorPolygonBatch.end();
        }
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }
}

