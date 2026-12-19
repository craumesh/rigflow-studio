package org.rigflow.editor.ui.titlebar;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import org.rigflow.editor.app.EditorCursor;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.ui.pane.EditorView;
import org.rigflow.editor.ui.pane.EditorViewManager;
import org.rigflow.editor.ui.studio.WorkspaceLayoutPreset;
import org.rigflow.editor.ui.theme.UiTheme;
import org.rigflow.editor.ui.widget.HoverCursorInputListener;

/**
 * Compact inline studio top menu bar (File · Edit · Rig · View) embedded in {@link TitleBarPanel}.
 */
public final class StudioMenuBar extends Table {
    private enum MenuKind {
        FILE, EDIT, RIG, VIEW
    }

    private HeaderDropdownMenu activeMenu;
    private MenuKind activeKind;
    private final TextButton fileButton;
    private final TextButton editButton;
    private final TextButton rigButton;
    private final TextButton viewButton;

    public StudioMenuBar() {
        this.setTouchable(Touchable.childrenOnly);
        TextButtonStyle triggerStyle = createMenuTriggerStyle();

        this.fileButton = createTrigger(EditorGlobals.localize("File"), triggerStyle, MenuKind.FILE);
        this.editButton = createTrigger(EditorGlobals.localize("Edit"), triggerStyle, MenuKind.EDIT);
        this.rigButton = createTrigger(EditorGlobals.localize("Rig"), triggerStyle, MenuKind.RIG);
        this.viewButton = createTrigger(EditorGlobals.localize("View"), triggerStyle, MenuKind.VIEW);

        this.add(this.fileButton).height(26.0f).padRight(1.0f);
        this.add(this.editButton).height(26.0f).padRight(1.0f);
        this.add(this.rigButton).height(26.0f).padRight(1.0f);
        this.add(this.viewButton).height(26.0f);
    }

    private static TextButtonStyle createMenuTriggerStyle() {
        UiTheme theme = UiTheme.current();
        TextButtonStyle base = EditorGlobals.skin.get("ghost", TextButtonStyle.class);
        TextButtonStyle style = new TextButtonStyle(base);
        style.fontColor = new Color(theme.textSecondary);
        style.overFontColor = new Color(theme.textPrimary);
        style.checkedFontColor = new Color(theme.accentCyan);
        style.downFontColor = new Color(theme.accentCyan);
        style.disabledFontColor = new Color(theme.textMuted.r, theme.textMuted.g, theme.textMuted.b, 0.45f);
        style.pressedOffsetY = 0.0f;
        return style;
    }

    private TextButton createTrigger(String label, TextButtonStyle style, final MenuKind kind) {
        TextButton button = new TextButton(label, style);
        button.pad(2.0f, 6.0f, 2.0f, 6.0f);
        button.setProgrammaticChangeEvents(false);
        button.addListener(new HoverCursorInputListener(EditorCursor.hand));
        button.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (button.isDisabled()) {
                    syncCheckedStates();
                    return;
                }
                toggleMenu(kind, button);
                syncCheckedStates();
            }
        });
        button.addListener(new InputListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (!button.isDisabled() && pointer == -1 && activeMenu != null && !activeMenu.isHidden && activeKind != kind) {
                    openMenu(kind, button);
                }
            }
        });
        return button;
    }

    public void setMenuDisabled(boolean disabled) {
        Touchable touchable = disabled ? Touchable.disabled : Touchable.enabled;
        this.fileButton.setDisabled(disabled);
        this.editButton.setDisabled(disabled);
        this.rigButton.setDisabled(disabled);
        this.viewButton.setDisabled(disabled);
        this.fileButton.setTouchable(touchable);
        this.editButton.setTouchable(touchable);
        this.rigButton.setTouchable(touchable);
        this.viewButton.setTouchable(touchable);
        if (disabled) {
            this.closeOpenMenus();
            this.syncCheckedStates();
        }
    }

    public boolean isMenuOpen() {
        return this.activeMenu != null && !this.activeMenu.isHidden && this.activeMenu.hasParent();
    }

    private void syncCheckedStates() {
        boolean open = this.activeMenu != null && !this.activeMenu.isHidden;
        setCheckedSilently(this.fileButton, open && this.activeKind == MenuKind.FILE);
        setCheckedSilently(this.editButton, open && this.activeKind == MenuKind.EDIT);
        setCheckedSilently(this.rigButton, open && this.activeKind == MenuKind.RIG);
        setCheckedSilently(this.viewButton, open && this.activeKind == MenuKind.VIEW);
    }

    private static void setCheckedSilently(TextButton button, boolean checked) {
        button.setProgrammaticChangeEvents(false);
        button.setChecked(checked);
        button.setProgrammaticChangeEvents(true);
    }

    private void toggleMenu(MenuKind kind, TextButton anchor) {
        if (EditorGlobals.ui != null && EditorGlobals.ui.isDialogOpen()) {
            this.closeOpenMenus();
            this.syncCheckedStates();
            return;
        }
        if (this.activeMenu != null && !this.activeMenu.isHidden && this.activeKind == kind) {
            this.closeOpenMenus();
            return;
        }
        this.openMenu(kind, anchor);
    }

    private void openMenu(MenuKind kind, TextButton anchor) {
        if (EditorGlobals.ui != null && EditorGlobals.ui.isDialogOpen()) {
            this.syncCheckedStates();
            return;
        }
        if (EditorGlobals.ui != null && EditorGlobals.ui.mainMenu != null && !EditorGlobals.ui.mainMenu.isHidden) {
            EditorGlobals.ui.mainMenu.hideMenu();
        }
        this.closeOpenMenus();
        HeaderDropdownMenu menu = new HeaderDropdownMenu(anchor, false);
        switch (kind) {
            case FILE -> populateFileMenu(menu);
            case EDIT -> populateEditMenu(menu);
            case RIG -> populateRigMenu(menu);
            case VIEW -> populateViewMenu(menu);
        }
        this.activeMenu = menu;
        this.activeKind = kind;
        menu.setOnHideCallback(() -> {
            if (activeMenu == menu) {
                activeMenu = null;
                activeKind = null;
            }
            syncCheckedStates();
        });
        if (!menu.showMenu()) {
            if (this.activeMenu == menu) {
                this.activeMenu = null;
                this.activeKind = null;
            }
        }
        this.syncCheckedStates();
    }

    private static void populateFileMenu(HeaderDropdownMenu menu) {
        menu.addActionItem("New Project", "New Project");
        menu.addActionItem("Open Project...", "Open Project");
        menu.addActionItem("Save Project", "Save Project");
        menu.addActionItem("Save Project As...", "Save Project As");
        menu.addSeparator();
        menu.addActionItem("Import Project...", "Import Project");
        menu.addActionItem("Import Data...", "Import Data");
        menu.addCallbackItem("Import PSD / Krita Layers...", null, org.rigflow.editor.ui.StudioFileActions::importLayeredPsdOrKra);
        menu.addCallbackItem("Import SVG Vector Mesh...", null, org.rigflow.editor.ui.StudioFileActions::importSvgVector);
        menu.addCallbackItem("Batch Relink Images...", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                    || EditorGlobals.editor.project.skeletons.isEmpty()) {
                return;
            }
            org.rigflow.editor.model.SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
            if (skel.imagesPath == null || skel.imagesPath.isBlank()) {
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Skeleton has no images directory set.");
                }
                return;
            }
            try {
                org.rigflow.editor.images.BatchAssetRelinker.RelinkReport rep =
                        org.rigflow.editor.images.BatchAssetRelinker.relinkMissingAttachments(
                                skel, java.nio.file.Path.of(skel.imagesPath), true);
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Relinked " + rep.relinked() + " of " + rep.scanned() + " attachment(s).");
                }
            } catch (java.io.IOException ex) {
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Batch relink failed: " + ex.getMessage());
                }
            }
        });
        menu.addActionItem("Export...", "Export");
        menu.addCallbackItem("Export glTF 2.0 / GLB...", null, org.rigflow.editor.ui.StudioFileActions::exportGltfOrGlb);
        menu.addCallbackItem("Export Inochi2D (.inp / .inx)...", null, org.rigflow.editor.ui.StudioFileActions::exportInochi2D);
        menu.addCallbackItem("Save Split JSON Bundle (.rigflow-proj)...", null, org.rigflow.editor.ui.StudioFileActions::saveSplitProjectBundle);
        menu.addCallbackItem("Open Split JSON Bundle (.rigflow-proj)...", null, org.rigflow.editor.ui.StudioFileActions::openSplitProjectBundle);
        menu.addSeparator();
        menu.addActionItem("Texture Packer...", "Texture Packer");
        menu.addActionItem("Texture Unpacker...", "Texture Unpacker");
        menu.addSeparator();
        menu.addActionItem("Settings...", "Settings");
        menu.addCallbackItem(EditorGlobals.localize("Welcome"), null, () -> {
            if (EditorGlobals.ui != null && EditorGlobals.ui.welcomeScreen != null) {
                EditorGlobals.ui.welcomeScreen.showWelcome();
            }
        });
    }

    private static void populateEditMenu(HeaderDropdownMenu menu) {
        menu.addActionItem("Undo", "Undo");
        menu.addActionItem("Redo", "Redo");
        menu.addSeparator();
        menu.addActionItem("Copy", "Copy");
        menu.addActionItem("Cut", "Cut");
        menu.addActionItem("Paste", "Paste");
        menu.addActionItem("Duplicate", "Duplicate");
        menu.addActionItem("Delete", "Delete");
        menu.addActionItem("Rename", "Rename");
        menu.addSeparator();
        menu.addActionItem("Find and Replace...", "Replace");
        menu.addCallbackItem(EditorGlobals.localize("Command Palette..."), "Ctrl+K", () -> {
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.toggleCommandPalette();
            }
        });
    }

    private static void populateRigMenu(HeaderDropdownMenu menu) {
        menu.addActionItem("New Skeleton", "New Skeleton");
        menu.addSeparator();
        menu.addActionItem("New Bone", "New Bone");
        menu.addActionItem("New Slot", "New Slot");
        menu.addSeparator();
        menu.addActionItem("New IK Constraint", "New IK Constraint");
        menu.addActionItem("New Transform Constraint", "New Transform Constraint");
        menu.addActionItem("New Path Constraint", "New Path Constraint");
        menu.addSeparator();
        menu.addActionItem("New Skin", "New Skin");
        menu.addActionItem("New Animation", "New Animation");
        menu.addActionItem("New Event", "New Event");
        menu.addSeparator();
        menu.addCallbackItem("Mirror Selected Pose", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.project == null) {
                return;
            }
            java.util.List<org.rigflow.editor.model.BoneModel> bones = new java.util.ArrayList<>();
            org.rigflow.editor.model.SkeletonModel skel = null;
            for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                if (item instanceof org.rigflow.editor.model.BoneModel b) {
                    bones.add(b);
                    if (skel == null) skel = b.skeleton;
                }
            }
            if (skel == null && EditorGlobals.editor.project.skeletons.notEmpty()) {
                skel = EditorGlobals.editor.project.skeletons.first();
                for (int i = 0; i < skel.bones.size; i++) {
                    bones.add(skel.bones.get(i));
                }
            }
            int count = org.rigflow.editor.pose.PoseMirrorMapper.mirrorBones(skel, bones, true);
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast("Mirrored " + count + " bones.");
            }
        });
        menu.addCallbackItem("Simplify Animation Keys", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                    || EditorGlobals.editor.project.skeletons.isEmpty()) {
                return;
            }
            org.rigflow.editor.model.SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
            org.rigflow.editor.model.AnimationModel anim = skel.getSelectedAnimation(true);
            if (anim != null) {
                int removed = org.rigflow.editor.graph.KeyframeSimplifier.simplifyAnimation(anim, 0.5f, true);
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Simplified " + removed + " keyframe(s).");
                }
            }
        });
        menu.addCallbackItem("Validate Rig...", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.rigValidator");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addSeparator();
        menu.addCallbackItem("Add Spring Physics Chain", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.selectionMgr == null) {
                return;
            }
            for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                if (item instanceof org.rigflow.editor.model.BoneModel b) {
                    org.rigflow.editor.physics.SpringPhysicsManager.createChainFromBone(
                            b, 4, org.rigflow.editor.physics.SpringPhysicsConfig.Preset.HAIR_SILKY);
                    b.skeleton.updateWorldTransform();
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Added spring physics chain on " + b.name + ".");
                    }
                    return;
                }
            }
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast("Select a root bone first.");
            }
        });
        menu.addCallbackItem("Create Multi-Bone FABRIK IK", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.selectionMgr == null) {
                return;
            }
            for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                if (item instanceof org.rigflow.editor.model.BoneModel b) {
                    com.badlogic.gdx.utils.Array<org.rigflow.editor.model.BoneModel> chain =
                            org.rigflow.editor.physics.FabrikChainHelper.collectChainFromBone(b, 5);
                    if (chain.size >= 3 && b.skeleton.bones.notEmpty()) {
                        org.rigflow.editor.model.BoneModel target = b.skeleton.bones.first();
                        org.rigflow.editor.physics.FabrikChainHelper.createFabrikChain(
                                b.skeleton, chain, target, b.name + "_fabrik", 0.35f, -120.0f, 120.0f, true);
                        if (EditorGlobals.ui != null) {
                            EditorGlobals.ui.showToast("Created " + chain.size + "-bone FABRIK IK chain.");
                        }
                    } else if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Select the root of a 3+ bone chain.");
                    }
                    return;
                }
            }
        });
        menu.addCallbackItem("Bake Physics to Keyframes", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                    || EditorGlobals.editor.project.skeletons.isEmpty()) {
                return;
            }
            org.rigflow.editor.model.SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
            org.rigflow.editor.model.AnimationModel anim = skel.getSelectedAnimation(true);
            if (anim != null) {
                java.util.List<org.rigflow.editor.physics.SpringPhysicsConfig> configs =
                        org.rigflow.editor.physics.SpringPhysicsManager.forSkeleton(skel.name);
                float endFrame = Math.max(30.0f, anim.getLastKeyTime());
                org.rigflow.editor.physics.PhysicsBaker.BakeResult res =
                        org.rigflow.editor.physics.PhysicsBaker.bakeToKeyframes(
                                skel, anim, configs, 0.0f, endFrame, 1.0f, 0.35f, true);
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Baked " + res.bonesBaked() + " bone(s), "
                            + (res.keysWritten() - res.keysSimplified()) + " keys kept.");
                }
            }
        });
    }

    private static void populateViewMenu(HeaderDropdownMenu menu) {
        WorkspaceLayoutPreset currentPreset = EditorGlobals.ui != null && EditorGlobals.ui.currentLayoutPreset != null
                ? EditorGlobals.ui.currentLayoutPreset
                : WorkspaceLayoutPreset.STUDIO_3COL;
        for (WorkspaceLayoutPreset preset : WorkspaceLayoutPreset.values()) {
            String marker = preset == currentPreset ? "* " : "  ";
            menu.addCallbackItem(marker + preset.displayName + " Layout", null, () -> {
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.applyWorkspacePreset(preset);
                }
            });
        }
        menu.addSeparator();
        String trailMarker = org.rigflow.editor.viewport.MotionTrailSettings.isEnabled() ? "* " : "  ";
        menu.addCallbackItem(trailMarker + "Motion Trails", null, () -> {
            boolean on = org.rigflow.editor.viewport.MotionTrailSettings.toggle();
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast(on ? "Motion trails enabled." : "Motion trails hidden.");
            }
        });
        menu.addCallbackItem("Pose Library", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.poseLibrary");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Rig Validator", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.rigValidator");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Physics Studio", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.physicsStudio");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Warp & Sculpt Studio", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.warpStudio");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Puppet Studio", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.puppetStudio");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Motion Studio (NLA & Lip-Sync)", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView(
                            org.rigflow.editor.nla.MotionStudioPanel.VIEW_ID);
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Live Studio (Tracking & Stage)", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView(
                            org.rigflow.editor.live.LiveStudioPanel.VIEW_ID);
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("AI Agent / MCP Studio", null, () -> {
            org.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    org.rigflow.editor.ui.pane.ViewRegistry.findDynamicView(
                            org.rigflow.editor.agent.AgentStudioPanel.VIEW_ID);
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        String heatMarker = org.rigflow.editor.deform.WeightHeatmapOverlay.isEnabled() ? "* " : "  ";
        menu.addCallbackItem(heatMarker + "Weight Heatmap Overlay", null, () -> {
            boolean on = org.rigflow.editor.deform.WeightHeatmapOverlay.toggle();
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast(on ? "Weight heatmap enabled." : "Weight heatmap hidden.");
            }
        });
        menu.addSeparator();
        addViewMenuItem(menu, EditorView.tree);
        addViewMenuItem(menu, EditorView.inspector);
        addViewMenuItem(menu, EditorView.dopesheet);
        addViewMenuItem(menu, EditorView.graph);
        addViewMenuItem(menu, EditorView.weights);
        addViewMenuItem(menu, EditorView.preview);
        addViewMenuItem(menu, EditorView.audio);
        addViewMenuItem(menu, EditorView.metrics);
        addViewMenuItem(menu, EditorView.outline);
        addViewMenuItem(menu, EditorView.playback);
        menu.addSeparator();
        menu.addActionItem("Minimize All Views", "Minimize Views");
    }

    private static void addViewMenuItem(HeaderDropdownMenu menu, final EditorView view) {
        String shortcut = EditorGlobals.editor != null && EditorGlobals.editor.hotkeyManager != null
                ? EditorGlobals.editor.hotkeyManager.getShortcut(view.itemName + " View")
                : "";
        menu.addCallbackItem(EditorGlobals.localizeName(view.itemName), shortcut, () -> EditorViewManager.showView(view));
    }

    public void closeOpenMenus() {
        if (this.activeMenu != null) {
            HeaderDropdownMenu closing = this.activeMenu;
            this.activeMenu = null;
            this.activeKind = null;
            closing.hideImmediately();
        }
        this.syncCheckedStates();
    }
}
