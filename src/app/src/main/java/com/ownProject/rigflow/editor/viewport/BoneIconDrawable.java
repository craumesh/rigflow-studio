package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;

public final class BoneIconDrawable extends BaseDrawable {
    private static SpriteDrawable boneDrawable;
    private static SpriteDrawable nullDrawable;
    private static SpriteDrawable boneConstrainedDrawable;
    private static final ObjectMap<String, SpriteDrawable> iconDrawables = new ObjectMap<>();
    public BoneModel boneModel;

    public BoneIconDrawable(BoneModel bone) {
        this.boneModel = bone;
        if (boneDrawable == null) {
            boneDrawable = (SpriteDrawable)EditorGlobals.skin.newDrawable("icon-bone", Color.WHITE);
            boneConstrainedDrawable = (SpriteDrawable)EditorGlobals.skin.newDrawable("icon-boneConstrained", Color.WHITE);
            nullDrawable = (SpriteDrawable)EditorGlobals.skin.newDrawable("icon-null", Color.WHITE);
            String[] iconNames = BoneRenderer.ICON_NAMES;
            int iconCount = BoneRenderer.ICON_NAMES.length;
            for (int j = 0; j < iconCount; ++j) {
                String iconName = iconNames[j];
                if (iconName.equals("bone") || iconName.equals("null")) continue;
                iconDrawables.put(iconName, (SpriteDrawable)EditorGlobals.skin.newDrawable("bone-" + iconName, Color.WHITE));
            }
        }
    }

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        if (this.boneModel == null) {
            return;
        }
        Color color = EditorGlobals.tempColor(this.boneModel.color);
        if (color.toIntBits() == BoneModel.defaultColor.toIntBits()) {
            color.set(1.0f, 1.0f, 1.0f, 1.0f);
        } else {
            EditorGlobals.adjustLightness(color);
            color.a = color.a * 0.35f + 0.65f;
        }
        SpriteDrawable icon = this.boneModel.iconName.equals("bone") ? (this.boneModel.length < 1.0f ? nullDrawable : (this.boneModel.hasConstraintMix() ? boneConstrainedDrawable : boneDrawable)) : iconDrawables.get(this.boneModel.iconName);
        icon.getSprite().setColor(color);
        icon.draw(batch, x, y, width, height);
    }

    @Override
    public float getMinWidth() {
        return boneDrawable.getMinWidth();
    }

    @Override
    public float getMinHeight() {
        return boneDrawable.getMinHeight();
    }
}

