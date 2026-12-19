package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.Preferences;
import com.ownProject.rigflow.editor.backend.LwjglApplication;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import java.io.File;

public abstract class FileBrowser extends Table {
    private String dialogTitle;
    private String filterDescription;
    private String[] filterExtensions;
    final RecentPathType recentPathType;
    final RecentPathType secondaryRecentPathType;
    final boolean selectFolders;
    final boolean mustExist;
    final boolean isEmbedded;
    Array<Entry> fileEntries = new Array<>(0);
    Array<Entry> folderEntries = new Array<>(0);
    private Table filesTable;
    private Table foldersTable;
    Drawable selectionRoundDrawable;
    Drawable downRoundDrawable;
    Drawable paddedSelectionDrawable;
    Drawable downDrawable;
    EditorScrollPane filesScrollPane;
    EditorScrollPane foldersScrollPane;
    public EditorTextField textField;
    private ImageButton addFavoriteButton;
    String initialPath;
    FileHandle selectedFile;
    private Preferences preferences = ((LwjglApplication)Gdx.app).getEditorPreferences();
    public boolean moveToTop;

    public FileBrowser(String title, String description, String[] extensions, RecentPathType primaryType, RecentPathType secondaryType, boolean foldersOnly, boolean existingOnly, String startPath, boolean embedded, boolean promote) {
        super(EditorGlobals.skin);
        if (description != null && extensions == null) {
            throw new IllegalArgumentException("fileExtensions cannot be null if fileType is not null.");
        }
        this.initialPath = startPath;
        this.dialogTitle = title;
        this.filterDescription = description;
        this.filterExtensions = extensions == null ? new String[]{} : extensions;
        this.recentPathType = primaryType;
        this.secondaryRecentPathType = secondaryType;
        this.selectFolders = foldersOnly;
        this.mustExist = existingOnly;
        this.isEmbedded = embedded;
        this.moveToTop = promote;
        this.selectionRoundDrawable = EditorGlobals.skin.getDrawable("selection-round");
        this.downRoundDrawable = EditorGlobals.skin.getDrawable("down-round");
        this.paddedSelectionDrawable = EditorGlobals.skin.newDrawable("selection-round");
        this.paddedSelectionDrawable.setLeftWidth(7.0f);
        this.paddedSelectionDrawable.setRightWidth(7.0f);
        this.downDrawable = EditorGlobals.skin.newDrawable(this.paddedSelectionDrawable, EditorGlobals.skin.getColor("down"));
        this.filesTable = new Table(EditorGlobals.skin);
        this.filesTable.pad(this.isEmbedded ? 0.0f : 6.0f).padRight(new Value() {
            @Override
            public float get(Actor actor) {
                if (isEmbedded) {
                    return filesScrollPane.isScrollY() ? 1.0f : 0.0f;
                }
                return 6.0f;
            }
        }).top().left().defaults().growX();
        this.foldersTable = new Table(EditorGlobals.skin);
        this.foldersTable.pad(this.isEmbedded ? 0.0f : 6.0f).padRight(new Value() {
            @Override
            public float get(Actor actor) {
                if (isEmbedded) {
                    return foldersScrollPane.isScrollY() ? 1.0f : 0.0f;
                }
                return 6.0f;
            }
        }).top().left().defaults().growX();
        this.addFavoriteButton = EditorGlobals.createImageButton("newGray", UiStyleNames.BTN_GHOST_ACTION);
        this.addFavoriteButton.getImageCell().padBottom(1.0f);
        Drawable groupBackground = EditorGlobals.skin.newDrawable("bg-group");
        groupBackground.setLeftWidth(0.0f);
        groupBackground.setRightWidth(0.0f);
        groupBackground.setTopHeight(0.0f);
        groupBackground.setBottomHeight(0.0f);
        this.filesScrollPane = new EditorScrollPane(this.filesTable, this.isEmbedded ? "round-dim" : "round");
        this.filesScrollPane.setScrollingDisabled(true, false);
        ScrollPaneStyle filesScrollStyle = new ScrollPaneStyle(this.filesScrollPane.getStyle());
        if (!this.isEmbedded) {
            filesScrollStyle.background = groupBackground;
        }
        this.filesScrollPane.setStyle(filesScrollStyle);
        this.filesScrollPane.showFadeEdges = false;
        this.filesScrollPane.reserveScrollBarWidth = true;
        this.foldersScrollPane = new EditorScrollPane(this.foldersTable, this.isEmbedded ? "round-dim" : "round");
        this.foldersScrollPane.setScrollingDisabled(true, false);
        ScrollPaneStyle foldersScrollStyle = new ScrollPaneStyle(this.foldersScrollPane.getStyle());
        if (!this.isEmbedded) {
            foldersScrollStyle.background = groupBackground;
        }
        this.foldersScrollPane.setStyle(foldersScrollStyle);
        this.foldersScrollPane.showFadeEdges = false;
        this.foldersScrollPane.reserveScrollBarWidth = true;
        this.textField = new EditorTextField("");
        new EditorTooltip(this.addFavoriteButton, EditorGlobals.localizeTooltip("Add a favorite folder"));
        Table filterTable = new Table(EditorGlobals.skin).padTop(6.0f);
        Label filterLabel = filterTable.add(EditorGlobals.localize("Filter:")).space(5.0f).padTop(-1.0f).padBottom(1.0f).getActor();
        if (this.isEmbedded) {
            filterLabel.setColor(UiTheme.current().textMuted);
        }
        filterTable.add(this.textField).width(this.isEmbedded ? 190.0f : 145.0f);
        Table table = EditorGlobals.rowTable(4);
        Label foldersLabel = EditorGlobals.createHeaderLabel(EditorGlobals.localize("Folders:"));
        if (this.isEmbedded) {
            foldersLabel.setColor(UiTheme.current().textSecondary);
        }
        table.add(foldersLabel).left().padLeft(8.0f).padBottom(-2.0f).expandX();
        table.add(this.addFavoriteButton).height(EditorGlobals.buttonHeight).right().padRight(-1 + (this.isEmbedded ? -6 : 0));
        this.defaults().space(4.0f);
        this.row().minWidth(0.0f);
        boolean splitEmbedded = this.isEmbedded && !this.selectFolders;
        if (!this.selectFolders) {
            Label filesLabel = EditorGlobals.createHeaderLabel(EditorGlobals.localize("Files:"));
            if (this.isEmbedded) {
                filesLabel.setColor(UiTheme.current().textSecondary);
            }
            this.add(filesLabel).left().padLeft(8.0f).padRight(6.0f).padBottom(-2.0f);
            if (splitEmbedded) {
                this.add().width(1.0f);
            }
        }
        this.add(table).growX();
        if (this.isEmbedded) {
            this.row().padTop(1.0f).minSize(0.0f, 50.0f).prefWidth(0.0f).minWidth(0.0f);
        } else {
            this.row().padTop(1.0f).minSize(EditorGlobals.scaleCeil(135.0f));
        }
        if (!this.selectFolders) {
            this.add(this.filesScrollPane).grow().padRight(2.0f);
            if (splitEmbedded) {
                this.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).width(1.0f).pad(0.0f, 8.0f, 0.0f, 8.0f).fillY();
            }
        }
        this.add(this.foldersScrollPane).grow();
        this.row();
        this.add(filterTable).colspan(this.selectFolders ? 1 : (splitEmbedded ? 3 : 2));
        this.addFavoriteButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String startPath = RecentPaths.getMostRecentPath(recentPathType, true, true);
                new AddFavoriteFolderNativeDialog(FileBrowser.this, EditorGlobals.localize("Add Favorite Folder"), null, new String[0], startPath);
            }
        });
        this.textField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                applyFilter(textField.getText().toLowerCase());
            }
        });
        this.textField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER) {
                    handleAction("enter");
                    return true;
                }
                return false;
            }
        });
        this.addCaptureListener(new InputListener() {
            @Override
            public boolean keyTyped(InputEvent inputEvent, char ch) {
                if (ch != '\u0000') {
                    if (EditorGlobals.stage.getKeyboardFocus() == FileBrowser.this) {
                        EditorGlobals.stage.setKeyboardFocus(textField);
                        textField.fire(inputEvent);
                    }
                }
                return false;
            }
        });
        this.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (EditorGlobals.stage.getKeyboardFocus() != textField) {
                    if (keycode == Keys.ENTER) {
                        handleAction("enter");
                        return true;
                    }
                    if (keycode == Keys.V && EditorGlobals.isCtrlDown() || keycode == Keys.INSERT && EditorGlobals.isShiftDown()) {
                        pasteClipboardPath();
                        return true;
                    }
                    if (keycode == Keys.SPACE || keycode == Keys.B && EditorGlobals.isAltDown()) {
                        handleAction("browse");
                        onFileAccepted();
                        return true;
                    }
                }
                return false;
            }
        });
        this.rebuildEntries();
    }

    public final void pasteClipboardPath() {
        String clipboard = this.preferences.getContents();
        if (!clipboard.isEmpty()) {
            FileHandle fileHandle = new FileHandle(clipboard);
            boolean handled;
            if (!fileHandle.exists()) {
                handled = false;
            } else {
                String folderPath = null;
                if (this.selectFolders) {
                    if (!fileHandle.isDirectory()) {
                        folderPath = fileHandle.parent().file().getAbsolutePath();
                    }
                } else if (fileHandle.isDirectory()) {
                    folderPath = fileHandle.file().getAbsolutePath();
                }
                if (folderPath != null) {
                    if (folderPath.trim().length() == 0) {
                        handled = false;
                    } else {
                        String initialPath = this.initialPath;
                        this.initialPath = folderPath;
                        this.handleAction("browse");
                        this.initialPath = initialPath;
                        handled = true;
                    }
                } else {
                    FileHandle acceptedFile = this.acceptFile(fileHandle);
                    if (acceptedFile != null) {
                        RecentPaths.addRecentPath(this.recentPathType, this.selectFolders, acceptedFile.file().getAbsolutePath(), this.moveToTop);
                        this.selectedFile = acceptedFile;
                        this.onFileAccepted();
                        handled = true;
                    } else {
                        handled = false;
                    }
                }
            }
            if (!handled) {
                this.textField.setText(clipboard);
                EditorGlobals.stage.setKeyboardFocus(this.textField);
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        focusBrowser();
                    }
                });
            }
        }
    }

    public final void rebuildEntries() {
        this.fileEntries.clear();
        if (!this.selectFolders) {
            for (RecentPath recentFile : RecentPaths.listRecentPaths(this.recentPathType, this.secondaryRecentPathType, false, true, true, this.initialPath, -1)) {
                this.fileEntries.add(new Entry(this, this.recentPathType, recentFile, true, true));
            }
        }
        this.folderEntries.clear();
        for (RecentPath recentFolder : RecentPaths.listRecentPaths(this.recentPathType, this.secondaryRecentPathType, true, true, true, this.selectFolders ? this.initialPath : null, -1)) {
            this.folderEntries.add(new Entry(this, RecentPathType.dirs, recentFolder, this.selectFolders, this.selectFolders));
        }
        Cell<EditorScrollPane> filesCell = this.getCell(this.filesScrollPane);
        Cell<EditorScrollPane> foldersCell = this.getCell(this.foldersScrollPane);
        if (!this.selectFolders) {
            filesCell.prefWidth(Value.prefWidth);
        }
        foldersCell.prefWidth(Value.prefWidth);
        this.applyFilter("");
        if (!this.selectFolders) {
            filesCell.prefWidth(this.filesScrollPane.getPrefWidth());
        }
        foldersCell.prefWidth(this.foldersScrollPane.getPrefWidth());
        String filter = this.textField.getText().toLowerCase();
        if (filter.length() > 0) {
            this.applyFilter(filter);
        }
        this.filesScrollPane.setScrollY(0.0f);
        this.filesScrollPane.updateVisualScroll();
        this.filesScrollPane.setScrollbarsVisible(false);
        this.foldersScrollPane.setScrollY(0.0f);
        this.foldersScrollPane.updateVisualScroll();
        this.foldersScrollPane.setScrollbarsVisible(false);
    }

    public final void applyFilter(String filter) {
        filter = filter.replace('\\', '/');
        this.filesTable.clearChildren();
        for (Entry fileBrowserEntry : this.fileEntries) {
            if (filter.length() != 0 && !fileBrowserEntry.searchText.contains(filter)) continue;
            this.filesTable.add(fileBrowserEntry).row();
        }
        this.foldersTable.clearChildren();
        for (Entry fileBrowserEntry : this.folderEntries) {
            if (filter.length() != 0 && !fileBrowserEntry.searchText.contains(filter)) continue;
            this.foldersTable.add(fileBrowserEntry).row();
        }
    }

    public final FileHandle findSelectedFile() {
        FileHandle selection = null;
        if (!this.selectFolders && this.filesTable.hasChildren()) {
            if (!this.textField.getText().isEmpty()) {
                selection = ((Entry)this.filesTable.getChild(0)).recentPath.file;
            } else {
                Array<RecentPath> array = new Array<>();
                for (Actor fileActor : this.filesTable.getChildren()) {
                    array.add(((Entry)fileActor).recentPath);
                }
                array.sort();
                selection = array.first().file;
            }
        } else if (this.selectFolders && this.foldersTable.hasChildren()) {
            if (!this.textField.getText().isEmpty()) {
                selection = ((Entry)this.foldersTable.getChild(0)).recentPath.file;
            } else {
                Array<RecentPath> array = new Array<>();
                for (Actor folderActor : this.foldersTable.getChildren()) {
                    array.add(((Entry)folderActor).recentPath);
                }
                array.sort();
                selection = array.first().file;
            }
        } else if (!this.textField.getText().isEmpty()) {
            selection = new FileHandle(this.textField.getText());
        }
        if (selection == null || !selection.exists()) {
            return null;
        }
        return selection;
    }

    public final void handleAction(Object action) {
        if (action.equals("browse")) {
            FileHandle fileHandle = null;
            if (this.initialPath != null && this.initialPath.trim().length() > 0) {
                fileHandle = new FileHandle(this.initialPath);
                if (!fileHandle.exists()) {
                    fileHandle = fileHandle.parent();
                    if (!fileHandle.exists()) {
                        fileHandle = null;
                    }
                }
            }
            if (fileHandle == null) {
                String recentPath = RecentPaths.getMostRecentPath(this.recentPathType, this.selectFolders, this.mustExist);
                if (recentPath != null) {
                    fileHandle = new FileHandle(recentPath);
                }
            }
            this.showNativeDialog(fileHandle);
            return;
        }
        if (action.equals("enter")) {
            FileHandle fileHandle = this.findSelectedFile();
            if (fileHandle == null) {
                if (!this.textField.getText().isEmpty() && !this.selectFolders && this.foldersTable.hasChildren()) {
                    this.showNativeDialog(((Entry)this.foldersTable.getChild(0)).recentPath.file);
                }
                return;
            }
            FileHandle acceptedFile = this.acceptFile(fileHandle);
            if (acceptedFile != null) {
                RecentPaths.addRecentPath(this.recentPathType, this.selectFolders, acceptedFile.file().getAbsolutePath(), this.moveToTop);
                this.selectedFile = acceptedFile;
                this.onFileAccepted();
            }
        }
    }

    public final void showNativeDialog(FileHandle initialFile) {
        new FileBrowserNativeDialog(this, this.dialogTitle, this.filterDescription, this.filterExtensions, initialFile);
    }

    protected void onNativeFileChosen(FileHandle file) {
        this.onFileAccepted();
    }

    protected void onFileAccepted() {
    }

    public final void focusBrowser() {
        if (EditorGlobals.stage.getKeyboardFocus() != this.textField) {
            EditorGlobals.stage.setKeyboardFocus(this);
        }
    }

    protected abstract FileHandle acceptFile(FileHandle file);

    static final class Entry extends Table implements Disableable {
        final RecentPath recentPath;
        final String searchText;
        final ImageButton iconButton;
        final ImageButton favoriteButton;
        private FileBrowserEntryLabel nameLabel;
        private ClickListener rowClickListener;
        final FileBrowser fileBrowser;

        public Entry(FileBrowser browser, RecentPathType recentPathType, RecentPath path, boolean iconClickable, boolean acceptOnClick) {
            super(EditorGlobals.skin);
            this.fileBrowser = browser;
            this.recentPath = path;
            this.searchText = path.resolved.toLowerCase().replace('\\', '/');
            this.favoriteButton = EditorGlobals.createToggleImageButton("favorite", "blank");
            this.favoriteButton.pad(-1.0f, 5.0f, 1.0f, 5.0f);
            this.favoriteButton.setChecked(path.favorite);
            ImageButton.ImageButtonStyle style = this.favoriteButton.getStyle();
            style.over = browser.paddedSelectionDrawable;
            style.down = browser.downDrawable;
            this.nameLabel = new FileBrowserEntryLabel(path.text);
            float labelMinWidth = Math.min(EditorGlobals.scaleCeil(265.0f), this.nameLabel.getPrefWidth() + 5.0f);
            this.nameLabel.setWrap(true);
            if (browser.isEmbedded) {
                labelMinWidth = 0.0f;
                this.nameLabel.setEllipsis(true);
            }
            this.iconButton = EditorGlobals.createImageButton("folder", "hover");
            ImageButton.ImageButtonStyle iconButtonStyle = this.iconButton.getStyle();
            iconButtonStyle.over = browser.paddedSelectionDrawable;
            iconButtonStyle.down = browser.downDrawable;
            iconButtonStyle.imageOver = iconButtonStyle.imageUp;
            iconButtonStyle.imageUp = EditorGlobals.skin.getDrawable(recentPathType.itemName);
            if (!iconClickable) {
                this.iconButton.setTouchable(Touchable.disabled);
            }
            this.iconButton.padTop(0.0f);
            this.iconButton.padBottom(-1.0f);
            this.setTouchable(Touchable.enabled);
            this.pad(browser.isEmbedded ? 3.0f : -1.0f, browser.isEmbedded ? 6.0f : 5.0f, browser.isEmbedded ? 3.0f : 1.0f, browser.isEmbedded ? 6.0f : 5.0f);
            this.add(this.iconButton).minWidth(Value.prefWidth).pad(1.0f, -5.0f, -1.0f, -5.0f).fillY();
            this.add(this.nameLabel).growX().left().spaceLeft(6.0f).minWidth(labelMinWidth);
            this.add(this.favoriteButton).pad(1.0f, -4.0f, -1.0f, -5.0f).growY();
            this.addListener(new HotkeyTooltip(path.file.file().getAbsolutePath(), null, 500.0f));
            this.rowClickListener = new ClickListener(-1) {
                @Override
                public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                    super.enter(inputEvent, x, y, pointer, fromActor);
                    if (inputEvent.getTarget().isDescendantOf(iconButton)) {
                        return;
                    }
                    if (inputEvent.getTarget().isDescendantOf(favoriteButton)) {
                        return;
                    }
                    background(fileBrowser.selectionRoundDrawable);
                }

                @Override
                public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                    super.exit(inputEvent, x, y, pointer, toActor);
                    if (toActor == null || toActor.isDescendantOf(iconButton) || toActor.isDescendantOf(favoriteButton) || !toActor.isDescendantOf(Entry.this)) {
                        background((Drawable)null);
                    }
                }

                @Override
                public void clicked(InputEvent inputEvent, float x, float y) {
                    if (this.getPressedButton() == Input.Buttons.RIGHT) {
                        String target = EditorGlobals.canonicalPath(path.file.file());
                        if (fileBrowser.initialPath != null && target.replace('\\', '/').equals(EditorGlobals.canonicalPath(new File(fileBrowser.initialPath)).replace('\\', '/'))) {
                            fileBrowser.initialPath = null;
                        }
                        RecentPaths.removeRecentPath(fileBrowser.recentPathType, recentPathType == RecentPathType.dirs, target);
                        if (fileBrowser.secondaryRecentPathType != null) {
                            RecentPaths.removeRecentPath(fileBrowser.secondaryRecentPathType, recentPathType == RecentPathType.dirs, target);
                        }
                        RecentPaths.removeRecentPath(recentPathType, recentPathType == RecentPathType.dirs, target);
                        fileBrowser.rebuildEntries();
                        return;
                    }
                    if (acceptOnClick) {
                        if (fileBrowser.mustExist && !path.file.exists()) {
                            fileBrowser.rebuildEntries();
                        } else {
                            FileHandle fileHandle = fileBrowser.acceptFile(path.file);
                            if (fileHandle != null) {
                                RecentPaths.addRecentPath(fileBrowser.recentPathType, fileBrowser.selectFolders, fileHandle.file().getAbsolutePath(), fileBrowser.moveToTop);
                                fileBrowser.selectedFile = fileHandle;
                                fileBrowser.onFileAccepted();
                            }
                        }
                    } else {
                        fileBrowser.showNativeDialog(path.file);
                    }
                }
            };
            this.addListener(this.rowClickListener);
            this.favoriteButton.addListener(new ClickListener() {
                @Override
                public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                    super.touchDown(inputEvent, x, y, pointer, button);
                    inputEvent.stop();
                    return true;
                }

                @Override
                public void clicked(InputEvent inputEvent, float x, float y) {
                    RecentPaths.setFavorite(path.path, favoriteButton.isChecked());
                }
            });
            this.iconButton.addListener(new ClickListener() {
                @Override
                public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                    super.touchDown(inputEvent, x, y, pointer, button);
                    inputEvent.stop();
                    return true;
                }

                @Override
                public void clicked(InputEvent inputEvent, float x, float y) {
                    fileBrowser.showNativeDialog(path.file);
                }
            });
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            if (this.getBackground() != null) {
                this.setBackground(this.rowClickListener.isVisualPressed() ? this.fileBrowser.downRoundDrawable : this.fileBrowser.selectionRoundDrawable);
            }
            super.draw(batch, parentAlpha);
            ClickListener clickListener = this.rowClickListener;
            if (this.rowClickListener.isVisualPressed() != clickListener.isPressed()) {
                Gdx.graphics.requestRendering();
            }
        }

        @Override
        public String toString() {
            return "open|" + this.recentPath.toString();
        }

        private boolean disabled;

        @Override
        public boolean isDisabled() {
            return this.disabled;
        }

        @Override
        public void setDisabled(boolean disabled) {
            this.disabled = disabled;
        }

        public static final class FileBrowserEntryLabel extends Label {
            public FileBrowserEntryLabel(CharSequence charSequence) {
                super(charSequence, EditorGlobals.skin);
            }

            @Override
            public void layout() {
                BitmapFont fontData = this.getStyle().font;
                BitmapFont.BitmapFontData data = fontData.getData();
                data.markupEnabled = true;
                super.layout();
                data.markupEnabled = false;
            }
        }
    }
}
