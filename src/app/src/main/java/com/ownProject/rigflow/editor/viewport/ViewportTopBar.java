package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.ParallelAction;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.ToolbarPosition;
import com.ownProject.rigflow.editor.ToolbarTextMode;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DopesheetKeyCanvas;
import com.ownProject.rigflow.editor.i18n.FontMetricsCache;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.ui.dialog.FloatingDialog;
import com.ownProject.rigflow.editor.ui.pane.EditorPaneContent;
import com.ownProject.rigflow.editor.ui.theme.UiMetrics;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.titlebar.ModeSwitchButton;
import com.ownProject.rigflow.editor.ui.toolbar.MainToolbar;
import com.ownProject.rigflow.editor.ui.toolbar.ToolRailPanel;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.tooltip.StatusToastGroup;
import com.ownProject.rigflow.editor.ui.tooltip.StatusToastHoldDelayAction;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ViewportTopBar extends Table implements EditorPaneContent {
    private static final Color rulerBackgroundColor = new Color(UiTheme.OBSIDIAN.viewport.rulerBackground);
    private static final Color rulerBorderColor = new Color(UiTheme.OBSIDIAN.viewport.rulerBorder);
    private static final Color rulerTickColor = new Color(UiTheme.OBSIDIAN.viewport.rulerTick);
    private static final Color rulerTextColor = new Color(UiTheme.OBSIDIAN.viewport.rulerText);
    public ViewportZoomPanel viewportZoomPanel;
    public Button rulersButton;
    public Stack stack;
    public Stack viewportStack;
    public MainToolbar toolbar;
    private Vector2 toolbarStagePos = new Vector2();
    private boolean hudPositionInitialized;
    public float bottomOffsetY;
    public ImageTextButton setupButton;
    Table selectionTitleTable;
    public Label selectionTitleLabel;
    public Label statusLabel;
    public WidgetGroup toastGroup;
    private WidgetGroup overlayGroup;
    private String lastToastText;
    private long lastToastTime;
    private float rulerWidth = 23.0f;
    private float rulerHeight = this.rulerWidth + 1.0f;
    private float currentRulerWidth;
    private float currentRulerHeight;

    public ViewportTopBar() {
        this.setTouchable(Touchable.childrenOnly);
        if (FontMetricsCache.smallFontSize == 11) {
            this.rulerWidth -= 2.0f;
            this.rulerHeight -= 2.0f;
        } else if (FontMetricsCache.smallFontSize == 15) {
            this.rulerWidth += 2.0f;
            this.rulerHeight += 2.0f;
        }
        this.stack = new Stack();
        this.viewportStack = new Stack();
        this.toolbar = new MainToolbar(this);
        this.setupButton = new ModeSwitchButton();
        this.setupButton.setName("setupmode");
        this.setupButton.pack();
        this.selectionTitleLabel = new Label("", EditorGlobals.skin, "title", "white");
        this.selectionTitleLabel.setTouchable(Touchable.disabled);
        this.statusLabel = new Label("", EditorGlobals.skin);
        this.statusLabel.setTouchable(Touchable.disabled);
        this.toastGroup = new StatusToastGroup();
        this.toastGroup.setTouchable(Touchable.childrenOnly);
        this.overlayGroup = new WidgetGroup();
        this.overlayGroup.setTouchable(Touchable.disabled);

        this.rulersButton = EditorGlobals.createImageButton("rulers", UiStyleNames.BTN_GHOST);
        this.rulersButton.pad(0.0f);
        this.rulersButton.setProgrammaticChangeEvents(false);
        this.rulersButton.setChecked(EditorGlobals.prefs.rulers);
        this.rulersButton.setProgrammaticChangeEvents(true);
        new EditorTooltip(this.rulersButton, EditorGlobals.localizeTooltip("Toggle rulers"), "Rulers");
        new EditorTooltip(this.setupButton, EditorGlobals.localizeTooltip("Toggle setup/animate mode"), "Setup/Animate Mode");

        Actor overlayContainer = new Container(this.overlayGroup);
        this.viewportStack.addActor(overlayContainer);
        EditorGlobals.stage.addActor(this.toastGroup);
        this.selectionTitleTable = new Table();
        Actor titleContainer = new Container(this.selectionTitleTable).top();
        this.viewportStack.addActor(titleContainer);
        this.selectionTitleTable.add(this.selectionTitleLabel).top().padTop(20.0f);

        this.setupButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.setupButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (EditorGlobals.ui.rootOverlayTable.getActions().size != 0) {
                    changeEvent.cancel();
                    return;
                }
                if (setupButton.isChecked()) {
                    EditorGlobals.ui.enterAnimateMode();
                } else {
                    EditorGlobals.ui.enterSetupMode();
                }
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.rulersButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.rulers = !EditorGlobals.prefs.rulers;
                EditorGlobals.prefs.save();
            }
        });
        this.rulersButton.addListener(new HoverCursorInputListener(EditorCursor.hand));

        this.addActor(this.stack);
        this.addActor(this.viewportStack);
        this.addActor(this.toolbar.toolRail);
        this.addActor(this.toolbar);
        this.addActor(this.toolbar.optionsPopover);
    }

    private void updateLayout() {
        float rulerLeft = EditorGlobals.round(this.currentRulerWidth);
        float rulerTop = EditorGlobals.round(this.currentRulerHeight);
        float areaWidth = Math.max(0.0f, this.getWidth() - rulerLeft);
        float areaHeight = Math.max(0.0f, this.getHeight() - rulerTop);

        boolean railOnRight = EditorGlobals.advancedPrefs.toolbarPosition == ToolbarPosition.right;
        boolean showRailText = EditorGlobals.advancedPrefs.toolbarText == ToolbarTextMode.show;

        ToolRailPanel rail = this.toolbar.toolRail;
        rail.updateLayoutMode(areaHeight, showRailText, railOnRight);
        float railW = Math.max(UiMetrics.TOOL_RAIL_WIDTH, rail.getPrefWidth());
        rail.setBounds(railOnRight ? this.getWidth() - railW : rulerLeft, 0.0f, railW, areaHeight);

        float canvasX = railOnRight ? rulerLeft : rulerLeft + railW;
        float canvasW = Math.max(1.0f, areaWidth - railW);

        this.toolbar.updateResponsiveLayout(canvasW);
        float hudMargin = MainToolbar.HUD_BOTTOM_MARGIN;
        float hudReservedH = this.toolbar.isVisible() ? this.toolbar.getHeight() + hudMargin : 0.0f;

        this.stack.setBounds(canvasX, hudReservedH + 4.0f, canvasW, Math.max(1.0f, areaHeight - hudReservedH - 4.0f));

        float maxSlide = Math.max(0.0f, canvasW - this.toolbar.getWidth() - 12.0f);
        ToolbarPosition pos = EditorGlobals.advancedPrefs.toolbarPosition;
        float relX;
        if (pos == ToolbarPosition.left) {
            relX = 6.0f;
        } else if (pos == ToolbarPosition.right) {
            relX = 6.0f + maxSlide;
        } else {
            relX = 6.0f + EditorGlobals.round(maxSlide * EditorGlobals.prefs.toolbarPosition);
        }
        Vector2 targetStagePos = this.localToStageCoordinates(EditorGlobals.tempVec2(canvasX + relX, hudMargin));
        if (!this.hudPositionInitialized || !EditorGlobals.advancedPrefs.animations) {
            this.toolbarStagePos.set(targetStagePos);
            this.hudPositionInitialized = true;
        } else {
            Vector2 moveDelta = EditorGlobals.setTempVec2C(targetStagePos).sub(this.toolbarStagePos).nor().scl(2500.0f * EditorGlobals.editor.frameDelta);
            this.toolbarStagePos.x = EditorGlobals.moveTowards(this.toolbarStagePos.x, targetStagePos.x, Math.abs(moveDelta.x));
            this.toolbarStagePos.y = EditorGlobals.moveTowards(this.toolbarStagePos.y, targetStagePos.y, Math.abs(moveDelta.y));
        }
        Vector2 toolbarLocalPos = this.stageToLocalCoordinates(EditorGlobals.setTempVec2B(this.toolbarStagePos));
        if (!(this.toolbar.hasActions() || EditorGlobals.isEqual(toolbarLocalPos.x, this.toolbar.getX(), 0.001f) && EditorGlobals.isEqual(toolbarLocalPos.y, this.toolbar.getY(), 0.001f))) {
            this.toolbar.setPosition(toolbarLocalPos.x, toolbarLocalPos.y);
            Gdx.graphics.requestRendering();
        }

        if (this.toolbar.optionsPopover != null) {
            float popW = this.toolbar.optionsPopover.getPrefWidth();
            float popH = this.toolbar.optionsPopover.getPrefHeight();
            float popX = railOnRight ? rail.getX() - popW - 6.0f : rail.getRight() + 6.0f;
            float popY = hudMargin;
            this.toolbar.optionsPopover.setBounds(popX, popY, popW, popH);
        }

        this.viewportStack.setBounds(canvasX, this.stack.getY(), canvasW, this.stack.getHeight());

        SnapshotArray<Actor> stageChildren = EditorGlobals.stage.getRoot().getChildren();
        FloatingDialog floatingDialog = null;
        for (int j = stageChildren.size - 1; j >= 0; --j) {
            if (stageChildren.get(j) instanceof FloatingDialog) {
                floatingDialog = (FloatingDialog)stageChildren.get(j);
                break;
            }
        }
        this.bottomOffsetY = Math.max(0.0f, toolbarLocalPos.y);
        if (floatingDialog != null) {
            Vector2 dialogTopPos = floatingDialog.localToStageCoordinates(EditorGlobals.setTempVec2C(0.0f, floatingDialog.getHeight()));
            this.stageToLocalCoordinates(dialogTopPos);
            this.bottomOffsetY = Math.max(0.0f, dialogTopPos.y - this.viewportStack.getY());
        }
        this.overlayGroup.setY(this.bottomOffsetY + 12.0f);
        this.viewportStack.validate();
        Vector2 overlayStagePos = this.overlayGroup.localToStageCoordinates(EditorGlobals.setTempVec2D(0.0f, 0.0f));
        this.toastGroup.setPosition(overlayStagePos.x, overlayStagePos.y);

        this.stack.toFront();
        this.viewportStack.toFront();
        rail.toFront();
        this.toolbar.toFront();
        if (this.toolbar.optionsPopover != null && this.toolbar.optionsPopover.isVisible()) {
            this.toolbar.optionsPopover.toFront();
        }
        if (EditorGlobals.ui == null || EditorGlobals.ui.getTopDialog() == null) {
            this.toastGroup.toFront();
        }
    }

    @Override
    public void layout() {
        super.layout();
        this.updateLayout();
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        float targetRulerWidth;
        float targetRulerHeight;
        if (EditorGlobals.prefs.rulers) {
            targetRulerWidth = this.rulerWidth;
            targetRulerHeight = this.rulerHeight;
        } else {
            targetRulerWidth = 0.0f;
            targetRulerHeight = 0.0f;
        }
        this.currentRulerWidth = EditorGlobals.animateTowards(this.currentRulerWidth, targetRulerWidth, EditorGlobals.advancedPrefs.animations ? 12.0f : 999.0f, 200.0f, 20.0f, delta);
        this.currentRulerHeight = EditorGlobals.animateTowards(this.currentRulerHeight, targetRulerHeight, EditorGlobals.advancedPrefs.animations ? 12.0f : 999.0f, 200.0f, 20.0f, delta);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.validate();
        this.updateLayout();
        super.draw(batch, parentAlpha);
    }

    @Override
    public void drawChildren(Batch batch, float parentAlpha) {
        super.drawChildren(batch, parentAlpha);
        if (this.currentRulerWidth > 0.0f || this.currentRulerHeight > 0.0f) {
            float fullRulerWidth = this.rulerWidth;
            float fullRulerHeight = this.rulerHeight;
            float rulerOffsetX = fullRulerWidth - EditorGlobals.round(this.currentRulerWidth);
            float rulerOffsetY = fullRulerHeight - EditorGlobals.round(this.currentRulerHeight);
            float barWidth = this.getWidth();
            float barHeight = this.getHeight();
            Vector2 worldMin = this.localToScreenCoordinates(EditorGlobals.setTempVec2C(0.0f, 0.0f));
            worldMin.set(EditorGlobals.editor.screenToWorld(worldMin.x, worldMin.y));
            Vector2 screenMax = this.localToScreenCoordinates(EditorGlobals.setTempVec2D(barWidth, barHeight));
            Vector2 worldMax = EditorGlobals.editor.screenToWorld(screenMax.x, screenMax.y);
            float worldWidth = worldMax.x - worldMin.x;
            float worldHeight = worldMax.y - worldMin.y;
            LineRenderer lineRenderer = (LineRenderer)batch;
            lineRenderer.setColor(rulerBackgroundColor);
            lineRenderer.draw(EditorGlobals.whiteRegion, -rulerOffsetX, 0.0f, fullRulerWidth, barHeight);
            lineRenderer.draw(EditorGlobals.whiteRegion, 0.0f, barHeight - fullRulerHeight + rulerOffsetY, barWidth, barHeight - fullRulerHeight);
            lineRenderer.setColor(rulerBorderColor);
            lineRenderer.drawStraightLine(fullRulerWidth - rulerOffsetX, 0.0f, fullRulerWidth, barHeight - fullRulerHeight + rulerOffsetY, 1.0f);
            lineRenderer.drawStraightLine(fullRulerWidth - rulerOffsetX, barHeight - fullRulerHeight + rulerOffsetY, barWidth, barHeight - fullRulerHeight + rulerOffsetY, 1.0f);
            lineRenderer.setColor(rulerTickColor);
            EditorGlobals.smallFont.setColor(rulerTextColor);
            float pixelsPerUnit = barWidth / worldWidth;
            float majorTickStep = EditorGlobals.computeTickStep(66.0f, pixelsPerUnit);
            float tickSpacing = majorTickStep * pixelsPerUnit;
            int subdivisions = tickSpacing / 8.0f < 7.0f ? 4 : 8;
            int halfSubdivisions = subdivisions / 2;
            tickSpacing /= (float)subdivisions;
            this.drawRulerTicks(lineRenderer, barHeight + rulerOffsetY, worldMin.x, worldWidth, pixelsPerUnit, majorTickStep, subdivisions, tickSpacing, halfSubdivisions);
            EditorGlobals.tempMatrix4.set(lineRenderer.getTransformMatrix());
            lineRenderer.getTransformMatrix().translate(barWidth, -1.0f, 0.0f);
            lineRenderer.getTransformMatrix().rotate(0.0f, 0.0f, 1.0f, 90.0f);
            lineRenderer.setTransformMatrix(lineRenderer.getTransformMatrix());
            this.drawRulerTicks(lineRenderer, barWidth + rulerOffsetX, worldMin.y, worldHeight, pixelsPerUnit, majorTickStep, subdivisions, tickSpacing, halfSubdivisions);
            lineRenderer.setTransformMatrix(EditorGlobals.tempMatrix4);
            Vector2 mouseLocal = this.screenToLocalCoordinates(EditorGlobals.tempVec2C.set(Gdx.input.getX(), Gdx.input.getY()));
            lineRenderer.setColor(DopesheetKeyCanvas.durationLineColor);
            lineRenderer.drawStraightLine(mouseLocal.x, barHeight - fullRulerHeight + 1.0f + rulerOffsetY, mouseLocal.x, barHeight, 1.0f);
            lineRenderer.drawStraightLine(0.0f, mouseLocal.y, fullRulerWidth - rulerOffsetX, mouseLocal.y, 1.0f);
            lineRenderer.setColor(rulerBackgroundColor);
            lineRenderer.draw(EditorGlobals.whiteRegion, -rulerOffsetX, barHeight - fullRulerHeight + rulerOffsetY, fullRulerWidth, fullRulerWidth);
        }
    }

    private void drawRulerTicks(LineRenderer lineRenderer, float topY, float worldStart, float worldSpan, float pixelsPerUnit, float majorStep, int subdivisions, float subTickSpacing, int midSubdivision) {
        int majorTickCount = (int)Math.ceil(worldSpan / majorStep) + 2;
        float firstTickWorld = worldStart - worldStart % majorStep - majorStep;
        float tickBaseY = topY - this.rulerHeight + 1.0f;
        float labelOffsetX = 5.0f;
        float labelY = topY - 3.0f;
        if (FontMetricsCache.smallFontSize == 15) {
            labelY += 1.0f;
        }
        for (int j = 0; j < majorTickCount; ++j) {
            float tickWorldValue = firstTickWorld + majorStep * j;
            float tickScreenX = (tickWorldValue - worldStart) * pixelsPerUnit;
            float tickPixelX = (float)Math.floor(tickScreenX);
            lineRenderer.drawStraightLine(tickPixelX, tickBaseY, tickPixelX, topY, 1.0f);
            for (int k = 1; k < subdivisions; ++k) {
                float subTickX = (float)Math.floor(tickScreenX + subTickSpacing * k);
                lineRenderer.drawStraightLine(subTickX, tickBaseY, subTickX, tickBaseY + (k == midSubdivision ? 6 : 3), 1.0f);
            }
            EditorGlobals.smallFont.draw(lineRenderer, "" + (int)tickWorldValue, tickPixelX + labelOffsetX, labelY);
        }
    }

    public void updateStatusLabel() {
        SelectionBox selectionBox = EditorGlobals.editor.selectionMgr.selectionBox;
        Object activeTarget = selectionBox.activeTarget;
        Object hoveredTarget = selectionBox.hoveredTarget;
        boolean isTreeScrollFocused = EditorGlobals.stage.getScrollFocus() == EditorGlobals.tree.treeScrollPane;
        if (!isTreeScrollFocused && hoveredTarget != activeTarget && hoveredTarget instanceof AttachmentModel) {
            this.statusLabel.setColor(ViewportRenderer.STATUS_HOVER_COLOR);
            AttachmentModel attachmentModel = (AttachmentModel)hoveredTarget;
            if (attachmentModel.hasSkinPlaceholder()) {
                attachmentModel = attachmentModel.skinPlaceholder;
            }
            if (attachmentModel.name.equals("__drag")) {
                this.statusLabel.setText("");
            } else {
                this.statusLabel.setText(attachmentModel.name);
            }
        } else if (!isTreeScrollFocused && hoveredTarget != activeTarget && hoveredTarget instanceof BoneModel) {
            this.statusLabel.setColor(ViewportRenderer.STATUS_HOVER_COLOR);
            this.statusLabel.setText(((BoneModel)hoveredTarget).name);
        } else {
            this.statusLabel.setColor(ViewportRenderer.STATUS_SELECTED_COLOR);
            if (activeTarget == null) {
                this.statusLabel.setText("");
            } else if (activeTarget instanceof BoneModel) {
                BoneModel boneModel = (BoneModel)activeTarget;
                this.statusLabel.setText((EditorGlobals.editor.selectionMgr.selected.size > 1 ? EditorGlobals.editor.selectionMgr.selected.size + " " + EditorGlobals.localize("Bones") : boneModel.name));
            } else if (activeTarget instanceof AttachmentModel) {
                AttachmentModel attachmentModel = (AttachmentModel)activeTarget;
                if (attachmentModel.hasSkinPlaceholder()) {
                    attachmentModel = attachmentModel.skinPlaceholder;
                }
                String labelText;
                if (EditorGlobals.editor.selectionMgr.selected.size > 1) {
                    labelText = EditorGlobals.tree.propertyPanels.formatSelectionTitle(EditorGlobals.editor.selectionMgr.selected.orderedItems());
                } else {
                    labelText = attachmentModel.name;
                }
                this.statusLabel.setText(labelText);
            }
        }
        if (EditorGlobals.ui != null && EditorGlobals.ui.statusBarPanel != null) {
            EditorGlobals.ui.statusBarPanel.updateSelectionContext(activeTarget, hoveredTarget);
        }
    }

    @Override
    public int getContentAlign() {
        return Align.bottomLeft;
    }

    @Override
    public boolean hasPaneChrome() {
        return false;
    }

    @Override
    public float getContentMinWidth() {
        return 115.0f;
    }

    @Override
    public float getContentMinHeight() {
        return 155.0f;
    }

    public Table showToast(String message, boolean showLogButton) {
        long now = System.currentTimeMillis();
        if (message.equals(this.lastToastText) && now - this.lastToastTime < 5000L) {
            return null;
        }
        this.lastToastText = message;
        this.lastToastTime = now;
        ToastTable toastTable = new ToastTable(this, EditorGlobals.skin);
        toastTable.background(UiStyleNames.BG_HUD);
        toastTable.pad(5.0f, 12.0f, 5.0f, 12.0f);
        Label label = new Label(message, EditorGlobals.skin);
        label.setTouchable(Touchable.disabled);
        toastTable.add(label);
        AtomicBoolean isHovered = new AtomicBoolean();
        if (showLogButton) {
            File logFile = EditorGlobals.getUserDataFile("rigflow.log");
            if (logFile.exists()) {
                ImageTextButton openLogButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Open Log"), "log", "hover");
                toastTable.add(openLogButton).pad(0.0f, 6.0f, 0.0f, -2.0f);
                openLogButton.addListener(new OpenLogButtonListener(isHovered, openLogButton, logFile));
            }
        }
        float holdDuration = showLogButton ? 8.0f : 5.0f;
        toastTable.pack();
        toastTable.setPosition(-EditorGlobals.round(toastTable.getWidth() / 2.0f), -14.0f);
        toastTable.getColor().a = 0.0f;
        toastTable.setTransform(true);
        toastTable.setOriginX(toastTable.getWidth() / 2.0f);
        toastTable.setOriginY(toastTable.getHeight() / 2.0f);
        ParallelAction enterAction = Actions.parallel(
                Actions.moveBy(0.0f, 14.0f, 0.18f, Interpolation.pow2Out),
                Actions.alpha(1.0f, 0.18f, Interpolation.pow2Out));
        ParallelAction exitAction = Actions.parallel(
                Actions.moveBy(0.0f, 18.0f, 0.25f, Interpolation.pow2In),
                Actions.alpha(0.0f, 0.25f, null));
        toastTable.addAction(Actions.sequence(enterAction, new StatusToastHoldDelayAction(holdDuration + 0.25f, isHovered), exitAction, new Action() {
            @Override
            public boolean act(float delta) {
                toastTable.remove();
                return true;
            }
        }));
        for (Actor childActor : this.toastGroup.getChildren()) {
            childActor.addAction(Actions.moveBy(0.0f, toastTable.getHeight() + 6.0f, 0.22f, Interpolation.pow2Out));
        }
        this.toastGroup.addAction(Actions.delay(0.22f));
        this.toastGroup.addActor(toastTable);
        return toastTable;
    }

    static final class OpenLogButtonListener extends ClickListener {
        private AtomicBoolean isHovered;
        private ImageTextButton actionButton;
        private File logFile;

        OpenLogButtonListener(AtomicBoolean isHovered, ImageTextButton actionButton, File logFile) {
            this.isHovered = isHovered;
            this.actionButton = actionButton;
            this.logFile = logFile;
        }

        @Override
        public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
            this.isHovered.set(true);
        }

        @Override
        public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
            if (toActor == null || !toActor.isDescendantOf(this.actionButton)) {
                this.isHovered.set(false);
            }
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            if (this.logFile.exists()) {
                EditorGlobals.openInDesktop(this.logFile);
            } else {
                boolean disabled = true;
                this.actionButton.setDisabled(disabled);
            }
        }
    }
}
