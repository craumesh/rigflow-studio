package org.rigflow.editor.ui.titlebar;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.AlphaAction;
import com.badlogic.gdx.scenes.scene2d.actions.DelayAction;
import com.badlogic.gdx.scenes.scene2d.actions.VisibleAction;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox.SelectBoxStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.SnapshotArray;
import org.rigflow.editor.Editor;
import org.rigflow.editor.app.DiagnosticContext;
import org.rigflow.editor.app.EditorCursor;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.app.EditorWindow;
import org.rigflow.editor.hotkey.HotkeyCategory;
import org.rigflow.editor.hotkey.HotkeyTooltip;
import org.rigflow.editor.project.OpenProjectDialog;
import org.rigflow.editor.runtime.animation.AnimationState;
import org.rigflow.editor.ui.EditorUi;
import org.rigflow.editor.ui.menu.MainMenuSection;
import org.rigflow.editor.ui.menu.PooledSequenceAction;
import org.rigflow.editor.ui.pane.EditorPane;
import org.rigflow.editor.ui.pane.EditorPaneContent;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.EditorViewCategoryComparator;
import org.rigflow.editor.ui.pane.EditorViewManager;
import org.rigflow.editor.ui.pane.MinimizedPanesBar;
import org.rigflow.editor.ui.pane.PaneTabButton;
import org.rigflow.editor.ui.studio.StudioEvent;
import org.rigflow.editor.ui.studio.StudioEventBus;
import org.rigflow.editor.ui.studio.WorkspaceLayoutPreset;
import org.rigflow.editor.ui.theme.UiExtensionRegistry;
import org.rigflow.editor.ui.theme.UiExtensionRegistry.HeaderSlot;
import org.rigflow.editor.ui.theme.UiExtensionRegistry.SlotItem;
import org.rigflow.editor.ui.theme.UiMetrics;
import org.rigflow.editor.ui.theme.UiStyleNames;
import org.rigflow.editor.ui.theme.UiTheme;
import org.rigflow.editor.ui.toolbar.ToolbarRowGroup;
import org.rigflow.editor.ui.tooltip.EditorTooltip;
import org.rigflow.editor.ui.widget.HoverCursorInputListener;
import org.rigflow.editor.ui.widget.IconSelectBox;
import org.rigflow.editor.ui.widget.ImageWidget;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.editor.utils.EditorErrors;

public final class TitleBarPanel extends Table {
    private static final Color MUTED_HINT = new Color(0x94A3B8FF);

    private Button windowMinButton;
    private Button windowMaxButton;
    private Button windowCloseButton;
    private ImageButton viewsMinimizeButton;
    ImageButton titleOpenButton;
    private ImageButton titleSaveButton;
    public ImageButton titleUndoButton;
    public ImageButton titleRedoButton;
    public ImageButton menuButton;
    public StudioMenuBar studioMenuBar;
    public Button commandPaletteButton;
    public Button presetSwitcherButton;
    private Label presetLabel;
    private HeaderDropdownMenu presetMenu;
    public Button windowFullButton;
    public IconSelectBox hoverSelectBox;
    final Array<EditorView> views = new Array<>();
    public ToolbarRowGroup titleWidgetGroup;
    private Label titleLabel;
    public ImageWidget logoImage;
    public ImageWidget logoGlowImage;
    private Table logoTable;
    private Table viewsTable;
    private final Table leftExtensionSlot;
    private final Table centerExtensionSlot;
    private final Table rightExtensionSlot;
    public String windowTitle = "Rigflow";
    public String projectTitle = "";
    private boolean lastUndoClean;
    private GlyphLayout glyphLayout = new GlyphLayout();
    private boolean fpsTimerStarted;
    private long lastFpsCheckTime;
    boolean logoGlowActive;
    public HotkeyTooltip maximizeTooltip;
    public HotkeyTooltip fullscreenTooltip;
    public AnimationState animationState;

    public TitleBarPanel() {
        this.setTouchable(Touchable.enabled);
        this.logoImage = new ImageWidget(EditorGlobals.skin, "logo");
        this.logoImage.setTouchable(Touchable.disabled);
        this.logoGlowImage = new ImageWidget(EditorGlobals.skin, "logoGlow");
        this.logoGlowImage.setTouchable(Touchable.disabled);
        this.logoGlowImage.getColor().a = 0.0f;
        if (EditorGlobals.prefs.glowLogo) {
            this.logoGlowImage.addAction(Actions.sequence(Actions.delay(1.2f), Actions.forever(Actions.sequence(Actions.delay(0.2f), Actions.fadeIn(0.5f, Interpolation.pow2), Actions.fadeOut(1.0f, Interpolation.pow2)))));
        } else {
            ImageWidget imageWidget = this.logoGlowImage;
            VisibleAction visibleAction = Actions.visible(false);
            AlphaAction fadeOutAction = Actions.fadeOut(1.0f, Interpolation.pow2);
            DelayAction holdDelayAction = Actions.delay(0.8f);
            AlphaAction fadeInAction = Actions.fadeIn(0.5f, Interpolation.pow2);
            DelayAction viewsTable = Actions.delay(1.2f);
            PooledSequenceAction glowSequence = PooledSequenceAction.obtain();
            glowSequence.addAction(viewsTable);
            glowSequence.addAction(fadeInAction);
            glowSequence.addAction(holdDelayAction);
            glowSequence.addAction(fadeOutAction);
            glowSequence.addAction(visibleAction);
            imageWidget.addAction(glowSequence);
        }
        this.logoTable = new Table();
        this.logoTable.setTouchable(Touchable.enabled);
        this.logoTable.setName("mainmenu");
        this.logoTable.add(new Stack(this.logoImage, this.logoGlowImage)).minWidth(Value.prefWidth);
        LabelStyle titleLabelStyle = new LabelStyle(EditorGlobals.skin.get(LabelStyle.class));
        titleLabelStyle.fontColor = new Color(UiTheme.current().textSecondary);
        this.titleLabel = new Label("", titleLabelStyle);
        this.titleLabel.setTouchable(Touchable.disabled);
        this.titleLabel.setEllipsis(true);

        this.titleOpenButton = this.createIconButton("titleOpen", true);
        this.titleOpenButton.getStyle().checked = this.titleOpenButton.getStyle().down;
        this.titleOpenButton.getStyle().imageChecked = EditorGlobals.skin.getDrawable("icon-recentProjects");
        this.titleSaveButton = this.createIconButton("titleSave", true);
        this.titleUndoButton = this.createIconButton("titleUndo", false);
        this.titleRedoButton = this.createIconButton("titleRedo", false);

        this.menuButton = this.createIconButton("modern-home", true);
        this.menuButton.getStyle().checked = EditorGlobals.skin.getDrawable(UiStyleNames.BG_PILL_SETUP);
        this.menuButton.getStyle().imageChecked = EditorGlobals.skin.getDrawable("icon-modern-home-over");
        this.menuButton.setProgrammaticChangeEvents(false);
        new EditorTooltip(this.menuButton, EditorGlobals.localizeTooltip("Welcome"));

        this.windowMinButton = new Button(EditorGlobals.skin, "window-min");
        this.windowMaxButton = new Button(EditorGlobals.skin, "window-max");
        this.windowFullButton = new Button(EditorGlobals.skin, "window-full");
        this.windowCloseButton = new Button(EditorGlobals.skin, "window-close");
        this.windowMinButton.setName("minimize");
        this.windowMaxButton.setName("maximize");
        this.windowFullButton.setName("fullscreen");
        this.windowCloseButton.setName("close");

        ToolbarRowGroup rowGroup = new ToolbarRowGroup();
        rowGroup.space = 6.0f;
        rowGroup.expand = true;
        rowGroup.fill = 1.0f;
        this.titleWidgetGroup = rowGroup;
        this.viewsMinimizeButton = new ImageButton(EditorGlobals.skin, "viewsMinimize") {
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public void draw(Batch batch, float parentAlpha) {
                this.getImage().getColor().a = this.isOver() && !this.isDisabled() ? 1.0f : 0.8f;
                super.draw(batch, parentAlpha);
            }

            @Override
            public boolean isOver() {
                if (constructed && TitleBarPanel.this.hoverSelectBox != null) {
                    if (TitleBarPanel.this.hoverSelectBox.iconSelectBoxScrollPane.hasParent()) return false;
                }
                return super.isOver();
            }
        };
        ImageButtonStyle viewsMinStyle = new ImageButtonStyle(this.viewsMinimizeButton.getStyle());
        viewsMinStyle.up = EditorGlobals.skin.getDrawable("button-ghost-up");
        viewsMinStyle.over = EditorGlobals.skin.getDrawable("button-ghost-over");
        viewsMinStyle.down = EditorGlobals.skin.getDrawable("button-ghost-down");
        viewsMinStyle.disabled = EditorGlobals.skin.getDrawable("button-ghost-up");
        viewsMinStyle.imageUp = EditorGlobals.skin.getDrawable("icon-viewsMinimize");
        viewsMinStyle.imageOver = EditorGlobals.skin.newDrawable("icon-viewsMinimize", Color.WHITE);
        viewsMinStyle.imageDown = viewsMinStyle.imageOver;
        viewsMinStyle.imageDisabled = EditorGlobals.skin.newDrawable("icon-viewsMinimize", new Color(1.0f, 1.0f, 1.0f, 0.35f));
        this.viewsMinimizeButton.setStyle(viewsMinStyle);
        this.viewsMinimizeButton.getImage().setScaling(Scaling.none);
        this.viewsMinimizeButton.pad(0.0f);

        this.hoverSelectBox = new IconSelectBox(new Array<>(), new Array<>(), "hover") {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                super.draw(batch, (this.clickListener.isOver() || this.iconSelectBoxScrollPane.hasParent()) && !this.disabled ? 1.0f : 0.8f);
            }

            @Override
            public boolean isItemDimmed(int index, String itemName) {
                EditorPane editorPane = EditorGlobals.ui.editorSplitPane.findPaneWithTab(views.get(index).itemName);
                if (editorPane == null) {
                    return false;
                }
                return !editorPane.isCollapsed();
            }
        };
        IconSelectBox hoverSelectBox = this.hoverSelectBox;
        SelectBox.SelectBoxStyle selectBoxStyle = new SelectBoxStyle(hoverSelectBox.style);
        selectBoxStyle.disabledFontColor = null;
        this.hoverSelectBox.setStyle(selectBoxStyle);
        this.hoverSelectBox.isCompact = true;
        new EditorTooltip(this.viewsMinimizeButton, EditorGlobals.localizeTooltip("Minimize all views"), "Minimize Views");
        new EditorTooltip(this.windowMinButton, EditorGlobals.localizeTooltip("Minimize"));
        this.maximizeTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Maximize"));
        this.windowMaxButton.addListener(this.maximizeTooltip);
        this.fullscreenTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Fullscreen"));
        this.windowFullButton.addListener(this.fullscreenTooltip);
        new EditorTooltip(this.windowCloseButton, EditorGlobals.localizeTooltip("Close"));

        this.leftExtensionSlot = new Table();
        this.leftExtensionSlot.setTouchable(Touchable.childrenOnly);
        this.centerExtensionSlot = new Table();
        this.centerExtensionSlot.setTouchable(Touchable.childrenOnly);
        this.rightExtensionSlot = new Table();
        this.rightExtensionSlot.setTouchable(Touchable.childrenOnly);

        this.studioMenuBar = new StudioMenuBar();

        UiTheme theme = UiTheme.current();
        Button.ButtonStyle commandStyle = createHeaderPillStyle(false);
        commandStyle.up = EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE);
        this.commandPaletteButton = new Button(commandStyle);
        this.commandPaletteButton.pad(2.0f, 7.0f, 2.0f, 7.0f);
        Image cmdSearchIcon = new Image(EditorGlobals.skin.getDrawable("icon-search-magnifier"));
        cmdSearchIcon.setScaling(Scaling.none);
        Label cmdKeyLabel = new Label("Ctrl+K", EditorGlobals.skin);
        cmdKeyLabel.setColor(MUTED_HINT);
        this.commandPaletteButton.add(cmdSearchIcon).size(12.0f, 12.0f).padRight(4.0f);
        this.commandPaletteButton.add(cmdKeyLabel);
        new EditorTooltip(this.commandPaletteButton, EditorGlobals.localizeTooltip("Command Palette") + " (Ctrl+K)");

        this.presetSwitcherButton = new Button(createHeaderPillStyle(true));
        this.presetSwitcherButton.pad(2.0f, 7.0f, 2.0f, 6.0f);
        this.presetLabel = new Label(WorkspaceLayoutPreset.STUDIO_3COL.displayName, EditorGlobals.skin);
        this.presetLabel.setColor(theme.accentCyan);
        Image presetArrow = new Image(EditorGlobals.skin.getDrawable("icon-arrowDown"));
        presetArrow.setScaling(Scaling.none);
        presetArrow.setColor(MUTED_HINT);
        this.presetSwitcherButton.add(this.presetLabel).padRight(4.0f);
        this.presetSwitcherButton.add(presetArrow).size(10.0f, 10.0f);
        new EditorTooltip(this.presetSwitcherButton, EditorGlobals.localizeTooltip("Workspace Layout Preset"));

        this.viewsTable = new Table().right();
        this.viewsTable.setTouchable(Touchable.childrenOnly);
        this.viewsTable.add(this.titleWidgetGroup).fillY().space(4.0f);
        this.viewsTable.add(this.viewsMinimizeButton).space(2.0f).size(24.0f, 24.0f);
        this.viewsTable.add(this.hoverSelectBox).padLeft(2.0f);
        this.viewsTable.setClip(true);

        Table leftZone = new Table();
        leftZone.setTouchable(Touchable.childrenOnly);
        leftZone.add(this.logoTable).padLeft(6.0f).padRight(4.0f);
        leftZone.add(this.headerDivider()).size(1.0f, 18.0f).padRight(2.0f);
        leftZone.add(this.studioMenuBar).padRight(2.0f);
        leftZone.add(this.headerDivider()).size(1.0f, 18.0f).padLeft(2.0f).padRight(3.0f);
        leftZone.add(this.titleUndoButton).size(24.0f, 24.0f).space(1.0f);
        leftZone.add(this.titleRedoButton).size(24.0f, 24.0f).space(1.0f);
        leftZone.add(this.menuButton).size(24.0f, 24.0f).space(1.0f);
        leftZone.add(this.headerDivider()).size(1.0f, 18.0f).padLeft(3.0f).padRight(6.0f);
        leftZone.add(this.titleLabel).growX().minWidth(0.0f).prefWidth(0.0f).left();
        leftZone.add(this.leftExtensionSlot).padLeft(2.0f);

        Table centerZone = new Table();
        centerZone.setTouchable(Touchable.childrenOnly);
        if (EditorGlobals.ui != null && EditorGlobals.ui.topBar != null && EditorGlobals.ui.topBar.setupButton != null) {
            centerZone.add(EditorGlobals.ui.topBar.setupButton).padLeft(6.0f).padRight(6.0f);
        }
        centerZone.add(this.centerExtensionSlot);

        Table rightZone = new Table();
        rightZone.setTouchable(Touchable.childrenOnly);
        rightZone.add().expandX().minWidth(0.0f);
        rightZone.add(this.rightExtensionSlot).padRight(3.0f);
        rightZone.add(this.commandPaletteButton).height(25.0f).padRight(3.0f);
        rightZone.add(this.presetSwitcherButton).height(25.0f).padRight(3.0f);
        rightZone.add(this.viewsTable).fillY().minWidth(0.0f);
        rightZone.add(this.headerDivider()).size(1.0f, 18.0f).padLeft(4.0f).padRight(3.0f);
        rightZone.add(this.windowMinButton).padLeft(2.0f);
        if (EditorGlobals.isWindows) {
            rightZone.add(this.windowFullButton).padLeft(2.0f);
        }
        rightZone.add(this.windowMaxButton).padLeft(2.0f);
        rightZone.add(this.windowCloseButton).padLeft(2.0f).padRight(4.0f);

        this.add(leftZone).expandX().fillX().minWidth(0.0f).growY().left();
        this.add(centerZone).growY().center();
        this.add(rightZone).expandX().fillX().minWidth(0.0f).growY().right();

        StudioEventBus.subscribe(StudioEvent.LayoutPresetApplied.class, event -> this.updatePresetLabel(event.preset()));

        this.initListeners();
        this.rebuildExtensions();
    }

    @Override
    public float getPrefHeight() {
        return UiMetrics.TITLE_BAR_HEIGHT;
    }

    private ImageWidget headerDivider() {
        return new ImageWidget(EditorGlobals.skin.newDrawable("white", UiTheme.current().borderDefault));
    }

    public void rebuildExtensions() {
        populateExtensionSlot(this.leftExtensionSlot, HeaderSlot.LEFT, 4.0f);
        populateExtensionSlot(this.centerExtensionSlot, HeaderSlot.CENTER, 4.0f);
        populateExtensionSlot(this.rightExtensionSlot, HeaderSlot.RIGHT, 4.0f);
    }

    private static void populateExtensionSlot(Table target, HeaderSlot slot, float spacing) {
        target.clearChildren();
        for (SlotItem<HeaderSlot> item : UiExtensionRegistry.getHeaderItems(slot)) {
            Actor widget = item.factory.get();
            if (widget != null) {
                target.add(widget).padLeft(spacing).padRight(spacing);
            }
        }
    }

    private static Button.ButtonStyle createHeaderPillStyle(boolean allowChecked) {
        Button.ButtonStyle style = new Button.ButtonStyle();
        style.up = EditorGlobals.skin.getDrawable("button-ghost-up");
        style.over = EditorGlobals.skin.getDrawable("button-ghost-over");
        style.down = EditorGlobals.skin.getDrawable("button-ghost-down");
        style.disabled = EditorGlobals.skin.getDrawable("button-ghost-up");
        if (allowChecked) {
            style.checked = EditorGlobals.skin.getDrawable("button-ghost-checked");
        }
        return style;
    }

    private ImageButton createIconButton(String iconName, boolean allowOnOverlay) {
        TitleBarButton button = new TitleBarButton(EditorGlobals.skin, UiStyleNames.BTN_GHOST, allowOnOverlay);
        ImageButtonStyle buttonStyle = new ImageButtonStyle(button.getStyle());
        if (iconName != null) {
            buttonStyle.imageUp = EditorGlobals.skin.getDrawable("icon-" + iconName);
            buttonStyle.imageDisabled = EditorGlobals.skin.newDrawable("icon-" + iconName, new Color(1.0f, 1.0f, 1.0f, 0.35f));
            try {
                buttonStyle.imageOver = EditorGlobals.skin.getDrawable("icon-" + iconName + "-over");
            }
            catch (Throwable ignored) {
                buttonStyle.imageOver = EditorGlobals.skin.newDrawable("icon-" + iconName, Color.WHITE);
            }
            buttonStyle.imageDown = buttonStyle.imageOver;
        }
        button.setStyle(buttonStyle);
        button.getImageCell().size(28.0f, 28.0f);
        ImageButton imageButton = (ImageButton)button;
        imageButton.getImage().setScaling(Scaling.none);
        button.pad(0.0f);
        return button;
    }

    public void rebuildViewsMenu() {
        this.views.clear();
        for (EditorView item : EditorView.viewsForCurrentMode()) {
            if (item.actor instanceof EditorPaneContent && !((EditorPaneContent)item.actor).hasPaneChrome()) continue;

            this.views.add(item);
        }
        this.views.sort(new EditorViewCategoryComparator());
        Array<String> shortcuts = new Array<>(16);
        shortcuts.add("");
        Array<String> viewNames = new Array<>(16);
        viewNames.add(EditorGlobals.localize("Views"));
        Array<String> iconNames = new Array<>(16);
        iconNames.add("icon-views");
        this.hoverSelectBox.separatorIndices.size = 0;
        HotkeyCategory currentCategory = this.views.first().hotkeyCategory;
        int viewCount = this.views.size;
        for (int j = 0; j < viewCount; ++j) {
            EditorView editorView = this.views.get(j);
            iconNames.add(PaneTabButton.getIconName(editorView.itemName));
            viewNames.add(EditorGlobals.localizeName(editorView.itemName));
            shortcuts.add(EditorGlobals.editor.hotkeyManager.getShortcut(editorView.itemName + " View"));
            if (currentCategory == editorView.hotkeyCategory) continue;
            currentCategory = editorView.hotkeyCategory;
            this.hoverSelectBox.separatorIndices.add(j);
        }
        this.hoverSelectBox.setItems(viewNames, IconSelectBox.resolveIcons(iconNames), shortcuts);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (this.animationState != null) {
            this.animationState.update(Math.min(delta, 0.033333335f));
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (UndoManager.isClean() != this.lastUndoClean) {
            this.setProjectTitle(this.projectTitle);
        }
        super.draw(batch, parentAlpha);
        boolean disableControls = EditorGlobals.ui.isDialogOpen();
        this.studioMenuBar.setMenuDisabled(disableControls);
        this.viewsMinimizeButton.setDisabled(disableControls);
        this.hoverSelectBox.setDisabled(disableControls);
        this.commandPaletteButton.setDisabled(disableControls);
        this.commandPaletteButton.setTouchable(disableControls ? Touchable.disabled : Touchable.enabled);
        this.presetSwitcherButton.setDisabled(disableControls);
        this.presetSwitcherButton.setTouchable(disableControls ? Touchable.disabled : Touchable.enabled);
        if (disableControls && this.presetMenu != null && !this.presetMenu.isHidden) {
            this.presetMenu.hideImmediately();
            this.presetMenu = null;
            setPresetButtonChecked(false);
        }
        if (EditorGlobals.advancedPrefs.showFPS && EditorGlobals.editor.isPlayingAnimation() && EditorGlobals.ui.hasNoOpenDialog()) {
            float indicatorX = this.viewsTable.localToAscendantCoordinates(this, EditorGlobals.tempVec2(0.0f, 0.0f)).x;
            float indicatorY = this.getY() + this.getHeight() * 0.5f + EditorGlobals.defaultFont.getCapHeight() * 0.5f;
            if (this.fpsTimerStarted) {
                String fpsText = "-- fps";
                if (System.currentTimeMillis() - this.lastFpsCheckTime > 1500L) {
                    fpsText = Gdx.graphics.getFramesPerSecond() + " fps";
                }
                EditorGlobals.defaultFont.setColor(UiTheme.current().textSecondary);
                this.glyphLayout.setText(EditorGlobals.defaultFont, fpsText);
                EditorGlobals.defaultFont.draw(batch, this.glyphLayout, indicatorX -= 11.0f + this.glyphLayout.width, indicatorY);
            } else {
                this.fpsTimerStarted = true;
                this.lastFpsCheckTime = System.currentTimeMillis();
            }
            if (EditorGlobals.ui.showLayoutIndicator) {
                EditorGlobals.ui.showLayoutIndicator = false;
                EditorGlobals.defaultFont.setColor(EditorUi.highlightColor);
                this.glyphLayout.setText(EditorGlobals.defaultFont, "LAYOUT");
                EditorGlobals.defaultFont.draw(batch, this.glyphLayout, indicatorX -= 11.0f + this.glyphLayout.width, indicatorY);
            }
        } else {
            this.fpsTimerStarted = false;
        }
    }

    private void initListeners() {
        this.commandPaletteButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.commandPaletteButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (commandPaletteButton.isDisabled()) {
                    return;
                }
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.toggleCommandPalette();
                }
            }
        });
        this.presetSwitcherButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.presetSwitcherButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (presetSwitcherButton.isDisabled()) {
                    setPresetButtonChecked(false);
                    return;
                }
                togglePresetMenu();
            }
        });
        this.hoverSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (hoverSelectBox.getSelectedIndex() == 0) {
                    return;
                }
                EditorView editorView = views.get(hoverSelectBox.getSelectedIndex() - 1);
                EditorViewManager.restoreViewByName(editorView.itemName);
                hoverSelectBox.setSelectedIndex(0);
            }
        });
        this.viewsMinimizeButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.hotkeyManager.executeAction("Minimize Views");
            }
        });
        this.windowMinButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Editor.window.minimize();
            }
        });
        this.windowMaxButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                Vector2 screenPos = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                Editor.window.toggleMaximizeAt((int)screenPos.x, (int)screenPos.y);
            }
        });
        this.windowMaxButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
            }
        });
        this.windowFullButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                Vector2 screenCoords = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                Editor.window.toggleFullscreenAt((int)screenCoords.x, (int)screenCoords.y);
            }
        });
        this.windowCloseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Editor.window.requestExit();
            }
        });
        this.windowCloseButton.addListener(new ClickListener(1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorWindow editorWindow = Editor.window;
                editorWindow.setAlwaysOnTop(!editorWindow.isAlwaysOnTop());
            }
        });
        this.titleOpenButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                titleOpenButton.setProgrammaticChangeEvents(false);
                titleOpenButton.setChecked(false);
                titleOpenButton.setProgrammaticChangeEvents(true);
                EditorGlobals.ui.mainMenu.openProjectButton.toggle();
            }
        });
        this.titleOpenButton.addListener(new ClickListener(1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                titleOpenButton.setProgrammaticChangeEvents(false);
                titleOpenButton.setChecked(false);
                titleOpenButton.setProgrammaticChangeEvents(true);
                EditorGlobals.ui.runIfSaved(new Runnable() {
                    @Override
                    public void run() {
                        new OpenProjectDialog(true);
                    }
                });
            }
        });
        this.titleOpenButton.addListener(new DragListener() {
            @Override
            public void dragStart(InputEvent inputEvent, float x, float y, int pointer) {
                EditorGlobals.ui.mainMenu.rebuildRecentProjects();
                if (EditorGlobals.ui.mainMenu.recentProjectFiles.isEmpty()) {
                    this.cancel();
                    return;
                }
                titleOpenButton.setProgrammaticChangeEvents(false);
                titleOpenButton.setChecked(true);
                titleOpenButton.setProgrammaticChangeEvents(true);
                MainMenuSection recentMenu = EditorGlobals.ui.mainMenu.recentProjectsMenu;
                recentMenu.showForButton((Button)null);
                recentMenu.anchorActor = titleOpenButton;
                recentMenu.clearActions();
                if (EditorGlobals.advancedPrefs.animations) {
                    recentMenu.setScale(1.0f, 0.0f);
                    recentMenu.setOrigin(Align.top);
                    recentMenu.addAction(Actions.sequence(Actions.scaleTo(1.0f, 1.0f, 0.1f, Interpolation.pow2Out), recentMenu.openedAction));
                } else {
                    recentMenu.setScale(1.0f, 1.0f);
                    float fadeDuration = 0.1f;
                    recentMenu.addAction(Actions.sequence(Actions.alpha(1.0f, fadeDuration, null), recentMenu.openedAction));
                }
            }

            @Override
            public void dragStop(InputEvent inputEvent, float x, float y, int pointer) {
                titleOpenButton.setProgrammaticChangeEvents(false);
                titleOpenButton.setChecked(false);
                titleOpenButton.setProgrammaticChangeEvents(true);
                titleOpenButton.getStyle().disabled = titleOpenButton.getStyle().checked;
                titleOpenButton.getStyle().imageDisabled = titleOpenButton.getStyle().imageOver;
                MainMenuSection recentMenu = EditorGlobals.ui.mainMenu.recentProjectsMenu;
                SnapshotArray<Actor> children = recentMenu.getChildren();
                int childCount = children.size;
                for (int j = 0; j < childCount; ++j) {
                    Button button = (Button)children.get(j);
                    if (button.isOver()) {
                        DiagnosticContext.logActorClick(button, 0.0f, 0.0f);
                        button.toggle();
                        button.getClickListener().setVisualPressed(true);
                        break;
                    }
                }
                recentMenu.hideAfter(0.0f);
                if (EditorGlobals.advancedPrefs.animations) {
                    recentMenu.clearActions();
                    recentMenu.setOrigin(Align.top);
                    recentMenu.addAction(Actions.sequence(Actions.delay(0.0f), new Action() {
                        @Override
                        public boolean act(float delta) {
                            titleOpenButton.getStyle().disabled = EditorGlobals.skin.getDrawable("button-default-blank");
                            titleOpenButton.getStyle().imageDisabled = titleOpenButton.getStyle().imageUp;
                            return true;
                        }
                    }, Actions.scaleTo(1.0f, 0.0f, 0.1f, Interpolation.pow2Out), recentMenu.openedAction));
                }
            }
        });
        this.titleSaveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (EditorGlobals.isShiftDown()) {
                    EditorGlobals.ui.mainMenu.saveProjectAsButton.toggle();
                } else {
                    EditorGlobals.ui.mainMenu.saveProjectButton.toggle();
                }
            }
        });
        this.titleUndoButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.ui.resetStageInput();
                UndoManager.undo();
            }
        });
        this.titleRedoButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.ui.resetStageInput();
                UndoManager.redo();
            }
        });
        this.menuButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (EditorGlobals.ui.welcomeScreen.showing) {
                    EditorGlobals.ui.welcomeScreen.hideWelcome(true, null);
                } else {
                    EditorGlobals.ui.welcomeScreen.showWelcome();
                }
            }
        });
        this.logoTable.addListener(new HoverCursorInputListener(EditorCursor.hand) {
            @Override
            public boolean handle(Event event) {
                return EditorGlobals.ui.hasNoOpenDialog() && super.handle(event);
            }

            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                super.enter(inputEvent, x, y, pointer, fromActor);
                if (!logoGlowActive && !EditorGlobals.prefs.glowLogo) {
                    logoGlowActive = true;
                    logoGlowImage.setVisible(true);
                    logoGlowImage.clearActions();
                    logoGlowImage.addAction(Actions.sequence(Actions.alpha(1.0f, 0.4f, Interpolation.pow2Out), Actions.forever(Actions.sequence(Actions.delay(0.1f), Actions.alpha(0.25f, 1.0f, Interpolation.pow2In), Actions.alpha(0.7f, 0.55f, Interpolation.pow2Out)))));
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                super.exit(inputEvent, x, y, pointer, toActor);
                if (!EditorGlobals.prefs.glowLogo) {
                    stopLogoGlow();
                }
            }
        });
        this.logoTable.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (!EditorGlobals.ui.hasNoOpenDialog()) {
                    return;
                }
                openMainMenu();
                if (EditorGlobals.isCtrlDown() && EditorGlobals.isAltDown() && EditorGlobals.isShiftDown()) {
                    EditorErrors.captureOutput = true;
                    throw new RuntimeException("Forced error.");
                }
            }
        });
    }

     void stopLogoGlow() {
        if (this.logoGlowActive) {
            this.logoGlowImage.clearActions();
            this.logoGlowImage.addAction(Actions.sequence(Actions.fadeOut(1.0f, Interpolation.pow2), Actions.visible(false)));
            this.logoGlowActive = false;
        }
    }

    public void openMainMenu() {
        this.closeAllHeaderMenus();
        EditorGlobals.editor.setCursor(EditorCursor.none);
        this.stopLogoGlow();
        if (EditorGlobals.prefs.glowLogo) {
            EditorGlobals.prefs.glowLogo = false;
            EditorGlobals.prefs.save();
        }
        EditorGlobals.ui.mainMenu.showMenu();
    }

    public void closeAllHeaderMenus() {
        if (this.studioMenuBar != null) {
            this.studioMenuBar.closeOpenMenus();
        }
        if (this.presetMenu != null && !this.presetMenu.isHidden) {
            this.presetMenu.hideImmediately();
        }
    }

    public void updatePresetLabel(WorkspaceLayoutPreset preset) {
        if (this.presetLabel != null && preset != null) {
            this.presetLabel.setText(preset.displayName);
        }
    }

    private void setPresetButtonChecked(boolean checked) {
        this.presetSwitcherButton.setProgrammaticChangeEvents(false);
        this.presetSwitcherButton.setChecked(checked);
        this.presetSwitcherButton.setProgrammaticChangeEvents(true);
    }

    private void togglePresetMenu() {
        if (EditorGlobals.ui != null && EditorGlobals.ui.isDialogOpen()) {
            setPresetButtonChecked(false);
            return;
        }
        if (this.studioMenuBar != null) {
            this.studioMenuBar.closeOpenMenus();
        }
        if (EditorGlobals.ui != null && EditorGlobals.ui.mainMenu != null && !EditorGlobals.ui.mainMenu.isHidden) {
            EditorGlobals.ui.mainMenu.hideMenu();
        }
        if (this.presetMenu != null && !this.presetMenu.isHidden) {
            HeaderDropdownMenu closing = this.presetMenu;
            this.presetMenu = null;
            closing.hideImmediately();
            setPresetButtonChecked(false);
            return;
        }
        HeaderDropdownMenu menu = new HeaderDropdownMenu(this.presetSwitcherButton, true);
        WorkspaceLayoutPreset activePreset = EditorGlobals.ui != null && EditorGlobals.ui.currentLayoutPreset != null
                ? EditorGlobals.ui.currentLayoutPreset
                : WorkspaceLayoutPreset.STUDIO_3COL;
        for (WorkspaceLayoutPreset preset : WorkspaceLayoutPreset.values()) {
            String marker = preset == activePreset ? "* " : "  ";
            menu.addCallbackItem(marker + preset.displayName + " Layout", null, () -> {
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.applyWorkspacePreset(preset);
                }
            });
        }
        this.presetMenu = menu;
        menu.setOnHideCallback(() -> {
            if (this.presetMenu == menu) {
                this.presetMenu = null;
            }
            setPresetButtonChecked(false);
        });
        if (!menu.showMenu()) {
            if (this.presetMenu == menu) {
                this.presetMenu = null;
            }
            setPresetButtonChecked(false);
        }
    }

    public void setProjectTitle(String title) {
        this.projectTitle = title;
        this.lastUndoClean = UndoManager.isClean();
        if (!this.lastUndoClean) {
            title = "*" + title;
        }
        this.windowTitle = title.isEmpty() ? "Rigflow" : "Rigflow - " + title;
        this.titleLabel.setText(title);
        if (!EditorGlobals.isMac) {
            Gdx.graphics.setTitle(this.windowTitle);
        }
    }

    public MinimizedPanesBar findMinimizedPanesBar(String tabName) {
        SnapshotArray<Actor> children = this.titleWidgetGroup.getChildren();
        int count = children.size;
        for (int j = 0; j < count; ++j) {
            MinimizedPanesBar minimizedPanesBar = (MinimizedPanesBar)children.get(j);
            if (!minimizedPanesBar.tabNames.contains(tabName, false)) continue;
            return minimizedPanesBar;
        }
        return null;
    }
}
