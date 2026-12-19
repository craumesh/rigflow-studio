package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.AxisSpace;

public class PointAttachmentModel extends AttachmentModel implements TransformableModel {
    public static final Color defaultColor = new Color(0xF1F100FF);
    private static final Vector2 scratchPoint = new Vector2();
    @ModelField(id=2101, group="setup")
    public float x;
    @ModelField(id=2102, group="setup")
    public float y;
    @ModelField(id=2103, group="setup")
    public float rotation;
    @ModelField(id=1101, group="identity")
    public Color color = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    public final EditorPointAttachment runtimeAttachment = new EditorPointAttachment(this);

    public PointAttachmentModel() {
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color = new Color(defaultColor);
    }

    public PointAttachmentModel(PointAttachmentModel source, SkeletonModel skeletonModel) {
        super(source, skeletonModel);
        this.supportsColor = false;
        this.isOverlayAttachment = true;
        this.color = new Color(defaultColor);
        this.x = source.x;
        this.y = source.y;
        this.rotation = source.rotation;
        this.color.set(source.color);
    }

    @Override
    public void updateAttachment() {
        super.updateAttachment();
        float setupValue = this.x;
        this.runtimeAttachment.x = setupValue;
        setupValue = this.y;
        this.runtimeAttachment.y = setupValue;
        setupValue = this.rotation;
        this.runtimeAttachment.rotation = setupValue;
    }

    @Override
    public EditorPointAttachment getAttachment() {
        return this.runtimeAttachment;
    }

    @Override
    public Color getColor() {
        return this.color;
    }

    @Override
    public Vector2 getWorldPosition(Vector2 out) {
        return this.runtimeAttachment.computeWorldPosition(this.slot.bone.runtimeBone, out);
    }

    public float getWorldRotation() {
        EditorBone bone = this.slot.bone.runtimeBone;
        EditorPointAttachment runtimeAttachment = this.runtimeAttachment;
        float cos = (float)Math.cos(runtimeAttachment.rotation * MathUtils.degreesToRadians);
        float sin = (float)Math.sin(runtimeAttachment.rotation * MathUtils.degreesToRadians);
        float worldDirX = cos * bone.a + sin * bone.b;
        sin = cos * bone.c + sin * bone.d;
        return (float)Math.atan2(sin, worldDirX) * MathUtils.radiansToDegrees;
    }

    public Vector2 parentToLocal(Vector2 point) {
        point.sub(this.x, this.y);
        EditorGlobals.rotateVector(point, -this.rotation);
        return point;
    }

    public Vector2 localToParent(Vector2 point) {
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
        return this.toWorld(this.localToParent(scratchPoint.set(1.0f, 0.0f)).sub(this.x, this.y)).sub(this.slot.bone.getWorldX(), this.slot.bone.getWorldY()).angleDeg();
    }

    public float getAxisAngleY(AxisSpace axisSpace) {
        if (axisSpace == AxisSpace.world) {
            return 90.0f;
        }
        if (axisSpace == AxisSpace.parent) {
            return EditorGlobals.editor.getAxisAngleY(this.slot.bone, AxisSpace.local);
        }
        return this.toWorld(this.localToParent(scratchPoint.set(0.0f, 1.0f)).sub(this.x, this.y)).sub(this.slot.bone.getWorldX(), this.slot.bone.getWorldY()).angleDeg();
    }

    @Override
    public float getHitDistance(Vector2 point) {
        return this.getWorldPosition(scratchPoint).dst(point);
    }

    @Override
    public String getTypeName() {
        return "point";
    }
}

