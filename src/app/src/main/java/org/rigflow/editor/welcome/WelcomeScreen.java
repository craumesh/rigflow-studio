package org.rigflow.editor.welcome;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import org.rigflow.editor.app.EditorCursor;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.project.OpenProjectDialog;
import org.rigflow.editor.project.ReopenLastProjectTask;
import org.rigflow.editor.ui.theme.UiExtensionRegistry;
import org.rigflow.editor.ui.theme.UiStyleNames;
import org.rigflow.editor.ui.theme.UiTheme;
import org.rigflow.editor.ui.widget.EditorCheckBox;
import org.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.ArrayList;
import java.util.List;

/**
 * The start page shown over the editor: a centered hero header, Start action cards (new, open, import + extensions),
 * and the Recent hub card. Wide windows show a 4-card grid above Recent; narrow windows put compact pills in a row.
 */
public final class WelcomeScreen extends Table {
    private static final float MAX_CONTENT_WIDTH = 980.0f;
    private static final float NARROW_WIDTH = 760.0f;

    public final WelcomeRecentProjectsPanel welcomeRecentProjectsPanel = new WelcomeRecentProjectsPanel();
    public boolean showing;
    public boolean hasBeenShown;
    int showCount;
    /** This showing is the one at startup (shown because of the "Show at startup" setting). */
    private boolean shownAtStartup;
    private final Table page = new Table(EditorGlobals.skin);
    private final Table body = new Table();
    private final Table startColumn = new Table();
    private final Table startActions = new Table();
    private final WelcomeActionButton[] coreActions;
    private final List<WelcomeActionButton> allActions = new ArrayList<>();
    private final Label heroSubtitle;
    private final ImageButton closeButton;
    private final EditorCheckBox showAtStartupCheckBox;
    private Boolean narrowLayout;

    public WelcomeScreen() {
        super(EditorGlobals.skin);
        this.setFillParent(true);
        Drawable editorBackground = EditorGlobals.skin.getDrawable("bg-editor");
        this.pad(org.rigflow.editor.ui.theme.UiMetrics.TITLE_BAR_HEIGHT, editorBackground.getLeftWidth(), editorBackground.getBottomHeight(), editorBackground.getRightWidth());

        this.coreActions = new WelcomeActionButton[]{
            new WelcomeActionButton(EditorGlobals.localize("New Project#startcaps"), EditorGlobals.localize("Create an empty rig"), "icon-welcomeNew", new ToggleMenuButton(0)),
            new WelcomeActionButton(EditorGlobals.localize("Open Project..."), EditorGlobals.localize("Browse local .rigflow files"), "icon-welcomeOpen", new OpenProject()),
            new WelcomeActionButton(EditorGlobals.localize("Import Project..."), EditorGlobals.localize("Merge an existing project"), "icon-importProject", new ToggleMenuButton(1)),
            new WelcomeActionButton(EditorGlobals.localize("Import Data..."), EditorGlobals.localize("Import JSON or binary data"), "icon-importData", new ToggleMenuButton(2)),
        };
        this.syncActionButtons();
        this.startColumn.top().left();
        this.startColumn.add(WelcomeScreen.sectionLabel(EditorGlobals.localize("Start"))).left().padBottom(8.0f).row();
        this.startColumn.add(this.startActions).growX();

        this.closeButton = EditorGlobals.createImageButton("x", UiStyleNames.BTN_GHOST_ACTION);
        ImageButtonStyle closeStyle = this.closeButton.getStyle();
        closeStyle.imageOver = EditorGlobals.skin.newDrawable(closeStyle.imageUp, Color.WHITE);
        closeStyle.imageUp = EditorGlobals.skin.newDrawable(closeStyle.imageUp, new Color(0x64748BFF));
        closeStyle.imageDown = EditorGlobals.skin.newDrawable(closeStyle.imageOver, UiTheme.current().textSecondary);
        this.closeButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.closeButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideWelcome(true, null);
            }
        });

        Table brandRow = new Table();
        brandRow.add(new Image(EditorGlobals.skin.getDrawable("logo"))).padRight(10.0f);
        Label versionLabel = new Label(EditorGlobals.localize("Version") + " 1.0.0", EditorGlobals.skin, UiStyleNames.LABEL_MUTED);
        versionLabel.setColor(UiTheme.current().textSecondary);
        Container<Label> versionBadge = new Container<>(versionLabel);
        versionBadge.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
        versionBadge.pad(2.0f, 8.0f, 2.0f, 8.0f);
        brandRow.add(versionBadge).center();

        this.heroSubtitle = new Label(EditorGlobals.localize("2D Skeletal Animation & Rigging Studio"), EditorGlobals.skin, UiStyleNames.LABEL_MUTED);
        this.heroSubtitle.setColor(new Color(0x8896ABFF));

        Table heroTable = new Table();
        heroTable.add(brandRow).center().row();
        heroTable.add(this.heroSubtitle).center().padTop(5.0f);

        Table header = new Table();
        header.add().width(32.0f);
        header.add(heroTable).expandX().center();
        header.add(this.closeButton).size(32.0f).top().right();

        this.showAtStartupCheckBox = new EditorCheckBox(EditorGlobals.localize("Show at startup"), UiStyleNames.CHECK_SWITCH);
        this.showAtStartupCheckBox.getLabelCell().padLeft(8.0f);
        this.showAtStartupCheckBox.getLabel().setColor(UiTheme.current().textSecondary);
        this.showAtStartupCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                boolean show = WelcomeScreen.this.showAtStartupCheckBox.isChecked();
                if (EditorGlobals.advancedPrefs.showWelcome != show) {
                    EditorGlobals.advancedPrefs.showWelcome = show;
                    EditorGlobals.prefs.save();
                }
            }
        });

        this.page.setTouchable(Touchable.enabled);
        this.page.background(new WelcomeGradientBackground());
        this.page.top().pad(20.0f, 36.0f, 14.0f, 36.0f);
        this.page.defaults().growX().maxWidth(MAX_CONTENT_WIDTH);
        this.page.add(header).padBottom(18.0f).row();
        this.page.add(this.body).grow().row();
        // In a full-width row of its own so it lines up with the (centered, width-limited) content above.
        Table footer = new Table();
        footer.add(this.showAtStartupCheckBox).left();
        footer.add().expandX();
        this.page.add(footer).padTop(12.0f);
        this.add(this.page).grow();

        this.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ESCAPE) {
                    hideWelcome(true, null);
                    return true;
                }
                return false;
            }
        });
        EditorGlobals.ui.welcomeScreen = this;
    }

    /** A section heading (Start, Recent). */
    static Label sectionLabel(String text) {
        Label label = new Label(text, EditorGlobals.skin, UiStyleNames.LABEL_SECTION);
        label.setColor(UiTheme.current().textSecondary);
        return label;
    }

    private void syncActionButtons() {
        this.allActions.clear();
        for (WelcomeActionButton action : this.coreActions) {
            this.allActions.add(action);
        }
        for (UiExtensionRegistry.WelcomeActionExtension ext : UiExtensionRegistry.getWelcomeActions()) {
            this.allActions.add(new WelcomeActionButton(ext.title, ext.subtitle, ext.iconName, ext.action));
        }
    }

    /** True when the Start actions are laid out in a row above Recent instead of cards. */
    public boolean isNarrowLayout() {
        return this.narrowLayout != null && this.narrowLayout;
    }

    private void applyLayout(boolean narrow) {
        this.narrowLayout = narrow;
        this.startActions.clearChildren();
        this.body.clearChildren();
        this.body.top().left();
        this.heroSubtitle.setVisible(!narrow);
        if (narrow) {
            this.page.pad(14.0f, 18.0f, 12.0f, 18.0f);
            for (int i = 0; i < this.allActions.size(); i++) {
                WelcomeActionButton action = this.allActions.get(i);
                action.setCompact(true);
                this.startActions.add(action).spaceRight(i + 1 < this.allActions.size() ? 6.0f : 0.0f);
            }
            this.startActions.add().expandX();
            this.body.add(this.startColumn).growX().padBottom(16.0f).row();
            this.body.add(this.welcomeRecentProjectsPanel).grow();
        } else {
            this.page.pad(20.0f, 36.0f, 14.0f, 36.0f);
            for (int i = 0; i < this.allActions.size(); i++) {
                WelcomeActionButton action = this.allActions.get(i);
                action.setCompact(false);
                int col = i % 4;
                int row = i / 4;
                boolean endOfRow = col == 3 || i + 1 == this.allActions.size();
                if (endOfRow) {
                    this.startActions.add(action).uniformX().growX().fill().padTop(row > 0 ? 12.0f : 0.0f).row();
                } else {
                    this.startActions.add(action).uniformX().growX().fill().spaceRight(12.0f).padTop(row > 0 ? 12.0f : 0.0f);
                }
            }
            this.body.add(this.startColumn).growX().padBottom(18.0f).row();
            this.body.add(this.welcomeRecentProjectsPanel).grow();
        }
    }

    @Override
    public void layout() {
        boolean narrow = this.getWidth() - this.getPadLeft() - this.getPadRight() < NARROW_WIDTH;
        if (this.narrowLayout == null || narrow != this.narrowLayout) {
            this.applyLayout(narrow);
        }
        super.layout();
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (this.showing && EditorGlobals.ui.getTopDialog() == null) {
            this.welcomeRecentProjectsPanel.fileBrowser.focusBrowser();
        }
        this.validate();
        super.draw(batch, parentAlpha);
    }

    public void showWelcome() {
        if (this.showing) {
            return;
        }
        this.syncActionButtons();
        if (this.narrowLayout != null) {
            this.applyLayout(this.narrowLayout);
        }
        this.showing = true;
        this.hasBeenShown = true;
        if (EditorGlobals.ui != null && EditorGlobals.ui.titleBarPanel != null) {
            EditorGlobals.ui.titleBarPanel.closeAllHeaderMenus();
        }
        ++this.showCount;
        this.shownAtStartup = this.showCount == 1 && EditorGlobals.advancedPrefs.showWelcome;
        this.showAtStartupCheckBox.setProgrammaticChangeEvents(false);
        this.showAtStartupCheckBox.setChecked(EditorGlobals.advancedPrefs.showWelcome);
        this.showAtStartupCheckBox.setProgrammaticChangeEvents(true);
        this.welcomeRecentProjectsPanel.fileBrowser.rebuildEntries();
        this.welcomeRecentProjectsPanel.fileBrowser.textField.setText("");
        this.welcomeRecentProjectsPanel.fileBrowser.applyFilter("");
        EditorGlobals.ui.titleBarPanel.menuButton.setChecked(true);
        this.clearActions();
        if (this.showCount != 1 && EditorGlobals.advancedPrefs.animations) {
            // Grow out of the title bar's welcome button.
            float buttonWidth = EditorGlobals.ui.titleBarPanel.menuButton.getWidth();
            float buttonHeight = EditorGlobals.ui.titleBarPanel.menuButton.getHeight();
            this.setTransform(true);
            this.setScale(buttonWidth / EditorGlobals.stage.getWidth(), buttonHeight / EditorGlobals.stage.getHeight());
            this.setSize(EditorGlobals.stage.getWidth(), EditorGlobals.stage.getHeight());
            this.setOrigin(Align.center);
            float duration = 0.3f;
            this.addAction(new TemporalAction(duration, Interpolation.pow2Out) {
                @Override
                public void update(float percent) {
                    Vector2 offset = EditorGlobals.ui.titleBarPanel.menuButton.localToStageCoordinates(EditorGlobals.tempVec2A.set(buttonWidth / 2.0f, buttonHeight / 2.0f)).sub(getWidth() / 2.0f, getHeight() / 2.0f);
                    Vector2 position = EditorGlobals.tempVec2B.set(offset).scl(1.0f - percent);
                    setPosition(Math.round(position.x), Math.round(position.y));
                    float distance = offset.scl(percent).len();
                    getColor().a = MathUtils.clamp((distance - 25.0f) / 50.0f, 0.0f, 1.0f);
                }
            });
            this.addAction(Actions.sequence(Actions.scaleTo(1.0f, 1.0f, duration, Interpolation.pow2In), new Action() {
                @Override
                public boolean act(float delta) {
                    hasBeenShown = false;
                    setTransform(false);
                    return true;
                }
            }));
        } else {
            this.setTransform(false);
            this.setScale(1.0f);
            this.getColor().a = 1.0f;
            this.setPosition(0.0f, 0.0f);
        }
        EditorGlobals.stage.addActor(this);
    }

    public void hideScreen(boolean openSelected) {
        this.hideWelcome(openSelected, null);
    }

    /**
     * Closes the screen. With openSelected on the first showing at startup (no project yet), the selected recent
     * project is opened instead; with nothing selected the editor starts an untitled project.
     */
    public void hideWelcome(boolean openSelected, Runnable onHidden) {
        if (!this.showing) {
            return;
        }
        if (openSelected && onHidden == null && this.shownAtStartup && EditorGlobals.ui.titleBarPanel.projectTitle.isEmpty()) {
            FileHandle file = this.welcomeRecentProjectsPanel.fileBrowser.findSelectedFile();
            if (file != null) {
                EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Open Project"), EditorGlobals.localize("Loading project, please wait..."), true, true, new ReopenLastProjectTask(file));
                return;
            }
            EditorGlobals.ui.titleBarPanel.setProjectTitle(EditorGlobals.localize("Untitled"));
        }
        this.showing = false;
        EditorGlobals.ui.titleBarPanel.menuButton.setChecked(false);
        this.clearActions();
        if (EditorGlobals.advancedPrefs.animations) {
            // Shrink back into the title bar's welcome button.
            float buttonWidth = EditorGlobals.ui.titleBarPanel.menuButton.getWidth();
            float buttonHeight = EditorGlobals.ui.titleBarPanel.menuButton.getHeight();
            this.setTransform(true);
            this.setScale(1.0f);
            this.setOrigin(Align.center);
            float duration = 0.3f;
            this.addAction(new TemporalAction(duration, Interpolation.pow2In) {
                @Override
                public void update(float percent) {
                    Vector2 offset = EditorGlobals.ui.titleBarPanel.menuButton.localToStageCoordinates(EditorGlobals.tempVec2A.set(buttonWidth / 2.0f, buttonHeight / 2.0f)).sub(getWidth() / 2.0f, getHeight() / 2.0f);
                    Vector2 position = EditorGlobals.tempVec2B.set(offset).scl(percent);
                    setPosition(Math.round(position.x), Math.round(position.y));
                    float distance = offset.scl(1.0f - percent).len();
                    getColor().a = MathUtils.clamp((distance - 25.0f) / 50.0f, 0.0f, 1.0f);
                }
            });
            this.addAction(Actions.sequence(Actions.scaleTo(buttonWidth / EditorGlobals.stage.getWidth(), buttonHeight / EditorGlobals.stage.getHeight(), duration, Interpolation.pow2Out), new Action() {
                @Override
                public boolean act(float delta) {
                    setTransform(false);
                    remove();
                    if (onHidden != null) {
                        onHidden.run();
                    }
                    return true;
                }
            }));
        } else {
            this.setTransform(false);
            this.remove();
            if (onHidden != null) {
                onHidden.run();
            }
        }
    }

    /** Runs a main menu item (its listener closes the welcome screen first): 0 new project, 1 import project, 2 import data. */
    private static final class ToggleMenuButton implements Runnable {
        private final int item;

        ToggleMenuButton(int item) {
            this.item = item;
        }

        @Override
        public void run() {
            switch (this.item) {
                case 0: EditorGlobals.ui.mainMenu.newProjectStartcapsButton.toggle(); break;
                case 1: EditorGlobals.ui.mainMenu.importProjectButton.toggle(); break;
                default: EditorGlobals.ui.mainMenu.importDataButton.toggle(); break;
            }
        }
    }

    /** Shows the open project dialog over the welcome screen (after asking to save unsaved changes). */
    private static final class OpenProject implements Runnable {
        @Override
        public void run() {
            EditorGlobals.ui.runIfSaved(new Runnable() {
                @Override
                public void run() {
                    new OpenProjectDialog(true);
                }
            });
        }
    }
}
