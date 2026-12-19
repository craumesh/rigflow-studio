package com.ownProject.rigflow.editor.ui.statusbar;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.ui.theme.UiExtensionRegistry;
import com.ownProject.rigflow.editor.ui.theme.UiExtensionRegistry.SlotItem;
import com.ownProject.rigflow.editor.ui.theme.UiExtensionRegistry.StatusBarSlot;
import com.ownProject.rigflow.editor.ui.theme.UiMetrics;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.toolbar.MainToolbar;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.viewport.ViewportTopBar;
import com.ownProject.rigflow.editor.viewport.ViewportZoomPanel;

/**
 * Integrated 26px full-width bottom status bar.
 * Displays selection readout, active tool and coordinate space, zoom slider + percentage + fit + rulers controls,
 * and extensible {@link UiExtensionRegistry.StatusBarSlot} regions.
 */
public final class StatusBarPanel extends Table {
    private final ViewportTopBar topBar;
    private final Label selectionMetaLabel;
    private final Label toolAxisLabel;
    private final TextButton axisPillButton;
    private final Table leftExtensionSlot;
    private final Table centerExtensionSlot;
    private final Table rightExtensionSlot;
    private final Table zoomControlsContainer;
    private final Label fpsLabel;

    private TextButton zoomPercentButton;
    private ViewportZoomPanel zoomPanel;
    private Button rulersButton;
    private int lastZoomPercent = -1;
    private long lastFpsSampleTime;

    public StatusBarPanel(ViewportTopBar topBar) {
        super(EditorGlobals.skin);
        this.topBar = topBar;
        this.setBackground(UiStyleNames.BG_STATUSBAR);
        this.setTouchable(Touchable.enabled);
        this.pad(0.0f, 10.0f, 0.0f, 10.0f);

        this.selectionMetaLabel = new Label(EditorGlobals.localize("Ready"), EditorGlobals.skin, UiStyleNames.LABEL_MUTED);
        this.selectionMetaLabel.setTouchable(Touchable.disabled);

        this.toolAxisLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MUTED);
        this.toolAxisLabel.setTouchable(Touchable.disabled);

        this.axisPillButton = new TextButton(EditorGlobals.localize("Local"), EditorGlobals.skin, UiStyleNames.BTN_GHOST);
        this.axisPillButton.pad(1.0f, 7.0f, 1.0f, 7.0f);
        this.axisPillButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.axisPillButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                cycleAxisSpace();
            }
        });
        new EditorTooltip(this.axisPillButton, EditorGlobals.localizeTooltip("Show values relative to the local axis"));

        this.fpsLabel = new Label("", EditorGlobals.skin, UiStyleNames.LABEL_MUTED);
        this.fpsLabel.setVisible(false);

        this.leftExtensionSlot = new Table();
        this.leftExtensionSlot.setTouchable(Touchable.childrenOnly);
        this.centerExtensionSlot = new Table();
        this.centerExtensionSlot.setTouchable(Touchable.childrenOnly);
        this.rightExtensionSlot = new Table();
        this.rightExtensionSlot.setTouchable(Touchable.childrenOnly);
        this.zoomControlsContainer = new Table();
        this.zoomControlsContainer.setTouchable(Touchable.childrenOnly);

        Table selectionGroup = new Table();
        selectionGroup.setTouchable(Touchable.enabled);
        selectionGroup.add(topBar.statusLabel).padRight(8.0f);
        selectionGroup.add(this.selectionMetaLabel);
        selectionGroup.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (this.getTapCount() == 2 && EditorGlobals.advancedPrefs.doubleClick) {
                    EditorGlobals.tree.selectOnly(null);
                    EditorGlobals.editor.hotkeyManager.executeAction("Rename");
                }
            }
        });

        Table leftZone = new Table();
        leftZone.setTouchable(Touchable.childrenOnly);
        leftZone.add(selectionGroup).left();
        leftZone.add(this.leftExtensionSlot).padLeft(8.0f);
        leftZone.add().expandX().minWidth(0.0f);

        Table centerZone = new Table();
        centerZone.setTouchable(Touchable.childrenOnly);
        centerZone.add(this.toolAxisLabel);
        centerZone.add(this.centerExtensionSlot).padLeft(8.0f);

        Table rightZone = new Table();
        rightZone.setTouchable(Touchable.childrenOnly);
        rightZone.add().expandX().minWidth(0.0f);
        rightZone.add(this.rightExtensionSlot).padRight(6.0f);
        rightZone.add(this.axisPillButton).height(20.0f);
        rightZone.add(this.verticalDivider()).size(1.0f, 12.0f).padLeft(6.0f).padRight(6.0f);
        rightZone.add(this.zoomControlsContainer);
        rightZone.add(this.fpsLabel).padLeft(8.0f);

        this.add(leftZone).expandX().fillX().minWidth(0.0f).growY().left();
        this.add(centerZone).growY().center().padLeft(10.0f).padRight(10.0f);
        this.add(rightZone).expandX().fillX().minWidth(0.0f).growY().right();

        this.rebuildExtensions();
        this.refreshToolAndAxis();
    }

    public static String formatZoomPercent(float cameraZoom) {
        float safeZoom = Math.max(0.01f, cameraZoom);
        return Math.round(100.0f / safeZoom) + "%";
    }

    public void attachZoomControls(ViewportZoomPanel zoomPanel, Button rulersButton) {
        this.zoomPanel = zoomPanel;
        this.rulersButton = rulersButton;
        this.zoomControlsContainer.clearChildren();

        if (zoomPanel != null) {
            zoomPanel.table.clearChildren();
            this.zoomPercentButton = new TextButton(formatZoomPercent(zoomPanel.targetZoom), EditorGlobals.skin, UiStyleNames.BTN_GHOST);
            this.zoomPercentButton.pad(1.0f, 5.0f, 1.0f, 5.0f);
            this.zoomPercentButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
            this.zoomPercentButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    if (StatusBarPanel.this.zoomPanel != null) {
                        StatusBarPanel.this.zoomPanel.zoomResetButton.toggle();
                    }
                }
            });
            new EditorTooltip(this.zoomPercentButton, EditorGlobals.localizeTooltip("Zoom to 100%"), "Zoom To 100%");

            this.zoomControlsContainer.add(zoomPanel.editorZoomSlider).width(72.0f).height(18.0f).padRight(4.0f);
            this.zoomControlsContainer.add(this.zoomPercentButton).height(20.0f).minWidth(38.0f).padRight(2.0f);
            this.zoomControlsContainer.add(zoomPanel.zoomResetButton).size(22.0f, 20.0f).padRight(1.0f);
            this.zoomControlsContainer.add(zoomPanel.zoomFitButton).size(22.0f, 20.0f);
            this.lastZoomPercent = -1;
        }

        if (rulersButton != null) {
            if (rulersButton instanceof ImageButton) {
                ImageButton imgBtn = (ImageButton)rulersButton;
                ImageButtonStyle style = new ImageButtonStyle(imgBtn.getStyle());
                style.checked = EditorGlobals.skin.getDrawable("button-ghost-checked");
                imgBtn.setStyle(style);
            }
            this.zoomControlsContainer.add(this.verticalDivider()).size(1.0f, 12.0f).padLeft(5.0f).padRight(5.0f);
            this.zoomControlsContainer.add(rulersButton).size(22.0f, 20.0f);
        }
        this.invalidateHierarchy();
    }

    public void updateSelectionContext(Object activeTarget, Object hoveredTarget) {
        String label = this.topBar.statusLabel.getText().toString();
        if (label.isEmpty()) {
            this.selectionMetaLabel.setText(EditorGlobals.localize("Ready"));
            return;
        }
        Object target = hoveredTarget != null && hoveredTarget != activeTarget ? hoveredTarget : activeTarget;
        if (target instanceof BoneModel) {
            BoneModel bone = (BoneModel)target;
            String meta = EditorGlobals.localize("Bone");
            if (bone.parent != null) {
                meta = meta + "  ·  " + bone.parent.name;
            }
            this.selectionMetaLabel.setText(meta);
        } else if (target instanceof AttachmentModel) {
            AttachmentModel att = (AttachmentModel)target;
            this.selectionMetaLabel.setText(att.slot != null ? att.slot.name : "");
        } else {
            this.selectionMetaLabel.setText("");
        }
    }

    public void refreshToolAndAxis() {
        String toolName = this.resolveActiveToolLabel();
        String axisName = this.resolveAxisLabel();
        this.toolAxisLabel.setText(toolName.isEmpty() ? axisName : toolName + "  ·  " + axisName);
        this.axisPillButton.setText(axisName);
    }

    public void rebuildExtensions() {
        populateExtensionSlot(this.leftExtensionSlot, StatusBarSlot.LEFT, 4.0f);
        populateExtensionSlot(this.centerExtensionSlot, StatusBarSlot.CENTER, 4.0f);
        populateExtensionSlot(this.rightExtensionSlot, StatusBarSlot.RIGHT, 4.0f);
    }

    private static void populateExtensionSlot(Table target, StatusBarSlot slot, float spacing) {
        target.clearChildren();
        for (SlotItem<StatusBarSlot> item : UiExtensionRegistry.getStatusBarItems(slot)) {
            Actor widget = item.factory.get();
            if (widget != null) {
                target.add(widget).padLeft(spacing).padRight(spacing);
            }
        }
    }

    private void cycleAxisSpace() {
        MainToolbar toolbar = this.topBar.toolbar;
        if (toolbar == null) {
            return;
        }
        AxisSpace space = EditorGlobals.prefs.axisType;
        if (space == AxisSpace.local) {
            toolbar.parentButton.setChecked(true);
        } else if (space == AxisSpace.parent) {
            toolbar.worldButton.setChecked(true);
        } else {
            toolbar.localButton.setChecked(true);
        }
    }

    private String resolveActiveToolLabel() {
        MainToolbar toolbar = this.topBar.toolbar;
        if (toolbar == null) {
            return "";
        }
        if (toolbar.rotateButton.isChecked()) return EditorGlobals.localize("Rotate");
        if (toolbar.translateButton.isChecked()) return EditorGlobals.localize("Translate");
        if (toolbar.scaleButton.isChecked()) return EditorGlobals.localize("Scale");
        if (toolbar.shearButton.isChecked()) return EditorGlobals.localize("Shear");
        if (toolbar.poseButton.isChecked()) return EditorGlobals.localize("Pose");
        if (toolbar.createButton.isChecked()) return EditorGlobals.localize("Create");
        if (toolbar.weightsButton.isChecked()) return EditorGlobals.localize("Weights");
        return "";
    }

    private String resolveAxisLabel() {
        AxisSpace space = EditorGlobals.prefs.axisType;
        if (space == AxisSpace.parent) return EditorGlobals.localize("Parent");
        if (space == AxisSpace.world) return EditorGlobals.localize("World");
        return EditorGlobals.localize("Local");
    }

    private ImageWidget verticalDivider() {
        return new ImageWidget(EditorGlobals.skin.newDrawable("white", UiTheme.current().borderDefault));
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (this.zoomPanel != null && this.zoomPercentButton != null && this.zoomPanel.orthographicCamera != null) {
            int pct = Math.round(100.0f / Math.max(0.01f, this.zoomPanel.orthographicCamera.zoom));
            if (pct != this.lastZoomPercent) {
                this.lastZoomPercent = pct;
                this.zoomPercentButton.setText(pct + "%");
            }
        }
        if (this.rulersButton != null && this.rulersButton.isChecked() != EditorGlobals.prefs.rulers) {
            this.rulersButton.setProgrammaticChangeEvents(false);
            this.rulersButton.setChecked(EditorGlobals.prefs.rulers);
            this.rulersButton.setProgrammaticChangeEvents(true);
        }
        boolean showFps = EditorGlobals.advancedPrefs.showFPS;
        if (this.fpsLabel.isVisible() != showFps) {
            this.fpsLabel.setVisible(showFps);
        }
        if (showFps) {
            long now = System.currentTimeMillis();
            if (now - this.lastFpsSampleTime >= 500L) {
                this.lastFpsSampleTime = now;
                this.fpsLabel.setText(Gdx.graphics.getFramesPerSecond() + " FPS");
            }
        }
    }

    @Override
    public float getPrefHeight() {
        return UiMetrics.STATUS_BAR_HEIGHT;
    }
}
