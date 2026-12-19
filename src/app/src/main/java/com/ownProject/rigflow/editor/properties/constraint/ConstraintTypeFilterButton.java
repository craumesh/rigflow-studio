package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.TintedIconDrawable;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.LayeredDrawable;

public final class ConstraintTypeFilterButton extends ImageButton {
    public static UndoableModel hoveredModel;
    public UndoableModel ownerModel;

    public ConstraintTypeFilterButton(IkConstraintModel ikConstraint, boolean isTarget) {
        this(ikConstraint, ConstraintTypeFilterButton.createStyle("icon-constraintIK", ikConstraint.targetBone.color, isTarget));
    }

    public ConstraintTypeFilterButton(TransformConstraintModel transformConstraintModel, boolean isTarget) {
        this(transformConstraintModel, ConstraintTypeFilterButton.createStyle("icon-constraintTransform", transformConstraintModel.targetBone.color, isTarget));
    }

    private static ImageButtonStyle createPathStyle(PathConstraintModel pathConstraint, boolean isTarget) {
        ImageButtonStyle buttonStyle = new ImageButtonStyle();
        if (isTarget) {
            buttonStyle.imageUp = new PathConstraintIconDrawable(pathConstraint, true);
            buttonStyle.imageOver = new LayeredDrawable(EditorGlobals.skin.getDrawable("icon-constraintPathTarget"), EditorGlobals.skin.getDrawable("icon-constraintTarget"));
        } else {
            buttonStyle.imageUp = new PathConstraintIconDrawable(pathConstraint, false);
            buttonStyle.imageOver = EditorGlobals.skin.getDrawable("icon-constraintPath");
        }
        return buttonStyle;
    }

    public ConstraintTypeFilterButton(PathConstraintModel pathConstraint, boolean isTarget) {
        this(pathConstraint, ConstraintTypeFilterButton.createPathStyle(pathConstraint, isTarget));
    }

    public ConstraintTypeFilterButton(Array<SkinModel> skins) {
        this(skins, ConstraintTypeFilterButton.createStyle("icon-skin", Color.WHITE, false));
    }

    private ConstraintTypeFilterButton(Object target, ImageButtonStyle imageButtonStyle) {
        super(imageButtonStyle);
        Array<UndoableModel> relatedModels;
        if (target instanceof ConstraintModel) {
            ConstraintModel constraint = (ConstraintModel)target;
            Array<BoneModel> bones = constraint.getBones();
            relatedModels = new Array<>(1 + bones.size);
            relatedModels.add(constraint.getTarget());
            relatedModels.addAll(bones);
        } else {
            relatedModels = target instanceof Array ? (Array<UndoableModel>)target : null;
        }
        this.getStyle().pressedOffsetY = -1.0f;
        this.getImage().setScaling(Scaling.none);
        float size = EditorGlobals.lineHeight;
        this.setSize(size, size);
        this.addListener(new ConstraintButtonSelectListener(this, target, relatedModels));
        this.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                changeEvent.stop();
            }
        });
        String tooltip = null;
        if (target instanceof Array) {
            Array<?> skins = (Array<?>)target;
            tooltip = skins.size == 1 && skins.first() instanceof NamedItem ? ((NamedItem)skins.first()).getItemName() : skins.size + " " + EditorGlobals.localize("Skins");
        } else if (target instanceof NamedItem) {
            tooltip = ((NamedItem)target).getItemName();
        }
        if (tooltip != null) {
            new EditorTooltip(this, tooltip).alwaysShow = true;
        }
    }

    private static ImageButtonStyle createStyle(String iconName, Color color, boolean isTarget) {
        ImageButtonStyle buttonStyle = new ImageButtonStyle();
        if (isTarget) {
            buttonStyle.imageUp = new TintedIconDrawable(iconName + "Target", PathConstraintIconDrawable.targetIconColor, "icon-constraintTarget", color);
            buttonStyle.imageOver = new LayeredDrawable(EditorGlobals.skin.getDrawable(iconName + "Target"), EditorGlobals.skin.getDrawable("icon-constraintTarget"));
        } else {
            buttonStyle.imageUp = new TintedIconDrawable(iconName, color);
            buttonStyle.imageOver = EditorGlobals.skin.getDrawable(iconName);
        }
        return buttonStyle;
    }

    static final class ConstraintButtonSelectListener extends ClickListener {
        private Object target;
        private Array<UndoableModel> items;
        private ConstraintTypeFilterButton constraintTypeFilterButton;

        ConstraintButtonSelectListener(ConstraintTypeFilterButton filterButton, Object target, Array<UndoableModel> models) {
            this.constraintTypeFilterButton = filterButton;
            this.target = target;
            this.items = models;
        }

        @Override
        public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int mouseButton) {
            inputEvent.stop();
            return super.touchDown(inputEvent, x, y, pointer, mouseButton);
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            this.constraintTypeFilterButton.validate();
            if (this.target instanceof UndoableModel) {
                EditorGlobals.tree.selectItem(this.target, false);
            } else {
                EditorGlobals.tree.saveAndSyncSelection();
                for (UndoableModel model : this.items) {
                    ItemTreeNode modelNode = model.getItemTreeNode(true);
                    ItemTreeNode node = modelNode != null ? modelNode.findNode(this.constraintTypeFilterButton.ownerModel) : null;
                    if (node != null) {
                        EditorGlobals.tree.addSelectedNode(node);
                        continue;
                    }
                    EditorGlobals.tree.addSelectedItem(model);
                }
            }
            EditorGlobals.tree.refreshTree();
            EditorGlobals.tree.scrollToSelection(false);
            inputEvent.stop();
        }

        @Override
        public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
            super.enter(inputEvent, x, y, pointer, actor);
            if (this.target instanceof UndoableModel) {
                ConstraintTypeFilterButton.hoveredModel = (UndoableModel)this.target;
                EditorGlobals.tree.addHighlight(true, (UndoableModel)this.target);
            }
            if (this.items != null) {
                for (UndoableModel model : this.items) {
                    EditorGlobals.tree.addHighlight(true, model);
                }
            }
        }

        @Override
        public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
            super.exit(inputEvent, x, y, pointer, actor);
            ConstraintTypeFilterButton.hoveredModel = null;
            EditorGlobals.tree.clearHighlights(true);
        }
    }
}
