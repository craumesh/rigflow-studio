package com.ownProject.rigflow.editor.ui.command;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import java.util.ArrayList;
import java.util.List;

/**
 * Ctrl+K Spotlight-style Command Palette modal searching Studio presets, views, actions, and skeleton objects.
 */
public final class CommandPaletteDialog extends EditorDialog {
    private static final int MAX_RESULTS = 45;
    private static final float ROW_HEIGHT = 28.0f;
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private static final Color SUBTLE_TEXT = new Color(0x64748BFF);

    private final EditorTextField searchField;
    private final Table resultsTable;
    private final EditorScrollPane resultsScrollPane;
    private final Label statusCountLabel;
    private final List<Table> rowTables = new ArrayList<>();

    private List<StudioCommand> allCommands = List.of();
    private List<StudioCommand> filteredCommands = List.of();
    private int selectedIndex = 0;

    public CommandPaletteDialog() {
        super(EditorGlobals.localize("Command Palette"), false);
        this.dimsBackground = true;
        this.autoCenter = false;
        this.savePosition = false;
        this.useSavedPosition = false;
        this.animateTitle = false;

        UiTheme theme = UiTheme.current();

        this.searchField = new EditorTextField("");
        this.searchField.setMessageText(EditorGlobals.localize("Search commands, views, presets, bones..."));

        Image searchIcon = new Image(EditorGlobals.skin.getDrawable("icon-search-magnifier"));
        searchIcon.setScaling(Scaling.none);

        Label escHintLabel = new Label("ESC", EditorGlobals.skin);
        escHintLabel.setColor(MUTED_TEXT);
        Container<Label> escPill = new Container<>(escHintLabel);
        escPill.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
        escPill.pad(2.0f, 6.0f, 2.0f, 6.0f);

        Table searchRow = new Table(EditorGlobals.skin);
        searchRow.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
        searchRow.pad(6.0f, 8.0f, 6.0f, 8.0f);
        searchRow.add(searchIcon).size(14.0f, 14.0f).padRight(7.0f);
        searchRow.add(this.searchField).growX().minWidth(0.0f).padRight(6.0f);
        searchRow.add(escPill).right();

        this.resultsTable = new Table(EditorGlobals.skin);
        this.resultsTable.top().left();
        this.resultsScrollPane = new EditorScrollPane(this.resultsTable);
        this.resultsScrollPane.setScrollingDisabled(true, false);
        this.resultsScrollPane.setFlickScroll(false);
        this.resultsScrollPane.setFadeScrollBars(true);

        Label navHint = new Label("Up/Down Navigate   Enter Run   Esc Close", EditorGlobals.skin);
        navHint.setColor(SUBTLE_TEXT);

        this.statusCountLabel = new Label("0 results", EditorGlobals.skin);
        this.statusCountLabel.setColor(MUTED_TEXT);

        Table footer = new Table();
        footer.add(navHint).left().expandX();
        footer.add(this.statusCountLabel).right();

        Table content = this.getContentTable();
        content.clearChildren();
        content.pad(8.0f, 10.0f, 10.0f, 10.0f);
        content.add(searchRow).width(470.0f).padBottom(7.0f).row();
        content.add(this.resultsScrollPane).width(470.0f).height(280.0f).padBottom(6.0f).row();
        content.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable(UiStyleNames.BG_DIVIDER))).growX().height(1.0f).padBottom(5.0f).row();
        content.add(footer).growX();

        this.searchField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                rebuildResults(searchField.getText());
            }
        });

        InputListener paletteKeyListener = new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Keys.ESCAPE) {
                    hide();
                    return true;
                }
                if (keycode == Keys.DOWN) {
                    moveSelection(1);
                    return true;
                }
                if (keycode == Keys.UP) {
                    moveSelection(-1);
                    return true;
                }
                if (keycode == Keys.ENTER || keycode == Keys.NUMPAD_ENTER) {
                    executeSelected();
                    return true;
                }
                return false;
            }
        };
        this.searchField.addCaptureListener(paletteKeyListener);
        this.addListener(paletteKeyListener);
        this.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (x < 0.0f || x > getWidth() || y < 0.0f || y > getHeight()) {
                    hide();
                    return true;
                }
                return false;
            }
        });
    }

    public void openPalette() {
        this.allCommands = CommandRegistry.collectLiveCommands();
        this.searchField.setText("");
        this.selectedIndex = 0;
        this.rebuildResults("");
        this.pack();
        this.show(EditorGlobals.stage);
        float stageW = EditorGlobals.stage.getWidth();
        float stageH = EditorGlobals.stage.getHeight();
        float px = Math.round((stageW - this.getWidth()) * 0.5f);
        float py = Math.max(24.0f, Math.round(stageH - this.getHeight() - 72.0f));
        this.setPosition(px, py);
        EditorGlobals.stage.setKeyboardFocus(this.searchField);
    }

    private void rebuildResults(String query) {
        this.filteredCommands = CommandRegistry.search(this.allCommands, query, MAX_RESULTS);
        this.selectedIndex = this.filteredCommands.isEmpty() ? -1 : 0;
        this.resultsTable.clearChildren();
        this.rowTables.clear();

        if (this.filteredCommands.isEmpty()) {
            Label emptyLabel = new Label(EditorGlobals.localize("No matching commands found."), EditorGlobals.skin);
            emptyLabel.setColor(MUTED_TEXT);
            this.resultsTable.add(emptyLabel).pad(18.0f).center().expandX();
            this.statusCountLabel.setText("0 results");
            return;
        }

        UiTheme theme = UiTheme.current();
        for (int i = 0; i < this.filteredCommands.size(); i++) {
            final int index = i;
            final StudioCommand cmd = this.filteredCommands.get(i);

            Label badgeLabel = new Label(cmd.category(), EditorGlobals.skin);
            badgeLabel.setColor(categoryColor(cmd.category(), theme));
            Container<Label> badge = new Container<>(badgeLabel);
            badge.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
            badge.pad(1.0f, 5.0f, 1.0f, 5.0f);
            badge.setTouchable(Touchable.disabled);

            Label titleLabel = new Label(cmd.title(), EditorGlobals.skin);
            titleLabel.setColor(theme.textPrimary);
            titleLabel.setEllipsis(true);
            titleLabel.setTouchable(Touchable.disabled);

            Table row = new Table(EditorGlobals.skin);
            row.setTouchable(Touchable.enabled);
            row.pad(3.0f, 7.0f, 3.0f, 7.0f);
            row.add(badge).width(68.0f).left().padRight(8.0f);
            row.add(titleLabel).left().expandX().fillX().minWidth(0.0f);

            if (!cmd.subtitle().isBlank()) {
                Label subLabel = new Label(cmd.subtitle(), EditorGlobals.skin);
                subLabel.setColor(SUBTLE_TEXT);
                subLabel.setEllipsis(true);
                subLabel.setTouchable(Touchable.disabled);
                row.add(subLabel).right().maxWidth(130.0f).padLeft(6.0f);
            }
            if (!cmd.shortcut().isBlank()) {
                Label keyLabel = new Label(cmd.shortcut(), EditorGlobals.skin);
                keyLabel.setColor(MUTED_TEXT);
                keyLabel.setTouchable(Touchable.disabled);
                Container<Label> keyPill = new Container<>(keyLabel);
                keyPill.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
                keyPill.pad(1.0f, 5.0f, 1.0f, 5.0f);
                keyPill.setTouchable(Touchable.disabled);
                row.add(keyPill).right().padLeft(6.0f);
            }

            row.addListener(new HoverCursorInputListener(EditorCursor.hand) {
                @Override
                public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                    super.enter(event, x, y, pointer, fromActor);
                    if (pointer == -1 && index != selectedIndex) {
                        selectedIndex = index;
                        refreshRowHighlights();
                    }
                }
            });
            row.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    executeCommand(cmd);
                }
            });

            this.rowTables.add(row);
            this.resultsTable.add(row).growX().minHeight(ROW_HEIGHT).padBottom(2.0f).row();
        }

        this.statusCountLabel.setText(this.filteredCommands.size() + (this.filteredCommands.size() == 1 ? " result" : " results"));
        this.refreshRowHighlights();
        this.resultsScrollPane.setScrollY(0.0f);
    }

    private void moveSelection(int delta) {
        if (this.filteredCommands.isEmpty()) {
            return;
        }
        int size = this.filteredCommands.size();
        this.selectedIndex = ((this.selectedIndex + delta) % size + size) % size;
        this.refreshRowHighlights();
        this.scrollToSelectedRow();
    }

    private void scrollToSelectedRow() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.rowTables.size()) {
            return;
        }
        this.resultsTable.validate();
        Table row = this.rowTables.get(this.selectedIndex);
        this.resultsScrollPane.scrollTo(0.0f, row.getY(), this.resultsTable.getWidth(), row.getHeight());
    }

    private void refreshRowHighlights() {
        Drawable selectedDrawable = EditorGlobals.skin.getDrawable(UiStyleNames.BG_PILL_SETUP);
        for (int i = 0; i < this.rowTables.size(); i++) {
            this.rowTables.get(i).setBackground(i == this.selectedIndex ? selectedDrawable : null);
        }
    }

    private void executeSelected() {
        if (this.selectedIndex < 0 || this.selectedIndex >= this.filteredCommands.size()) {
            return;
        }
        this.executeCommand(this.filteredCommands.get(this.selectedIndex));
    }

    private void executeCommand(StudioCommand command) {
        if (command == null) {
            return;
        }
        this.hide();
        Gdx.app.postRunnable(command.action());
    }

    private static Color categoryColor(String category, UiTheme theme) {
        return switch (category) {
            case StudioCommand.CAT_VIEW, StudioCommand.CAT_PRESET -> theme.accentCyan;
            case StudioCommand.CAT_ANIMATION -> theme.accentAnimate;
            case StudioCommand.CAT_BONE -> new Color(0x34D399FF);
            case StudioCommand.CAT_CONSTRAINT -> new Color(0xA78BFAFF);
            default -> MUTED_TEXT;
        };
    }
}
