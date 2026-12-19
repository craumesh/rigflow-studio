package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.ownProject.rigflow.editor.dopesheet.TintedIconDrawable;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;

public final class PathConstraintIconDrawable extends TintedIconDrawable {
    public static Color targetIconColor = new Color(0xB0B0B0FF);
    private final PathConstraintModel pathConstraintModel;
    private final boolean isTarget;

    public PathConstraintIconDrawable(PathConstraintModel pathConstraint, boolean target) {
        super(target ? "icon-constraintPathTarget" : "icon-constraintPath", target ? targetIconColor : Color.WHITE, target ? "icon-constraintTarget" : null, target ? Color.WHITE : null);
        this.pathConstraintModel = pathConstraint;
        this.isTarget = target;
    }

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        Color color = this.pathConstraintModel.getDisplayColor((AttachmentModel)null);
        if (this.isTarget) {
            this.overlayColor = color;
        } else {
            this.iconColor = color;
        }
        super.draw(batch, x, y, width, height);
    }
}

