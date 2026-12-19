package com.ownProject.rigflow.editor.preview;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.EditorAnimation;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.runtime.animation.AnimationState;
import com.ownProject.rigflow.editor.runtime.animation.AnimationStateData;
import com.ownProject.rigflow.editor.runtime.animation.MixBlend;
import com.ownProject.rigflow.editor.runtime.animation.TrackEntry;
import com.ownProject.rigflow.editor.tree.ItemTree;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class PreviewTrackControls extends Table {
    private EditorSelectBox<SkeletonModel> skeletonSelectBox;
    private Table skeletonTable;
    private Cell skeletonCell;
    private SkeletonModel lastSkeleton;
    public ItemTree animationTree;
    final NumericSlider previewmixSlider;
    final NumericSlider previewspeedSlider;
    private ImageButton resetButton;
    final ImageButton repeatButton;
    final ImageButton holdPreviousButton;
    final ImageButton previewAdditiveButton;
    public final Array<PreviewTrackSettings> trackSettings;
    private Table trackButtonsTable;
    final ButtonGroup<TextButton> trackButtonGroup;
    final Table alphaTable;
    final NumericSlider previewalphaSlider;
    private boolean isAlphaHidden;
    private PreviewPanel previewPanel;

    public PreviewTrackControls(PreviewPanel panel) {
        super(EditorGlobals.skin);
        this.previewPanel = panel;
        this.skeletonSelectBox = new EditorSelectBox<>(false);
        this.animationTree = new ItemTree(EditorGlobals.skin.getDrawable("icon-animation")) {
            private void playAnimation(AnimationModel animation) {
                AnimationState animationState = getAnimationState();
                if (animationState == null) {
                    return;
                }
                int trackIndex = trackButtonGroup.getCheckedIndex();
                if (animation == null) {
                    animationState.setEmptyAnimation(trackIndex, previewmixSlider.value);
                    return;
                }
                TrackEntry trackEntry = animationState.getCurrent(trackIndex);
                if (trackEntry == null || trackEntry.animation != animation.animation) {
                    playOnTrack(trackIndex, animation.animation);
                }
                TrackEntry current = animationState.getCurrent(trackIndex);
                if (current != null && !current.animation.timelines.isEmpty()) return;
                if (trackIndex == trackSettings.size - 1 && trackSettings.size < 15) {
                    addTrackRow();
                    rebuildTrackRows();
                }
            }

            @Override
            protected void onDoubleClick(SelectableModel selectableModel, int button) {
                if (EditorGlobals.isRightButton(button) && selectableModel instanceof AnimationModel && selectableModel.getActiveSkeleton().getSelectedAnimation(false) != selectableModel) {
                    EditorGlobals.ui.toggleVisibility(selectableModel, null, true);
                    this.playAnimation((AnimationModel)selectableModel);
                }
            }
        };
        this.previewmixSlider = new NumericSlider("previewmix", 0.0f, 2.0f, 0.01f);
        this.previewspeedSlider = new NumericSlider("previewspeed", 0.0f, 200.0f, 0.1f);
        this.resetButton = EditorGlobals.createImageButton("reset", UiStyleNames.BTN_GHOST_ACTION);
        this.resetButton.pad(0.0f);
        this.repeatButton = EditorGlobals.createToggleImageButton("repeat", UiStyleNames.BTN_GHOST);
        this.repeatButton.pad(0.0f);
        this.holdPreviousButton = EditorGlobals.createToggleImageButton("holdPrevious", UiStyleNames.BTN_GHOST);
        this.holdPreviousButton.pad(0.0f);
        this.previewAdditiveButton = EditorGlobals.createToggleImageButton("previewAdditive", UiStyleNames.BTN_GHOST);
        this.previewAdditiveButton.pad(0.0f);
        this.trackSettings = new Array<>();
        this.trackButtonGroup = new EditorButtonGroup<>();
        this.alphaTable = new Table(EditorGlobals.skin);
        this.previewalphaSlider = new NumericSlider("previewalpha", 0.0f, 100.0f, 0.1f);
        this.isAlphaHidden = true;
        this.animationTree.isEditable = false;
        this.trackButtonsTable = EditorGlobals.rowTable(4);
        this.trackButtonsTable.setTouchable(Touchable.enabled);
        this.repeatButton.setChecked(true);
        this.previewalphaSlider.decimals = 1;
        this.previewalphaSlider.setValue(100.0f);
        this.previewspeedSlider.clampToSliderMax = false;
        this.previewspeedSlider.maxValue = 1000.0f;
        this.previewspeedSlider.setValue(100.0f);
        this.previewspeedSlider.slider.setSnapToValues(1.0f, new float[]{50.0f, 75.0f, 100.0f, 125.0f, 150.0f, 200.0f});
        this.previewmixSlider.decimals = 2;
        this.previewmixSlider.clampToSliderMax = false;
        this.previewmixSlider.maxValue = 20.0f;
        this.previewmixSlider.setValue(0.25f);
        this.previewmixSlider.slider.setSnapToValues(0.1f, new float[]{1.0f, 1.5f, 2.0f, 2.5f, 3.0f});
        new EditorTooltip(this.previewspeedSlider, EditorGlobals.localizeTooltip("The playback speed percentage for all tracks"));
        new EditorTooltip(this.resetButton, EditorGlobals.localizeTooltip("Resets the playback speed to 100%"));
        new EditorTooltip(this.previewmixSlider, EditorGlobals.localizeTooltip("The mix duration in seconds to crossfade the next selected animation"));
        new EditorTooltip(this.repeatButton, EditorGlobals.localizeTooltip("The loop setting for the next selected animation"));
        new EditorTooltip(this.previewalphaSlider, EditorGlobals.localizeTooltip("The percentage for how much this track is mixed with the track(s) below"));
        new EditorTooltip(this.trackButtonsTable, EditorGlobals.localizeTooltip("Keys in animations on higher tracks override lower tracks"), "!" + EditorGlobals.localizeTooltip("Right click to toggle"));
        new EditorTooltip(this.previewAdditiveButton, EditorGlobals.localizeTooltip("Mixes this track additively with the track(s) below"));
        new EditorTooltip(this.holdPreviousButton, EditorGlobals.localizeTooltip("The previous animation is applied as normal instead of being mixed out"));
        this.pad(4.0f, 8.0f, 6.0f, 8.0f).bottom().right().defaults().space(5.0f);
        this.columnDefaults(0).top().right().padTop(1.0f).padRight(-1.0f);
        this.columnDefaults(1).left().growX();
        this.skeletonTable = new Table(EditorGlobals.skin);
        this.skeletonTable.padTop(1.0f).padBottom(5.0f).defaults().space(6.0f);
        this.skeletonTable.add(EditorGlobals.localize("Skeleton:"), "default", UiTheme.current().textSecondary).padBottom(2.0f);
        this.skeletonTable.add(this.skeletonSelectBox).minWidth(30.0f).padRight(-7.0f).row();
        this.skeletonCell = this.add().left().colspan(2).spaceBottom(0.0f);
        this.row();
        this.add(this.animationTree.scrollPane).grow().colspan(2).spaceTop(0.0f).minHeight(87.0f).row();
        this.add(EditorGlobals.localize("Speed:"), "default", UiTheme.current().textSecondary);
        Table sliderRow = EditorGlobals.rowTable(3);
        sliderRow.add(this.previewspeedSlider).growX().prefWidth(0.0f);
        sliderRow.add(this.resetButton).height(EditorGlobals.buttonHeight);
        this.add(sliderRow).fill().row();
        this.add(EditorGlobals.localize("Mix:"), "default", UiTheme.current().textSecondary);
        sliderRow = EditorGlobals.rowTable(3);
        sliderRow.add(this.previewmixSlider).growX().prefWidth(0.0f);
        sliderRow.add(this.repeatButton).height(EditorGlobals.buttonHeight);
        this.add(sliderRow).fill();
        this.row().spaceBottom(0.0f).padTop(1.0f).padBottom(-1.0f);
        this.trackButtonsTable.defaults().minWidth(EditorGlobals.iconButtonWidth).spaceBottom(5.0f).height(EditorGlobals.buttonHeight);
        this.add(this.trackButtonsTable).colspan(2).padRight(0.0f);
        this.row().spaceTop(0.0f);
        this.alphaTable.setClip(true);
        this.alphaTable.row().padTop(5.0f).padRight(1.0f).space(2.0f);
        Cell<Label> alphaLabelCell = (Cell)this.alphaTable.add(EditorGlobals.localize("Alpha:"), "default", UiTheme.current().textSecondary).width(this.getColumnPrefWidth(0) - 4.0f).padRight(2.0f);
        alphaLabelCell.getActor().setAlignment(Align.right);
        this.alphaTable.add(this.previewalphaSlider).prefWidth(0.0f).padRight(0.0f).growX();
        this.alphaTable.add(this.holdPreviousButton).height(EditorGlobals.buttonHeight).space(3.0f);
        this.alphaTable.add(this.previewAdditiveButton).height(EditorGlobals.buttonHeight);
        this.add(this.alphaTable).height(0.0f).colspan(2).fill().row();
        this.addTrackRow();
        this.resetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                previewspeedSlider.setValue(100.0f);
            }
        });
        this.previewalphaSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                int trackIndex = trackButtonGroup.getCheckedIndex();
                if (trackIndex > 0) {
                    AnimationState entry = getAnimationState();
                    if (entry == null) {
                        return;
                    }
                    TrackEntry current = entry.getCurrent(trackIndex);
                    if (current != null) {
                        float alpha = previewalphaSlider.value / 100.0f;
                        current.alpha = alpha;
                        current.timelinesRotation.size = 0;
                    }
                }
                trackSettings.get(trackIndex).alpha = previewalphaSlider.value;
            }
        });
        this.previewmixSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                AnimationState state = getAnimationState();
                if (state != null) {
                    float defaultMix = previewmixSlider.value;
                    AnimationStateData animationStateData = state.animationStateData;
                    animationStateData.defaultMix = defaultMix;
                }
                trackSettings.get(trackButtonGroup.getCheckedIndex()).mixDuration = previewmixSlider.value;
            }
        });
        this.holdPreviousButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                trackSettings.get(trackButtonGroup.getCheckedIndex()).isHoldPrevious = holdPreviousButton.isChecked();
            }
        });
        this.repeatButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                trackSettings.get(trackButtonGroup.getCheckedIndex()).isLooping = repeatButton.isChecked();
            }
        });
        this.previewAdditiveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                trackSettings.get(trackButtonGroup.getCheckedIndex()).isAdditive = previewAdditiveButton.isChecked();
                updateAlphaRange();
            }
        });
        EventListener checkListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                int trackIndex = trackButtonGroup.getCheckedIndex();
                if (trackIndex == -1) {
                    return;
                }
                getSelectedTrackEntry();
                PreviewTrackSettings settings = trackSettings.get(trackIndex);
                boolean programmaticEvents = false;
                holdPreviousButton.setProgrammaticChangeEvents(programmaticEvents);
                holdPreviousButton.setChecked(settings.isHoldPrevious);
                programmaticEvents = true;
                holdPreviousButton.setProgrammaticChangeEvents(programmaticEvents);
                programmaticEvents = false;
                repeatButton.setProgrammaticChangeEvents(programmaticEvents);
                repeatButton.setChecked(settings.isLooping);
                programmaticEvents = true;
                repeatButton.setProgrammaticChangeEvents(programmaticEvents);
                programmaticEvents = false;
                previewAdditiveButton.setProgrammaticChangeEvents(programmaticEvents);
                previewAdditiveButton.setChecked(settings.isAdditive);
                programmaticEvents = true;
                previewAdditiveButton.setProgrammaticChangeEvents(programmaticEvents);
                previewmixSlider.setValue(settings.mixDuration);
                updateAlphaRange();
                previewalphaSlider.setValue(settings.alpha);
            }
        });
        PreviewTrackToggleListener toggleListener = new PreviewTrackToggleListener(this, Input.Buttons.RIGHT);
        this.trackButtonsTable.addListener(checkListener);
        this.trackButtonsTable.addListener(toggleListener);
    }

    public void playCurrentAnimation(SkeletonModel skeletonModel) {
        AnimationState animation = this.getAnimationState();
        if (animation == null) {
            return;
        }
        skeletonModel.animationState.clearTracks();
        this.trackSettings.first().isLooping = true;
        AnimationModel selectedAnimation = skeletonModel.getSelectedAnimation(true);
        if (selectedAnimation != null) {
            skeletonModel.animationState.setAnimation(0, selectedAnimation.animation, true);
            this.previewPanel.previewTrackControls.animationTree.setHierarchyModel(selectedAnimation);
        }
        this.trackButtonGroup.getButtons().first().setChecked(true);
        this.previewPanel.previewTrackControls.repeatButton.setChecked(true);
    }

     TrackEntry getSelectedTrackEntry() {
        int trackIndex = this.trackButtonGroup.getCheckedIndex();
        if (trackIndex == -1) {
            return null;
        }
        AnimationState current = this.getAnimationState();
        if (current == null) {
            return null;
        }
        TrackEntry trackEntry = current.getCurrent(trackIndex);
        if (trackEntry != null) {
            if (trackEntry.animation instanceof EditorAnimation) {
                this.animationTree.setHierarchyModel(((EditorAnimation)trackEntry.animation).animationModel);
                return trackEntry;
            }
        }
        this.animationTree.setHierarchyModel(null);
        return trackEntry;
    }

     void updateAlphaRange() {
        boolean isAdditive = this.previewAdditiveButton.isChecked();
        this.previewalphaSlider.clampToSliderMin = !isAdditive;
        this.previewalphaSlider.clampToSliderMax = !isAdditive;
        this.previewalphaSlider.minValue = isAdditive ? -1000.0f : 0.0f;
        this.previewalphaSlider.maxValue = isAdditive ? 1000.0f : 100.0f;
        if (isAdditive) {
            this.previewalphaSlider.slider.setSnapToValues(3.0f, new float[]{-100.0f, 0.0f, 100.0f});
        } else {
            this.previewalphaSlider.slider.setSnapToValues((float[])null, 0.0f);
        }
    }

     void playOnTrack(int trackIndex, EditorAnimation editorAnimation) {
        if (trackIndex == -1) {
            return;
        }
        AnimationState animationState = this.getAnimationState();
        if (animationState == null) {
            return;
        }
        AnimationModel animationModel = editorAnimation.animationModel;
        animationModel.rebuildAnimation();
        PreviewTrackSettings settings = this.trackSettings.get(trackIndex);
        TrackEntry currentEntry = animationState.getCurrent(trackIndex);
        TrackEntry trackEntry;
        if (currentEntry == null) {
            animationState.setEmptyAnimation(trackIndex, 0.0f);
            trackEntry = animationState.addAnimation(trackIndex, editorAnimation, settings.isLooping, 0.0f);
            float mixDuration = settings.mixDuration;
            trackEntry.mixDuration = mixDuration;
        } else {
            trackEntry = animationState.setAnimation(trackIndex, editorAnimation, settings.isLooping);
        }
        boolean isHoldPrevious = settings.isHoldPrevious;
        trackEntry.holdPrevious = isHoldPrevious;
        MixBlend mixBlend = settings.isAdditive ? MixBlend.add : MixBlend.replace;
        TrackEntry entry = trackEntry;
        if (mixBlend == null) {
            throw new IllegalArgumentException("mixBlend cannot be null.");
        }
        entry.mixBlend = mixBlend;
        float alpha;
        trackEntry.alpha = alpha = settings.alpha / 100.0f;
        animationModel.skeleton.previewTracks.add(animationModel);
        animationModel.skeleton.updateRuntimeSkeleton(false, false);
        EditorGlobals.ui.assetManager.update(1000);
        animationModel.skeleton.updateRuntimeSkeleton(false, false);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        Group group;
        for (group = this.getParent(); group != null; group = group.getParent()) {
            if (group.isVisible()) continue;
            return;
        }
        Array<SkeletonModel> skeletons = EditorGlobals.editor.getVisibleSkeletons();
        for (int j = skeletons.size - 1; j >= 0; --j) {
            if (!skeletons.get(j).animations.isEmpty()) continue;
            skeletons.removeIndex(j);
        }
        if (!skeletons.equals(this.skeletonSelectBox.getItems())) {
            this.skeletonSelectBox.setItems(skeletons);
        }
        this.skeletonCell.setActor(skeletons.size > 1 ? this.skeletonTable : null);
        Array<SkeletonModel> visibleSkeletons = EditorGlobals.editor.getVisibleSkeletons();
        if (visibleSkeletons.size == 1) {
            this.skeletonSelectBox.setSelected(visibleSkeletons.first());
        }
        SelectBox<SkeletonModel> selectedBox = this.skeletonSelectBox;
        SkeletonModel skeleton = selectedBox.getSelection().first();
        boolean hasNoSkeleton = skeleton == null;
        ButtonGroup<TextButton> target = this.trackButtonGroup;
        boolean isDisabled;
        for (TextButton textButton : target.getButtons()) {
            isDisabled = hasNoSkeleton;
            textButton.setDisabled(isDisabled);
        }
        isDisabled = hasNoSkeleton;
        this.repeatButton.setDisabled(isDisabled);
        isDisabled = hasNoSkeleton;
        this.holdPreviousButton.setDisabled(isDisabled);
        this.previewspeedSlider.setDisabled(hasNoSkeleton);
        isDisabled = hasNoSkeleton;
        this.resetButton.setDisabled(isDisabled);
        this.previewmixSlider.setDisabled(hasNoSkeleton);
        boolean isAlphaToggled = false;
        if (this.trackButtonGroup.getCheckedIndex() == 0) {
            if (!this.isAlphaHidden) {
                this.isAlphaHidden = true;
                isAlphaToggled = true;
            }
        } else if (this.isAlphaHidden) {
            this.isAlphaHidden = false;
            isAlphaToggled = true;
        }
        if (isAlphaToggled) {
            this.alphaTable.clearActions();
            float startHeight = this.alphaTable.getHeight();
            float endHeight = this.isAlphaHidden ? 0.0f : this.alphaTable.getPrefHeight();
            Cell<Table> cell = ((Table)this.alphaTable.getParent()).getCell(this.alphaTable);
            this.alphaTable.addAction(new TemporalAction(EditorGlobals.advancedPrefs.animations ? 0.3f : 0.1f) {
                @Override
                public void update(float percent) {
                    cell.height(Math.round(Interpolation.fade.apply(startHeight, endHeight, percent)));
                    alphaTable.invalidateHierarchy();
                }
            });
        }
        if (skeleton == null) {
            this.animationTree.setRootFolder(null);
        } else {
            this.getSelectedTrackEntry();
            if (this.animationTree.rootFolder != skeleton.animationsRoot) {
                if (this.lastSkeleton != null) {
                    this.lastSkeleton.expandedSkinFolders.clear();
                    this.animationTree.findExpandedValues(this.lastSkeleton.expandedSkinFolders);
                }
                this.animationTree.setRootFolder(skeleton.animationsRoot);
                this.animationTree.restoreExpandedValues(skeleton.expandedSkinFolders);
                this.lastSkeleton = skeleton;
            }
        }
    }

     AnimationState getAnimationState() {
        SkeletonModel skeletonModel = this.skeletonSelectBox.getSelection().first();
        if (skeletonModel == null) {
            return null;
        }
        return skeletonModel.animationState;
    }

    public int getTrackButtonCount() {
        return this.trackButtonsTable.getCells().size / 6 * 5;
    }

    public void rebuildTrackRows() {
        this.trackButtonsTable.clearChildren();
        while (this.getTrackButtonCount() < this.trackSettings.size) {
            this.addTrackRow();
        }
        if (this.trackButtonGroup.getCheckedIndex() == -1) {
            this.trackButtonGroup.getButtons().peek().setChecked(true);
        }
    }

    public void addTrackRow() {
        int trackCount = this.getTrackButtonCount();
        this.trackButtonsTable.row();
        if (trackCount == 0) {
            Cell<Label> element = this.trackButtonsTable.add(EditorGlobals.localize("Track:"), "default", UiTheme.current().textSecondary).width(this.getColumnPrefWidth(0) - 4.0f);
            element.getActor().setAlignment(Align.right);
        } else if (trackCount + 5 == this.trackSettings.size) {
            Cell<ImageButton> cell = this.trackButtonsTable.add(EditorGlobals.createImageButton("previewRemove", "hover")).right().height(EditorGlobals.buttonHeight);
            cell.getActor().addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent changeEvent, Actor actor) {
                    int firstTrack = getTrackButtonCount() - 5;
                    for (int j = 4; j >= 0; --j) {
                        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
                        for (int k = 0; k < skeletonCount; ++k) {
                            PreviewAnimationState previewState = EditorGlobals.editor.project.skeletons.get(k).animationState;
                            if (previewState.getCurrent(firstTrack + j) == null) continue;
                            previewState.setEmptyAnimation(firstTrack + j, 0.0f);
                        }
                        TextButton textButton = trackButtonGroup.getButtons().get(firstTrack + j);
                        textButton.remove();
                        trackButtonGroup.remove(textButton);
                        trackSettings.removeIndex(firstTrack + j);
                    }
                    rebuildTrackRows();
                }
            });
        } else {
            this.trackButtonsTable.add();
        }
        if (this.trackSettings.size > trackCount) {
            for (int j = 0; j < 5; ++j) {
                TextButton textButton = this.trackButtonGroup.getButtons().get(trackCount + j);
                textButton.setText("" + (trackCount + j));
                this.trackButtonsTable.add(textButton);
            }
        } else {
            for (int j = 0; j < 5; ++j) {
                TextButton textButton = new TextButton("" + this.trackSettings.size, EditorGlobals.skin, "toggle");
                this.trackButtonGroup.add(textButton);
                this.trackButtonsTable.add(textButton);
                this.trackSettings.add(new PreviewTrackSettings());
            }
        }
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        UiTheme theme = UiTheme.current();
        SkeletonModel skeleton = this.skeletonSelectBox.getSelection().first();
        if (skeleton != null) {
            int buttonCount = this.trackButtonGroup.getButtons().size;
            for (int j = 0; j < buttonCount; ++j) {
                TextButton textButton = this.trackButtonGroup.getButtons().get(j);
                TrackEntry current = skeleton.animationState.getCurrent(j);
                if (current == null || !(current.animation instanceof EditorAnimation)) {
                    textButton.getLabel().getColor().set(theme.textPrimary);
                    continue;
                }
                textButton.getLabel().getColor().set(theme.accentCyan);
            }
        } else {
            for (TextButton textButton : this.trackButtonGroup.getButtons()) {
                textButton.getLabel().getColor().set(theme.textPrimary);
            }
        }
        super.draw(gdxBatch, parentAlpha);
    }

    static final class PreviewTrackToggleListener extends ClickListener {
        private Array<EditorAnimation> removedAnimations;
        private PreviewTrackControls previewTrackControls;

        PreviewTrackToggleListener(PreviewTrackControls previewTrackControls, int button) {
            super(button);
            this.previewTrackControls = previewTrackControls;
            this.removedAnimations = new Array<>();
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            Event event = (Event)inputEvent;
            TextButton textButton = event.getTarget().firstAscendant(TextButton.class);
            int trackIndex = this.previewTrackControls.trackButtonGroup.getButtons().indexOf(textButton, true);
            if (trackIndex == -1) {
                return;
            }
            AnimationState animationState = this.previewTrackControls.getAnimationState();
            if (animationState == null) {
                return;
            }
            ButtonGroup<TextButton> current = this.previewTrackControls.trackButtonGroup;
            this.removedAnimations.setSize(current.getButtons().size);
            TrackEntry trackEntry = animationState.getCurrent(trackIndex);
            if (trackEntry != null) {
                if (trackEntry.animation instanceof EditorAnimation) {
                    this.removedAnimations.set(trackIndex, (EditorAnimation)trackEntry.animation);
                    animationState.setEmptyAnimation(trackIndex, this.previewTrackControls.trackSettings.get(trackIndex).mixDuration);
                    if (trackIndex != this.previewTrackControls.trackButtonGroup.getCheckedIndex()) return;
                    this.previewTrackControls.animationTree.setHierarchyModel(null);
                    return;
                }
            }
            if (this.removedAnimations.get(trackIndex) == null) return;
            if (trackIndex == this.previewTrackControls.trackButtonGroup.getCheckedIndex()) {
                this.previewTrackControls.animationTree.setHierarchyModel(this.removedAnimations.get(trackIndex).animationModel);
            }
            this.previewTrackControls.playOnTrack(trackIndex, this.removedAnimations.get(trackIndex));
            this.removedAnimations.set(trackIndex, null);
        }
    }
}
