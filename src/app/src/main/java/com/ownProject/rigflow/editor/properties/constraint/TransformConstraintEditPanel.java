package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.EditorBone;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.tool.mode.AddTransformConstraintBoneMode;
import com.ownProject.rigflow.editor.tool.mode.SetTransformTargetBoneMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.CollapsibleSection;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class TransformConstraintEditPanel extends TransformConstraintPropertyPanel {
    private PropertyGroupBox offsetGroupBox = new PropertyGroupBox();
    private PropertyGroupBox mixGroupBox = new PropertyGroupBox();
    TransformConstraintModel currentConstraint;
    SkinModel currentSkin;
    boolean updating;
    boolean isSyncingLinkedSliders;
    NumericSlider translateMixSlider;
    NumericSlider rotationMixSlider;
    NumericSlider scaleMixSlider;
    NumericSlider shearMixSlider;
    NumericSlider offsetXSlider;
    NumericSlider offsetYSlider;
    NumericSlider offsetRotateSlider;
    NumericSlider offsetScaleXSlider;
    NumericSlider offsetScaleYSlider;
    NumericSlider offsetShearYSlider;
    EditorCheckBox linkSlidersCheckBox;
    private ImageTextButton matchButton;

    public TransformConstraintEditPanel() {
        this.duplicateButton.setDisabled(true);
        this.targetBoneLabel.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                BoneModel bone = currentConstraint.targetBone;
                EditorGlobals.tree.selectItem(bone, true);
                EditorGlobals.editor.selectionMgr.selectOnly(currentConstraint.targetBone);
            }
        });
        this.constrainedBonesLabel.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                EditorGlobals.tree.selectItem(currentConstraint.bones.first(), true);
                EditorGlobals.editor.selectionMgr.selectOnly(currentConstraint.bones.first());
            }
        });
        this.offsetRotateSlider = new NumericSlider("transformrotate", -180.0f, 180.0f, 0.1f, "blank", "noTrackRound");
        this.offsetRotateSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
        this.offsetRotateSlider.addViewportHighlightListener();
        this.matchButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Match"), "match");
        this.offsetXSlider = new NumericSlider("transformxoffset", -50.0f, 50.0f, 0.1f, "blank", "noTrackRound");
        this.offsetXSlider.minValue = Integer.MIN_VALUE;
        this.offsetXSlider.maxValue = Integer.MAX_VALUE;
        this.offsetXSlider.slider.setSnapToValues(2.0f, new float[]{0.0f});
        this.offsetXSlider.addViewportHighlightListener();
        this.offsetYSlider = new NumericSlider("transformyoffset", -50.0f, 50.0f, 0.1f, "blank", "noTrackRound");
        this.offsetYSlider.minValue = Integer.MIN_VALUE;
        this.offsetYSlider.maxValue = Integer.MAX_VALUE;
        this.offsetYSlider.slider.setSnapToValues(2.0f, new float[]{0.0f});
        this.offsetYSlider.addViewportHighlightListener();
        this.offsetScaleXSlider = new NumericSlider("transformscalexoffset", -1.0f, 1.0f, 0.01f, "blank", "noTrackRound");
        this.offsetScaleXSlider.minValue = Integer.MIN_VALUE;
        this.offsetScaleXSlider.maxValue = Integer.MAX_VALUE;
        this.offsetScaleXSlider.slider.setSnapToValues(0.03f, new float[]{0.0f});
        this.offsetScaleXSlider.addViewportHighlightListener();
        this.offsetScaleYSlider = new NumericSlider("transformscaleyoffset", -1.0f, 1.0f, 0.01f, "blank", "noTrackRound");
        this.offsetScaleYSlider.minValue = Integer.MIN_VALUE;
        this.offsetScaleYSlider.maxValue = Integer.MAX_VALUE;
        this.offsetScaleYSlider.slider.setSnapToValues(0.03f, new float[]{0.0f});
        this.offsetScaleYSlider.addViewportHighlightListener();
        this.offsetShearYSlider = new NumericSlider("transformshearyoffset", -180.0f, 180.0f, 0.1f, "blank", "noTrackRound");
        this.offsetShearYSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
        this.offsetShearYSlider.addViewportHighlightListener();
        this.translateMixSlider = new NumericSlider("transformtranslate", 0.0f, 100.0f, 0.1f, "blank", "noTrackRoundFill") {
            @Override
            public float getSnapValue(float value) {
                if (value > -15.0f && value < 0.0f) {
                    return 0.0f;
                }
                if (value < 115.0f && value > 100.0f) {
                    return 100.0f;
                }
                return super.getSnapValue(value);
            }
        };
        this.translateMixSlider.bgSeparatorVertDrawable = null;
        this.translateMixSlider.minValue = Integer.MIN_VALUE;
        this.translateMixSlider.maxValue = Integer.MAX_VALUE;
        this.translateMixSlider.addViewportHighlightListener();
        this.rotationMixSlider = new NumericSlider("transformrotate", 0.0f, 100.0f, 0.1f, "blank", "noTrackRoundFill") {
            @Override
            public float getSnapValue(float value) {
                if (value > -15.0f && value < 0.0f) {
                    return 0.0f;
                }
                if (value < 115.0f && value > 100.0f) {
                    return 100.0f;
                }
                return super.getSnapValue(value);
            }
        };
        this.rotationMixSlider.bgSeparatorVertDrawable = null;
        this.rotationMixSlider.minValue = Integer.MIN_VALUE;
        this.rotationMixSlider.maxValue = Integer.MAX_VALUE;
        this.rotationMixSlider.slider.setSnapToValues(3.0f, new float[]{0.0f, 100.0f});
        this.rotationMixSlider.addViewportHighlightListener();
        this.scaleMixSlider = new NumericSlider("transformscale", 0.0f, 100.0f, 0.1f, "blank", "noTrackRoundFill") {
            @Override
            public float getSnapValue(float value) {
                if (value > -15.0f && value < 0.0f) {
                    return 0.0f;
                }
                if (value < 115.0f && value > 100.0f) {
                    return 100.0f;
                }
                return super.getSnapValue(value);
            }
        };
        this.scaleMixSlider.bgSeparatorVertDrawable = null;
        this.scaleMixSlider.minValue = Integer.MIN_VALUE;
        this.scaleMixSlider.maxValue = Integer.MAX_VALUE;
        this.scaleMixSlider.slider.setSnapToValues(3.0f, new float[]{0.0f, 100.0f});
        this.scaleMixSlider.addViewportHighlightListener();
        this.shearMixSlider = new NumericSlider("transformshear", 0.0f, 100.0f, 0.1f, "blank", "noTrackRoundFill") {
            @Override
            public float getSnapValue(float value) {
                if (value > -15.0f && value < 0.0f) {
                    return 0.0f;
                }
                if (value < 115.0f && value > 100.0f) {
                    return 100.0f;
                }
                return super.getSnapValue(value);
            }
        };
        this.shearMixSlider.bgSeparatorVertDrawable = null;
        this.shearMixSlider.minValue = Integer.MIN_VALUE;
        this.shearMixSlider.maxValue = Integer.MAX_VALUE;
        this.shearMixSlider.slider.setSnapToValues(3.0f, new float[]{0.0f, 100.0f});
        this.shearMixSlider.addViewportHighlightListener();
        Table translateOffsetTable = new Table();
        translateOffsetTable.padRight(3.0f).defaults().space(5.0f).growX();
        translateOffsetTable.add(new OverlayStack(this.offsetXSlider));
        translateOffsetTable.add(new OverlayStack(this.offsetYSlider));
        Table scaleOffsetTable = new Table();
        scaleOffsetTable.padRight(3.0f).defaults().space(5.0f).growX();
        scaleOffsetTable.add(new OverlayStack(this.offsetScaleXSlider));
        scaleOffsetTable.add(new OverlayStack(this.offsetScaleYSlider));
        Actor[] actors = new Actor[]{new OverlayStack(this.offsetRotateSlider)};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-rotate", EditorGlobals.localize("Rotate"));
        this.offsetGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{translateOffsetTable};
        propertyGroupHeader = new PropertyGroupHeader("icon-translate", EditorGlobals.localize("Translate"));
        this.offsetGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{scaleOffsetTable};
        propertyGroupHeader = new PropertyGroupHeader("icon-scale", EditorGlobals.localize("Scale"));
        this.offsetGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{new OverlayStack(this.offsetShearYSlider)};
        propertyGroupHeader = new PropertyGroupHeader("icon-shear", EditorGlobals.localize("Shear Y"));
        this.offsetGroupBox.addRow(true, propertyGroupHeader, actors);
        actors = new Actor[]{new OverlayStack(this.rotationMixSlider)};
        propertyGroupHeader = new PropertyGroupHeader("icon-rotate", EditorGlobals.localize("Rotate"));
        this.mixGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{new OverlayStack(this.translateMixSlider)};
        propertyGroupHeader = new PropertyGroupHeader("icon-translate", EditorGlobals.localize("Translate"));
        this.mixGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{new OverlayStack(this.scaleMixSlider)};
        propertyGroupHeader = new PropertyGroupHeader("icon-scale", EditorGlobals.localize("Scale"));
        this.mixGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{new OverlayStack(this.shearMixSlider)};
        propertyGroupHeader = new PropertyGroupHeader("icon-shear", EditorGlobals.localize("Shear Y"));
        this.mixGroupBox.addRow(true, propertyGroupHeader, actors);
        this.linkSlidersCheckBox = new EditorCheckBox(EditorGlobals.localize("Link sliders"));
        CollapsibleSection mixSection = new CollapsibleSection(EditorGlobals.localize("Mix"));
        mixSection.headerTable.add(this.linkSlidersCheckBox);
        mixSection.contentTable.add(this.mixGroupBox).growX();
        CollapsibleSection offsetSection = new CollapsibleSection(EditorGlobals.localize("Offset"));
        offsetSection.collapseInAnimateMode = true;
        offsetSection.headerTable.add(new OverlayStack(this.matchButton)).padBottom(-4.0f);
        offsetSection.contentTable.add(this.offsetGroupBox).growX();
        this.contentTable.add(offsetSection).growX().row();
        this.contentTable.add(mixSection).growX();
        new EditorTooltip(this.rotationMixSlider, EditorGlobals.localizeTooltip("The percentage of influence the constraint has on rotation"));
        new EditorTooltip(this.translateMixSlider, EditorGlobals.localizeTooltip("The percentage of influence the constraint has on translation"));
        new EditorTooltip(this.scaleMixSlider, EditorGlobals.localizeTooltip("The percentage of influence the constraint has on scale"));
        new EditorTooltip(this.shearMixSlider, EditorGlobals.localizeTooltip("The percentage of influence the constraint has on shear"));
        new EditorTooltip(this.matchButton, EditorGlobals.localizeTooltip("Sets the offset to match the current transform of the first bone"));
        new EditorTooltip(this.offsetXSlider, EditorGlobals.localizeTooltip("The amount added to the target bone's X translation"));
        new EditorTooltip(this.offsetYSlider, EditorGlobals.localizeTooltip("The amount added to the target bone's Y translation"));
        new EditorTooltip(this.offsetRotateSlider, EditorGlobals.localizeTooltip("The amount added to the target bone's rotation"));
        new EditorTooltip(this.offsetScaleXSlider, EditorGlobals.localizeTooltip("The amount added to the target bone's scale X"));
        new EditorTooltip(this.offsetScaleYSlider, EditorGlobals.localizeTooltip("The amount added to the target bone's scale Y"));
        new EditorTooltip(this.offsetShearYSlider, EditorGlobals.localizeTooltip("The amount added to the target bone's shear Y"));
        this.relativeCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginAndRecord(currentConstraint);
                currentConstraint.relative = relativeCheckBox.isChecked();
                setConstraint(currentConstraint, currentSkin);
                UndoManager.commitGroup();
            }
        });
        this.localCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginAndRecord(currentConstraint);
                currentConstraint.local = localCheckBox.isChecked();
                UndoManager.commitGroup();
            }
        });
        this.matchButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                if (currentConstraint.bones.isEmpty()) {
                    return;
                }
                UndoManager.beginAndRecord(currentConstraint);
                BoneModel constrainedBone = currentConstraint.bones.first();
                BoneModel targetBone = currentConstraint.targetBone;
                if (currentConstraint.local) {
                    EditorBone constrainedRuntimeBone = constrainedBone.runtimeBone;
                    EditorBone targetRuntimeBone = targetBone.runtimeBone;
                    currentConstraint.offsetRotation = constrainedRuntimeBone.arotation - targetRuntimeBone.arotation;
                    currentConstraint.offsetX = constrainedRuntimeBone.ax - targetRuntimeBone.ax;
                    currentConstraint.offsetY = constrainedRuntimeBone.ay - targetRuntimeBone.ay;
                    currentConstraint.offsetScaleX = constrainedRuntimeBone.ascaleX - targetRuntimeBone.ascaleX;
                    currentConstraint.offsetScaleY = constrainedRuntimeBone.ascaleY - targetRuntimeBone.ascaleY;
                    currentConstraint.offsetShearY = Math.round((constrainedRuntimeBone.ashearY - constrainedRuntimeBone.ashearX - 90.0f - (targetRuntimeBone.ashearY - targetRuntimeBone.ashearX - 90.0f)) * 10.0f) / 10.0f;
                } else {
                    currentConstraint.offsetRotation = constrainedBone.getWorldRotationX() - targetBone.getWorldRotationX();
                    Vector2 localPos = Editor.worldToLocal(targetBone, EditorGlobals.tempVec2(constrainedBone.getWorldX(), constrainedBone.getWorldY()));
                    currentConstraint.offsetX = localPos.x;
                    currentConstraint.offsetY = localPos.y;
                    currentConstraint.offsetScaleX = constrainedBone.getWorldScaleX() - targetBone.getWorldScaleX();
                    currentConstraint.offsetScaleY = constrainedBone.getWorldScaleY() - targetBone.getWorldScaleY();
                    currentConstraint.offsetShearY = Math.round((constrainedBone.computeWorldRotationY() - constrainedBone.getWorldRotationX() - 90.0f - (targetBone.computeWorldRotationY() - targetBone.getWorldRotationX() - 90.0f)) * 10.0f) / 10.0f;
                }
                while (currentConstraint.offsetRotation > 180.0f) {
                    currentConstraint.offsetRotation -= 360.0f;
                }
                while (currentConstraint.offsetRotation < -180.0f) {
                    currentConstraint.offsetRotation += 360.0f;
                }
                setConstraint(currentConstraint, currentSkin);
                UndoManager.commitGroup();
            }
        });
        this.linkSlidersCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginAndRecord(currentConstraint);
                currentConstraint.linkSliders = linkSlidersCheckBox.isChecked();
                UndoManager.commitGroup();
                if (!linkSlidersCheckBox.isChecked()) {
                    return;
                }
                float maxMix = rotationMixSlider.value;
                maxMix = Math.max(maxMix, translateMixSlider.value);
                maxMix = Math.max(maxMix, scaleMixSlider.value);
                maxMix = Math.max(maxMix, shearMixSlider.value);
                rotationMixSlider.setValue(maxMix);
                translateMixSlider.setValue(maxMix);
                scaleMixSlider.setValue(maxMix);
                shearMixSlider.setValue(maxMix);
            }
        });
        this.offsetRotateSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (offsetRotateSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.offsetRotation = offsetRotateSlider.value;
            }
        });
        this.offsetXSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (offsetXSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.offsetX = offsetXSlider.value;
            }
        });
        this.offsetYSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (offsetYSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.offsetY = offsetYSlider.value;
            }
        });
        this.offsetScaleXSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (offsetScaleXSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.offsetScaleX = offsetScaleXSlider.value;
            }
        });
        this.offsetScaleYSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (offsetScaleYSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.offsetScaleY = offsetScaleYSlider.value;
            }
        });
        this.offsetShearYSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (offsetShearYSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.offsetShearY = offsetShearYSlider.value;
            }
        });
        this.rotationMixSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingLinkedSliders && rotationMixSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.setRotateMix(rotationMixSlider.value / 100.0f);
                if (!isSyncingLinkedSliders) {
                    if (linkSlidersCheckBox.isChecked()) {
                        isSyncingLinkedSliders = true;
                        translateMixSlider.setValue(rotationMixSlider.value);
                        scaleMixSlider.setValue(rotationMixSlider.value);
                        shearMixSlider.setValue(rotationMixSlider.value);
                        isSyncingLinkedSliders = false;
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    AnimationKeyStateManager.refreshKeyState(currentConstraint);
                }
            }
        });
        this.translateMixSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingLinkedSliders && translateMixSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.setTranslateMix(translateMixSlider.value / 100.0f);
                if (!isSyncingLinkedSliders) {
                    if (linkSlidersCheckBox.isChecked()) {
                        isSyncingLinkedSliders = true;
                        rotationMixSlider.setValue(translateMixSlider.value);
                        scaleMixSlider.setValue(translateMixSlider.value);
                        shearMixSlider.setValue(translateMixSlider.value);
                        isSyncingLinkedSliders = false;
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    AnimationKeyStateManager.refreshKeyState(currentConstraint);
                }
            }
        });
        this.scaleMixSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingLinkedSliders && scaleMixSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.setScaleMix(scaleMixSlider.value / 100.0f);
                if (!isSyncingLinkedSliders) {
                    if (linkSlidersCheckBox.isChecked()) {
                        isSyncingLinkedSliders = true;
                        rotationMixSlider.setValue(scaleMixSlider.value);
                        translateMixSlider.setValue(scaleMixSlider.value);
                        shearMixSlider.setValue(scaleMixSlider.value);
                        isSyncingLinkedSliders = false;
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    AnimationKeyStateManager.refreshKeyState(currentConstraint);
                }
            }
        });
        this.shearMixSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingLinkedSliders && shearMixSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(currentConstraint);
                }
                currentConstraint.setShearMix(shearMixSlider.value / 100.0f);
                if (!isSyncingLinkedSliders) {
                    if (linkSlidersCheckBox.isChecked()) {
                        isSyncingLinkedSliders = true;
                        rotationMixSlider.setValue(shearMixSlider.value);
                        scaleMixSlider.setValue(shearMixSlider.value);
                        translateMixSlider.setValue(shearMixSlider.value);
                        isSyncingLinkedSliders = false;
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    AnimationKeyStateManager.refreshKeyState(currentConstraint);
                }
            }
        });
        this.editButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                EditorGlobals.editor.setMode(new AddTransformConstraintBoneMode(currentConstraint));
            }
        });
        this.editTargetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editTargetButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                EditorGlobals.editor.setMode(new SetTransformTargetBoneMode(currentConstraint));
            }
        });
        this.skinRemoveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                SkinMembershipService.removeConstraintsFromSkins(Array.with(currentConstraint), Array.with(currentSkin));
            }
        });
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (EditorGlobals.editor.animateMode) {
            this.updating = true;
            if (!EditorGlobals.isEqual(this.rotationMixSlider.value, this.currentConstraint.animateRotateMix * 100.0f, 0.01f)) {
                this.rotationMixSlider.setValue(this.currentConstraint.animateRotateMix * 100.0f);
            }
            if (!EditorGlobals.isEqual(this.translateMixSlider.value, this.currentConstraint.animateTranslateMix * 100.0f, 0.01f)) {
                this.translateMixSlider.setValue(this.currentConstraint.animateTranslateMix * 100.0f);
            }
            if (!EditorGlobals.isEqual(this.scaleMixSlider.value, this.currentConstraint.animateScaleMix * 100.0f, 0.01f)) {
                this.scaleMixSlider.setValue(this.currentConstraint.animateScaleMix * 100.0f);
            }
            if (!EditorGlobals.isEqual(this.shearMixSlider.value, this.currentConstraint.animateShearMix * 100.0f, 0.01f)) {
                this.shearMixSlider.setValue(this.currentConstraint.animateShearMix * 100.0f);
            }
            this.updating = false;
        }
    }

    @Override
    public void onFocus() {
        EditorGlobals.tree.selectItem(this.currentConstraint, false);
        EditorGlobals.tree.scrollToSelection(true);
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteTransformConstraints();
    }

    @Override
    public void onRename() {
        RenameNamedItemDialog.forTransformConstraint(this.currentConstraint).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode itemTreeNode = selectedNodes.first();
        Object parentValue = itemTreeNode.getParent().getValue();
        this.setConstraint((TransformConstraintModel)itemTreeNode.getValue(), parentValue instanceof SkinModel ? (SkinModel)parentValue : null);
    }

    public void setConstraint(TransformConstraintModel constraint, SkinModel skin) {
        this.currentConstraint = constraint;
        this.currentSkin = skin;
        this.label.setText(EditorGlobals.localize("Transform Constraint") + ": " + constraint.name);
        if (constraint.bones.isEmpty()) {
            this.constrainedBonesLabel.setBone((BoneModel)null);
            this.bonesContainer.setActor(null);
            this.bonesContainer.padRight(4.0f);
        } else if (constraint.bones.size == 1) {
            this.constrainedBonesLabel.setBone(constraint.bones.first());
            this.bonesContainer.setActor(this.constrainedBonesLabel);
            this.bonesContainer.padRight(0.0f);
        } else {
            this.bonesButton.setBones(constraint.bones);
            this.bonesContainer.setActor(this.bonesButton);
            this.bonesContainer.padRight(-4.0f);
        }
        this.targetBoneLabel.setBone(constraint.targetBone);
        this.updating = true;
        this.rotationMixSlider.setValue(constraint.getRotateMix() * 100.0f);
        this.translateMixSlider.setValue(constraint.getTranslateMix() * 100.0f);
        this.scaleMixSlider.setValue(constraint.getScaleMix() * 100.0f);
        this.shearMixSlider.setValue(constraint.getShearMix() * 100.0f);
        this.rotationMixSlider.setDisabled(false);
        this.translateMixSlider.setDisabled(false);
        this.scaleMixSlider.setDisabled(false);
        this.shearMixSlider.setDisabled(false);
        this.offsetRotateSlider.setDisabled(false);
        this.offsetXSlider.setDisabled(false);
        this.offsetYSlider.setDisabled(false);
        this.offsetScaleXSlider.setDisabled(false);
        this.offsetScaleYSlider.setDisabled(false);
        this.offsetShearYSlider.setDisabled(false);
        this.offsetRotateSlider.setValue(constraint.offsetRotation);
        this.offsetXSlider.setValue(constraint.offsetX);
        this.offsetYSlider.setValue(constraint.offsetY);
        this.offsetScaleXSlider.setValue(constraint.offsetScaleX);
        this.offsetScaleYSlider.setValue(constraint.offsetScaleY);
        this.offsetShearYSlider.setValue(constraint.offsetShearY);
        this.matchButton.setDisabled(EditorGlobals.editor.animateMode || constraint.relative);
        this.offsetRotateSlider.setDisabled(EditorGlobals.editor.animateMode);
        this.offsetXSlider.setDisabled(EditorGlobals.editor.animateMode);
        this.offsetYSlider.setDisabled(EditorGlobals.editor.animateMode);
        this.offsetScaleXSlider.setDisabled(EditorGlobals.editor.animateMode);
        this.offsetScaleYSlider.setDisabled(EditorGlobals.editor.animateMode);
        this.offsetShearYSlider.setDisabled(EditorGlobals.editor.animateMode);
        this.linkSlidersCheckBox.setChecked(constraint.linkSliders);
        this.linkSlidersCheckBox.setDisabled(false);
        this.localCheckBox.setChecked(constraint.local);
        this.localCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.relativeCheckBox.setChecked(constraint.relative);
        this.relativeCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.updating = false;
        this.setFocusButtonVisible(skin != null, false);
        Cell<Actor> actionButtonCell = this.headerButtonsTable.getCell(this.deleteButton);
        if (actionButtonCell == null) {
            actionButtonCell = this.headerButtonsTable.getCell(this.skinRemoveButton);
        }
        actionButtonCell.setActor((skin != null ? this.skinRemoveButton : this.deleteButton));
    }
}

