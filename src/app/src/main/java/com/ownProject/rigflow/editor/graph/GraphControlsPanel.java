package com.ownProject.rigflow.editor.graph;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.GraphPreset;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.TimelineModeSwitch;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import com.ownProject.rigflow.editor.ui.studio.StudioEvent;
import com.ownProject.rigflow.editor.ui.studio.StudioEventBus;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class GraphControlsPanel extends Table {
    public GraphCanvas graphCanvas;
    ImageButton curveLinearButton;
    ImageButton curveBezierButton;
    ImageButton curveSteppedButton;
    ImageTextButton matchButton;
    private AnimationKey selectedKey;
    public List<GraphPreset> presetsList;
    private ImageButton plusButton;
    ImageButton minusButton;
    Cell presetsCell;
    Table buttonsTable;
    private ImageTextButton presetsButton;
    private Label curveLabel;
    private float widePrefWidth;
    private boolean wideLayout = true;

    public GraphControlsPanel() {
        this.graphCanvas = new GraphCanvas() {
            @Override
            public void draw(Batch gdxBatch, float delta) {
                super.draw(gdxBatch, delta);
                GraphPreset graphPreset = presetsList.getSelection().first();
                if (graphPreset != null && this.dragKey != null) {
                    UndoManager.record(graphPreset);
                    UndoManager.record(graphPreset.curve);
                    saveCurveToPreset(graphPreset);
                }
            }

            @Override
            protected void onDragEnd() {
                EditorGlobals.prefs.save();
                publishKeySelectionEvent();
            }
        };
        this.curveLinearButton = new ImageButton(EditorGlobals.skin, "curveLinear");
        this.curveLinearButton.setChecked(true);
        this.curveBezierButton = new ImageButton(EditorGlobals.skin, "curveBezier");
        this.curveSteppedButton = new ImageButton(EditorGlobals.skin, "curveStepped");
        new EditorTooltip(this.curveLinearButton, EditorGlobals.localizeTooltip("Linear Curve"));
        new EditorTooltip(this.curveBezierButton, EditorGlobals.localizeTooltip("Bezier Curve"));
        new EditorTooltip(this.curveSteppedButton, EditorGlobals.localizeTooltip("Stepped Curve"));
        new EditorButtonGroup(this.curveLinearButton, this.curveBezierButton, this.curveSteppedButton);
        this.matchButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Match"), "match", UiStyleNames.BTN_GHOST);
        this.matchButton.setChecked(true);
        this.curveLinearButton.getImageCell().size(16.0f).padTop(2.0f);
        this.curveBezierButton.getImageCell().size(16.0f).padTop(2.0f);
        this.curveSteppedButton.getImageCell().size(16.0f).padTop(2.0f);
        Table curveTable = new Table();
        this.curveLabel = new Label(EditorGlobals.localize("Curve") + ":", EditorGlobals.skin);
        this.curveLabel.setColor(UiTheme.current().textSecondary);
        curveTable.add(this.curveLabel).pad(0.0f, 2.0f, 3.0f, 4.0f);
        curveTable.left().defaults().size(26.0f, EditorGlobals.buttonHeight).spaceRight(2.0f);
        curveTable.add(this.curveLinearButton);
        curveTable.add(this.curveBezierButton);
        curveTable.add(this.curveSteppedButton);
        this.presetsButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Presets"), "graphPresets", UiStyleNames.BTN_GHOST);
        Table table = new Table();
        table.add(TimelineModeSwitch.create(true)).height(22.0f).padRight(2.0f);
        table.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).pad(2.0f, 4.0f, 2.0f, 4.0f).width(1.0f).fillY();
        table.add(curveTable);
        table.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).pad(3.0f, 6.0f, 3.0f, 6.0f).width(1.0f).fillY();
        table.add(this.matchButton);
        table.add(this.presetsButton).expandX().right().spaceLeft(4.0f);
        this.presetsList = new List<>(EditorGlobals.skin);
        this.presetsList.getSelection().setRequired(false);
        this.presetsList.getSelection().setToggle(true);
        this.presetsList.setItems(EditorGlobals.prefs.graphPresets);
        EditorScrollPane presetsScrollPane = new EditorScrollPane(new Container<>(this.presetsList).padRight(5.0f).fill(), "list");
        presetsScrollPane.setFlickScroll(false);
        presetsScrollPane.setScrollingDisabled(true, false);
        presetsScrollPane.reserveScrollBarWidth = true;
        this.plusButton = new ImageButton(EditorGlobals.skin, "plus");
        this.minusButton = new ImageButton(EditorGlobals.skin, "minus");
        this.minusButton.setDisabled(true);
        this.buttonsTable = new Table(EditorGlobals.skin);
        this.buttonsTable.padLeft(6.0f).defaults().space(5.0f);
        this.buttonsTable.add(presetsScrollPane).expand().fill().colspan(2).minWidth(Value.prefWidth).row();
        this.buttonsTable.defaults().size(EditorGlobals.buttonHeight);
        this.buttonsTable.add(this.plusButton).right();
        this.buttonsTable.add(this.minusButton).left();
        Table groupTable = new Table();
        groupTable.pad(2.0f, 2.0f, 2.0f, 2.0f);
        groupTable.add(table).fillX().colspan(2).space(5.0f);
        groupTable.row();
        groupTable.add(this.graphCanvas).fill().expand().minSize(120.0f, 85.0f);
        this.presetsCell = groupTable.add().fill();
        this.setClip(true);
        this.top().left().background(EditorGlobals.skin.getDrawable("bg-paneContent")).pad(6.0f);
        this.add(groupTable).fill().expand();
        this.pack();
        this.widePrefWidth = this.getPrefWidth();
        new EditorTooltip(this.matchButton, EditorGlobals.localizeTooltip("All selected keys are modified at the same time"));
        this.curveLinearButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                UndoManager.beginGroup();
                graphCanvas.zoomDelay = 0.0f;
                Array.ArrayIterator<AnimationKey> graphPreset = graphCanvas.selectedKeys.iterator();
                while (graphPreset.hasNext()) {
                    AnimationKey animationKey = graphPreset.next();
                    UndoManager.record(animationKey);
                    animationKey.curveType = CurveType.linear;
                    EditorGlobals.editor.updateSkeleton(animationKey.timeline.timelineGroup.animation.skeleton);
                    if (!matchButton.isChecked()) {
                        break;
                    }
                }
                GraphPreset selected = presetsList.getSelected();
                if (selected != null) {
                    UndoManager.record(selected);
                    selected.type = CurveType.linear;
                }
                publishKeySelectionEvent();
            }
        });
        this.curveBezierButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                boolean resetHandles = true;
                for (AnimationKey animationKey : graphCanvas.selectedKeys) {
                    if (animationKey.curveType != CurveType.curve) {
                        resetHandles = false;
                        break;
                    }
                }
                UndoManager.beginGroup();
                graphCanvas.zoomDelay = 0.0f;
                for (AnimationKey animationKey : graphCanvas.selectedKeys) {
                    UndoManager.record(animationKey);
                    animationKey.curveType = CurveType.curve;
                    if (resetHandles) {
                        animationKey.cx1 = 0.25f;
                        animationKey.cy1 = 0.0f;
                        animationKey.cx2 = 0.75f;
                        animationKey.cy2 = 1.0f;
                    }
                    EditorGlobals.editor.updateSkeleton(animationKey.timeline.timelineGroup.animation.skeleton);
                    if (!matchButton.isChecked()) {
                        break;
                    }
                }
                GraphPreset selected = presetsList.getSelected();
                if (selected != null) {
                    UndoManager.record(selected);
                    UndoManager.record(selected.curve);
                    selected.type = CurveType.curve;
                    graphCanvas.selectedKeys.first().getCurve(selected.curve);
                }
                publishKeySelectionEvent();
            }
        });
        this.curveSteppedButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                UndoManager.beginGroup();
                graphCanvas.zoomDelay = 0.0f;
                for (AnimationKey animationKey : graphCanvas.selectedKeys) {
                    UndoManager.record(animationKey);
                    animationKey.curveType = CurveType.stepped;
                    EditorGlobals.editor.updateSkeleton(animationKey.timeline.timelineGroup.animation.skeleton);
                    if (!matchButton.isChecked()) {
                        break;
                    }
                }
                GraphPreset selected = presetsList.getSelected();
                if (selected != null) {
                    UndoManager.record(selected);
                    selected.type = CurveType.stepped;
                }
                publishKeySelectionEvent();
            }
        });
        this.presetsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                presetsCell.setActor(buttonsTable.hasParent() ? null : buttonsTable);
            }
        });
        this.plusButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                presetsList.getSelection().clear();
                new NameInputDialog(EditorGlobals.localize("Add Graph Preset"), EditorGlobals.localize("Enter a name for the new graph preset:"), null) {
                    @Override
                    public void onResult(Object result) {
                        if (!((Boolean)result)) {
                            return;
                        }
                        String name = this.textField.getText().trim();
                        if (name.equalsIgnoreCase("Default")) {
                            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name reserved"), EditorGlobals.localize("The preset name \"Default\" is reserved.\nPlease enter a different name."), this);
                            return;
                        }
                        super.onResult(result);
                    }

                    @Override
                    public void applyName(String name) {
                        GraphPreset preset = new GraphPreset();
                        preset.name = name;
                        GraphControlsPanel.this.saveCurveToPreset(preset);
                        UndoManager.beginAndRecord(EditorGlobals.prefs.graphPresets);
                        EditorGlobals.prefs.graphPresets.add(preset);
                        EditorGlobals.prefs.graphPresets.sort();
                        GraphControlsPanel.this.presetsList.setItems(EditorGlobals.prefs.graphPresets);
                        EditorGlobals.prefs.save();
                        GraphControlsPanel.this.presetsList.setSelected(preset);
                    }
                }.show(EditorGlobals.stage);
            }
        });
        this.minusButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(EditorGlobals.prefs.graphPresets);
                EditorGlobals.prefs.graphPresets.removeValue(presetsList.getSelection().first(), true);
                presetsList.setItems(EditorGlobals.prefs.graphPresets);
                EditorGlobals.prefs.save();
            }
        });
        this.presetsList.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                GraphPreset graphPreset = presetsList.getSelection().first();
                minusButton.setDisabled(false);
                if (graphPreset == null || graphPreset.name.equals("Default")) {
                    minusButton.setDisabled(true);
                    if (graphPreset == null) {
                        return;
                    }
                }
                if (graphPreset.type == CurveType.linear) {
                    curveLinearButton.setChecked(true);
                } else if (graphPreset.type == CurveType.curve) {
                    curveBezierButton.setChecked(true);
                } else {
                    curveSteppedButton.setChecked(true);
                }
                UndoManager.beginGroup();
                graphCanvas.zoomDelay = 0.0f;
                for (AnimationKey key : graphCanvas.selectedKeys) {
                    UndoManager.record(key);
                    key.curveType = graphPreset.type;
                    if (graphPreset.type == CurveType.curve) {
                        key.setCurve(graphPreset.curve);
                    }
                    EditorGlobals.editor.updateSkeleton(key.timeline.timelineGroup.animation.skeleton);
                    if (!matchButton.isChecked()) {
                        break;
                    }
                }
            }
        });
        this.presetsList.addListener(new ClickListener() {
            private int lastClickedIndex;

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (!EditorGlobals.advancedPrefs.doubleClick) {
                    return;
                }
                List<GraphPreset> list = presetsList;
                int clickedIndex = (int)((presetsList.getHeight() - y) / list.getItemHeight());
                list = presetsList;
                if (clickedIndex >= list.getItems().size) {
                    list = presetsList;
                    clickedIndex = list.getItems().size - 1;
                }
                if (this.getTapCount() % 2 != 0) {
                    this.lastClickedIndex = clickedIndex;
                    return;
                }
                if (this.lastClickedIndex != clickedIndex) {
                    return;
                }
                list = presetsList;
                GraphPreset preset = list.getItems().get(clickedIndex);
                if (preset == null) {
                    return;
                }
                if (preset.name.equals("Default")) {
                    return;
                }
                new NameInputDialog(EditorGlobals.localize("Rename Graph Preset"), EditorGlobals.localize("Enter a new name for the graph preset:"), preset) {
                    @Override
                    public void onResult(Object result) {
                        if (!((Boolean)result)) {
                            return;
                        }
                        String name = this.textField.getText().trim();
                        if (name.equalsIgnoreCase("Default")) {
                            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name reserved"), EditorGlobals.localize("The preset name \"Default\" is reserved.\nPlease enter a different name."), this);
                            return;
                        }
                        super.onResult(result);
                    }

                    @Override
                    public void applyName(String name) {
                        GraphControlsPanel.this.presetsList.getPrefWidth();
                        preset.name = name;
                        EditorGlobals.prefs.graphPresets.sort();
                        GraphControlsPanel.this.presetsList.setItems(EditorGlobals.prefs.graphPresets);
                        EditorGlobals.prefs.save();
                    }
                }.show(EditorGlobals.stage);
            }
        });
    }

    @Override
    public void layout() {
        super.layout();
        boolean isWide = this.getWidth() > this.widePrefWidth;
        if (isWide == this.wideLayout) {
            return;
        }
        this.wideLayout = isWide;
        if (isWide) {
            this.presetsButton.setText(EditorGlobals.localize("Presets"));
            this.matchButton.setText(EditorGlobals.localize("Match"));
            this.curveLabel.setText(EditorGlobals.localize("Curve") + ":");
            ((Table)this.curveLabel.getParent()).getCell(this.curveLabel).pad(0.0f, 2.0f, 3.0f, 4.0f);
        } else {
            this.matchButton.setText("");
            this.presetsButton.setText("");
            this.curveLabel.setText("");
            ((Table)this.curveLabel.getParent()).getCell(this.curveLabel).pad(0.0f, 0.0f, 3.0f, 0.0f);
        }
        this.applyButtonPadding(this.presetsButton, isWide);
        this.applyButtonPadding(this.matchButton, isWide);
    }

    private void applyButtonPadding(Button button, boolean isWide) {
        button.padLeft(EditorGlobals.buttonPadding);
        button.padRight(isWide ? EditorGlobals.buttonPadding : 3.0f);
    }

     void saveCurveToPreset(GraphPreset preset) {
        if (this.curveLinearButton.isChecked()) {
            preset.type = CurveType.linear;
        } else if (this.curveBezierButton.isChecked()) {
            preset.type = CurveType.curve;
            this.graphCanvas.selectedKeys.first().getCurve(preset.curve);
        } else if (this.curveSteppedButton.isChecked()) {
            preset.type = CurveType.stepped;
        }
    }

    public void clearKeys() {
        this.selectedKey = this.graphCanvas.selectedKeys.notEmpty() ? this.graphCanvas.selectedKeys.first() : null;
        this.graphCanvas.zoomDelay = 0.0f;
        this.graphCanvas.selectedKeys.clear();
        boolean state = true;
        this.curveLinearButton.setDisabled(state);
        state = true;
        this.curveBezierButton.setDisabled(state);
        state = true;
        this.curveSteppedButton.setDisabled(state);
        state = true;
        this.matchButton.setDisabled(state);
        List<GraphPreset> list = this.presetsList;
        list.getSelection().clear();
        state = true;
        list.getSelection().setDisabled(state);
        state = true;
        this.plusButton.setDisabled(state);
        state = true;
        this.minusButton.setDisabled(state);
        this.publishKeySelectionEvent();
    }

    public void addKey(AnimationKey animationKey) {
        ArraySelection<GraphPreset> selection = this.presetsList.getSelection();
        boolean state;
        if (selection.isDisabled()) {
            this.presetsList.setItems(EditorGlobals.prefs.graphPresets);
            List<GraphPreset> presetsList = this.presetsList;
            state = false;
            presetsList.getSelection().setDisabled(state);
            state = false;
            this.plusButton.setDisabled(state);
        }
        state = false;
        this.curveLinearButton.setDisabled(state);
        state = false;
        this.curveBezierButton.setDisabled(state);
        state = false;
        this.curveSteppedButton.setDisabled(state);
        if (this.graphCanvas.selectedKeys.isEmpty() || this.selectedKey == animationKey) {
            this.curveLinearButton.setChecked(animationKey.curveType == CurveType.linear);
            this.curveBezierButton.setChecked(animationKey.curveType == CurveType.curve);
            this.curveSteppedButton.setChecked(animationKey.curveType == CurveType.stepped);
        }
        if (this.selectedKey == animationKey) {
            this.graphCanvas.selectedKeys.insert(0, animationKey);
        } else {
            this.graphCanvas.selectedKeys.add(animationKey);
        }
        state = this.graphCanvas.selectedKeys.size <= 1;
        this.matchButton.setDisabled(state);
        this.publishKeySelectionEvent();
    }

    public AnimationKey getPrimarySelectedKey() {
        return this.graphCanvas.selectedKeys.notEmpty() ? this.graphCanvas.selectedKeys.first() : null;
    }

    public int getSelectedKeyCount() {
        return this.graphCanvas.selectedKeys.size;
    }

    public void applyEasingPreset(EasingPreset preset) {
        if (preset == null || this.graphCanvas.selectedKeys.isEmpty()) {
            return;
        }
        UndoManager.beginGroup();
        this.graphCanvas.zoomDelay = 0.0f;
        for (AnimationKey key : this.graphCanvas.selectedKeys) {
            UndoManager.record(key);
            key.curveType = preset.curveType;
            if (preset.curveType == CurveType.curve) {
                key.cx1 = preset.cx1;
                key.cy1 = preset.cy1;
                key.cx2 = preset.cx2;
                key.cy2 = preset.cy2;
            }
            if (key.timeline != null && key.timeline.timelineGroup != null
                    && key.timeline.timelineGroup.animation != null
                    && key.timeline.timelineGroup.animation.skeleton != null
                    && EditorGlobals.editor != null) {
                EditorGlobals.editor.updateSkeleton(key.timeline.timelineGroup.animation.skeleton);
            }
            if (!this.matchButton.isChecked()) {
                break;
            }
        }
        this.curveLinearButton.setChecked(preset.curveType == CurveType.linear);
        this.curveBezierButton.setChecked(preset.curveType == CurveType.curve);
        this.curveSteppedButton.setChecked(preset.curveType == CurveType.stepped);
        this.publishKeySelectionEvent();
    }

    private void publishKeySelectionEvent() {
        AnimationKey key = this.getPrimarySelectedKey();
        if (key == null) {
            StudioEventBus.publish(new StudioEvent.KeySelectionChanged(0, CurveType.linear, 0.25f, 0.0f, 0.75f, 1.0f));
        } else {
            StudioEventBus.publish(new StudioEvent.KeySelectionChanged(
                    this.graphCanvas.selectedKeys.size, key.curveType, key.cx1, key.cy1, key.cx2, key.cy2));
        }
    }
}

