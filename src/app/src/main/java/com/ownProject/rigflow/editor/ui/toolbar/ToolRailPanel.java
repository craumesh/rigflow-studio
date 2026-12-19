package com.ownProject.rigflow.editor.ui.toolbar;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiExtensionRegistry;
import com.ownProject.rigflow.editor.ui.theme.UiExtensionRegistry.SlotItem;
import com.ownProject.rigflow.editor.ui.theme.UiExtensionRegistry.ToolRailGroup;
import com.ownProject.rigflow.editor.ui.theme.UiMetrics;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import java.util.List;

/**
 * Slim vertical tool rail along the left (or right) edge of the main editor canvas.
 * Houses icon-first grouped tool buttons, axis space toggles, compensation toggles,
 * viewport options popover trigger, and {@link UiExtensionRegistry.ToolRailGroup} extension slots.
 */
public final class ToolRailPanel extends Table {
    public static final float COMPACT_HEIGHT_THRESHOLD = 460.0f;

    private final MainToolbar toolbar;
    private final OverlayStack weightsSlot;
    public final Table contentTable;
    public final ScrollPane scrollPane;

    private boolean initialized;
    private boolean lastCompact;
    private boolean lastShowText;
    private boolean lastDockRight;
    private boolean extensionsDirty = true;

    public ToolRailPanel(MainToolbar toolbar) {
        this.toolbar = toolbar;
        this.weightsSlot = new OverlayStack(toolbar.weightsButton);
        this.setTouchable(Touchable.enabled);

        this.contentTable = new Table();
        this.contentTable.center().top();

        this.scrollPane = new ScrollPane(this.contentTable, new ScrollPaneStyle());
        this.scrollPane.setScrollingDisabled(true, false);
        this.scrollPane.setOverscroll(false, false);
        this.scrollPane.setCancelTouchFocus(false);
        this.scrollPane.setFlickScroll(false);

        this.add(this.scrollPane).grow();
        this.updateLayoutMode(634.0f, false, false);
    }

    public static boolean isCompactMode(float availableHeight) {
        return availableHeight < COMPACT_HEIGHT_THRESHOLD;
    }

    public static float computeButtonHeight(float availableHeight) {
        return isCompactMode(availableHeight) ? 23.0f : 28.0f;
    }

    public static float computeButtonGap(float availableHeight) {
        return isCompactMode(availableHeight) ? 1.0f : 2.0f;
    }

    public void updateLayoutMode(float availableHeight, boolean showText, boolean dockRight) {
        boolean compact = isCompactMode(availableHeight);
        if (this.initialized
                && !this.extensionsDirty
                && compact == this.lastCompact
                && showText == this.lastShowText
                && dockRight == this.lastDockRight) {
            return;
        }
        this.initialized = true;
        this.extensionsDirty = false;
        this.lastCompact = compact;
        this.lastShowText = showText;
        this.lastDockRight = dockRight;

        this.setBackground(EditorGlobals.skin.getDrawable(dockRight ? "bg-toolrail-right" : UiStyleNames.BG_TOOLRAIL));
        this.rebuildContents(compact, showText, dockRight);
    }

    public void rebuildExtensions() {
        this.extensionsDirty = true;
        this.updateLayoutMode(this.lastCompact ? COMPACT_HEIGHT_THRESHOLD - 1.0f : COMPACT_HEIGHT_THRESHOLD + 1.0f,
                this.lastShowText, this.lastDockRight);
    }

    private void rebuildContents(boolean compact, boolean showText, boolean dockRight) {
        float padV = compact ? 4.0f : 6.0f;
        float btnH = compact ? 23.0f : 28.0f;
        float gap = compact ? 1.0f : 2.0f;
        float divPad = compact ? 2.0f : 4.0f;

        this.contentTable.clearChildren();
        this.contentTable.center().top().pad(padV, dockRight ? 5.0f : 4.0f, padV, dockRight ? 4.0f : 5.0f);

        configureRailTextButton(this.toolbar.rotateButton, "Rotate", showText);
        configureRailTextButton(this.toolbar.translateButton, "Translate", showText);
        configureRailTextButton(this.toolbar.scaleButton, "Scale", showText);
        configureRailTextButton(this.toolbar.shearButton, "Shear", showText);
        configureRailTextButton(this.toolbar.poseButton, "Pose", showText);
        configureRailTextButton(this.toolbar.createButton, "Create", showText);
        configureRailTextButton(this.toolbar.weightsButton, "Weights", showText);
        configureRailTextButton(this.toolbar.localButton, "Local", showText);
        configureRailTextButton(this.toolbar.parentButton, "Parent", showText);
        configureRailTextButton(this.toolbar.worldButton, "World", showText);
        configureRailTextButton(this.toolbar.bonesButton, "Bones", showText);
        configureRailTextButton(this.toolbar.imagesButton, "Images", showText);

        // 1. Transform tools
        this.addRailItem(this.toolbar.rotateButton, btnH, gap, showText);
        this.addRailItem(this.toolbar.translateButton, btnH, gap, showText);
        this.addRailItem(this.toolbar.scaleButton, btnH, gap, showText);
        List<SlotItem<ToolRailGroup>> transformExt = UiExtensionRegistry.getToolRailItems(ToolRailGroup.TRANSFORM);
        this.addRailItem(this.toolbar.shearButton, btnH, transformExt.isEmpty() ? 0.0f : gap, showText);
        this.addExtensions(transformExt, btnH, gap, showText);

        this.addDivider(divPad, showText);

        // 2. Rigging tools
        this.addRailItem(this.toolbar.poseButton, btnH, gap, showText);
        this.addRailItem(this.toolbar.createButton, btnH, gap, showText);
        List<SlotItem<ToolRailGroup>> riggingExt = UiExtensionRegistry.getToolRailItems(ToolRailGroup.RIGGING);
        this.addRailItem(this.weightsSlot, btnH, riggingExt.isEmpty() ? 0.0f : gap, showText);
        this.addExtensions(riggingExt, btnH, gap, showText);

        this.addDivider(divPad, showText);

        // 3. Axes space
        this.addRailItem(this.toolbar.localButton, btnH, gap, showText);
        this.addRailItem(this.toolbar.parentButton, btnH, gap, showText);
        List<SlotItem<ToolRailGroup>> axesExt = UiExtensionRegistry.getToolRailItems(ToolRailGroup.AXES);
        this.addRailItem(this.toolbar.worldButton, btnH, axesExt.isEmpty() ? 0.0f : gap, showText);
        this.addExtensions(axesExt, btnH, gap, showText);

        this.addDivider(divPad, showText);

        // 4. Compensation toggles
        this.addRailItem(this.toolbar.bonesButton, btnH, gap, showText);
        List<SlotItem<ToolRailGroup>> compExt = UiExtensionRegistry.getToolRailItems(ToolRailGroup.COMPENSATE);
        this.addRailItem(this.toolbar.imagesButton, btnH, compExt.isEmpty() ? 0.0f : gap, showText);
        this.addExtensions(compExt, btnH, gap, showText);

        this.addDivider(divPad, showText);

        // 5. Viewport options popover trigger
        List<SlotItem<ToolRailGroup>> viewportExt = UiExtensionRegistry.getToolRailItems(ToolRailGroup.VIEWPORT);
        this.addRailItem(this.toolbar.optionsButton, btnH, viewportExt.isEmpty() ? 0.0f : gap, showText);
        this.addExtensions(viewportExt, btnH, gap, showText);

        // 6. Custom extension slots
        List<SlotItem<ToolRailGroup>> customExt = UiExtensionRegistry.getToolRailItems(ToolRailGroup.CUSTOM);
        if (!customExt.isEmpty()) {
            this.addDivider(divPad, showText);
            this.addExtensions(customExt, btnH, gap, showText);
        }

        this.contentTable.pack();
        this.invalidateHierarchy();
    }

    private void addExtensions(List<SlotItem<ToolRailGroup>> items, float btnH, float gap, boolean showText) {
        int count = items.size();
        for (int i = 0; i < count; i++) {
            Actor widget = items.get(i).factory.get();
            if (widget != null) {
                this.addRailItem(widget, btnH, i < count - 1 ? gap : 0.0f, showText);
            }
        }
    }

    private void addRailItem(Actor actor, float btnH, float spaceBottom, boolean showText) {
        Cell<Actor> cell = this.contentTable.add(actor);
        if (showText) {
            cell.growX().height(btnH).minWidth(86.0f);
        } else {
            cell.size(34.0f, btnH);
        }
        if (spaceBottom > 0.0f) {
            cell.spaceBottom(spaceBottom);
        }
        cell.row();
    }

    private void addDivider(float divPad, boolean showText) {
        ImageWidget divider = new ImageWidget(EditorGlobals.skin.newDrawable("white", UiTheme.current().borderDefault));
        Cell<ImageWidget> cell = this.contentTable.add(divider).height(1.0f).padTop(divPad).padBottom(divPad);
        if (showText) {
            cell.growX();
        } else {
            cell.width(22.0f);
        }
        cell.row();
    }

    private static void configureRailTextButton(ImageTextButton button, String localizationKey, boolean showText) {
        if (showText) {
            button.setText(EditorGlobals.localize(localizationKey));
            button.pad(0.0f, 6.0f, 0.0f, 8.0f);
            button.left();
            button.getImageCell().space(6.0f).pad(0.0f).size(18.0f);
        } else {
            button.setText("");
            button.pad(0.0f);
            button.center();
            button.getImageCell().space(0.0f).pad(0.0f).size(18.0f);
        }
        button.invalidateHierarchy();
    }

    @Override
    public float getPrefWidth() {
        if (!this.lastShowText) {
            return UiMetrics.TOOL_RAIL_WIDTH;
        }
        return Math.max(UiMetrics.TOOL_RAIL_WIDTH, this.contentTable.getPrefWidth() + 4.0f);
    }
}
