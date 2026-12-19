package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.action.VertexRotateTool;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.mesh.MeshFullSyncDeferredAction;
import com.ownProject.rigflow.editor.mesh.MeshVertexSnapshot;
import com.ownProject.rigflow.editor.mesh.weights.MeshOrientationSnapshot;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class MeshAttachmentModel extends VertexAttachmentModel implements RenamableItem, TooltipProvider {
    public static final FloatArray scratchValues = new FloatArray();
    @ModelField(id=2201, group="setup")
    public FloatArray regionUvs;
    @ModelField(id=2202, group="setup")
    public ShortArray triangles;
    @ModelField(id=1201, group="identity")
    public String imagePath;
    @ModelField(id=9201, group="legacy")
    @Deprecated
    public Color legacyColor;
    @ModelField(id=2203, group="setup")
    public float x;
    @ModelField(id=2204, group="setup")
    public float y;
    @ModelField(id=9202, group="legacy")
    @Deprecated
    public WeightVertex legacyWeights;
    @ModelField(id=9203, group="legacy")
    @Deprecated
    public FloatArray legacyRegionUvs;
    @ModelField(id=9204, group="legacy")
    @Deprecated
    public boolean legacyLinked;
    @ModelField(id=1202, group="identity")
    public MeshAttachmentModel parentMesh;
    @ModelField(id=2205, group="setup")
    public boolean inheritDeform;
    @ModelField(id=2206, group="setup")
    public boolean showHull;
    public final EditorMeshAttachment runtimeAttachment;
    public ImageFileItem imageFileItem;
    public long imageLastModified;
    public final Array<MeshAttachmentModel> linkedMeshes;
    public MeshWeights meshWeights;
    private final IntArray triangleEdges;
    public float width;
    public float height;
    public DeferredAction fullSyncAction;

    public MeshAttachmentModel() {
        this.regionUvs = new FloatArray();
        this.triangles = new ShortArray();
        this.imagePath = "";
        this.runtimeAttachment = new EditorMeshAttachment(this);
        this.linkedMeshes = new Array<>();
        this.triangleEdges = new IntArray();
        this.fullSyncAction = new MeshFullSyncDeferredAction(this, true);
    }

    public MeshAttachmentModel(RegionAttachmentModel regionAttachmentModel) {
        super(regionAttachmentModel, regionAttachmentModel.getActiveSkeleton());
        this.regionUvs = new FloatArray();
        this.triangles = new ShortArray();
        this.imagePath = "";
        this.runtimeAttachment = new EditorMeshAttachment(this);
        this.linkedMeshes = new Array<>();
        this.triangleEdges = new IntArray();
        this.fullSyncAction = new MeshFullSyncDeferredAction(this, true);
        this.color.set(regionAttachmentModel.color);
        float[] regionOffsets = new float[8];
        EditorGlobals.arrayCopy(regionAttachmentModel.worldVertices, 0, regionOffsets, 0, 8);
        float savedX = regionAttachmentModel.x;
        float savedY = regionAttachmentModel.y;
        float savedRotation = regionAttachmentModel.rotation;
        float savedScaleX = regionAttachmentModel.scaleX;
        float savedScaleY = regionAttachmentModel.scaleY;
        regionAttachmentModel.y = 0.0f;
        regionAttachmentModel.x = 0.0f;
        regionAttachmentModel.rotation = -this.slot.bone.getWorldRotationX();
        regionAttachmentModel.scaleX = 1.0f;
        regionAttachmentModel.scaleY = 1.0f;
        regionAttachmentModel.updateAttachment();
        float[] worldVertices = new float[8];
        regionAttachmentModel.runtimeAttachment.computeWorldVertices(regionAttachmentModel.slot.bone.runtimeBone, worldVertices, 0, 2);
        for (int j = 0; j < 8; j += 2) {
            Vector2 localPoint = regionAttachmentModel.toLocal(EditorGlobals.tempVec2(regionOffsets[j], regionOffsets[j + 1]));
            this.vertices.add(localPoint.x);
            this.vertices.add(localPoint.y);
        }
        this.rotation = savedRotation;
        this.scaleX = savedScaleX;
        this.setupScaleY = savedScaleY;
        this.setImagePath(regionAttachmentModel.getImagePath());
        this.regionUvs.addAll(1.0f, 1.0f, 0.0f, 1.0f, 0.0f, 0.0f, 1.0f, 0.0f);
        this.edges.addAll(0, 2, 2, 4, 4, 6, 0, 6);
        this.hullLength = 8;
        this.meshWeights = new MeshWeights(this);
        this.weights = this.meshWeights;
        this.weights.addBone(this.slot.bone, 1.0f, false);
        regionAttachmentModel.x = savedX;
        regionAttachmentModel.y = savedY;
        regionAttachmentModel.rotation = savedRotation;
        regionAttachmentModel.scaleX = savedScaleX;
        regionAttachmentModel.scaleY = savedScaleY;
        regionAttachmentModel.updateAttachment();
        this.updateAttachment();
        this.triangulate();
    }

    public MeshAttachmentModel(MeshAttachmentModel mesh, SkeletonModel skeletonModel) {
        super(mesh, skeletonModel);
        this.regionUvs = new FloatArray();
        this.triangles = new ShortArray();
        this.imagePath = "";
        this.runtimeAttachment = new EditorMeshAttachment(this);
        this.linkedMeshes = new Array<>();
        this.triangleEdges = new IntArray();
        this.fullSyncAction = new MeshFullSyncDeferredAction(this, true);
        this.setImagePath(mesh.getResolvedImagePath());
        this.color.set(mesh.color);
        this.x = mesh.x;
        this.y = mesh.y;
        if (!mesh.isLinkedMesh()) {
            this.weights = this.meshWeights = new MeshWeights(mesh.meshWeights, this, skeletonModel);
            this.regionUvs = new FloatArray(mesh.regionUvs);
            this.triangles = new ShortArray(mesh.triangles);
        } else {
            SkinPlaceholderModel placeholder = mesh.parentMesh.skinPlaceholder;
            if (placeholder != null) {
                placeholder = skeletonModel.findSkinPlaceholder(this.slot, mesh.parentMesh.skinPlaceholder.name);
                if (placeholder == null) {
                    throw new RuntimeException("Parent mesh skin placeholder not found: " + mesh.parentMesh.skinPlaceholder.name);
                }
            }
            SkinModel parentSkin = mesh.parentMesh.skin;
            if (parentSkin != null) {
                parentSkin = (SkinModel)skeletonModel.skinsRoot.findItemByPath(parentSkin.getFullPath());
                if (parentSkin == null) {
                    throw new RuntimeException("Parent mesh skin not found: " + mesh.parentMesh.skin.getFullPath());
                }
            }
            MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)skeletonModel.findAttachmentModel(this.slot, mesh.parentMesh.name, placeholder, parentSkin);
            if (meshAttachmentModel == null) {
                throw new RuntimeException("Parent mesh not found: " + mesh.parentMesh.name);
            }
            this.inheritDeform = mesh.inheritDeform;
            this.setParentMesh(meshAttachmentModel);
        }
    }

    @Override
    public void normalizeLoaded() {
        this.meshWeights = (MeshWeights)this.weights;
        if (this.parentMesh == null) {
            this.inheritDeform = false;
        }
        super.normalizeLoaded();
        if (this.legacyWeights != null && this.legacyWeights.bones.notEmpty()) {
            this.migrateLegacyWeights();
        }
        if (this.legacyColor != null) {
            this.color.set(this.legacyColor);
            this.legacyColor = null;
        }
        if (this.vertices.size != this.regionUvs.size && this.legacyVertices != null && this.legacyVertices.size == this.regionUvs.size) {
            this.vertices.size = 0;
            this.vertices.addAll(this.legacyVertices);
            ProjectIO.addWarning("Recovered invalid mesh (wrong number of vertices): " + EditorGlobals.describeAttachment(this));
        }
        if (this.imagePath == null) {
            this.setImagePath("");
        }
        if (this.imagePath.equals(this.name)) {
            this.imagePath = "";
        }
    }

    private void migrateLegacyWeights() {
        this.legacyRegionUvs = null;
        if (this.legacyWeights == null) {
            return;
        }
        if (this.isLinkedMesh()) {
            this.meshWeights = new MeshWeights();
            this.weights = this.meshWeights;
            this.weights.vertexAttachmentModel = this;
        } else {
            this.setDeformEnabled(false);
            this.meshWeights = new MeshWeights(this.legacyWeights, this);
            this.weights = this.meshWeights;
            this.weighted = this.legacyLinked;
            if (this.weights.bones.isEmpty()) {
                this.slot.skeleton.sortBones();
                this.weights.addBone(this.slot.bone, 1.0f, false);
                this.triangulate();
            }
        }
        this.legacyWeights = null;
    }

    @Override
    public void validateLoaded() {
        if (this.weights == null) {
            this.setDeformEnabled(false);
            this.meshWeights = new MeshWeights(this);
            this.weights = this.meshWeights;
            this.slot.skeleton.sortBones();
            this.weights.addBone(this.slot.bone, 1.0f, false);
            this.triangulate();
        }
        if (this.isLinkedMesh() && this.weights == this.parentMesh.weights) {
            this.meshWeights = new MeshWeights(this);
            this.weights = this.meshWeights;
            this.meshWeights.shareWeightsWith(this.parentMesh.meshWeights);
        }
        this.migrateLegacyWeights();
        if (this.isLinkedMesh()) {
            this.meshWeights.shareWeightsWith(this.parentMesh.meshWeights);
        }
        super.validateLoaded();
        if (this.triangles.size == 0) {
            ProjectIO.addWarning("Reset mesh (no triangles): " + EditorGlobals.describeAttachment(this));
            if (this.isLinkedMesh()) {
                this.meshWeights = new MeshWeights();
                this.weights = this.meshWeights;
                this.weights.vertexAttachmentModel = this;
                this.meshWeights.shareWeightsWith(this.parentMesh.meshWeights);
            } else {
                this.setDeformEnabled(false);
                this.meshWeights = new MeshWeights(this);
                this.weights = this.meshWeights;
                this.slot.skeleton.sortBones();
                this.weights.addBone(this.slot.bone, 1.0f, false);
            }
            this.triangulate();
        }
        int n = this.weights.bones.size;
        for (int j = 0; j < n; ++j) {
            BoneModel bone = this.weights.bones.get(j);
            if (bone.skeleton == this.slot.skeleton) continue;
            ProjectIO.removeWithWarning(this, "Removed invalid mesh (duplicated with wrong bones): " + EditorGlobals.describeAttachment(this));
            this.slot.skeleton.deleteAttachment(this, true, false);
            return;
        }
        this.updateTriangleOrder();
        if (this.parentMesh != null) {
            MeshAttachmentModel mesh = this.parentMesh;
            while (mesh.parentMesh != null) {
                mesh = mesh.parentMesh;
            }
            if (this.parentMesh != mesh) {
                this.parentMesh = mesh;
                ProjectIO.addWarning("Fixed linked mesh (parent mesh was another linked mesh): " + EditorGlobals.describeAttachment(this));
            }
        }
        if (this.isLinkedMesh()) {
            if (this.parentMesh.slot != this.slot) {
                ProjectIO.removeWithWarning(this, "Removed linked mesh (not in the source mesh's slot): " + EditorGlobals.describeAttachment(this));
                this.slot.skeleton.deleteAttachment(this, false, false);
                return;
            }
            this.parentMesh.linkedMeshes.add(this);
        }
    }

    @Override
    public void updateAttachment() {
        this.meshWeights = (MeshWeights)this.weights;
        if (this.isLinkedMesh()) {
            this.hullLength = this.parentMesh.hullLength;
            this.weighted = this.parentMesh.weighted;
        }
        if (this.vertices.size != this.regionUvs.size) {
            throw new IllegalStateException("setup " + this.vertices.size + " != " + this.regionUvs.size);
        }
        super.updateAttachment();
        this.triangles.shrink();
        this.regionUvs.shrink();
        this.runtimeAttachment.color.set(this.color);
        this.runtimeAttachment.setParentMesh(this.isLinkedMesh() ? this.parentMesh.runtimeAttachment : null);
        int[] weightData = this.weights.runtimeBones.items;
        this.runtimeAttachment.bones = weightData;
        float[] floatArray = this.weights.runtimeVertices.items;
        this.runtimeAttachment.vertices = floatArray;
        int newWorldLength = this.weights.weights.size << 1;
        this.runtimeAttachment.worldVerticesLength = newWorldLength;
        int worldLength = this.runtimeAttachment.worldVerticesLength;
        short[] triangles = this.triangles.items;
        this.runtimeAttachment.triangles = triangles;
        float[] uvs = this.regionUvs.items;
        this.runtimeAttachment.regionUVs = uvs;
        this.runtimeAttachment.deformAttachment = this.inheritDeform ? this.parentMesh.runtimeAttachment : this.runtimeAttachment;
        this.runtimeAttachment.updateUVs();
        float[] worldVertices = this.worldVertices.setSize(worldLength);
        this.runtimeAttachment.computeWorldVertices(this.slot.runtimeSlot, 0, worldLength, worldVertices, 0, 2);
        float[] localVertices = this.vertices.setSize(worldLength);
        if (!this.isCurrentAttachment() && !this.hasCurrentLinkedMesh()) {
            return;
        }
        float[] inverseMatrix;
        try {
            inverseMatrix = EditorGlobals.tempMatrix3.set(this.slot.bone.getWorldMatrix()).inv().val;
        }
        catch (GdxRuntimeException e) {
            inverseMatrix = EditorGlobals.tempMatrix3.idt().val;
        }
        float m00 = inverseMatrix[0];
        float m01 = inverseMatrix[3];
        float m02 = inverseMatrix[6];
        float m10 = inverseMatrix[1];
        float m11 = inverseMatrix[4];
        float m12 = inverseMatrix[7];
        for (int j = 0; j < worldLength; j += 2) {
            float worldX = worldVertices[j];
            float worldY = worldVertices[j + 1];
            localVertices[j] = worldX * m00 + worldY * m01 + m02;
            localVertices[j + 1] = worldX * m10 + worldY * m11 + m12;
        }
    }

    @Override
    public void setImageFileItem(ImageFileItem imageFileItem) {
        this.imageFileItem = imageFileItem;
        if (EditorGlobals.ui == null) {
            return;
        }
        float oldWidth = this.x;
        float oldHeight = this.y;
        Texture texture = EditorGlobals.advancedPrefs.missingImages ? EditorGlobals.ui.missingTexture : EditorGlobals.ui.blankTexture;
        String path;
        if (imageFileItem != null) {
            imageFileItem.isUsed = true;
            path = imageFileItem.loadedPath;
            if (path != null) {
                if (EditorGlobals.ui.assetManager.isLoaded(path)) {
                    texture = EditorGlobals.ui.assetManager.get(path, Texture.class);
                    this.x = texture.getWidth();
                    this.y = texture.getHeight();
                    TextureFilter filter = EditorGlobals.advancedPrefs.linearFiltering ? TextureFilter.Linear : TextureFilter.Nearest;
                    if (texture.getMinFilter() != filter || texture.getMagFilter() != filter) {
                        texture.setFilter(filter, filter);
                    }
                } else {
                    texture = EditorGlobals.ui.loadingTexture;
                }
            }
        }
        TextureRegion runtimeAttachmentRegion = this.runtimeAttachment.getRegion();
        if (runtimeAttachmentRegion.getTexture() != texture) {
            this.runtimeAttachment.getRegion().setRegion(texture);
        }
        if (this.isUnlinkedMesh() && (oldWidth != 0.0f && oldWidth != this.x || oldHeight != 0.0f && oldHeight != this.y) && (this.width == 0.0f || this.height == 0.0f)) {
            this.width = oldWidth;
            this.height = oldHeight;
            if (this.slot.skeleton.project.resizedImagePaths.add(imageFileItem.relativePath)) {
                path = imageFileItem.relativePath;
                FileHandle file = imageFileItem.assetFolderNode.getFile();
                if (file != null) {
                    path = EditorGlobals.canonicalPath(file.child(path).file());
                }
                EditorGlobals.logWarning("Mesh image file dimensions changed: " + path);
            }
        }
    }

    public boolean triangulate() {
        try {
            ShortArray result = EditorGlobals.editor.triangulator.triangulate(this.regionUvs, this.regionUvs.size, this.hullLength, this.edges, true, this.x, this.y);
            this.triangles.size = 0;
            this.triangles.addAll(result);
            this.triangles.shrink();
            this.updateTriangleOrder();
            return this.triangles.size > 0;
        }
        catch (Throwable e) {
            return false;
        }
    }

    public void clearTriangleEdges() {
        this.triangleEdges.size = 0;
    }

    public void updateTriangleOrder() {
        ((MeshWeights)this.weights).sortTrianglesByBone(this.triangles);
        this.clearTriangleEdges();
    }

    public boolean isValidMesh() {
        if (this.hullLength < 6) {
            return false;
        }
        try {
            EditorGlobals.editor.triangulator.triangulate(this.regionUvs, this.regionUvs.size, this.hullLength, this.edges, true, this.x, this.y);
            return true;
        }
        catch (Throwable e) {
            EditorGlobals.logDebug("isValidMesh(): Triangulation failed: " + e.getMessage(), e);
            return false;
        }
    }

    public boolean hasCurrentLinkedMesh() {
        int linkedCount = this.linkedMeshes.size;
        for (int j = 0; j < linkedCount; ++j) {
            if (!this.linkedMeshes.get(j).isCurrentAttachment()) continue;
            return true;
        }
        return false;
    }

    public boolean hasOwnDeform() {
        return this.parentMesh == null || !this.inheritDeform;
    }

    @Override
    public boolean isKeyedInAnimations() {
        if (this.isLinkedMesh() && !this.hasOwnDeform()) {
            return this.parentMesh.isKeyedInAnimations();
        }
        if (super.isKeyedInAnimations()) {
            return true;
        }
        int linkedCount = this.linkedMeshes.size;
        for (int j = 0; j < linkedCount; ++j) {
            if (!this.linkedMeshes.get(j).isKeyedInOwnAnimations()) continue;
            return true;
        }
        return false;
    }

    private boolean isKeyedInOwnAnimations() {
        return super.isKeyedInAnimations();
    }

    @Override
    public void removeDeformKeys() {
        if (this.isLinkedMesh()) {
            this.parentMesh.removeDeformKeys();
            return;
        }
        super.removeDeformKeys();
        int linkedCount = this.linkedMeshes.size;
        for (int j = 0; j < linkedCount; ++j) {
            MeshAttachmentModel mesh = this.linkedMeshes.get(j);
            if (!mesh.hasOwnDeform()) continue;
            mesh.removeOwnDeformKeys();
        }
    }

    private void removeOwnDeformKeys() {
        super.removeDeformKeys();
    }

    @Override
    public void moveToBone(BoneModel bone) {
        if (this.isLinkedMesh()) {
            return;
        }
        super.moveToBone(bone);
        this.updateTriangleOrder();
        this.updateAttachment();
    }

    @Override
    public void removeVertex(int index) {
        this.regionUvs.removeIndex(index + 1);
        this.regionUvs.removeIndex(index);
        super.removeVertex(index);
    }

    public int findTriangleWithEdge(int edgeStart, int edgeEnd) {
        int indexCount = this.triangles.size;
        for (int j = 0; j < indexCount; j += 3) {
            int first = this.triangles.get(j) << 1;
            int second = this.triangles.get(j + 1) << 1;
            int third = this.triangles.get(j + 2) << 1;
            if (first == edgeStart && second == edgeEnd || first == edgeEnd && second == edgeStart) {
                return j;
            }
            if (second == edgeStart && third == edgeEnd || second == edgeEnd && third == edgeStart) {
                return j;
            }
            if ((third != edgeStart || first != edgeEnd) && (third != edgeEnd || first != edgeStart)) continue;
            return j;
        }
        return -1;
    }

    public IntArray findReplacementHullPath(int triangle, int hullStart, int hullEnd) {
        if (triangle == -1) {
            return null;
        }
        if (!this.isHullVertex(hullStart)) {
            throw new IllegalArgumentException("hullVertex1 must be in hull");
        }
        if (!this.isHullVertex(hullEnd)) {
            throw new IllegalArgumentException("hullVertex2 must be in hull");
        }
        if (triangle < 0) {
            throw new IllegalArgumentException("triangle " + triangle);
        }
        IntArray regionVertices = new IntArray();
        IntSet visitedTriangles = new IntSet(this.triangles.size);
        visitedTriangles.add(triangle);
        int first = this.triangles.get(triangle) << 1;
        int second = this.triangles.get(triangle + 1) << 1;
        int third = this.triangles.get(triangle + 2) << 1;
        try {
            this.collectRegionVertices(visitedTriangles, regionVertices, first, second);
            this.collectRegionVertices(visitedTriangles, regionVertices, second, third);
            this.collectRegionVertices(visitedTriangles, regionVertices, third, first);
        }
        catch (MeshAttachmentModelException ex) {
            return null;
        }
        IntArray hullPath = EditorGlobals.editor.edgePathFinder.findPath(hullStart, hullEnd, regionVertices, this.edges);
        if (hullPath != null) {
            if (regionVertices.size - 1 != hullPath.size) {
                return null;
            }
            int pathLength = hullPath.size;
            for (int j = 0; j < pathLength; ++j) {
                if (!this.isHullVertex(hullPath.get(j))) continue;
                return null;
            }
        }
        return hullPath;
    }

    private void collectRegionVertices(IntSet visitedTriangles, IntArray regionVertices, int edgeStart, int edgeEnd) throws MeshAttachmentModelException {
        int edge = this.findEdge(edgeStart, edgeEnd);
        if (edge != -1) {
            if (!this.isHullEdge(edge)) {
                regionVertices.add(edge);
            }
            return;
        }
        if (!this.hasVertexEdge(edgeStart) || !this.hasVertexEdge(edgeEnd)) {
            throw new MeshAttachmentModelException();
        }
        int indexCount = this.triangles.size;
        for (int triangle = 0; triangle < indexCount; triangle += 3) {
            if (visitedTriangles.contains(triangle)) continue;
            int first = this.triangles.get(triangle) << 1;
            int second = this.triangles.get(triangle + 1) << 1;
            int third = this.triangles.get(triangle + 2) << 1;
            if (first == edgeStart && second == edgeEnd || first == edgeEnd && second == edgeStart) {
                visitedTriangles.add(triangle);
                this.collectRegionVertices(visitedTriangles, regionVertices, second, third);
                this.collectRegionVertices(visitedTriangles, regionVertices, third, first);
                continue;
            }
            if (second == edgeStart && third == edgeEnd || second == edgeEnd && third == edgeStart) {
                visitedTriangles.add(triangle);
                this.collectRegionVertices(visitedTriangles, regionVertices, first, second);
                this.collectRegionVertices(visitedTriangles, regionVertices, third, first);
                continue;
            }
            if ((third != edgeStart || first != edgeEnd) && (third != edgeEnd || first != edgeStart)) continue;
            visitedTriangles.add(triangle);
            this.collectRegionVertices(visitedTriangles, regionVertices, first, second);
            this.collectRegionVertices(visitedTriangles, regionVertices, second, third);
        }
    }

    public void insertIntoHull(IntArray vertices, int hullVertex) {
        if (!this.isHullVertex(hullVertex)) {
            throw new IllegalArgumentException();
        }
        int count = vertices.size;
        for (int i = 0; i < count; ++i) {
            int vertex = vertices.get(i);
            this.moveVertexToHull(vertex + (i << 1), hullVertex);
        }
        int offset = vertices.size << 1;
        vertices.sort();
        for (int i = vertices.size - 1; i >= 0; --i) {
            int vertex = vertices.get(i) + offset;
            this.removeVertexCoords(vertex);
            this.regionUvs.removeIndex(vertex + 1);
            this.regionUvs.removeIndex(vertex);
            this.weights.removeVertexWeight(vertex);
            int edgeCount = this.edges.size;
            for (int j = 0; j < edgeCount; ++j) {
                int edgeVertex = this.edges.get(j);
                if (edgeVertex < vertex) continue;
                this.edges.incr(j, -2);
            }
        }
        this.meshWeights.removeVerticesOffsets(vertices, offset);
    }

    private void moveVertexToHull(int from, int to) {
        if (!this.isHullVertex(to)) {
            throw new IllegalArgumentException("to must be in hull");
        }
        if (this.isHullVertex(from)) {
            throw new IllegalArgumentException("from can't be in hull");
        }
        float px = this.vertices.get(from);
        float py = this.vertices.get(from + 1);
        this.insertVertex(to, px, py);
        this.meshWeights.copyVertexOffsets(from, to);
        px = this.regionUvs.get(from);
        py = this.regionUvs.get(from + 1);
        this.regionUvs.insert(to, py);
        this.regionUvs.insert(to, px);
        this.weights.copyVertexWeight(from, to);
        this.hullLength += 2;
        int edgeCount = this.edges.size;
        for (int j = 0; j < edgeCount; ++j) {
            int edgeVertex = this.edges.get(j);
            if (edgeVertex >= to) {
                this.edges.incr(j, 2);
            }
            if (edgeVertex != from) continue;
            this.edges.set(j, to);
        }
    }

    public int[] findFarthestOutsideVertex(IntArray excluded) {
        int bestVertex = -1;
        int bestEdgeStart = -1;
        int bestEdgeEnd = -1;
        float bestDistance = Integer.MIN_VALUE;
        int uvCount = this.regionUvs.size;
        for (int vertexIndex = this.hullLength; vertexIndex < uvCount; vertexIndex += 2) {
            if (excluded.contains(vertexIndex)) continue;
            float pointU = this.regionUvs.get(vertexIndex);
            float pointV = this.regionUvs.get(vertexIndex + 1);
            if (PolygonGeometry.isPointInPolygon(this.regionUvs.items, this.hullLength, pointU, pointV, false)) continue;
            float minDistance = Integer.MAX_VALUE;
            int nearestStart = -1;
            int nearestEnd = -1;
            int prevIndex = this.hullLength - 2;
            int hullSize = this.hullLength;
            for (int j = 0; j < hullSize; j += 2) {
                float x1 = this.regionUvs.get(prevIndex);
                float y1 = this.regionUvs.get(prevIndex + 1);
                float x2 = this.regionUvs.get(j);
                float y2 = this.regionUvs.get(j + 1);
                float distance = Intersector.distanceSegmentPoint(x1, y1, x2, y2, pointU, pointV);
                if (distance < minDistance) {
                    minDistance = distance;
                    nearestStart = prevIndex;
                    nearestEnd = j;
                }
                prevIndex = j;
            }
            if (!(minDistance > bestDistance)) continue;
            bestDistance = minDistance;
            bestVertex = vertexIndex;
            bestEdgeStart = nearestStart;
            bestEdgeEnd = nearestEnd;
        }
        if (bestVertex == -1) {
            return null;
        }
        return new int[]{bestVertex, bestEdgeStart, bestEdgeEnd};
    }

    public IntArray getVerticesOutsideHull() {
        IntArray outside = new IntArray();
        int uvCount = this.regionUvs.size;
        for (int vertexIndex = this.hullLength; vertexIndex < uvCount; vertexIndex += 2) {
            float pointU = this.regionUvs.get(vertexIndex);
            float pointV = this.regionUvs.get(vertexIndex + 1);
            if (PolygonGeometry.isPointInPolygon(this.regionUvs.items, this.hullLength, pointU, pointV, false)) continue;
            outside.add(vertexIndex);
        }
        return outside;
    }

    public void removeFromHull(int hullVertex) {
        if (hullVertex % 2 != 0) {
            throw new IllegalArgumentException("hullVertex " + hullVertex);
        }
        if (!this.isHullVertex(hullVertex)) {
            throw new IllegalArgumentException("hullVertex must be in hull");
        }
        float px = this.vertices.get(hullVertex);
        float py = this.vertices.get(hullVertex + 1);
        this.removeVertexCoords(hullVertex);
        this.addVertex(px, py);
        this.meshWeights.moveVertexOffsetsToEnd(hullVertex);
        float v = this.regionUvs.removeIndex(hullVertex + 1);
        float u = this.regionUvs.removeIndex(hullVertex);
        this.regionUvs.add(u);
        this.regionUvs.add(v);
        WeightVertex weightVertex = this.weights;
        weightVertex.moveVertexWeight(hullVertex, weightVertex.weights.size << 1);
        this.hullLength -= 2;
        int lastVertex = this.vertices.size - 2;
        int edgeCount = this.edges.size;
        for (int j = 0; j < edgeCount; ++j) {
            if (this.edges.get(j) == hullVertex) {
                this.edges.set(j, lastVertex);
                continue;
            }
            if (this.edges.get(j) <= hullVertex) continue;
            this.edges.incr(j, -2);
        }
    }

    public boolean polygonContainsHullVertex(IntArray polygonVertices) {
        FloatArray polygon = new FloatArray();
        int count = polygonVertices.size;
        for (int index = 0; index < count; ++index) {
            int vertex = polygonVertices.get(index);
            polygon.add(this.regionUvs.get(vertex));
            polygon.add(this.regionUvs.get(vertex + 1));
        }
        int hullLength = this.hullLength;
        for (int index = 0; index < hullLength; index += 2) {
            if (polygonVertices.contains(index)) continue;
            float pointU = this.regionUvs.get(index);
            float pointV = this.regionUvs.get(index + 1);
            if (!PolygonGeometry.isPointInPolygon(polygon.items, polygon.size, pointU, pointV, false)) continue;
            return true;
        }
        return false;
    }

    public MeshVertexSnapshot createVertexSnapshot() {
        return new MeshVertexSnapshot(this);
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
    public VertexAttachment getAttachment() {
        return this.runtimeAttachment;
    }

    public void setParentMesh(MeshAttachmentModel parentMesh) {
        if (parentMesh == null) {
            throw new IllegalArgumentException("The parent mesh cannot be null.");
        }
        parentMesh.linkedMeshes.removeValue(this, true);
        parentMesh.linkedMeshes.add(this);
        this.parentMesh = parentMesh;
        this.hullLength = parentMesh.hullLength;
        this.edges = parentMesh.edges;
        this.regionUvs = parentMesh.regionUvs;
        this.triangles = parentMesh.triangles;
        this.vertices = parentMesh.vertices;
        this.clearTriangleEdges();
        this.runtimeAttachment.setParentMesh(parentMesh.runtimeAttachment);
        this.weights = this.meshWeights = new MeshWeights(this);
        this.meshWeights.shareWeightsWith(parentMesh.meshWeights);
    }

    public void unlinkFromParent() {
        UndoManager.record(this.parentMesh.linkedMeshes);
        this.parentMesh.linkedMeshes.removeValue(this, true);
        UndoManager.record(this);
        this.edges = new IntArray(this.parentMesh.edges);
        this.regionUvs = new FloatArray(this.parentMesh.regionUvs);
        this.triangles = new ShortArray(this.parentMesh.triangles);
        this.vertices = new FloatArray(this.parentMesh.vertices);
        UndoManager.record(this.fullSyncAction);
        this.clearTriangleEdges();
        this.meshWeights = new MeshWeights(this.parentMesh.weights, this);
        this.weights = this.meshWeights;
        this.parentMesh = null;
        this.inheritDeform = false;
    }

    public IntArray walkEdgePath(int previous, int current) {
        IntArray path = new IntArray();
        IntArray neighbors = new IntArray();
        while (true) {
            this.getConnectedVertices(current, neighbors);
            if (neighbors.size == 2) {
                int next = neighbors.first();
                if (next == previous) {
                    next = neighbors.items[neighbors.size - 1];
                }
                previous = current;
                current = next;
            } else {
                if (neighbors.size != 4) break;
                float previousX = this.vertices.get(previous);
                float previousY = this.vertices.get(previous + 1);
                float currentX = this.vertices.get(current);
                float currentY = this.vertices.get(current + 1);
                float dx = currentX - previousX;
                float dy = currentY - previousY;
                int bestVertex = -1;
                float bestAngle = Integer.MAX_VALUE;
                for (int j = 0; j < 4; ++j) {
                    int neighbor = neighbors.get(j);
                    if (neighbor == previous) continue;
                    float offsetX = this.vertices.get(neighbor) - currentX;
                    float offsetY = this.vertices.get(neighbor + 1) - currentY;
                    float angle = Math.abs((float)Math.atan2(offsetX * dy - offsetY * dx, offsetX * dx + offsetY * dy));
                    if (!(angle < bestAngle)) continue;
                    bestAngle = angle;
                    bestVertex = neighbor;
                }
                if (bestVertex == -1) break;
                previous = current;
                current = bestVertex;
            }
            if (path.contains(current)) break;
            path.add(current);
            neighbors.size = 0;
        }
        return path;
    }

    @Override
    public void resetWeights() {
        if (this.isLinkedMesh()) {
            throw new UnsupportedOperationException();
        }
        this.meshWeights = new MeshWeights(this);
        this.weights = this.meshWeights;
        for (MeshAttachmentModel mesh : this.linkedMeshes) {
            mesh.meshWeights = new MeshWeights(mesh);
            mesh.weights = mesh.meshWeights;
            mesh.meshWeights.shareWeightsWith(this.meshWeights);
        }
    }

    @Override
    public void clearWeights() {
        for (MeshAttachmentModel mesh : this.linkedMeshes) {
            UndoManager.record(mesh);
        }
        super.clearWeights();
    }

    @Override
    public void setDeformEnabled(boolean deformEnabled) {
        if (this.isLinkedMesh()) {
            throw new UnsupportedOperationException();
        }
        super.setDeformEnabled(deformEnabled);
        for (MeshAttachmentModel mesh : this.linkedMeshes) {
            mesh.weighted = deformEnabled;
        }
    }

    public void deleteLinkedMeshes(boolean showWarning) {
        int linkedCount = this.linkedMeshes.size;
        for (MeshAttachmentModel mesh : new Array<>(this.linkedMeshes)) {
            if (showWarning) {
                EditorGlobals.logWarning("Linked mesh deleted: " + EditorGlobals.describeAttachment(mesh));
            }
            this.slot.skeleton.deleteAttachment(mesh, true, false);
        }
        if (linkedCount > 0 && showWarning) {
            if (linkedCount == 1) {
                ModelUiBridge.showStickyToast(EditorGlobals.localize("A linked mesh has been deleted."));
            } else {
                ModelUiBridge.showStickyToast(EditorGlobals.localizeFormat("%1 linked meshes have been deleted.", linkedCount));
            }
        }
    }

    public void resetVerticesFromUvs() {
        MeshOrientationSnapshot orientation = new MeshOrientationSnapshot(this);
        float imageWidth = this.getImageWidth();
        float imageHeight = this.getImageHeight();
        FloatArray vertices = this.vertices;
        int n = this.regionUvs.size;
        for (int j = 0; j < n; j += 2) {
            vertices.set(j, this.regionUvs.get(j) * imageWidth - imageWidth / 2.0f);
            vertices.set(j + 1, (1.0f - this.regionUvs.get(j + 1)) * imageHeight - imageHeight / 2.0f);
        }
        this.weights.updateBindingsFromSetup();
        this.updateAttachment();
        this.scaleX = 1.0f;
        this.setupScaleY = 1.0f;
        orientation.restoreOrientation(this);
    }

    public Vector2 resetVerticesAndGetCenter() {
        this.clearWeights();
        this.resetVerticesFromUvs();
        if (this.vertices.isEmpty()) {
            return new Vector2();
        }
        float centerX = this.vertices.get(0);
        float centerY = this.vertices.get(1);
        Vector2 offset = new Vector2(-this.x * this.regionUvs.get(0), -this.y * this.regionUvs.get(1));
        EditorGlobals.rotateVector(offset, -this.rotation);
        centerX += offset.x;
        centerY -= offset.y;
        offset.set(this.x / 2.0f, this.y / 2.0f);
        EditorGlobals.rotateVector(offset, -this.rotation);
        return new Vector2(centerX + offset.x, centerY - offset.y);
    }

    public void resetToQuad() {
        EditorGlobals.editor.selectionMgr.clear();
        UndoManager.record(this);
        UndoManager.record(this.vertices);
        UndoManager.record(this.regionUvs);
        UndoManager.record(this.edges);
        UndoManager.record(this.triangles);
        UndoManager.record(this.fullSyncAction);
        for (MeshAttachmentModel mesh : this.linkedMeshes) {
            UndoManager.record(mesh);
        }
        Vector2 center = this.resetVerticesAndGetCenter();
        float centerX = center.x;
        float centerY = center.y;
        this.regionUvs.size = 0;
        this.regionUvs.addAll(1.0f, 1.0f, 0.0f, 1.0f, 0.0f, 0.0f, 1.0f, 0.0f);
        this.edges.size = 0;
        this.edges.addAll(0, 2, 2, 4, 4, 6, 0, 6);
        this.hullLength = 8;
        float halfWidth = this.getImageWidth() / 2.0f;
        float halfHeight = this.getImageHeight() / 2.0f;
        this.vertices.size = 0;
        this.vertices.addAll(centerX + halfWidth, centerY - halfHeight, centerX - halfWidth, centerY - halfHeight, centerX - halfWidth, centerY + halfHeight, centerX + halfWidth, centerY + halfHeight);
        this.resetWeights();
        this.weights.addBone(this.slot.bone, 1.0f, false);
        this.weights.updateBindingsFromSetup();
        Vector2 worldCenter = this.toWorld(new Vector2(centerX, centerY));
        VertexRotateTool.rotateVertices(this, this.rotation, worldCenter.x, worldCenter.y);
        this.updateAttachment();
        this.triangulate();
    }

    public float getImageWidth() {
        if (this.x == 0.0f) {
            return 32.0f;
        }
        return this.x;
    }

    public float getImageHeight() {
        if (this.y == 0.0f) {
            return 32.0f;
        }
        return this.y;
    }

    @Override
    public String getTypeName() {
        if (this.linkedMeshes.notEmpty()) {
            return "source mesh";
        }
        if (this.parentMesh != null) {
            return "linked mesh";
        }
        return "mesh";
    }

    public IntArray getTriangleEdges() {
        if (this.triangleEdges.isEmpty()) {
            IntSet seenEdges = new IntSet();
            int vertexCount = this.vertices.size;
            int edgeCount = this.edges.size;
            for (int j = 0; j < edgeCount; j += 2) {
                seenEdges.add(this.edgeKey(this.edges.get(j), this.edges.get(j + 1), vertexCount));
            }
            short[] runtimeTriangles = this.runtimeAttachment.triangles;
            int indexCount = runtimeTriangles.length;
            for (edgeCount = 0; edgeCount < indexCount; edgeCount += 3) {
                int first = runtimeTriangles[edgeCount] << 1;
                int second = runtimeTriangles[edgeCount + 1] << 1;
                int third = runtimeTriangles[edgeCount + 2] << 1;
                if (seenEdges.add(this.edgeKey(first, second, vertexCount))) {
                    this.triangleEdges.add(first, second);
                }
                if (seenEdges.add(this.edgeKey(second, third, vertexCount))) {
                    this.triangleEdges.add(second, third);
                }
                if (!seenEdges.add(this.edgeKey(third, first, vertexCount))) continue;
                this.triangleEdges.add(third, first);
            }
        }
        return this.triangleEdges;
    }

    int edgeKey(int first, int second, int vertexCount) {
        if (first > second) {
            int swap = first;
            first = second;
            second = swap;
        }
        return first + second * vertexCount;
    }

    public boolean isLinkedMesh() {
        return this.parentMesh != null;
    }

    public boolean isUnlinkedMesh() {
        return this.parentMesh == null;
    }

    public static final class MeshAttachmentModelException extends Exception {
    }
}
