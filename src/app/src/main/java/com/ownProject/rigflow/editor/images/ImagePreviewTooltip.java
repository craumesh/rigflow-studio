package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;

public final class ImagePreviewTooltip extends Table {
    ImageWidget imageWidget;
    Label label;
    final float chromeWidth;
    final float chromeHeight;
    Cell<ImageWidget> cell;
    public boolean isHidden = true;
    public ImageFileItem imageFileItem;
    public boolean isLoading;
    public final Vector2 anchor = new Vector2();
    public Action action = new Action() {
        @Override
        public boolean act(float delta) {
            if (imageFileItem == null) {
                return true;
            }
            imageFileItem.folderNode.skeletonModel.tooltipImage = imageFileItem;
            boolean isLoaded = EditorGlobals.ui.assetManager.isLoaded(imageFileItem.loadedPath);
            isLoading = !isLoaded;
            if (isLoaded) {
                imageFileItem.imageFileItemDrawable.updateTexture();
                Group treeParent = EditorGlobals.tree.getParent();
                if (treeParent == null) {
                    return true;
                }
                Vector2 treeStagePos = treeParent.localToStageCoordinates(EditorGlobals.tempVec2B.set(0.0f, 0.0f));
                float treeX = treeStagePos.x;
                float treeY = treeStagePos.y;
                float treeWidth = EditorGlobals.tree.getWidth();
                float treeHeight = EditorGlobals.tree.getHeight();
                float stageWidth = EditorGlobals.stage.getWidth();
                float stageHeight = EditorGlobals.stage.getHeight();
                float tooltipX = stageHeight - (treeY + treeHeight);
                float tooltipY = treeStagePos.x;
                float availableWidth = treeY;
                float spaceRight = stageWidth - (treeStagePos.x + treeWidth);
                boolean showAbove = tooltipX > spaceRight && tooltipX > availableWidth && tooltipX > tooltipY;
                boolean showRight = spaceRight > tooltipX && spaceRight > availableWidth && spaceRight > tooltipY;
                boolean showBelow = availableWidth > tooltipX && availableWidth > spaceRight && availableWidth > tooltipY;
                boolean showLeft = tooltipY > tooltipX && tooltipY > spaceRight && tooltipY > availableWidth;
                tooltipX = 0.0f;
                tooltipY = 0.0f;
                availableWidth = 0.0f;
                float availableHeight = 0.0f;
                if (showAbove) {
                    tooltipX = anchor.x;
                    tooltipY = treeY + treeHeight - 10.0f;
                    availableWidth = stageWidth;
                    availableHeight = stageHeight - tooltipY;
                    label.setAlignment(Align.right);
                } else if (showBelow) {
                    tooltipX = anchor.x;
                    tooltipY = treeY + 10.0f;
                    availableWidth = stageWidth;
                    availableHeight = tooltipY;
                    label.setAlignment(Align.right);
                } else if (showLeft) {
                    tooltipX = treeX + 11.0f;
                    tooltipY = Math.round(anchor.y + (label.getHeight() - 5.0f) / 2.0f);
                    availableWidth = tooltipX - 11.0f;
                    availableHeight = stageHeight;
                    label.setAlignment(Align.right);
                } else if (showRight) {
                    tooltipX = treeX + treeWidth - 9.0f;
                    tooltipY = Math.round(anchor.y + (label.getHeight() - 5.0f) / 2.0f);
                    availableWidth = stageWidth - tooltipX + 11.0f;
                    availableHeight = stageHeight;
                    label.setAlignment(Align.left);
                }
                ImageFileTextureDrawable drawable = imageFileItem.imageFileItemDrawable;
                imageWidget.setDrawable(drawable);
                treeY = Math.max(64.0f, Math.min(drawable.getMinWidth(), availableWidth - chromeWidth + 3.0f));
                treeWidth = Math.max(64.0f, Math.min(drawable.getMinHeight(), availableHeight - chromeHeight));
                Vector2 vector = Scaling.fit.apply(drawable.getMinWidth(), drawable.getMinHeight(), treeY, treeWidth);
                cell.size(vector.x, vector.y);
                imageWidget.invalidateHierarchy();
                label.setText((int)imageFileItem.imageFileItemDrawable.getMinWidth() + " x " + (int)imageFileItem.imageFileItemDrawable.getMinHeight());
                pack();
                if (showLeft) {
                    tooltipX -= getWidth();
                }
                if (showBelow) {
                    tooltipY -= getHeight();
                }
                if (showAbove || showBelow) {
                    if (tooltipX < 0.0f) {
                        tooltipX = 0.0f;
                    }
                    if (tooltipX + getWidth() > availableWidth) {
                        tooltipX = availableWidth - getWidth();
                    }
                } else if (showLeft || showRight) {
                    tooltipY -= (float)Math.round(getHeight() / 2.0f);
                    if (tooltipY + getHeight() > availableHeight) {
                        tooltipY = availableHeight - getHeight();
                    }
                    if (tooltipY < 0.0f) {
                        tooltipY = 0.0f;
                    }
                }
                setPosition(tooltipX, tooltipY);
            }
            return isLoaded;
        }
    };

    public ImagePreviewTooltip() {
        this.imageWidget = new ImageWidget();
        this.imageWidget.setScaling(Scaling.fit);
        this.setTouchable(Touchable.disabled);
        this.label = new Label("", EditorGlobals.skin);
        Label style = this.label;
        Label.LabelStyle labelStyle = new LabelStyle(style.getStyle());
        labelStyle.fontColor = Color.GRAY;
        this.label.setStyle(labelStyle);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-group"));
        this.pad(6.0f);
        this.cell = this.add(this.imageWidget).expand().fill().size(0.0f);
        this.row();
        this.add(this.label).fill().padTop(5.0f);
        this.chromeWidth = this.getPrefWidth();
        this.chromeHeight = this.getPrefHeight();
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (!Editor.window.isInsideWindow()) {
            this.hideTooltip(false);
        }
        super.draw(batch, parentAlpha);
    }

    @Override
    public boolean remove() {
        if (this.imageFileItem != null) {
            this.imageFileItem.folderNode.skeletonModel.tooltipImage = null;
            this.imageFileItem = null;
        }
        return super.remove();
    }

    public void hideTooltip(boolean immediately) {
        if (immediately) {
            this.clearActions();
            this.remove();
            this.isHidden = true;
            return;
        }
        if (this.isHidden) {
            return;
        }
        this.isHidden = true;
        if (this.getColor().a == 0.0f) {
            this.clearActions();
            this.remove();
        } else {
            this.addAction(Actions.sequence(Actions.delay(0.25f), Actions.fadeOut(0.25f, Interpolation.fade), Actions.removeActor()));
        }
    }
}

