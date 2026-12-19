package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Manages tree search query parsing (wildcard and regex), live node filtering, and search match navigation.
 */
final class TreeSearchController {
    private static final Pattern regexQueryPattern = Pattern.compile("\\/(.+)\\/(i?)");
    private static final Pattern wildcardSplitPattern = Pattern.compile("(?<=(?<!\\\\)([*?\\\\]))|(?=(?<!\\\\)([*?\\\\]))");
    private static final Pattern wildcardUnescapePattern = Pattern.compile("\\\\([*?\\\\])");
    private final TreePanel panel;
    private final Array<Object> expandedBeforeSearch = new Array<>();

    static final class ParsedQuery {
        final Pattern pattern;
        final boolean invalid;

        ParsedQuery(Pattern pattern, boolean invalid) {
            this.pattern = pattern;
            this.invalid = invalid;
        }
    }

    TreeSearchController(TreePanel panel) {
        this.panel = panel;
    }

    static ParsedQuery parseQuery(String query) {
        if (query == null) {
            query = "";
        }
        Pattern pattern = null;
        boolean invalid = false;
        Matcher regexMatcher = regexQueryPattern.matcher(query);
        if (regexMatcher.matches()) {
            int regexFlags = 0;
            if (regexMatcher.group(2).contains("i")) {
                regexFlags |= 2;
            }
            try {
                pattern = Pattern.compile(regexMatcher.group(1), regexFlags);
            } catch (Throwable ex) {
                invalid = true;
            }
        }
        if (pattern == null) {
            StringBuilder regexBuilder = new StringBuilder(query.length() + 8);
            for (String token : wildcardSplitPattern.split(query)) {
                if (token.length() == 0) continue;
                if (token.equals("*")) {
                    regexBuilder.append(".*");
                    continue;
                }
                if (token.equals("?")) {
                    regexBuilder.append(".");
                    continue;
                }
                regexBuilder.append(Pattern.quote(wildcardUnescapePattern.matcher(token).replaceAll("$1")));
            }
            pattern = regexBuilder.length() == 0 ? null : Pattern.compile(regexBuilder.toString(), Pattern.CASE_INSENSITIVE);
        }
        return new ParsedQuery(pattern, invalid);
    }

    void reset() {
        this.panel.searchMatches.clear();
        this.expandedBeforeSearch.clear();
        this.panel.currentSearchMatchIndex = -1;
        this.panel.searchField.setText("");
        this.panel.searchInvalid = false;
    }

    void updateSearchFilter() {
        if (this.panel.isRebuilding()) {
            return;
        }
        int matchCount = this.panel.searchMatches.size;
        for (int j = 0; j < matchCount; ++j) {
            ItemTreeNode matchedNode = this.panel.searchMatches.get(j);
            matchedNode.isSearchMatch = false;
            Actor actor = matchedNode.getActor();
            if (actor.getColor().r == 0.99f) {
                actor.getColor().set(TreePanel.dimmedTextColor);
                continue;
            }
            actor.getColor().a = 1.0f;
        }
        this.panel.searchMatches.clear();
        if (!this.expandedBeforeSearch.isEmpty()) {
            this.panel.selectionHistory.collapseAll();
            this.panel.selectionHistory.restoreExpandedValues(this.expandedBeforeSearch);
            this.expandedBeforeSearch.clear();
        }
        this.panel.currentSearchMatchIndex = -1;
        ParsedQuery parsedQuery = parseQuery(this.panel.searchField.getText());
        this.panel.searchInvalid = parsedQuery.invalid;
        Pattern pattern = parsedQuery.pattern;
        boolean filterBySearch = this.panel.treeFilterPanel.isTextSearchFilterActive();
        if (pattern != null && filterBySearch) {
            this.panel.selectionHistory.findExpandedValues(this.expandedBeforeSearch);
        }
        SelectionHistory tree = this.panel.selectionHistory;
        // The filter below edits node child arrays directly, so the tree's actors would no longer match the nodes.
        // libGDX 1.14 removes node actors by position, so detach every node first (while the arrays still match the
        // actors; ItemTreeNode.removeFromTree also takes out its overlay widgets). With no node attached,
        // remove()/expandTo() only touch the arrays, and updateRootNodes() re-adds the actors in order, as the old
        // editor Tree rebuilt them. Leftover actors are dropped with Group.removeActorAt, which keeps the selection.
        Array<ItemTreeNode> attachedRoots = tree.getRootNodes();
        for (int r = 0; r < attachedRoots.size; ++r) {
            ItemTreeNode rootNode = attachedRoots.get(r);
            int rootIndex = rootNode.getActor().getZIndex();
            if (rootIndex != -1) rootNode.removeFromTree(tree, rootIndex);
        }
        for (int a = tree.getChildren().size - 1; a >= 0; --a) {
            tree.removeActorAt(a, true);
        }
        tree.getRootNodes().clear();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int i = 0; i < skeletonCount; ++i) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(i);
            ItemTreeNode skeletonNode = skeletonModel.getItemTreeNode(false);
            if (skeletonNode != null && (skeletonNode.applyFilter(pattern, filterBySearch, this.panel.searchMatches) || !filterBySearch)) {
                this.panel.selectionHistory.getRootNodes().add(skeletonNode);
            }
        }
        this.panel.selectionHistory.getRootNodes().reverse();
        this.panel.selectionHistory.updateRootNodes();
        this.panel.syncSelectionState();
    }

    void selectPreviousMatch() {
        if (this.panel.searchMatches.isEmpty()) {
            return;
        }
        ++this.panel.currentSearchMatchIndex;
        if (this.panel.currentSearchMatchIndex >= this.panel.searchMatches.size) {
            this.panel.currentSearchMatchIndex = 0;
        }
        ItemTreeNode itemTreeNode = this.panel.searchMatches.get(this.panel.currentSearchMatchIndex);
        this.panel.selectNode(itemTreeNode, false);
        this.panel.scrollToNode(itemTreeNode);
        this.panel.refreshTree();
    }

    void selectNextMatch() {
        if (this.panel.searchMatches.isEmpty()) {
            return;
        }
        --this.panel.currentSearchMatchIndex;
        if (this.panel.currentSearchMatchIndex < 0) {
            this.panel.currentSearchMatchIndex = this.panel.searchMatches.size - 1;
        }
        ItemTreeNode itemTreeNode = this.panel.searchMatches.get(this.panel.currentSearchMatchIndex);
        this.panel.selectNode(itemTreeNode, false);
        this.panel.scrollToNode(itemTreeNode);
        this.panel.refreshTree();
    }
}
