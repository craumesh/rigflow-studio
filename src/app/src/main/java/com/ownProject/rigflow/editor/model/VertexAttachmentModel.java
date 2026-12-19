package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.attachment.VertexAttachment;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.ui.tooltip.TooltipProvider;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import java.util.Arrays;

public abstract class VertexAttachmentModel extends AttachmentModel implements TransformableModel, PostLoadNormalizable, TooltipProvider {
    public static final Vector2 scratchPoint = new Vector2();
    private static final Vector2 scratchCenter = new Vector2();
    public static final int maxVertexCount = 3000;
    @ModelField(id=9101, group="legacy")
    @Deprecated
    public FloatArray legacyVertices;
    @ModelField(id=2101, group="setup")
    public int hullLength;
    @ModelField(id=2102, group="setup")
    public IntArray edges = new IntArray();
    @ModelField(id=3101, group="animate")
    public float animateRotation;
    @ModelField(id=3102, group="animate")
    public float animateScaleX = 1.0f;
    @ModelField(id=3103, group="animate")
    public float animateScaleY = 1.0f;
    @ModelField(id=2103, group="setup")
    public FloatArray vertices = new FloatArray();
    @ModelField(id=2104, group="setup")
    public float rotation;
    @ModelField(id=2105, group="setup")
    public float scaleX = 1.0f;
    @ModelField(id=2106, group="setup")
    public float setupScaleY = 1.0f;
    @ModelField(id=9102, group="legacy")
    @Deprecated
    public FloatArray legacyUvs;
    @ModelField(id=2107, group="setup")
    public WeightVertex weights;
    @ModelField(id=9103, group="legacy")
    @Deprecated
    public FloatArray legacyDeform = new FloatArray();
    @ModelField(id=2108, group="setup")
    public boolean weighted;
    @ModelField(id=1101, group="identity")
    public Color color = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    public final FloatArray worldVertices = new FloatArray();

    public VertexAttachmentModel() {
    }

    protected VertexAttachmentModel(AttachmentModel attachment, SkeletonModel skeletonModel) {
        super(attachment, skeletonModel);
    }

    public VertexAttachmentModel(VertexAttachmentModel source, SkeletonModel skeletonModel) {
        super(source, skeletonModel);
        this.vertices = new FloatArray(source.vertices);
        this.hullLength = source.hullLength;
        this.edges = new IntArray(source.edges);
        this.animateRotation = source.animateRotation;
        this.animateScaleX = source.animateScaleX;
        this.animateScaleY = source.animateScaleY;
        this.rotation = source.rotation;
        this.scaleX = source.scaleX;
        this.setupScaleY = source.setupScaleY;
        this.weights = new WeightVertex(source.weights, this, skeletonModel);
        this.weighted = source.weighted;
    }

    @Override
    public void normalizeLoaded() {
        if (this.legacyVertices != null && this.vertices.isEmpty()) {
            this.vertices.addAll(this.legacyVertices);
            this.rotation = this.animateRotation;
            this.scaleX = this.animateScaleX;
            this.setupScaleY = this.animateScaleY;
        }
    }

    @Override
    public void validateLoaded() {
        if (this.weights == null) {
            this.setDeformEnabled(false);
            this.weights = new WeightVertex(this);
            this.slot.skeleton.sortBones();
            this.weights.addBone(this.slot.bone, 1.0f, false);
        }
        if (!this.weighted && this.weights.bones.first() != this.slot.bone) {
            this.weights.bones.set(0, this.slot.bone);
        }
    }

    @Override
    public void resetToSetupPose() {
        super.resetToSetupPose();
        this.animateRotation = this.rotation;
        this.animateScaleX = this.scaleX;
        this.animateScaleY = this.setupScaleY;
        Arrays.fill(this.weights.floatItems.items, 0, this.weights.floatItems.size, 0.0f);
    }

    @Override
    public void updateAttachment() {
        if (this.vertices.size / 2 != this.weights.weights.size) {
            throw new IllegalStateException("Invalid bindings: " + this.vertices.size / 2 + " != " + this.weights.weights.size + " (" + this.getTypeName() + ")");
        }
        super.updateAttachment();
        this.weights.update();
        this.vertices.shrink();
    }

    @Override
    public void rebindToBone(BoneModel bone) {
        super.rebindToBone(bone);
        if (!(this.weighted || this instanceof MeshAttachmentModel && !((MeshAttachmentModel)this).isUnlinkedMesh())) {
            this.weights.setBone(0, bone, true);
        }
    }

    @Override
    public void setSlot(SlotModel slotModel, boolean keepWorldTransform) {
        SlotModel previousSlot = this.slot;
        if (previousSlot == null) {
            super.setSlot(slotModel, keepWorldTransform);
            return;
        }
        UnstableOrderedSet<TimelineGroupModel> affectedGroups = new UnstableOrderedSet<>();
        Array<TimelineModel> movedTimelines = new Array<>();
        for (AnimationModel animation : slotModel.skeleton.animations) {
            movedTimelines.clear();
            for (TimelineGroupModel group : new Array<TimelineGroupModel>(animation.timelineGroups)) {
                for (TimelineModel timelineModel : new Array<>(group.timelines)) {
                    if (timelineModel.targetAttachment != this) continue;
                    UndoManager.record(group.timelines);
                    group.timelines.removeValue(timelineModel, true);
                    affectedGroups.add(group);
                    movedTimelines.add(timelineModel);
                }
                if (!group.timelines.isEmpty()) continue;
                UndoManager.record(animation.timelineGroups);
                UndoManager.record(animation.summaryRebuildAction);
                animation.timelineGroups.removeValue(group, true);
            }
            for (TimelineModel movedTimeline : movedTimelines) {
                TimelineModel updatedTimeline = movedTimeline.copyToSlot(slotModel, true, true);
                affectedGroups.add(updatedTimeline.timelineGroup);
            }
        }
        for (TimelineGroupModel timelineGroup : affectedGroups) {
            timelineGroup.refreshTimeline();
        }
        super.setSlot(slotModel, keepWorldTransform);
        if (!(this.weighted || this instanceof MeshAttachmentModel && !((MeshAttachmentModel)this).isUnlinkedMesh())) {
            this.weights.setBone(this.weights.bones.indexOf(previousSlot.bone, true), slotModel.bone, true);
        }
        if (affectedGroups.notEmpty()) {
            for (TimelineGroupModel timelineGroup : affectedGroups) {
                timelineGroup.refreshTimeline();
            }
            ModelUiBridge.rebuildDopesheetRows();
        }
        this.updateAttachment();
    }

    @Override
    public void moveToBone(BoneModel bone) {
        if (this.slot == null) {
            throw new IllegalStateException("Polygon has no slot.");
        }
        if (EditorGlobals.isLinkedMeshAttachment(this)) {
            return;
        }
        BoneModel currentBone = this.slot.bone;
        boolean otherSkeleton = bone.skeleton != currentBone.skeleton;
        if (!this.weighted) {
            if (currentBone != bone) {
                this.weights.updateBoneBinding(0, bone, true);
            }
            return;
        }
        if (otherSkeleton) {
            boolean noMatchFound = true;
            int boneCount = this.weights.bones.size;
            for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                BoneModel boundBone = this.weights.bones.get(boneIndex);
                boundBone = bone.skeleton.findBone(boundBone.name);
                if (boundBone == null) continue;
                this.weights.updateBoneBinding(boneIndex, boundBone, true);
                noMatchFound = false;
            }
            if (noMatchFound) {
                this.weights.updateBoneBinding(0, bone, true);
            }
        }
        this.updateAttachment();
    }

    @Override
    public void transferToSkeleton(SkeletonModel skeletonModel, SlotModel slotModel) {
        super.transferToSkeleton(skeletonModel, slotModel);
        if (EditorGlobals.isLinkedMeshAttachment(this)) {
            return;
        }
        if (!this.weighted) {
            this.weights.setBone(this.weights.bones.indexOf(this.weights.bones.first(), true), slotModel.bone, true);
            return;
        }
        for (int boneIndex = this.weights.bones.size - 1; boneIndex >= 0; --boneIndex) {
            BoneModel existingBone = this.weights.bones.get(boneIndex);
            BoneModel bone = skeletonModel.findBone(existingBone.name);
            if (bone == null) continue;
            this.weights.setBone(boneIndex, bone, true);
        }
        boolean removedBones = false;
        for (int j = this.weights.bones.size - 1; j >= 0; --j) {
            BoneModel bone = this.weights.bones.get(j);
            if (bone.skeleton == skeletonModel) continue;
            removedBones = true;
            EditorGlobals.logWarning("Bone not found with name: " + bone.name);
            if (this.weights.bones.size == 1) {
                this.weights.setBone(0, this.slot.bone, true);
                UndoManager.record(this);
                this.setDeformEnabled(false);
                break;
            }
            this.weights.removeBone(bone);
        }
        if (removedBones) {
            ModelUiBridge.showStickyToast(EditorGlobals.localize("Weights were removed for missing bones."));
        }
    }

    @Override
    public void setLocalTransform(float x, float y, float newRotation, float newScaleX, float newScaleY) {
        Vector2 center = this.getCenter(EditorGlobals.tempVec2B);
        this.toLocal(center);
        FloatArray vertices = this.vertices;
        float deltaAngle = newRotation - this.getActiveRotation();
        float cos = (float)Math.cos(deltaAngle * MathUtils.degreesToRadians);
        float sin = (float)Math.sin(deltaAngle * MathUtils.degreesToRadians);
        int vertexCount = vertices.size;
        for (int j = 0; j < vertexCount; j += 2) {
            float relX = vertices.get(j) - center.x;
            float relY = vertices.get(j + 1) - center.y;
            float rotatedX = relX * cos - relY * sin + center.x;
            float rotatedY = relX * sin + relY * cos + center.y;
            float deltaX = rotatedX - vertices.get(j);
            float deltaY = rotatedY - vertices.get(j + 1);
            this.moveVertex(j, deltaX, deltaY);
        }
        this.setRotation(newRotation);
        float currentScaleX = this.getScaleX();
        float currentScaleY = this.getScaleY();
        float scaleRatioX = MathUtils.isZero(currentScaleX) ? 0.0f : newScaleX / currentScaleX;
        float scaleRatioY = MathUtils.isZero(currentScaleY) ? 0.0f : newScaleY / currentScaleY;
        int count = vertices.size;
        for (int vertexIndex = 0; vertexIndex < count; vertexIndex += 2) {
            float relX = vertices.get(vertexIndex) - center.x;
            float relY = vertices.get(vertexIndex + 1) - center.y;
            float scaledX = relX * scaleRatioX + center.x;
            float scaledY = relY * scaleRatioY + center.y;
            this.moveVertex(vertexIndex, scaledX - vertices.get(vertexIndex), scaledY - vertices.get(vertexIndex + 1));
        }
        this.setScaleX(newScaleX);
        this.setScaleY(newScaleY);
        float offsetX = x - center.x;
        float offsetY = y - center.y;
        count = vertices.size;
        for (int vertexIndex = 0; vertexIndex < count; vertexIndex += 2) {
            this.moveVertex(vertexIndex, offsetX, offsetY);
        }
        this.updateAttachment();
    }

    @Override
    public VertexAttachment getAttachment() {
        throw new IllegalStateException();
    }

    @Override
    public float getHitDistance(Vector2 point) {
        if (!this.isCurrentAttachment()) {
            return Integer.MAX_VALUE;
        }
        try {
            if (!PolygonGeometry.isPointInPolygon(this.worldVertices.items, this.hullLength, point.x, point.y, true)) {
                return Integer.MAX_VALUE;
            }
            Vector2 centroid = PolygonTriangulator.polygonCentroid(this.worldVertices.items, 0, this.hullLength, EditorGlobals.tempVec2A);
            return point.dst(centroid);
        }
        catch (Throwable e) {
            throw new RuntimeException("Attachment: " + EditorGlobals.describeAttachment(this), e);
        }
    }

    public Vector2 getCenter(Vector2 out) {
        if (this.worldVertices.isEmpty()) {
            return out.set(0.0f, 0.0f);
        }
        if (this.worldVertices.size == 2) {
            return out.set(this.worldVertices.first(), this.worldVertices.peek());
        }
        FloatArray hull = EditorGlobals.editor.convexHull.computePolygon(this.worldVertices, false);
        if (hull.size < 4) {
            return out.set(this.worldVertices.first(), this.worldVertices.peek());
        }
        if (PolygonTriangulator.polygonArea(hull.items, 0, hull.size) < 0.01f) {
            return this.getBoundingBoxCenter(out);
        }
        return PolygonTriangulator.polygonCentroid(hull.items, 0, hull.size, out);
    }

    public Vector2 getBoundingBoxCenter(Vector2 out) {
        float minX = Integer.MAX_VALUE;
        float minY = Integer.MAX_VALUE;
        float maxX = Integer.MIN_VALUE;
        float maxY = Integer.MIN_VALUE;
        int count = this.hullLength;
        for (int j = 0; j < count; j += 2) {
            float vx = this.worldVertices.items[j];
            float vy = this.worldVertices.items[j + 1];
            minX = Math.min(minX, vx);
            minY = Math.min(minY, vy);
            maxX = Math.max(maxX, vx);
            maxY = Math.max(maxY, vy);
        }
        out.x = minX + (maxX - minX) / 2.0f;
        out.y = minY + (maxY - minY) / 2.0f;
        return out;
    }

    public Vector2 worldToLocalCenter(Vector2 point) {
        point.sub(this.getCenter(scratchCenter));
        EditorGlobals.rotateVector(point, -this.getActiveRotation());
        float currentScaleX = this.getScaleX();
        float currentScaleY = this.getScaleY();
        point.x = MathUtils.isZero(currentScaleX) ? 0.0f : (point.x /= currentScaleX);
        point.y = MathUtils.isZero(currentScaleY) ? 0.0f : (point.y /= currentScaleY);
        return point;
    }

    public Vector2 localToWorldCenter(Vector2 point) {
        point.scl(this.getScaleX(), this.getScaleY());
        EditorGlobals.rotateVector(point, this.getActiveRotation());
        point.add(this.getCenter(scratchCenter));
        return point;
    }

    public float getAxisAngleX(AxisSpace axisSpace) {
        if (axisSpace == AxisSpace.world) {
            return 0.0f;
        }
        if (axisSpace == AxisSpace.parent) {
            return EditorGlobals.editor.getAxisAngleX(this.slot.bone, AxisSpace.local);
        }
        return EditorGlobals.editor.getAxisAngleX(this.slot.bone, AxisSpace.local) + this.getActiveRotation();
    }

    public float getAxisAngleY(AxisSpace axisSpace) {
        if (axisSpace == AxisSpace.world) {
            return 90.0f;
        }
        if (axisSpace == AxisSpace.parent) {
            return EditorGlobals.editor.getAxisAngleY(this.slot.bone, AxisSpace.local);
        }
        return EditorGlobals.editor.getAxisAngleY(this.slot.bone, AxisSpace.local) + this.getActiveRotation();
    }

    public void moveVertex(int vertexIndex, float dx, float dy) {
        if (!EditorGlobals.editor.animateMode) {
            this.weights.translateSetupVertex(vertexIndex, dx, dy, this.slot.bone);
        } else {
            this.weights.translateDeformVertex(vertexIndex, dx, dy, this.slot.bone);
        }
    }

    public void removeVertex(int vertexIndex) {
        if (vertexIndex % 2 != 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        this.weights.removeVertexWeight(vertexIndex);
        this.removeVertexCoords(vertexIndex);
        this.removeVertexEdges(vertexIndex, false);
        int edgeCount = this.edges.size;
        for (int j = 0; j < edgeCount; ++j) {
            if (this.edges.get(j) < vertexIndex) continue;
            this.edges.incr(j, -2);
        }
        this.weights.removeDeformVertex(vertexIndex);
    }

    public void addVertex(float x, float y) {
        this.vertices.add(x);
        this.vertices.add(y);
    }

    public void insertVertex(int vertexIndex, float x, float y) {
        this.vertices.insert(vertexIndex, y);
        this.vertices.insert(vertexIndex, x);
    }

    public void removeVertexCoords(int vertexIndex) {
        this.vertices.removeIndex(vertexIndex + 1);
        this.vertices.removeIndex(vertexIndex);
    }

    public int[] getEdgeVertices(int edgeIndex) {
        if (edgeIndex % 2 != 0) {
            throw new IllegalArgumentException("edge " + edgeIndex);
        }
        int firstVertex = this.edges.get(edgeIndex);
        int secondVertex = this.edges.get(edgeIndex + 1);
        if (firstVertex > secondVertex) {
            int swapTemp = firstVertex;
            firstVertex = secondVertex;
            secondVertex = swapTemp;
        }
        return new int[]{firstVertex, secondVertex};
    }

    public boolean hasEdge(int fromVertex, int toVertex) {
        return this.findEdge(fromVertex, toVertex) != -1;
    }

    public boolean hasVertexEdge(int vertexIndex) {
        if (vertexIndex % 2 != 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        int edgeCount = this.edges.size;
        for (int j = 0; j < edgeCount; ++j) {
            if (this.edges.get(j) != vertexIndex) continue;
            return true;
        }
        return false;
    }

    public int findEdge(int fromVertex, int toVertex) {
        if (fromVertex % 2 != 0) {
            throw new IllegalArgumentException("from " + fromVertex);
        }
        if (toVertex % 2 != 0) {
            throw new IllegalArgumentException("to " + toVertex);
        }
        for (int j = this.edges.size - 2; j >= 0; j -= 2) {
            int edgeStart = this.edges.get(j);
            int edgeEnd = this.edges.get(j + 1);
            if ((edgeStart != fromVertex || edgeEnd != toVertex) && (edgeStart != toVertex || edgeEnd != fromVertex)) continue;
            return j;
        }
        return -1;
    }

    public void removeEdgeBetween(int fromVertex, int toVertex) {
        if (fromVertex % 2 != 0) {
            throw new IllegalArgumentException("from " + fromVertex);
        }
        if (toVertex % 2 != 0) {
            throw new IllegalArgumentException("to " + toVertex);
        }
        int edgeIndex = this.findEdge(fromVertex, toVertex);
        if (edgeIndex == -1) {
            return;
        }
        this.removeEdge(edgeIndex);
    }

    public void removeEdge(int edgeIndex) {
        if (edgeIndex % 2 != 0) {
            throw new IllegalArgumentException("edge " + edgeIndex);
        }
        this.edges.removeIndex(edgeIndex + 1);
        this.edges.removeIndex(edgeIndex);
    }

    public void removeVertexEdges(int vertexIndex, boolean keepHullEdges) {
        if (vertexIndex % 2 != 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        for (int j = this.edges.size - 2; j >= 0; j -= 2) {
            if (keepHullEdges && this.isHullEdge(j)) continue;
            int edgeStart = this.edges.get(j);
            int edgeEnd = this.edges.get(j + 1);
            if (edgeStart != vertexIndex && edgeEnd != vertexIndex) continue;
            this.removeEdge(j);
        }
    }

    public int addEdge(int fromVertex, int toVertex) {
        if (fromVertex % 2 != 0) {
            throw new IllegalArgumentException("from " + fromVertex);
        }
        if (toVertex % 2 != 0) {
            throw new IllegalArgumentException("to " + toVertex);
        }
        if (fromVertex == toVertex) {
            throw new IllegalArgumentException(fromVertex + " == " + toVertex);
        }
        int existingIndex = this.findEdge(fromVertex, toVertex);
        if (existingIndex != -1) {
            return existingIndex;
        }
        this.edges.add(fromVertex, toVertex);
        return this.edges.size - 2;
    }

    public boolean isHullEdge(int edgeIndex) {
        if (edgeIndex % 2 != 0) {
            throw new IllegalArgumentException("edge " + edgeIndex);
        }
        int firstVertex = this.edges.get(edgeIndex);
        int secondVertex = this.edges.get(edgeIndex + 1);
        return VertexAttachmentModel.isHullEdge(firstVertex, secondVertex, this.hullLength);
    }

    public static boolean isHullEdge(int fromVertex, int toVertex, int hullVertexCount) {
        if (!VertexAttachmentModel.isHullVertex(fromVertex, hullVertexCount) || !VertexAttachmentModel.isHullVertex(toVertex, hullVertexCount)) {
            return false;
        }
        return fromVertex + 2 == toVertex || fromVertex - 2 == toVertex || fromVertex == 0 && toVertex == hullVertexCount - 2 || fromVertex == hullVertexCount - 2 && toVertex == 0;
    }

    public boolean isHullVertex(int vertexIndex) {
        if (vertexIndex % 2 != 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        if (vertexIndex < 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        return vertexIndex < this.hullLength;
    }

    public static boolean isHullVertex(int vertexIndex, int hullVertexCount) {
        if (vertexIndex % 2 != 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        if (vertexIndex < 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        return vertexIndex < hullVertexCount;
    }

    public int[] getAdjacentHullVertices(int hullVertex) {
        if (!this.isHullVertex(hullVertex)) {
            throw new IllegalArgumentException("hullVertex must be in hull");
        }
        if (hullVertex % 2 != 0) {
            throw new IllegalArgumentException("hullVertex " + hullVertex);
        }
        int firstNeighbor = -1;
        int secondNeighbor = -1;
        for (int j = this.edges.size - 2; j >= 0; j -= 2) {
            if (!this.isHullEdge(j)) continue;
            int edgeStart = this.edges.get(j);
            int edgeEnd = this.edges.get(j + 1);
            if (edgeStart == hullVertex) {
                if (firstNeighbor == -1) {
                    firstNeighbor = edgeEnd;
                    continue;
                }
                if (edgeEnd == firstNeighbor) continue;
                secondNeighbor = edgeEnd;
                break;
            }
            if (edgeEnd != hullVertex) continue;
            if (firstNeighbor == -1) {
                firstNeighbor = edgeStart;
                continue;
            }
            if (edgeStart != firstNeighbor) {
                secondNeighbor = edgeStart;
                break;
            }
        }
        if (firstNeighbor == -1 || secondNeighbor == -1) {
            throw new RuntimeException("Unable to find adjacent hull vertices: " + hullVertex + " " + firstNeighbor + " " + secondNeighbor);
        }
        if (hullVertex == 0 || hullVertex == this.hullLength - 2) {
            if (firstNeighbor < secondNeighbor) {
                return new int[]{secondNeighbor, firstNeighbor};
            }
            return new int[]{firstNeighbor, secondNeighbor};
        }
        if (firstNeighbor > secondNeighbor) {
            return new int[]{secondNeighbor, firstNeighbor};
        }
        return new int[]{firstNeighbor, secondNeighbor};
    }

    public void getConnectedVertices(int vertexIndex, IntArray outVertices) {
        if (vertexIndex % 2 != 0) {
            throw new IllegalArgumentException("vertex " + vertexIndex);
        }
        for (int j = this.edges.size - 2; j >= 0; j -= 2) {
            int edgeStart = this.edges.get(j);
            int edgeEnd = this.edges.get(j + 1);
            if (edgeStart == vertexIndex) {
                outVertices.add(edgeEnd);
                continue;
            }
            if (edgeEnd != vertexIndex) continue;
            outVertices.add(edgeStart);
        }
    }

    public float getActiveRotation() {
        return EditorGlobals.editor.animateMode ? this.animateRotation : this.rotation;
    }

    public float getScaleX() {
        return EditorGlobals.editor.animateMode ? this.animateScaleX : this.scaleX;
    }

    public float getScaleY() {
        return EditorGlobals.editor.animateMode ? this.animateScaleY : this.setupScaleY;
    }

    public void setRotation(float degrees) {
        if (EditorGlobals.editor.animateMode) {
            this.animateRotation = degrees;
        } else {
            this.rotation = degrees;
        }
    }

    public void setScaleX(float newScaleX) {
        if (EditorGlobals.editor.animateMode) {
            this.animateScaleX = newScaleX;
        } else {
            this.scaleX = newScaleX;
        }
    }

    public void setScaleY(float newScaleY) {
        if (EditorGlobals.editor.animateMode) {
            this.animateScaleY = newScaleY;
        } else {
            this.setupScaleY = newScaleY;
        }
    }

    public void setDeformEnabled(boolean deformEnabled) {
        this.weighted = deformEnabled;
    }

    public int getDeformArraySize() {
        return this.vertices.size * this.weights.bones.size;
    }

    public void removeDeformKeys() {
        this.slot.skeleton.removeTimelinesMatching(t -> t.targetAttachment == this, true);
    }

    @Override
    public boolean isKeyedInAnimations() {
        BoneModel bone = this.slot.bone;
        for (AnimationModel animation : this.slot.skeleton.animations) {
            for (TimelineGroupModel timelineGroup : animation.timelineGroups) {
                if (timelineGroup.bone != bone) continue;
                for (TimelineModel timelineModel : timelineGroup.timelines) {
                    if (timelineModel.targetAttachment != this) continue;
                    return true;
                }
            }
        }
        return false;
    }

    public void resetWeights() {
        this.weights = new WeightVertex(this);
    }

    public void clearWeights() {
        UndoManager.record(this);
        this.resetWeights();
        this.weights.addBone(this.slot.bone, 1.0f, false);
        this.setDeformEnabled(false);
        this.updateAttachment();
    }

    @Override
    public Vector2 getWorldPosition(Vector2 out) {
        return this.getCenter(out);
    }

    @Override
    public Color getColor() {
        return this.color;
    }

    public static void copyDeformTimelines(VertexAttachmentModel source, VertexAttachmentModel target) {
        for (AnimationModel animation : source.getActiveSkeleton().animations) {
            boolean modified = false;
            int groupCount = animation.timelineGroups.size;
            for (int j = 0; j < groupCount; ++j) {
                TimelineGroupModel timelineGroupModel = animation.timelineGroups.get(j);
                int timelineCount = timelineGroupModel.timelines.size;
                for (int k = 0; k < timelineCount; ++k) {
                    TimelineModel timelineModel = timelineGroupModel.timelines.get(k);
                    if (timelineModel.targetAttachment != source || timelineModel.timelineClass != DeformTimeline.class) continue;
                    TimelineModel copiedTimeline = new TimelineModel(timelineModel, timelineGroupModel, true);
                    copiedTimeline.targetAttachment = target;
                    UndoManager.record(timelineGroupModel.timelines);
                    timelineGroupModel.timelines.add(copiedTimeline);
                    EditorGlobals.sort.sort(timelineGroupModel.timelines, ModelComparator.timelineComparator);
                    timelineGroupModel.refreshTimeline();
                    modified = true;
                }
            }
            if (!modified) continue;
            animation.rebuildAnimation();
        }
    }

    public static void confirmRemoveDeformKeys(VertexAttachmentModel attachment, ToggleCallback callback) {
        if (!attachment.isKeyedInAnimations()) {
            callback.onToggle(true);
            return;
        }
        ModelUiBridge.confirmRemoveDeformKeys(attachment, callback::onToggle);
    }

    public static void confirmRemoveWeights(VertexAttachmentModel attachment, ToggleCallback callback) {
        VertexAttachmentModel sourceAttachment = EditorGlobals.getSourceAttachment(attachment);
        if (sourceAttachment.weights.bones.size < 2) {
            VertexAttachmentModel.confirmRemoveDeformKeys(sourceAttachment, new ToggleCallback() {
                @Override
                public void onToggle(boolean confirmed) {
                    if (confirmed) {
                        sourceAttachment.clearWeights();
                    }
                    callback.onToggle(confirmed);
                }
            });
            return;
        }
        ModelUiBridge.confirmRemoveWeights(sourceAttachment, callback::onToggle);
    }
}

