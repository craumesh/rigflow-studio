package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.graphics.TrimOffsetTextureData;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class RegionAttachmentModel extends AttachmentModel implements RenamableItem, TransformableModel, PostLoadNormalizable {
    public static final Vector2 scratchPoint = new Vector2();
    @ModelField(id=2101, group="setup")
    public float x;
    @ModelField(id=2102, group="setup")
    public float y;
    @ModelField(id=2103, group="setup")
    public float scaleX;
    @ModelField(id=2104, group="setup")
    public float scaleY;
    @ModelField(id=2105, group="setup")
    public float rotation;
    @ModelField(id=2106, group="setup")
    public float width;
    @ModelField(id=2107, group="setup")
    public float height;
    @ModelField(id=1101, group="identity")
    public String imagePath;
    @ModelField(id=1102, group="identity")
    public Color color;
    public EditorRegionAttachment runtimeAttachment;
    public ImageFileItem imageFileItem;
    public long imageLastModified;
    public final float[] worldVertices;

    public RegionAttachmentModel() {
        this.scaleX = 1.0f;
        this.scaleY = 1.0f;
        this.imagePath = "";
        this.color = new Color(Color.WHITE);
        this.runtimeAttachment = new EditorRegionAttachment(this);
        this.worldVertices = new float[8];
    }

    public RegionAttachmentModel(RegionAttachmentModel regionAttachmentModel, SkeletonModel skeletonModel) {
        super(regionAttachmentModel, skeletonModel);
        this.scaleX = 1.0f;
        this.scaleY = 1.0f;
        this.imagePath = "";
        this.color = new Color(Color.WHITE);
        this.runtimeAttachment = new EditorRegionAttachment(this);
        this.worldVertices = new float[8];
        this.x = regionAttachmentModel.x;
        this.y = regionAttachmentModel.y;
        this.scaleX = regionAttachmentModel.scaleX;
        this.scaleY = regionAttachmentModel.scaleY;
        this.rotation = regionAttachmentModel.rotation;
        this.width = regionAttachmentModel.width;
        this.height = regionAttachmentModel.height;
        this.setImagePath(regionAttachmentModel.getResolvedImagePath());
        this.color.set(regionAttachmentModel.color);
    }

    public RegionAttachmentModel(MeshAttachmentModel mesh) {
        super(mesh, mesh.getActiveSkeleton());
        this.scaleX = 1.0f;
        this.scaleY = 1.0f;
        this.imagePath = "";
        this.color = new Color(Color.WHITE);
        this.runtimeAttachment = new EditorRegionAttachment(this);
        this.worldVertices = new float[8];
        Vector2 position = mesh.resetVerticesAndGetCenter();
        this.x = position.x;
        this.y = position.y;
        this.rotation = mesh.rotation;
        this.scaleX = 1.0f;
        this.scaleY = 1.0f;
        this.setImagePath(mesh.getImagePath());
        this.color.set(mesh.color);
    }

    @Override
    public void normalizeLoaded() {
        if (this.imagePath == null) {
            this.setImagePath("");
        }
        if (this.imagePath.equals(this.name)) {
            this.imagePath = "";
        }
    }

    @Override
    public void updateAttachment() {
        super.updateAttachment();
        if (this.width == 0.0f) {
            this.width = 32.0f;
        }
        if (this.height == 0.0f) {
            this.height = 32.0f;
        }
        this.runtimeAttachment.modelWidth = this.width;
        this.runtimeAttachment.modelHeight = this.height;
        this.runtimeAttachment.setRegion(this.runtimeAttachment.getRegion());
        float value = this.x;
        EditorRegionAttachment attachment = this.runtimeAttachment;
        this.runtimeAttachment.x = value;
        value = this.y;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.y = value;
        value = this.scaleX;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.scaleX = value;
        value = this.scaleY;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.scaleY = value;
        value = this.rotation;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.rotation = value;
        value = this.width;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.width = value;
        value = this.height;
        attachment = this.runtimeAttachment;
        this.runtimeAttachment.height = value;
        attachment = this.runtimeAttachment;
        attachment.color.set(this.color);
        this.runtimeAttachment.updateOffset();
        this.runtimeAttachment.computeWorldVertices(this.slot.bone.runtimeBone, this.worldVertices, 0, 2);
    }

    @Override
    public void setImageFileItem(ImageFileItem imageFileItem) {
        this.imageFileItem = imageFileItem;
        if (EditorGlobals.ui == null) {
            return;
        }
        Texture texture = EditorGlobals.advancedPrefs.missingImages ? EditorGlobals.ui.missingTexture : EditorGlobals.ui.blankTexture;
        if (imageFileItem != null) {
            boolean isDragPreview = this.name.equals("__drag");
            if (!isDragPreview) {
                imageFileItem.isUsed = true;
            }
            String loadedPath = imageFileItem.loadedPath;
            if (loadedPath != null) {
                if (EditorGlobals.ui.assetManager.isLoaded(loadedPath)) {
                    texture = EditorGlobals.ui.assetManager.get(loadedPath, Texture.class);
                    boolean sizeChanged = isDragPreview && (this.width != texture.getWidth() || this.height != texture.getHeight());
                    this.width = texture.getWidth();
                    this.height = texture.getHeight();
                    if (sizeChanged) {
                        ModelUiBridge.notifyDragPreviewResized();
                    }
                    TextureFilter filter = EditorGlobals.advancedPrefs.linearFiltering ? TextureFilter.Linear : TextureFilter.Nearest;
                    if (texture.getMinFilter() != filter || texture.getMagFilter() != filter) {
                        texture.setFilter(filter, filter);
                    }
                } else {
                    texture = EditorGlobals.ui.loadingTexture;
                }
            }
        }
        TextureRegion textureRegion = this.runtimeAttachment.getRegion();
        if (textureRegion.getTexture() != texture) {
            this.runtimeAttachment.getRegion().setRegion(texture);
        }
    }

    @Override
    public float getHitDistance(Vector2 point) {
        if (!this.containsPoint(point.x, point.y)) {
            return -1.0f;
        }
        Vector2 position = this.getWorldPosition(EditorGlobals.tempVec2A);
        TextureRegion regionData = this.runtimeAttachment.getRegion();
        if (regionData != null) {
            if (regionData.getTexture() != null) {
                Texture texture = regionData.getTexture();
                if (texture.getTextureData() instanceof TrimOffsetTextureData) {
                    Texture regionDataTexture = regionData.getTexture();
                    TrimOffsetTextureData textureData = (TrimOffsetTextureData)regionDataTexture.getTextureData();
                    position.add(EditorGlobals.rotateVector(EditorGlobals.setTempVec2B(textureData.offsetX, textureData.offsetY), this.rotation + this.slot.bone.getWorldRotationX()));
                }
            }
        }
        return point.dst(position.x, position.y);
    }

    @Override
    public Vector2 getWorldPosition(Vector2 out) {
        return this.toWorld(out.set(this.x, this.y));
    }

    public Vector2 boneToLocal(Vector2 point) {
        point.sub(this.x, this.y);
        EditorGlobals.rotateVector(point, -this.rotation);
        point.scl(1.0f / this.scaleX, 1.0f / this.scaleY);
        return point;
    }

    public Vector2 localToBone(Vector2 point) {
        point.scl(this.scaleX, this.scaleY);
        EditorGlobals.rotateVector(point, this.rotation);
        point.add(this.x, this.y);
        return point;
    }

    public float getAxisAngleX(AxisSpace axisSpace) {
        if (axisSpace == AxisSpace.world) {
            return 0.0f;
        }
        if (axisSpace == AxisSpace.parent) {
            return EditorGlobals.editor.getAxisAngleX(this.slot.bone, AxisSpace.local);
        }
        return this.toWorld(this.localToBone(scratchPoint.set(1.0f, 0.0f)).sub(this.x, this.y)).sub(this.slot.bone.getWorldX(), this.slot.bone.getWorldY()).angleDeg();
    }

    public float getAxisAngleY(AxisSpace axisSpace) {
        if (axisSpace == AxisSpace.world) {
            return 90.0f;
        }
        if (axisSpace == AxisSpace.parent) {
            return EditorGlobals.editor.getAxisAngleY(this.slot.bone, AxisSpace.local);
        }
        return this.toWorld(this.localToBone(scratchPoint.set(0.0f, 1.0f)).sub(this.x, this.y)).sub(this.slot.bone.getWorldX(), this.slot.bone.getWorldY()).angleDeg();
    }

    public boolean containsPoint(float pointX, float pointY) {
        float[] vertices = this.worldVertices;
        int crossings = 0;
        for (int j = 0; j < 4; ++j) {
            float x1 = vertices[j << 1];
            float y1 = vertices[(j << 1) + 1];
            float x2 = vertices[(j + 1 << 1) % 8];
            float y2 = vertices[((j + 1 << 1) + 1) % 8];
            if (!(y1 <= pointY && pointY < y2) && (!(y2 <= pointY) || !(pointY < y1)) || !(pointX < (x2 - x1) / (y2 - y1) * (pointY - y1) + x1)) continue;
            ++crossings;
        }
        return ((crossings & 1) != 0);
    }

    @Override
    public void moveToBone(BoneModel bone) {
        if (this.slot == null) {
            throw new IllegalStateException("Region has no slot.");
        }
        UndoManager.record(this);
        SlotModel newSlot = new SlotModel();
        EditorGlobals.editor.projectIO.copyInto(this.slot, newSlot);
        newSlot.bone = bone;
        newSlot.syncRuntimeSlot();
        BoneModel oldBone = this.slot.bone;
        Vector2 worldPosition = this.getWorldPosition(EditorGlobals.tempVec2A);
        float newBoneRotation = bone.getWorldRotationX() - this.rotation;
        if (bone.getReflectionSign() < 0.0f) {
            newBoneRotation = 360.0f - newBoneRotation;
        }
        float rotationDelta = oldBone.getWorldRotationX() - this.rotation;
        if (oldBone.getReflectionSign() < 0.0f) {
            rotationDelta = 360.0f - rotationDelta;
        }
        rotationDelta = newBoneRotation - rotationDelta;
        SlotModel oldSlot = this.slot;
        this.slot = newSlot;
        this.updateAttachment();
        this.toLocal(worldPosition);
        this.x = worldPosition.x;
        this.y = worldPosition.y;
        this.rotation = EditorGlobals.normalizeAngle(this.rotation - rotationDelta);
        this.slot = oldSlot;
        this.updateAttachment();
    }

    @Override
    public void setLocalTransform(float newX, float newY, float newRotation, float newScaleX, float newScaleY) {
        this.x = newX;
        this.y = newY;
        this.rotation = newRotation;
        this.scaleX = newScaleX;
        this.scaleY = newScaleY;
    }

    @Override
    public String getResolvedImagePath() {
        if (this.imagePath == null) {
            this.imagePath = "";
        }
        return this.imagePath.length() == 0 ? this.name : this.imagePath;
    }

    @Override
    public String getImagePath() {
        if (this.imagePath == null) {
            this.imagePath = "";
        }
        return this.imagePath;
    }

    @Override
    public void setImagePath(String path) {
        if (path == null) {
            path = "";
        }
        if (path.equals(this.name)) {
            path = "";
        }
        this.imagePath = path;
    }

    @Override
    public Color getColor() {
        return this.color;
    }

    @Override
    public Attachment getAttachment() {
        return this.runtimeAttachment;
    }

    @Override
    public boolean isViewportVisible(boolean forSelection, boolean animateMode) {
        if (animateMode) {
            return false;
        }
        return super.isViewportVisible(forSelection, animateMode);
    }

    @Override
    public String getTypeName() {
        return "region";
    }
}

