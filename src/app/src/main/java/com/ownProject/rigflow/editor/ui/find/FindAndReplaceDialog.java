package com.ownProject.rigflow.editor.ui.find;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldListener;
import com.badlogic.gdx.scenes.scene2d.ui.Value.Fixed;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuItemButton;
import com.ownProject.rigflow.editor.ui.menu.SelectionPopupMenu;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.util.regex.Pattern;

public final class FindAndReplaceDialog extends EditorDialog {
    private static Class<?>[][] typeClasses = new Class<?>[][]{{SkeletonModel.class}, {BoneModel.class}, {SlotModel.class}, {RegionAttachmentModel.class}, {MeshAttachmentModel.class}, {BoundingBoxAttachmentModel.class}, {PathAttachmentModel.class}, {PointAttachmentModel.class}, {ClippingAttachmentModel.class}, {SkinPlaceholderModel.class}, {SkinModel.class}, {AnimationModel.class}, {EventModel.class}, {IkConstraintModel.class, TransformConstraintModel.class, PathConstraintModel.class}};
    private static String[] typeIconNames = new String[]{"icon-skeleton", "icon-bone", "icon-slot-colored", "icon-region", "icon-mesh", "icon-boundingBox-colored", "icon-path-colored", "icon-point-colored", "icon-clipping-colored", "icon-skinPlaceholder", "icon-skin", "icon-animation", "icon-event", "icon-constraints"};
    private static String[] typeDisplayNames = new String[]{EditorGlobals.localize("Skeleton"), EditorGlobals.localize("Bone"), EditorGlobals.localize("Slot"), EditorGlobals.localize("Region"), EditorGlobals.localize("Mesh"), EditorGlobals.localize("Bounding Box"), EditorGlobals.localize("Path"), EditorGlobals.localize("Point"), EditorGlobals.localize("Clipping"), EditorGlobals.localize("Skin Placeholder"), EditorGlobals.localize("Skin"), EditorGlobals.localize("Animation"), EditorGlobals.localize("Event"), EditorGlobals.localize("Constraint")};
    private final Array<Object> scopeItems = new Array<>();
    private final Array<Object> typeFilteredItems = new Array<>();
    EditorTextField findField;
    private EditorTextField replaceField;
    private CheckBox matchCaseCheckBox;
    private CheckBox firstOccurrenceCheckBox;
    private CheckBox regularExpressionCheckBox;
    Table resultsTable;
    float hoverRow = -1.0f;
    private boolean isPatternValid;
    SelectionPopupMenu typesPopupMenu;
    private SelectionPopupMenu scopePopupMenu;
    private final IntArray selectedTypeIndices = new IntArray();
    private Label countLabel;
    private EditorCheckBox showFoldersCheckBox;
    private final Array<FindReplaceEntry> resultEntries = new Array<>();
    private final Array<FindReplaceEntry> previousResultEntries = new Array<>();
    private final ObjectMap<SkeletonModel, String> skeletonNames = new ObjectMap<>();
    private PopupMenuItemButton nameFieldButton;
    private PopupMenuItemButton pathFieldButton;
    private PopupMenuItemButton entireProjectButton;
    private PopupMenuItemButton treeSelectionButton;
    private PopupMenuItemButton currentSkinButton;
    boolean isUpdating;
    private boolean hasExecuted;
    private Drawable arrowReplaceDrawable;
    private Drawable redArrowReplaceDrawable;
    private Drawable greenArrowReplaceDrawable;
    private Drawable folderDrawable;
    public Array<Object> treeSelectionItems;
    public final Array<Object> projectItems = new Array<>();
    public final Array<AttachmentModel> currentSkinItems = new Array<>();

    public FindAndReplaceDialog() {
        super(EditorGlobals.localize("Find and Replace"));
        this.setResizable(true);
        this.arrowReplaceDrawable = EditorGlobals.skin.getDrawable("icon-arrowReplace");
        this.greenArrowReplaceDrawable = EditorGlobals.skin.newDrawable("icon-arrowReplace", Color.GREEN);
        this.redArrowReplaceDrawable = EditorGlobals.skin.newDrawable("icon-arrowReplace", Color.RED);
        this.folderDrawable = EditorGlobals.skin.getDrawable("icon-folder");
        this.findField = new EditorTextField("");
        this.replaceField = new EditorTextField("");
        this.matchCaseCheckBox = new EditorCheckBox(EditorGlobals.localize("Match case"));
        this.firstOccurrenceCheckBox = new EditorCheckBox(EditorGlobals.localize("First occurrence"));
        this.firstOccurrenceCheckBox.setChecked(true);
        this.regularExpressionCheckBox = new EditorCheckBox(EditorGlobals.localize("Regular expression"));
        Drawable rowHoverDrawable = EditorGlobals.skin.getDrawable("over-round");
        this.resultsTable = new Table(EditorGlobals.skin) {
            @Override
            public void drawBackground(Batch batch, float x, float y, float parentAlpha) {
                super.drawBackground(batch, x, y, parentAlpha);
                if (hoverRow != -1.0f) {
                    float rowHeight = resultsTable.getRowHeight(0);
                    float rowY = this.getHeight() - this.getPadTop() - rowHeight - hoverRow * rowHeight;
                    rowHoverDrawable.draw(batch, this.getX(), this.getY() + rowY, this.getWidth() - 4.0f, rowHeight - 1.0f);
                }
            }
        };
        this.resultsTable.pad(-1.0f, 5.0f, 6.0f, 6.0f).top().left();
        this.resultsTable.setTouchable(Touchable.enabled);
        EditorScrollPane resultsScrollPane = new EditorScrollPane(this.resultsTable);
        resultsScrollPane.showFadeEdges = false;
        ScrollPaneStyle scrollPaneStyle = new ScrollPaneStyle(resultsScrollPane.getStyle());
        NinePatchDrawable background = new NinePatchDrawable((NinePatchDrawable)EditorGlobals.skin.getDrawable("bg-dark-border"));
        scrollPaneStyle.background = background;
        background.setTopHeight(5.0f);
        background.setLeftWidth(5.0f);
        background.setMinWidth(0.0f);
        background.setRightWidth(1.0f);
        background.setBottomHeight(1.0f);
        resultsScrollPane.setStyle(scrollPaneStyle);
        resultsScrollPane.setScrollbarsOnTop(true);
        resultsScrollPane.invalidate();
        ImageTextButton noneButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("None"), "none");
        ImageTextButton allButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("All"), "all");
        this.countLabel = new Label("", EditorGlobals.skin);
        this.showFoldersCheckBox = new EditorCheckBox(EditorGlobals.localize("Show folders"));
        ImageButton helpButton = new ImageButton(EditorGlobals.skin, "help");
        helpButton.getImage().setScaling(Scaling.none);
        Table optionsTable = new Table(EditorGlobals.skin).left();
        optionsTable.defaults().space(0.0f, 10.0f, 0.0f, 10.0f).left();
        optionsTable.add(EditorGlobals.rowTable(6, this.matchCaseCheckBox, this.firstOccurrenceCheckBox)).colspan(2).row();
        optionsTable.add(this.regularExpressionCheckBox);
        optionsTable.add(helpButton).size(EditorGlobals.buttonHeight - 3.0f).padTop(3.0f).bottom().expandX();
        SelectionPopupMenu fieldMenu = new SelectionPopupMenu();
        this.nameFieldButton = fieldMenu.addItem(null, EditorGlobals.localize("Name"), null);
        this.pathFieldButton = fieldMenu.addItem(null, EditorGlobals.localize("Path#file"), null);
        new EditorButtonGroup(this.pathFieldButton, this.nameFieldButton);
        this.scopePopupMenu = new SelectionPopupMenu();
        this.entireProjectButton = this.scopePopupMenu.addItem(null, EditorGlobals.localize("Entire project"), null);
        this.treeSelectionButton = this.scopePopupMenu.addItem(null, EditorGlobals.localize("Tree selection"), null);
        this.currentSkinButton = this.scopePopupMenu.addItem(null, EditorGlobals.localize("Current skin"), null);
        new EditorButtonGroup(this.treeSelectionButton, this.currentSkinButton, this.entireProjectButton);
        this.typesPopupMenu = new SelectionPopupMenu();
        this.typesPopupMenu.background((Drawable)null).pad(0.0f, 0.0f, 0.0f, 5.0f);
        int typeCount = typeIconNames.length;
        for (int j = 0; j < typeCount; ++j) {
            this.typesPopupMenu.addItem(typeIconNames[j], typeDisplayNames[j], null);
        }
        Container container = new Container(new EditorScrollPane(this.typesPopupMenu));
        container.setBackground(EditorGlobals.skin.getDrawable("bg-panel-dark"));
        container.pad(6.0f, 6.0f, 6.0f, 1.0f).fill().minHeight(Fixed.valueOf(75.0f));
        Table formTable = new Table(EditorGlobals.skin);
        formTable.defaults().space(6.0f);
        formTable.columnDefaults(0).right().top();
        formTable.columnDefaults(1).left().fillX();
        formTable.add(EditorGlobals.localize("Find:"));
        formTable.add(this.findField).row();
        formTable.add(EditorGlobals.localize("Replace:"));
        formTable.add(this.replaceField).row();
        formTable.add(EditorGlobals.localize("Options:")).padTop(-4.0f);
        formTable.add(optionsTable).pad(-2.0f, 0.0f, 1.0f, 0.0f).row();
        formTable.add(EditorGlobals.localize("Scope:")).padTop(6.0f);
        formTable.add(this.scopePopupMenu).row();
        formTable.add(EditorGlobals.localize("Field:")).padTop(6.0f);
        formTable.add(fieldMenu).row();
        formTable.add(EditorGlobals.localize("Types:")).padTop(6.0f);
        formTable.add(container).growX().row();
        Table table = new Table();
        table.defaults().space(5.0f);
        table.add(resultsScrollPane).minWidth(350.0f).expand().fill().colspan(4).row();
        table.add(this.showFoldersCheckBox).spaceRight(9.0f).padBottom(-1.0f);
        table.add(this.countLabel).padLeft(3.0f).padBottom(1.0f).expandX();
        table.add(allButton).padBottom(-1.0f).padTop(1.0f);
        table.add(noneButton).padBottom(-1.0f).padTop(1.0f);
        Table contentTable = this.getContentTable();
        contentTable.pad(10.0f);
        contentTable.defaults().space(6.0f);
        contentTable.add(formTable).top();
        contentTable.add(table).spaceLeft(8.0f).expand().fill();
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Replace"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        EditorGlobals.addListenerToAll(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (typesPopupMenu == null) {
                    return;
                }
                resetResults();
            }
        }, this.typesPopupMenu, this.scopePopupMenu, fieldMenu);
        TextFieldListener findFieldFilter = (TextFieldListener)(new TextFieldListener() {
            @Override
            public void keyTyped(TextField textField, char ch) {
                resetResults();
            }
        });
        this.findField.setTextFieldListener(findFieldFilter);
        TextFieldListener replaceFieldFilter = (TextFieldListener)(new TextFieldListener() {
            @Override
            public void keyTyped(TextField textField, char ch) {
                resetResults();
            }
        });
        this.replaceField.setTextFieldListener(replaceFieldFilter);
        this.matchCaseCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                resetResults();
            }
        });
        this.firstOccurrenceCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                resetResults();
            }
        });
        this.regularExpressionCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                resetResults();
            }
        });
        this.entireProjectButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateScope();
            }
        });
        this.treeSelectionButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateScope();
            }
        });
        this.currentSkinButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateScope();
            }
        });
        this.showFoldersCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                resetResults();
            }
        });
        this.resultsTable.addListener(new ClickListener() {
            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                hoverRow = resultsTable.getRow(y + 3.0f);
                return false;
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (actor == null || !resultsTable.isAscendantOf(actor)) {
                    hoverRow = -1.0f;
                }
                super.exit(inputEvent, x, y, pointer, actor);
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                int row = resultsTable.getRow(y);
                if (row >= 0 && inputEvent.getTarget().firstAscendant(EditorCheckBox.class) == null) {
                    SnapshotArray<Actor> children = resultsTable.getChildren();
                    int childCount = children.size;
                    for (int j = 0; j < childCount; ++j) {
                        Actor child = children.get(j);
                        if (child instanceof EditorCheckBox && --row < 0) {
                            ((EditorCheckBox)child).toggle();
                            break;
                        }
                    }
                }
                updateResults();
            }
        });
        allButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                isUpdating = true;
                for (Actor child : resultsTable.getChildren()) {
                    if (!(child instanceof CheckBox)) continue;
                    ((CheckBox)child).setChecked(true);
                }
                isUpdating = false;
                updateResults();
            }
        });
        noneButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                isUpdating = true;
                for (Actor child : resultsTable.getChildren()) {
                    if (!(child instanceof CheckBox)) continue;
                    ((CheckBox)child).setChecked(false);
                }
                isUpdating = false;
                updateResults();
            }
        });
        helpButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Regular expressions"), EditorGlobals.localize("Regular expressions allow for more powerful matching.\nBelow are some common patterns.") + "\n\n^ " + EditorGlobals.localize("matches the start") + ":\n      " + EditorGlobals.localize("Find") + ":  ^something\n\n$ " + EditorGlobals.localize("matches the end") + ":\n      " + EditorGlobals.localize("Find") + ":  something$\n\n. " + EditorGlobals.localize("matches any single character") + ":\n      " + EditorGlobals.localize("Find") + ":  s.mething\n\n.+ " + EditorGlobals.localize("matches everything") + ":\n      " + EditorGlobals.localize("Find") + ":  some.+\n\n" + EditorGlobals.localize("Parenthesis group a match, which can be used in the replacement:") + "\n      " + EditorGlobals.localize("Find") + ":  some(th.+)\n      " + EditorGlobals.localize("Replace") + ":  other$1\n      " + EditorGlobals.localize("Result") + ":  something -> otherthing", FindAndReplaceDialog.this);
                hide();
            }
        });
        new EditorTooltip(this.treeSelectionButton, EditorGlobals.localizeTooltip("Search only tree selection, or all visible items in the tree if nothing is selected"));
    }

    @Override
    public float getPrefWidth() {
        return Math.max(EditorGlobals.scaleCeil(800.0f), super.getPrefWidth());
    }

    @Override
    public float getPrefHeight() {
        return EditorGlobals.ceilScaled(600.0f);
    }

    public void updateScope() {
        if (this.currentSkinButton.isChecked()) {
            this.setScopeItems(this.currentSkinItems);
        } else if (this.entireProjectButton.isChecked() || this.treeSelectionItems.isEmpty()) {
            this.setScopeItems(this.projectItems);
        } else {
            this.setScopeItems(this.treeSelectionItems);
        }
        this.resetResults();
    }

    private boolean setScopeItems(Array<?> items) {
        if (items == null) {
            throw new IllegalArgumentException("objects cannot be null.");
        }
        this.skeletonNames.clear(16);
        this.scopeItems.clear();
        for (Object item : items) {
            Class<?> clazz = item.getClass();
            boolean isSupported = false;
            for (Class<?>[] typeGroup : typeClasses) {
                for (Class<?> typeClass : typeGroup) {
                    if (typeClass.isAssignableFrom(clazz)) {
                        isSupported = true;
                        break;
                    }
                }
            }
            if (!isSupported) {
                isSupported = item instanceof SelectableModel;
            }
            if (!isSupported) continue;
            SkeletonModel skeletonModel = ((SelectableModel)item).getActiveSkeleton();
            if (skeletonModel == null) {
                throw new RuntimeException();
            }
            this.skeletonNames.put(skeletonModel, skeletonModel.name);
            this.scopeItems.add(item);
        }
        if (this.scopeItems.isEmpty()) {
            return false;
        }
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                findField.selectAll();
                EditorGlobals.stage.setKeyboardFocus(findField);
            }
        });
        this.resetResults();
        return true;
    }

    private void collectCheckedIndices(Table menu, IntArray indices) {
        indices.size = 0;
        SnapshotArray<Actor> children = menu.getChildren();
        int childCount = children.size;
        for (int j = 0; j < childCount; ++j) {
            Actor actor = children.get(j);
            if (!((PopupMenuItemButton)actor).isChecked()) continue;
            indices.add(j);
        }
    }

     void resetResults() {
        this.resultEntries.clear();
        this.updateResults();
    }

     void updateResults() {
        if (this.isUpdating) {
            return;
        }
        this.isUpdating = true;
        try {
            this.resultsTable.clearChildren();
            this.collectCheckedIndices(this.typesPopupMenu, this.selectedTypeIndices);
            this.typeFilteredItems.clear();
            for (Object item : this.scopeItems) {
                Class<?> itemClass = item.getClass();
                int itemTypeIndex = -1;
                int selectedTypeCount = this.selectedTypeIndices.size;
                for (int j = 0; j < selectedTypeCount; ++j) {
                    for (Class<?> typeClass : typeClasses[this.selectedTypeIndices.get(j)]) {
                        if (typeClass.isAssignableFrom(itemClass)) {
                            itemTypeIndex = this.selectedTypeIndices.get(j);
                            break;
                        }
                    }
                }
                if (itemTypeIndex != -1) {
                    this.typeFilteredItems.add(item);
                }
            }
            this.countLabel.setText(EditorGlobals.localizeFormat("%1 of %2", "0", Integer.toString(this.typeFilteredItems.size)));
            String findText = this.findField.getText();
            if (findText.length() == 0) {
                return;
            }
            String replacement = this.replaceField.getText();
            this.isPatternValid = true;
            Pattern pattern;
            try {
                if (this.regularExpressionCheckBox.isChecked()) {
                    pattern = this.matchCaseCheckBox.isChecked() ? Pattern.compile(findText) : Pattern.compile(findText, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
                } else {
                    pattern = this.matchCaseCheckBox.isChecked() ? Pattern.compile(Pattern.quote(findText)) : Pattern.compile(Pattern.quote(findText), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
                    replacement = replacement.replace("\\", "\\\\").replace("$", "\\$");
                }
            }
            catch (Throwable e) {
                this.isPatternValid = false;
                return;
            }
            this.previousResultEntries.clear();
            this.previousResultEntries.addAll(this.resultEntries);
            this.resultEntries.clear();
            int checkedCount = 0;
            for (Object candidate : this.typeFilteredItems) {
                FindReplaceEntry entry = null;
                if (this.nameFieldButton.isChecked()) {
                    SelectableModel model = (SelectableModel)candidate;
                    String itemName = model.getItemName();
                    String newName;
                    try {
                        newName = this.firstOccurrenceCheckBox.isChecked() ? pattern.matcher(itemName).replaceFirst(replacement) : pattern.matcher(itemName).replaceAll(replacement);
                    }
                    catch (Throwable e) {
                        this.isPatternValid = false;
                        this.resultsTable.clearChildren();
                        return;
                    }
                    if (itemName.equals(newName)) continue;
                    entry = new ItemNameReplaceEntry();
                    entry.item = model;
                    entry.oldName = itemName;
                    entry.newName = newName;
                }
                if (this.pathFieldButton.isChecked() && candidate instanceof RenamableItem) {
                    String resolvedImagePath = ((RenamableItem)candidate).getResolvedImagePath();
                    String newPath;
                    try {
                        newPath = this.firstOccurrenceCheckBox.isChecked() ? pattern.matcher(resolvedImagePath).replaceFirst(replacement) : pattern.matcher(resolvedImagePath).replaceAll(replacement);
                    }
                    catch (Throwable e) {
                        this.isPatternValid = false;
                        this.resultsTable.clearChildren();
                        return;
                    }
                    if (resolvedImagePath.equals(newPath)) continue;
                    entry = new ImagePathReplaceEntry();
                    entry.item = candidate;
                    entry.oldName = resolvedImagePath;
                    entry.newName = newPath;
                }
                if (entry == null) continue;
                entry.checkBox.setChecked(true);
                for (FindReplaceEntry previousEntry : this.previousResultEntries) {
                    if (entry.item == previousEntry.item && entry.getClass() == previousEntry.getClass()) {
                        entry.checkBox.setChecked(previousEntry.checkBox.isChecked());
                        break;
                    }
                }
                this.resultEntries.add(entry);
            }
            for (FindReplaceEntry entry : this.resultEntries) {
                if (!entry.checkBox.isChecked()) continue;
                entry.applyName(entry.newName, false);
                ++checkedCount;
            }
            for (FindReplaceEntry rowEntry : this.resultEntries) {
                rowEntry.isValid = rowEntry.isNameValid();
                Class<?> itemClass = rowEntry.item.getClass();
                int typeIndex = -1;
                int selectedTypeCount = this.selectedTypeIndices.size;
                for (int j = 0; j < selectedTypeCount; ++j) {
                    for (Class<?> typeClass : typeClasses[this.selectedTypeIndices.get(j)]) {
                        if (typeClass.isAssignableFrom(itemClass)) {
                            typeIndex = this.selectedTypeIndices.get(j);
                            break;
                        }
                    }
                }
                if (typeIndex == -1) continue;
                String iconName = typeIconNames[typeIndex];
                if (rowEntry.item instanceof ConstraintModel) {
                    if (rowEntry.item instanceof IkConstraintModel) {
                        iconName = "icon-constraintIK-colored";
                    } else if (rowEntry.item instanceof PathConstraintModel) {
                        iconName = "icon-constraintPath-colored";
                    } else if (rowEntry.item instanceof TransformConstraintModel) {
                        iconName = "icon-constraintTransform-colored";
                    }
                }
                boolean hasConflict = rowEntry.checkBox.isChecked() && !rowEntry.isValid;
                this.resultsTable.add(rowEntry.checkBox).spaceRight(1.0f);
                if (this.showFoldersCheckBox.isChecked()) {
                    if (rowEntry.item instanceof HierarchyModel && !((HierarchyModel)rowEntry.item).getFolder().isRoot()) {
                        this.resultsTable.add(new ImageWidget(this.folderDrawable)).spaceRight(6.0f);
                        this.resultsTable.add(((HierarchyModel)rowEntry.item).getFolder().getPath()).left().spaceRight(6.0f);
                    } else {
                        this.resultsTable.add();
                        this.resultsTable.add();
                    }
                }
                this.resultsTable.add(new ImageWidget(EditorGlobals.skin, iconName)).spaceRight(6.0f);
                this.resultsTable.add(rowEntry.oldName).left().spaceRight(8.0f);
                Drawable arrowDrawable = this.arrowReplaceDrawable;
                if (rowEntry.checkBox.isChecked()) {
                    arrowDrawable = hasConflict ? this.redArrowReplaceDrawable : this.greenArrowReplaceDrawable;
                }
                this.resultsTable.add(new ImageWidget(arrowDrawable, Scaling.none)).spaceRight(7.0f).padBottom(-4.0f);
                this.resultsTable.add(rowEntry.newName, "default", hasConflict ? Color.RED : Color.WHITE).left();
                if (this.skeletonNames.size > 1 && !(rowEntry.item instanceof SkeletonModel)) {
                    this.resultsTable.add(new ImageWidget(EditorGlobals.skin, "icon-skeleton")).spaceLeft(12.0f);
                    SkeletonModel skeletonModel = EditorGlobals.getActiveSkeleton(rowEntry.item);
                    if (skeletonModel == null) {
                        throw new RuntimeException();
                    }
                    this.resultsTable.add(this.skeletonNames.get(skeletonModel)).left().spaceRight(8.0f);
                }
                this.resultsTable.row();
            }
            for (FindReplaceEntry restoreEntry : this.resultEntries) {
                restoreEntry.applyName(restoreEntry.oldName, false);
            }
            this.countLabel.setText(EditorGlobals.localizeFormat("%1 of %2", Integer.toString(checkedCount), Integer.toString(this.typeFilteredItems.size)));
        }
        finally {
            this.isUpdating = false;
        }
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String text = this.findField.getText();
        if (text.length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter the text to find."), this);
            return;
        }
        if (!this.isPatternValid) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("Please enter a valid regular expression and replace pattern."), this);
            return;
        }
        for (FindReplaceEntry entry : this.resultEntries) {
            if (!entry.checkBox.isChecked() || entry.isValid) continue;
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid replace"), EditorGlobals.localize("Please correct the conflicting names before replacing."), this);
            return;
        }
        UndoManager.beginGroup();
        for (FindReplaceEntry replaceEntry : this.resultEntries) {
            if (!replaceEntry.checkBox.isChecked()) continue;
            UndoManager.record(replaceEntry.item);
            replaceEntry.applyName(replaceEntry.newName, true);
        }
        EditorGlobals.tree.rebuildAllTrees(true);
    }

    @Override
    public void pack() {
        if (this.hasExecuted) {
            return;
        }
        this.hasExecuted = true;
        super.pack();
        Stage stage = this.getStage();
        if (stage == null) {
            return;
        }
        if (this.getWidth() > stage.getWidth()) {
            this.setWidth(stage.getWidth());
        }
        if (this.getHeight() > stage.getHeight()) {
            this.setHeight(stage.getHeight());
        }
    }

    static final class ImagePathReplaceEntry extends FindReplaceEntry {

        ImagePathReplaceEntry() {
            super();
        }

        @Override
        public void applyName(String name, boolean commit) {
            if (!commit) {
                return;
            }
            if (this.item instanceof RenamableItem) {
                RenamableItem renamableItem = (RenamableItem)this.item;
                if (renamableItem.getItemName().equals(name)) {
                    renamableItem.setImagePath("");
                } else {
                    renamableItem.setImagePath(name);
                }
            }
        }

        @Override
        public boolean isNameValid() {
            return true;
        }
    }

    static final class ItemNameReplaceEntry extends FindReplaceEntry {

        ItemNameReplaceEntry() {
            super();
        }

        @Override
        public void applyName(String name, boolean commit) {
            ((SelectableModel)this.item).setItemName(name, commit);
        }

        @Override
        public boolean isNameValid() {
            if (this.newName.length() == 0) {
                return false;
            }
            if (this.item instanceof SkinModel) {
                if (this.newName.equalsIgnoreCase("default")) {
                    return false;
                }
                if (this.newName.indexOf('/') != -1) {
                    return false;
                }
            } else if ((this.item instanceof EventModel || this.item instanceof AnimationModel) && this.newName.indexOf('/') != -1) {
                return false;
            }
            if (this.item instanceof SelectableModel) {
                return EditorDialog.validateUniqueNameIn(null, this.newName, this.item, ((SelectableModel)this.item).getNameSiblings(), null);
            }
            return false;
        }
    }
}
