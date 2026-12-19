package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.ui.Value.Fixed;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.Selection;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.properties.TreePropertyPanels;
import com.ownProject.rigflow.editor.properties.attachment.AttachmentFilterButton;
import com.ownProject.rigflow.editor.ui.pane.PaneHeaderProvider;
import com.ownProject.rigflow.editor.ui.settings.IconButtonPopupMenu;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.toolbar.ToolbarRowGroup;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorDragScrollListener;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import java.util.Comparator;

public final class TreePanel extends Table implements PaneHeaderProvider, Runnable {
    static final Color dimmedTextColor = new Color(UiTheme.OBSIDIAN.textMuted);
    public SelectionHistory selectionHistory;
    public Selection<ItemTreeNode> uiSelection;
    private Cell<Actor> propertiesCell;
    public TreePropertyContainer treePropertyContainer;
    private boolean showProperties = true;
    private Table settingsButtonTable;
    ImageButton paneSettingsToggleButton;
    IconButtonPopupMenu settingsPopup;
    EditorCheckBox showAllSkinAttachmentsCheckBox;
    EditorCheckBox hideSkeletonNamesCheckBox;
    EditorCheckBox hideSkinNamesCheckBox;
    EditorCheckBox hideSkinBonesCheckBox;
    EditorCheckBox hideViewportSkinBonesCheckBox;
    Drawable bgTreeHighlightDrawable;
    Drawable bgTreeSearchHighlightDrawable;
    NinePatch separatorLeftPatch;
    NinePatch separatorRightPatch;
    public EditorScrollPane treeScrollPane;
    ImageButton bonesToggleButton;
    ImageButton slotsToggleButton;
    ImageButton attachmentsToggleButton;
    private ImageButton replaceButton;
    public ImageButton focusButton;
    public TreeFilterPanel treeFilterPanel;
    private ImageButton collapseButton;
    private ImageButton expandButton;
    private Table headerTable;
    Table treeBackgroundTable;
    Table treeContentTable;
    Cell<SelectionHistory> treeCell;
    Drawable treeBgScrollFadeDrawable;
    Table overlayTable;
    int currentSearchMatchIndex = -1;
    public final Array<ItemTreeNode> searchMatches = new Array<>();
    public EditorTextField searchField;
    private ImageWidget searchIconImage;
    public ImageButton clearSearchButton;
    public ImageButton searchPrevButton;
    public ImageButton searchNextButton;
    private boolean rebuilding;
    boolean searchInvalid;
    public TreePropertyPanels propertyPanels;
    public TreeHierarchyEditHelper treeHierarchyHelper;
    private final TreeSearchController searchController;
    private final TreeNodeBuilder nodeBuilder;
    private final TreePropertyRouter propertyRouter;
    private final TreeSelectionAndHoverController selectionHoverController;
    Drawable orangeKeyDrawable;
    Drawable orangeKeyHoverDrawable;
    Drawable greenKeyDrawable;
    Drawable greenKeyHoverDrawable;
    Drawable redKeyDrawable;
    Drawable redKeyHoverDrawable;
    public Object activePropertyItem;
    final UnstableOrderedSet<UndoableModel> selectionHighlightedModels = new UnstableOrderedSet<>();
    final UnstableOrderedSet<UndoableModel> hoverHighlightedModels = new UnstableOrderedSet<>();
    public EventModel eventModel;
    public EventModel selectedEventModel;
    public EventKey eventKey;
    /**
     * Orders draw order slot nodes (whose values are {@link DrawOrderEntryModel}s) by descending
     * {@link DrawOrderEntryModel#drawOrderIndex}, so the slot drawn last is listed first.
     */
    static final Comparator<ItemTreeNode> nodeOrderComparator = TreeNodeBuilder.nodeOrderComparator;

    boolean isRebuilding() {
        return this.rebuilding;
    }

    void setRebuilding(boolean rebuilding) {
        this.rebuilding = rebuilding;
    }

    public TreePanel() {
        EditorGlobals.tree = this;
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.bgTreeHighlightDrawable = EditorGlobals.skin.getDrawable("bg-treeHighlight");
        this.bgTreeSearchHighlightDrawable = EditorGlobals.skin.getDrawable("bg-treeSearchHighlight");
        this.separatorLeftPatch = EditorGlobals.skin.getPatch("tree-separator-left");
        this.separatorRightPatch = EditorGlobals.skin.getPatch("tree-separator-right");
        this.selectionHistory = new SelectionHistory();
        this.uiSelection = this.selectionHistory.getSelection();
        this.treeContentTable = new Table() {
            @Override
            public float getPrefHeight() {
                return super.getPrefHeight() + ((int)EditorGlobals.ceilSnap(this.getParent().getHeight() / 2.0f));
            }

            @Override
            public void setCullingArea(Rectangle cullingArea) {
                super.setCullingArea(cullingArea);
                selectionHistory.setCullingArea(cullingArea);
            }
        };
        this.treeCell = this.treeContentTable.add(this.selectionHistory).expand().fill();
        this.treeBgScrollFadeDrawable = EditorGlobals.skin.getDrawable("tree-bgScrollFade");
        this.treeBackgroundTable = new Table(EditorGlobals.skin) {
            @Override
            public void layout() {
                super.layout();
                overlayTable.sizeBy(0.0f, -TreePanel.this.treeScrollPane.getScrollBarHeight());
                overlayTable.moveBy(0.0f, TreePanel.this.treeScrollPane.getScrollBarHeight());
                selectionHistory.updateNodeWidgets();
            }

            @Override
            public void draw(Batch batch, float parentAlpha) {
                float rightPad = TreePanel.this.treeScrollPane.isScrollY() ? 1.0f : 0.0f;
                if (this.getPadRight() != rightPad) {
                    this.padRight(rightPad);
                    this.invalidate();
                }
                super.draw(batch, parentAlpha);
                if (!TreePanel.this.treeScrollPane.isScrollX() && !TreePanel.this.treeScrollPane.isScrollY()) return;
                treeBgScrollFadeDrawable.draw(batch, this.getX(), this.getY() + TreePanel.this.treeScrollPane.getScrollBarHeight() + 1.0f, 44.0f, 3.0f);
            }
        };
        this.treeBackgroundTable.setBackground(EditorGlobals.skin.getDrawable("tree-bg"));
        this.treeBackgroundTable.pad(4.0f, 0.0f, 2.0f, 0.0f);
        this.overlayTable = new Table() {
            @Override
            public void drawChildren(Batch batch, float parentAlpha) {
                super.drawChildren(batch, parentAlpha);
                Vector2 offset = selectionHistory.localToAscendantCoordinates(treeScrollPane, EditorGlobals.tempVec2A.set(0.0f, 0.0f));
                offset.y -= treeScrollPane.getScrollBarHeight();
                Array<ItemTreeNode> rootNodes = selectionHistory.getRootNodes();
                int count = rootNodes.size;
                for (int j = 1; j < count; ++j) {
                    ItemTreeNode itemTreeNode = rootNodes.get(j);
                    Actor actor = itemTreeNode.getActor();
                    separatorLeftPatch.draw(batch, 0.0f, offset.y + actor.getTop() + 1.0f, this.getWidth(), 6.0f);
                }
            }
        };
        this.overlayTable.setClip(true);
        this.treeScrollPane = new EditorScrollPane(this.treeContentTable) {
            @Override
            public void drawChildren(Batch batch, float parentAlpha) {
                Vector2 offset = selectionHistory.localToAscendantCoordinates(treeScrollPane, EditorGlobals.tempVec2A.set(0.0f, 0.0f));
                Array<ItemTreeNode> rootNodes = selectionHistory.getRootNodes();
                int count = rootNodes.size;
                for (int j = 1; j < count; ++j) {
                    ItemTreeNode itemTreeNode = rootNodes.get(j);
                    Actor actor = itemTreeNode.getActor();
                    separatorRightPatch.draw(batch, 0.0f, offset.y + actor.getTop() + 1.0f, this.getWidth() - offset.x, 6.0f);
                }
                super.drawChildren(batch, parentAlpha);
            }
        };
        this.treeScrollPane.setFlickScroll(false);
        this.treeScrollPane.addListener(new EditorDragScrollListener(this.treeScrollPane));
        this.replaceButton = new ImageButton(EditorGlobals.skin, "replace");
        this.replaceButton.getImage().setScaling(Scaling.none);
        this.treeFilterPanel = new FilterButton();
        this.paneSettingsToggleButton = new ImageButton(EditorGlobals.skin, "paneSettingsToggle");
        this.settingsButtonTable = new Table().padBottom(1.0f);
        this.settingsButtonTable.add(this.paneSettingsToggleButton).expand().fill().size(EditorGlobals.buttonHeight);
        this.showAllSkinAttachmentsCheckBox = new EditorCheckBox(EditorGlobals.localize("Show all skin attachments"));
        this.showAllSkinAttachmentsCheckBox.setChecked(EditorGlobals.prefs.treeShowAllSkins);
        this.hideSkeletonNamesCheckBox = new EditorCheckBox(EditorGlobals.localize("Hide skeleton names"));
        this.hideSkeletonNamesCheckBox.setChecked(EditorGlobals.prefs.treeHideSkeletonNames);
        this.hideSkinNamesCheckBox = new EditorCheckBox(EditorGlobals.localize("Hide skin names"));
        this.hideSkinNamesCheckBox.setChecked(EditorGlobals.prefs.treeHideSkinNames);
        this.hideSkinBonesCheckBox = new EditorCheckBox(EditorGlobals.localize("Hide skin bones and constraints"));
        this.hideSkinBonesCheckBox.setChecked(EditorGlobals.prefs.treeHideSkinBones);
        this.hideViewportSkinBonesCheckBox = new EditorCheckBox(EditorGlobals.localize("Hide viewport skin bones"));
        this.hideViewportSkinBonesCheckBox.setChecked(EditorGlobals.prefs.hideSkinBones);
        this.settingsPopup = new IconButtonPopupMenu(this.paneSettingsToggleButton);
        this.settingsPopup.defaults().pad(1.0f, 5.0f, 1.0f, 5.0f).left();
        this.settingsPopup.add(this.showAllSkinAttachmentsCheckBox).row();
        this.settingsPopup.add(this.hideSkeletonNamesCheckBox).row();
        this.settingsPopup.add(this.hideSkinNamesCheckBox).row();
        this.settingsPopup.add(this.hideSkinBonesCheckBox).row();
        this.settingsPopup.add(this.hideViewportSkinBonesCheckBox).row();
        this.settingsPopup.pack();
        this.bonesToggleButton = new ImageButton(EditorGlobals.skin, "bonesToggle") {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                Array<String> treeFilters = EditorGlobals.prefs.treeFilters;
                this.setChecked(EditorGlobals.prefs.treeFilter && (treeFilters.isEmpty() || treeFilters.contains("bones", false)));
                super.draw(batch, parentAlpha);
            }
        };
        this.bonesToggleButton.getImage().setScaling(Scaling.none);
        this.slotsToggleButton = new ImageButton(EditorGlobals.skin, "slotsToggle") {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                Array<String> treeFilters = EditorGlobals.prefs.treeFilters;
                this.setChecked(EditorGlobals.prefs.treeFilter && (treeFilters.isEmpty() || treeFilters.contains("slots", false)));
                super.draw(batch, parentAlpha);
            }
        };
        this.slotsToggleButton.getImage().setScaling(Scaling.none);
        this.attachmentsToggleButton = new AttachmentFilterButton(EditorGlobals.skin, "attachmentsToggle");
        this.attachmentsToggleButton.getImage().setScaling(Scaling.none);
        this.focusButton = EditorGlobals.createImageButton("focus", UiStyleNames.BTN_GHOST);
        this.focusButton.pad(0.0f);
        this.focusButton.setChecked(EditorGlobals.prefs.treeScroll);
        this.collapseButton = new ImageButton(EditorGlobals.skin, "collapse");
        this.expandButton = new ImageButton(EditorGlobals.skin, "expand");
        this.searchIconImage = new ImageWidget(EditorGlobals.skin, "icon-search-magnifier");
        this.searchIconImage.setTouchable(Touchable.disabled);
        Drawable focusBackground = EditorGlobals.skin.getDrawable("textField-round-focus");
        Drawable errorBackground = EditorGlobals.skin.getDrawable("textField-round-error");
        this.searchField = new TreeSearchTextField(this, "", errorBackground, focusBackground);
        boolean focusTraversal = false;
        this.searchField.setFocusTraversal(focusTraversal);
        this.clearSearchButton = EditorGlobals.createImageButton("clear", "blank");
        this.searchPrevButton = EditorGlobals.createImageButton("search-prev", UiStyleNames.BTN_GHOST_ACTION);
        this.searchPrevButton.pad(0.0f);
        this.searchPrevButton.getImageCell().pad(0.0f);
        this.searchNextButton = EditorGlobals.createImageButton("search-next", UiStyleNames.BTN_GHOST_ACTION);
        this.searchNextButton.pad(0.0f);
        this.searchNextButton.getImageCell().pad(0.0f);
        this.orangeKeyDrawable = EditorGlobals.skin.newDrawable("button-key", new Color(0.97f, 0.47f, 0.11f, 1.0f));
        this.orangeKeyHoverDrawable = EditorGlobals.skin.newDrawable("button-key", new Color(0.97f, 0.6f, 0.18f, 1.0f));
        this.greenKeyDrawable = EditorGlobals.skin.newDrawable("button-key", new Color(0.0f, 1.0f, 0.0f, 0.6f));
        this.greenKeyHoverDrawable = EditorGlobals.skin.newDrawable("button-key", Color.GREEN);
        this.redKeyDrawable = EditorGlobals.skin.newDrawable("button-key", new Color(1.0f, 0.0f, 0.0f, 0.75f));
        this.redKeyHoverDrawable = EditorGlobals.skin.newDrawable("button-key", Color.RED);
        new EditorTooltip(this.expandButton, EditorGlobals.localizeTooltip("Expand all if nothing is selected or if right clicked, else expand everything under the selected node"));
        new EditorTooltip(this.collapseButton, EditorGlobals.localizeTooltip("Collapse all if nothing is selected or if right clicked, else collapse everything under the selected node"));
        new EditorTooltip(this.treeFilterPanel, EditorGlobals.localizeTooltip("Customize what is shown in the tree, right click to toggle"));
        new EditorTooltip(this.replaceButton, EditorGlobals.localizeTooltip("Find and replace text in the project"));
        new EditorTooltip(this.focusButton, EditorGlobals.localizeTooltip("Expand and scroll the tree as the editor selection changes"));
        new EditorTooltip(this.searchField, EditorGlobals.localizeTooltip("* = any characters\n? = any single character\n\\ = escape for literal *, ?, or \\"), "Search");
        new EditorTooltip(this.searchNextButton, EditorGlobals.localizeTooltip("Select previous search result"), "Search - Next");
        new EditorTooltip(this.searchPrevButton, EditorGlobals.localizeTooltip("Select previous search result"), "Search - Previous");
        new EditorTooltip(this.showAllSkinAttachmentsCheckBox, EditorGlobals.localizeTooltip("All skins with attachments will be shown under each skin placeholder"));
        new EditorTooltip(this.hideSkeletonNamesCheckBox, EditorGlobals.localizeTooltip("Skeleton names will be hidden in attachment names to reduce clutter"));
        new EditorTooltip(this.hideSkinNamesCheckBox, EditorGlobals.localizeTooltip("Skin names will be hidden in attachment names to reduce clutter"));
        new EditorTooltip(this.hideSkinBonesCheckBox, EditorGlobals.localizeTooltip("Skin bones and constraints that aren't active will be hidden in the tree to reduce clutter"));
        new EditorTooltip(this.hideViewportSkinBonesCheckBox, EditorGlobals.localizeTooltip("Skin bones that are active will be shown in the viewport"));
        new EditorTooltip(this.bonesToggleButton, EditorGlobals.localizeTooltip("Filter bones"));
        new EditorTooltip(this.slotsToggleButton, EditorGlobals.localizeTooltip("Filter slots"));
        new EditorTooltip(this.attachmentsToggleButton, EditorGlobals.localizeTooltip("Filter attachments"));
        this.propertyPanels = new TreePropertyPanels(this);
        this.treeHierarchyHelper = new TreeHierarchyEditHelper(this);
        this.searchController = new TreeSearchController(this);
        this.nodeBuilder = new TreeNodeBuilder(this);
        this.propertyRouter = new TreePropertyRouter(this);
        this.selectionHoverController = new TreeSelectionAndHoverController(this);
        this.layoutUi();
        this.registerListeners();
    }

    private void layoutUi() {
        this.expandButton.pad(0.0f);
        this.expandButton.getImageCell().size(16.0f).pad(0.0f);
        this.collapseButton.pad(0.0f);
        this.collapseButton.getImageCell().size(16.0f).pad(0.0f);
        this.treeFilterPanel.pad(0.0f);
        this.treeFilterPanel.getImageCell().size(16.0f).pad(0.0f);
        this.focusButton.pad(0.0f);
        this.focusButton.getImageCell().size(16.0f).pad(0.0f);
        this.replaceButton.pad(0.0f);
        this.replaceButton.getImageCell().size(16.0f).pad(0.0f);
        this.bonesToggleButton.pad(0.0f, 5.0f, 0.0f, 5.0f);
        this.bonesToggleButton.getImageCell().size(16.0f).pad(0.0f);
        this.slotsToggleButton.pad(0.0f, 5.0f, 0.0f, 5.0f);
        this.slotsToggleButton.getImageCell().size(16.0f).pad(0.0f);
        this.attachmentsToggleButton.pad(0.0f, 5.0f, 0.0f, 5.0f);
        this.attachmentsToggleButton.getImageCell().size(16.0f).pad(0.0f);
        ToolbarRowGroup filterButtonsGroup = new ToolbarRowGroup();
        filterButtonsGroup.fill = 1.0f;
        filterButtonsGroup.expand = true;
        filterButtonsGroup.space = 2.0f;
        Table buttonsTable = new Table(EditorGlobals.skin);
        buttonsTable.defaults().space(2.0f).height(EditorGlobals.buttonHeight);
        buttonsTable.add(filterButtonsGroup);
        buttonsTable.add(this.treeFilterPanel).size(23.0f, EditorGlobals.buttonHeight);
        buttonsTable.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).width(1.0f).fillY().pad(4.0f, 2.0f, 4.0f, 2.0f);
        buttonsTable.add(this.focusButton).size(23.0f, EditorGlobals.buttonHeight);
        buttonsTable.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).width(1.0f).fillY().pad(4.0f, 2.0f, 4.0f, 2.0f);
        buttonsTable.add(this.replaceButton).size(23.0f, EditorGlobals.buttonHeight);
        buttonsTable.add(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert"))).width(1.0f).fillY().pad(4.0f, 2.0f, 4.0f, 2.0f);
        buttonsTable.add(this.collapseButton).size(23.0f, EditorGlobals.buttonHeight);
        buttonsTable.add(this.expandButton).size(23.0f, EditorGlobals.buttonHeight);
        Table searchOverlayTable = EditorGlobals.rowTable(0);
        searchOverlayTable.add(this.searchIconImage).left().expandX().padLeft(7.0f);
        searchOverlayTable.add(this.clearSearchButton);
        Table searchTable = EditorGlobals.rowTable(0);
        searchTable.add(new Stack(this.searchField, searchOverlayTable)).spaceLeft(0.0f).spaceRight(4.0f).growX().minWidth(EditorGlobals.scaleCeil(100.0f));
        searchTable.add(this.searchPrevButton).size(22.0f, EditorGlobals.buttonHeight).spaceRight(2.0f);
        searchTable.add(this.searchNextButton).size(22.0f, EditorGlobals.buttonHeight);
        Container<Table> searchContainer = new Container<>(searchTable).fill();
        Container<ImageWidget> separatorContainer = new Container<>(new ImageWidget(EditorGlobals.skin.getTiledDrawable("bg-separatorVert")));
        Value separatorWidth = Fixed.valueOf(1.0f);
        if (separatorWidth == null) {
            throw new IllegalArgumentException("width cannot be null.");
        }
        separatorContainer.minWidth(separatorWidth);
        separatorContainer.prefWidth(separatorWidth);
        separatorContainer.maxWidth(separatorWidth);
        separatorContainer.fillY();
        Container<ImageWidget> container = separatorContainer.padLeft(4.0f).padRight(4.0f);
        TreeToolbarLayoutGroup toolbar = new TreeToolbarLayoutGroup(this, filterButtonsGroup, container, buttonsTable, searchContainer);
        toolbar.align = Align.center;
        toolbar.rowAlign = Align.left;
        toolbar.wrap = true;
        toolbar.wrapSpace = 6.0f;
        toolbar.fill = 1.0f;
        this.treeBackgroundTable.add(this.overlayTable).width(45.0f).fill();
        this.treeBackgroundTable.add(this.treeScrollPane).expand().fill();
        this.overlayTable.toFront();
        this.headerTable = new Table();
        this.headerTable.setBackground((Drawable)null);
        this.headerTable.add(toolbar).pad(6.0f, 8.0f, 6.0f, 8.0f).fillX().row();
        this.headerTable.add(this.treeBackgroundTable).pad(0.0f).expand().fill().minHeight(80.0f);
        this.top().left().pad(0.0f).defaults().fill();
        this.add(this.headerTable).expand();
        this.row();
        this.propertiesCell = this.add();
    }

    @Override
    public void reset() {
        this.searchController.reset();
        Array<ItemTreeNode> rootNodes = this.selectionHistory.getRootNodes();
        for (ItemTreeNode rootNode : rootNodes) {
            rootNode.unlinkModels();
        }
        this.selectionHistory.clearChildren();
        this.selectionHistory.history.clear();
        this.selectionHistory.forwardHistory.clear();
        this.overlayTable.clearChildren();
    }

    public void rebuildAllTrees() {
        this.rebuildAllTrees(true);
    }

    public void rebuildAllTrees(boolean updateAllAttachments) {
        this.nodeBuilder.rebuildAllTrees(updateAllAttachments);
    }

    public void rebuildSkeletonTree(SkeletonModel skeleton) {
        this.rebuildSkeletonTree(skeleton, true, true);
    }

    public void rebuildSkeletonTree(SkeletonModel skeleton, boolean restoreSelection, boolean updateAllAttachments) {
        this.nodeBuilder.rebuildSkeletonTree(skeleton, restoreSelection, updateAllAttachments);
    }

    public void updateDrawOrderNodes(SkeletonModel skeleton) {
        this.nodeBuilder.updateDrawOrderNodes(skeleton);
    }

    public void expandToSelection() {
        this.selectionHoverController.expandToSelection();
    }

    public void scrollToSelection(boolean forceScroll) {
        this.selectionHoverController.scrollToSelection(forceScroll);
    }

    public void saveAndSyncSelection() {
        this.selectionHoverController.saveAndSyncSelection();
    }

    public void toggleItemSelection(Object item) {
        this.selectionHoverController.toggleItemSelection(item);
    }

    public boolean selectItem(Object item, boolean scroll) {
        return this.selectionHoverController.selectItem(item, scroll);
    }

    public void selectNode(ItemTreeNode node, boolean scroll) {
        this.selectionHoverController.selectNode(node, scroll);
    }

    public void addSelectedNode(ItemTreeNode node) {
        this.selectionHoverController.addSelectedNode(node);
    }

    public ItemTreeNode addSelectedItem(Object item) {
        return this.selectionHoverController.addSelectedItem(item);
    }

    public ItemTreeNode removeSelectedItem(Object item) {
        return this.selectionHoverController.removeSelectedItem(item);
    }

    public Object getFirstSelectedItem() {
        return this.selectionHoverController.getFirstSelectedItem();
    }

    public Array getSelectedItems(Array output) {
        return this.selectionHoverController.getSelectedItems(output);
    }

    public void selectOnly() {
        this.selectOnly(null);
    }

    public void selectOnly(Object item) {
        this.selectionHoverController.selectOnly(item);
    }

    public void scrollToNode(ItemTreeNode node) {
        this.selectionHoverController.scrollToNode(node);
    }

    public void refreshTree() {
        this.selectionHoverController.refreshTree();
    }

    public Array<SkeletonModel> getSelectedSkeletons() {
        return this.selectionHoverController.getSelectedSkeletons();
    }

    void updateSearchFilter() {
        this.searchController.updateSearchFilter();
    }

    private void registerListeners() {
        this.paneSettingsToggleButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (paneSettingsToggleButton.isChecked()) {
                    settingsPopup.showMenu();
                }
            }
        });
        this.showAllSkinAttachmentsCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.treeShowAllSkins = showAllSkinAttachmentsCheckBox.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.tree.rebuildAllTrees(true);
                EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            }
        });
        this.hideSkeletonNamesCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.treeHideSkeletonNames = hideSkeletonNamesCheckBox.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.tree.rebuildAllTrees(true);
            }
        });
        this.hideSkinNamesCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.treeHideSkinNames = hideSkinNamesCheckBox.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.tree.rebuildAllTrees(true);
            }
        });
        this.hideSkinBonesCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.treeHideSkinBones = hideSkinBonesCheckBox.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.tree.rebuildAllTrees(true);
            }
        });
        this.hideViewportSkinBonesCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.hideSkinBones = hideViewportSkinBonesCheckBox.isChecked();
                EditorGlobals.prefs.save();
            }
        });
        this.searchField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateSearchFilter();
            }
        });
        this.clearSearchButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                searchField.setText("");
                updateSearchFilter();
                scrollToSelection(false);
            }
        });
        this.searchPrevButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                searchController.selectPreviousMatch();
            }
        });
        this.searchNextButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                searchController.selectNextMatch();
            }
        });
        this.bonesToggleButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (treeFilterPanel.isFilterActive()) {
                    if (EditorGlobals.prefs.treeFilters.size == 1 && EditorGlobals.prefs.treeFilters.contains("bones", false)) {
                        treeFilterPanel.filterButton.setChecked(false);
                    } else {
                        treeFilterPanel.bonesButton.toggle();
                    }
                } else {
                    treeFilterPanel.filterButton.setChecked(true);
                    treeFilterPanel.selectionPopupMenu.setAllChecked(false);
                    treeFilterPanel.bonesButton.setChecked(true);
                }
            }
        });
        this.slotsToggleButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (treeFilterPanel.isFilterActive()) {
                    if (EditorGlobals.prefs.treeFilters.size == 1 && EditorGlobals.prefs.treeFilters.contains("slots", false)) {
                        treeFilterPanel.filterButton.setChecked(false);
                    } else {
                        treeFilterPanel.slotsButton.toggle();
                    }
                } else {
                    treeFilterPanel.filterButton.setChecked(true);
                    treeFilterPanel.selectionPopupMenu.setAllChecked(false);
                    treeFilterPanel.slotsButton.setChecked(true);
                }
            }
        });
        this.attachmentsToggleButton.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (treeFilterPanel.isFilterActive()) {
                    boolean enableAll = !treeFilterPanel.regionsButton.isChecked() && !treeFilterPanel.meshesButton.isChecked() && !treeFilterPanel.boundingBoxesButton.isChecked() && !treeFilterPanel.pathsButton.isChecked() && !treeFilterPanel.skinPlaceholdersButton.isChecked() && !treeFilterPanel.pointsButton.isChecked() && !treeFilterPanel.clippingButton.isChecked();
                    treeFilterPanel.regionsButton.setChecked(enableAll);
                    treeFilterPanel.meshesButton.setChecked(enableAll);
                    treeFilterPanel.boundingBoxesButton.setChecked(enableAll);
                    treeFilterPanel.pathsButton.setChecked(enableAll);
                    treeFilterPanel.skinPlaceholdersButton.setChecked(enableAll);
                    treeFilterPanel.pointsButton.setChecked(enableAll);
                    treeFilterPanel.clippingButton.setChecked(enableAll);
                } else {
                    treeFilterPanel.filterButton.setChecked(true);
                    treeFilterPanel.selectionPopupMenu.setAllChecked(false);
                    treeFilterPanel.regionsButton.setChecked(true);
                    treeFilterPanel.meshesButton.setChecked(true);
                    treeFilterPanel.boundingBoxesButton.setChecked(true);
                    treeFilterPanel.pathsButton.setChecked(true);
                    treeFilterPanel.skinPlaceholdersButton.setChecked(true);
                    treeFilterPanel.pointsButton.setChecked(true);
                    treeFilterPanel.clippingButton.setChecked(true);
                }
            }
        });
        this.addListener(new DragListener() {
            private ItemTreeNodeEditWidget startToggleWidget;
            private boolean targetVisible;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                this.startToggleWidget = null;
                if (EditorGlobals.isLeftButton(button)) {
                    Actor actor = inputEvent.getStage().hit(inputEvent.getStageX(), inputEvent.getStageY(), true);
                    if (actor instanceof ItemTreeNodeEditWidget) {
                        this.startToggleWidget = (ItemTreeNodeEditWidget)actor;
                    }
                }
                return super.touchDown(inputEvent, x, y, pointer, button);
            }

            @Override
            public void dragStart(InputEvent inputEvent, float x, float y, int pointer) {
                if (this.startToggleWidget == null) {
                    return;
                }
                this.targetVisible = !this.startToggleWidget.isItemVisible;
                UndoManager.setBatching(true);
                this.startToggleWidget.setItemVisible(this.targetVisible, true);
            }

            @Override
            public void drag(InputEvent inputEvent, float x, float y, int pointer) {
                if (this.startToggleWidget == null) {
                    return;
                }
                Actor editWidget = inputEvent.getStage().hit(inputEvent.getStageX(), inputEvent.getStageY(), true);
                if (editWidget instanceof ItemTreeNodeEditWidget && !EditorGlobals.ui.dragAndDrop.isDragging()) {
                    ItemTreeNodeEditWidget itemTreeNodeEditWidget = (ItemTreeNodeEditWidget)editWidget;
                    if (!itemTreeNodeEditWidget.isToggleDisabled) {
                        itemTreeNodeEditWidget.setItemVisible(this.targetVisible, true);
                    }
                }
            }

            @Override
            public void dragStop(InputEvent inputEvent, float x, float y, int pointer) {
                if (this.startToggleWidget != null) {
                    UndoManager.setBatching(false);
                }
            }
        });
        this.expandButton.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (uiSelection.isEmpty() || this.getTapCount() == 2 && EditorGlobals.advancedPrefs.doubleClick || this.getPressedButton() == Input.Buttons.RIGHT) {
                    SelectionHistory.expandNodes(selectionHistory.getRootNodes(), 0);
                    return;
                }
                for (ItemTreeNode itemTreeNode : uiSelection) {
                    itemTreeNode.expandTo();
                    itemTreeNode.expandAll();
                }
            }
        });
        this.collapseButton.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (this.getTapCount() == 2 && EditorGlobals.advancedPrefs.doubleClick || this.getPressedButton() == Input.Buttons.RIGHT) {
                    Array<ItemTreeNode> rootNodes = selectionHistory.getRootNodes();
                    for (ItemTreeNode rootNode : rootNodes) {
                        Array<ItemTreeNode> children = rootNode.getChildren();
                        for (ItemTreeNode childNode : children) {
                            childNode.collapseAll();
                        }
                    }
                    return;
                }
                if (uiSelection.isEmpty()) {
                    selectionHistory.collapseAll();
                    return;
                }
                for (ItemTreeNode selectedNode : uiSelection.toArray()) {
                    selectedNode.collapseAll();
                }
            }
        });
        this.replaceButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.hotkeyManager.executeAction("Replace");
            }
        });
        this.focusButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.treeScroll = focusButton.isChecked();
                EditorGlobals.prefs.save();
                scrollToSelection(false);
            }
        });
    }

    @Override
    public void run() {
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        this.selectionHoverController.updateSelectionHighlights();
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.selectionHistory.setOverNode(null);
        this.selectionHoverController.updateHoveredNode();
        if (EditorGlobals.ui.dragAndDrop.getDragSource() != null) {
            Source dragSource = EditorGlobals.ui.dragAndDrop.getDragSource();
            if (dragSource.getActor() != this.selectionHistory) {
                this.selectionHistory.setOverNode(null);
            }
        }
        this.clearSearchButton.setVisible(!this.searchField.getText().isEmpty());
        boolean showSearchIcon = this.searchField.getText().isEmpty() && EditorGlobals.stage.getKeyboardFocus() != this.searchField;
        this.searchIconImage.setVisible(showSearchIcon);
        this.searchNextButton.setDisabled(this.searchMatches.isEmpty());
        this.searchPrevButton.setDisabled(this.searchNextButton.isDisabled());
        float bottomPad = this.treeScrollPane.isScrollX() ? 5.0f : 0.0f;
        if (this.treeCell.getPadBottom() != bottomPad) {
            this.treeCell.padBottom(bottomPad);
            this.treeContentTable.invalidate();
            this.treeContentTable.validate();
        }
        if (!EditorGlobals.ui.rootOverlayTable.hasActions()) {
            this.selectionHistory.updateNodeWidgets();
        }
        super.draw(batch, parentAlpha);
        this.selectionHoverController.updateHoverPreviewTooltip();
    }

    public void syncSelectionState() {
        this.propertyRouter.syncSelectionState();
    }

    public void setPropertyPanel(TreePropertyContainer panel) {
        this.treePropertyContainer = panel;
        com.badlogic.gdx.utils.OrderedSet<ItemTreeNode> selectedNodes = this.uiSelection.items();
        int selectionCount = selectedNodes.size;
        Object primaryItem = selectionCount > 0 ? selectedNodes.first().getValue() : null;
        boolean inspectorHosted = EditorGlobals.ui != null
                && EditorGlobals.ui.inspectorPanel != null
                && com.ownProject.rigflow.editor.ui.pane.EditorView.inspector.isShown();
        if (inspectorHosted) {
            this.propertiesCell.setActor(null);
            EditorGlobals.ui.inspectorPanel.setActivePropertyPanel(panel, primaryItem, selectionCount);
        } else {
            if (EditorGlobals.ui != null && EditorGlobals.ui.inspectorPanel != null) {
                EditorGlobals.ui.inspectorPanel.clearPrimaryPropertyPanel();
            }
            if (this.showProperties && panel != null) {
                this.propertiesCell.setActor(panel);
            } else {
                this.propertiesCell.setActor(null);
            }
        }
        this.headerTable.setBackground((Drawable)null);
        com.ownProject.rigflow.editor.ui.studio.StudioEventBus.publish(
                new com.ownProject.rigflow.editor.ui.studio.StudioEvent.SelectionChanged(primaryItem, selectionCount, panel));
    }

    public void syncPropertyHosting() {
        this.setPropertyPanel(this.treePropertyContainer);
    }

    public void setShowProperties(boolean show) {
        if (this.showProperties == show) {
            return;
        }
        this.showProperties = show;
        this.setPropertyPanel(this.treePropertyContainer);
    }

    public void expandSingleSkeleton() {
        if (EditorGlobals.editor.project.skeletons.size == 1) {
            SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.first();
            ItemTreeNode itemTreeNode = this.selectionHistory.findNode(skeleton);
            if (itemTreeNode != null) {
                itemTreeNode.setExpanded(true);
            }
        }
    }

    public void resetEventEditState() {
        this.propertyRouter.resetEventEditState();
    }

    public void collectNodeValues(Array<ItemTreeNode> nodes, Array output) {
        int count = nodes.size;
        for (int j = 0; j < count; ++j) {
            ItemTreeNode currentNode = nodes.get(j);
            output.add(currentNode.getValue());
            this.collectNodeValues(currentNode.getChildren(), output);
        }
    }

    public Object getOverItem() {
        return this.selectionHoverController.getOverItem();
    }

    public AttachmentModel getOverAttachment() {
        return this.selectionHoverController.getOverAttachment();
    }

    public void clearHighlights(boolean isHover) {
        this.selectionHoverController.clearHighlights(isHover);
    }

    public void addHighlight(boolean isHover, UndoableModel model) {
        this.selectionHoverController.addHighlight(isHover, model);
    }

    @Override
    public Table getHeaderTable() {
        return this.settingsButtonTable;
    }

    static final class FilterButton extends TreeFilterPanel {
    }
}
