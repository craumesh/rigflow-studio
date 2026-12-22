package org.rigflow.editor.mesh;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.MeshWeights;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SlotModel;

/** Puts attachments made in code on their slot. */
public final class NewAttachment {
    private NewAttachment() {
    }

    /**
     * Where a new picture for the slot goes: x, y, rotation, and scale of a region, relative to the slot's bone. It
     * takes the place of the region that the slot shows, or of its first region; next to a mesh it goes upright on the
     * middle of the mesh. A slot without art has its picture on the bone. The size of the region is that of the old
     * one, or 0.
     */
    public static RegionAttachmentModel placeFor(SlotModel slot) {
        RegionAttachmentModel place = new RegionAttachmentModel();
        RegionAttachmentModel old = slot.activeAttachment instanceof RegionAttachmentModel shown ? shown : null;
        for (AttachmentModel other : slot.skeleton.attachments) {
            if (old == null && other.slot == slot && other instanceof RegionAttachmentModel region) old = region;
        }
        if (old != null) {
            place.x = old.x;
            place.y = old.y;
            place.rotation = old.rotation;
            place.scaleX = old.scaleX;
            place.scaleY = old.scaleY;
            place.width = old.width;
            place.height = old.height;
        } else if (slot.activeAttachment instanceof MeshAttachmentModel mesh && mesh.vertices.notEmpty()) {
            BoneWorldMatrix pose = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);
            float[] v = pose.meshVertices(slot, mesh);
            float minX = v[0], maxX = v[0], minY = v[1], maxY = v[1];
            for (int i = 2; i < v.length; i += 2) {
                minX = Math.min(minX, v[i]);
                maxX = Math.max(maxX, v[i]);
                minY = Math.min(minY, v[i + 1]);
                maxY = Math.max(maxY, v[i + 1]);
            }
            float[] m = pose.of(slot.bone);
            float det = m[0] * m[3] - m[1] * m[2];
            if (det != 0.0f) {
                float dx = (minX + maxX) * 0.5f - m[4];
                float dy = (minY + maxY) * 0.5f - m[5];
                place.x = (dx * m[3] - dy * m[1]) / det;
                place.y = (dy * m[0] - dx * m[2]) / det;
                place.rotation = -(float) Math.toDegrees(Math.atan2(m[2], m[0]));
            }
        }
        return place;
    }

    /** Moves mesh vertices, given around the middle of a picture of this size, to a place from {@link #placeFor}. */
    public static void moveTo(RegionAttachmentModel place, MeshAttachmentModel mesh, float width, float height) {
        float scaleX = place.scaleX * (place.width > 0.0f ? place.width / width : 1.0f);
        float scaleY = place.scaleY * (place.height > 0.0f ? place.height / height : 1.0f);
        double angle = Math.toRadians(place.rotation);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        for (int i = 0; i + 1 < mesh.vertices.size; i += 2) {
            float x = mesh.vertices.get(i) * scaleX;
            float y = mesh.vertices.get(i + 1) * scaleY;
            mesh.vertices.set(i, x * cos - y * sin + place.x);
            mesh.vertices.set(i + 1, x * sin + y * cos + place.y);
        }
    }

    /**
     * Adds the attachment to the slot and its skeleton, which is what saves it, and shows it. The attachments that the
     * slot has stay; when one has the same name, the new one gets a number.
     * A mesh comes with its vertices relative to the slot's bone, texture coordinates, triangles, and hull length, the
     * outline vertices first and in order. It follows the slot's bone.
     */
    public static void addTo(SlotModel slot, AttachmentModel attachment) {
        attachment.slot = slot;
        attachment.name = EditorGlobals.uniqueName(attachment.name, slot.skeleton.attachments, slot);
        if (attachment instanceof MeshAttachmentModel mesh) {
            mesh.edges.clear();
            for (int i = 0; i + 2 < mesh.hullLength; i += 2) mesh.edges.addAll(i, i + 2);
            mesh.edges.addAll(0, mesh.hullLength - 2);
            mesh.meshWeights = new MeshWeights(mesh);
            mesh.weights = mesh.meshWeights;
            // Not addBone: it goes through world space and needs the runtime bones, which may not know a new bone yet.
            mesh.weights.bones.add(slot.bone);
            for (int v = 0; v < mesh.weights.weights.size; v++) {
                WeightedVertexData data = mesh.weights.weights.get(v);
                data.boneLocalPositions.add(mesh.vertices.get(v * 2), mesh.vertices.get(v * 2 + 1));
                data.floatItems.add(1.0f);
            }
        }
        slot.skeleton.attachments.add(attachment);
        slot.activeAttachment = attachment;
        slot.animateAttachment = attachment;
    }
}
