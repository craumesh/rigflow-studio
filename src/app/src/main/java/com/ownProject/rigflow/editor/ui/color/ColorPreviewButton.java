package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TiledDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.ColorableModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;

public class ColorPreviewButton extends Button {
    SpriteDrawable spriteDrawable;
    private Array<ColorableModel> models = new Array<>();
    final Array<Color> colors = new Array<>();
    public boolean isOpaque;
    public boolean isDialogModal;
    public boolean shouldRecordUndo = true;
    boolean isAlphaEnabled = true;
    float savedAlpha;

    public ColorPreviewButton(String title, String styleName) {
        super(EditorGlobals.skin, styleName);
        TiledDrawable swatchImage = EditorGlobals.skin.getTiledDrawable("colorchooser-squares");
        this.spriteDrawable = (SpriteDrawable)EditorGlobals.skin.newDrawable("white", Color.WHITE);
        ImageWidget imageWidget = new ImageWidget(new BaseDrawable() {
            @Override
            public void draw(Batch batch, float x, float y, float width, float height) {
                if (!isOpaque) {
                    swatchImage.draw(batch, x, y, width, height);
                }
                spriteDrawable.draw(batch, x, y, width, height);
            }
        });
        imageWidget.setScaling(Scaling.stretch);
        this.add(imageWidget).grow().minWidth(54.0f).prefHeight(EditorGlobals.buttonHeight - 6.0f);
        this.pad(3.0f);
        this.addListener(new ColorPreviewOpenDialogListener(this, title));
    }

    public final void setModel(ColorableModel model) {
        this.models.clear();
        this.models.add(model);
        this.colors.clear();
        this.colors.add(model.getColor());
        this.applyColorInternal(model.getColor());
        this.savedAlpha = model.getColor().a;
    }

    public final void setModels(Array<? extends ColorableModel> modelArray) {
        this.models.clear();
        this.models.addAll(modelArray);
        this.colors.clear();
        for (ColorableModel model : modelArray) {
            if (model instanceof SkinPlaceholderModel && ((SkinPlaceholderModel)model).getActiveSkeleton().skin == null) continue;
            this.colors.add(model.getColor());
        }
        this.applyColorInternal(modelArray.first().getColor());
        this.savedAlpha = modelArray.first().getColor().a;
    }

    @Override
    public void setColor(Color color) {
        this.models.clear();
        this.colors.clear();
        this.colors.add(color);
        this.applyColorInternal(color);
        this.savedAlpha = color.a;
    }

    public final void setAlphaEnabled(boolean enabled) {
        if (this.isAlphaEnabled == enabled) {
            return;
        }
        this.isAlphaEnabled = enabled;
        for (Color color : this.colors) {
            color.a = enabled ? this.savedAlpha : 1.0f;
        }
        if (this.colors.notEmpty()) {
            this.applyColorInternal(this.colors.first());
            AnimationKeyStateManager.refreshSlotPanel();
        }
    }

    final void applyColorInternal(Color color) {
        if (this.isOpaque) {
            this.spriteDrawable.getSprite().setColor(color.r, color.g, color.b, 1.0f);
        } else {
            this.spriteDrawable.getSprite().setColor(color);
        }
    }

    protected void onColorChanged() {
    }

    protected void onColorCommitted() {
    }
}

