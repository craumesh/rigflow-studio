package com.ownProject.rigflow.editor.ui.titlebar;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.studio.WorkspaceLayoutPreset;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;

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
                toggleMenu(kind, button);
            }
        });
        button.addListener(new InputListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1 && activeMenu != null && !activeMenu.isHidden && activeKind != kind) {
                    openMenu(kind, button);
                }
            }
        });
        return button;
    }

    private void toggleMenu(MenuKind kind, TextButton anchor) {
        if (EditorGlobals.ui != null && !EditorGlobals.ui.hasNoOpenDialog()) {
            return;
        }
        if (this.activeMenu != null && this.activeMenu.consumeSuppressReopen()) {
            return;
        }
        if (this.activeMenu != null && !this.activeMenu.isHidden && this.activeKind == kind) {
            this.closeOpenMenus();
            return;
        }
        this.openMenu(kind, anchor);
    }

    private void openMenu(MenuKind kind, TextButton anchor) {
        if (EditorGlobals.ui != null && !EditorGlobals.ui.hasNoOpenDialog()) {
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
        });
        menu.showMenu();
    }

    private static void populateFileMenu(HeaderDropdownMenu menu) {
        menu.addActionItem("New Project", "New Project");
        menu.addActionItem("Open Project...", "Open Project");
        menu.addActionItem("Save Project", "Save Project");
        menu.addActionItem("Save Project As...", "Save Project As");
        menu.addSeparator();
        menu.addActionItem("Import Project...", "Import Project");
        menu.addActionItem("Import Data...", "Import Data");
        menu.addCallbackItem("Import PSD / Krita Layers...", null, com.ownProject.rigflow.editor.ui.StudioFileActions::importLayeredPsdOrKra);
        menu.addCallbackItem("Import SVG Vector Mesh...", null, com.ownProject.rigflow.editor.ui.StudioFileActions::importSvgVector);
        menu.addCallbackItem("Batch Relink Images...", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                    || EditorGlobals.editor.project.skeletons.isEmpty()) {
                return;
            }
            com.ownProject.rigflow.editor.model.SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
            if (skel.imagesPath == null || skel.imagesPath.isBlank()) {
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Skeleton has no images directory set.");
                }
                return;
            }
            try {
                com.ownProject.rigflow.editor.images.BatchAssetRelinker.RelinkReport rep =
                        com.ownProject.rigflow.editor.images.BatchAssetRelinker.relinkMissingAttachments(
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
        menu.addCallbackItem("Export glTF 2.0 / GLB...", null, com.ownProject.rigflow.editor.ui.StudioFileActions::exportGltfOrGlb);
        menu.addCallbackItem("Export Inochi2D (.inp / .inx)...", null, com.ownProject.rigflow.editor.ui.StudioFileActions::exportInochi2D);
        menu.addCallbackItem("Save Split JSON Bundle (.rigflow-proj)...", null, com.ownProject.rigflow.editor.ui.StudioFileActions::saveSplitProjectBundle);
        menu.addCallbackItem("Open Split JSON Bundle (.rigflow-proj)...", null, com.ownProject.rigflow.editor.ui.StudioFileActions::openSplitProjectBundle);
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
            java.util.List<com.ownProject.rigflow.editor.model.BoneModel> bones = new java.util.ArrayList<>();
            com.ownProject.rigflow.editor.model.SkeletonModel skel = null;
            for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                if (item instanceof com.ownProject.rigflow.editor.model.BoneModel b) {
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
            int count = com.ownProject.rigflow.editor.pose.PoseMirrorMapper.mirrorBones(skel, bones, true);
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast("Mirrored " + count + " bones.");
            }
        });
        menu.addCallbackItem("Simplify Animation Keys", null, () -> {
            if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                    || EditorGlobals.editor.project.skeletons.isEmpty()) {
                return;
            }
            com.ownProject.rigflow.editor.model.SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
            com.ownProject.rigflow.editor.model.AnimationModel anim = skel.getSelectedAnimation(true);
            if (anim != null) {
                int removed = com.ownProject.rigflow.editor.graph.KeyframeSimplifier.simplifyAnimation(anim, 0.5f, true);
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Simplified " + removed + " keyframe(s).");
                }
            }
        });
        menu.addCallbackItem("Validate Rig...", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.rigValidator");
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
                if (item instanceof com.ownProject.rigflow.editor.model.BoneModel b) {
                    com.ownProject.rigflow.editor.physics.SpringPhysicsManager.createChainFromBone(
                            b, 4, com.ownProject.rigflow.editor.physics.SpringPhysicsConfig.Preset.HAIR_SILKY);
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
                if (item instanceof com.ownProject.rigflow.editor.model.BoneModel b) {
                    com.badlogic.gdx.utils.Array<com.ownProject.rigflow.editor.model.BoneModel> chain =
                            com.ownProject.rigflow.editor.physics.FabrikChainHelper.collectChainFromBone(b, 5);
                    if (chain.size >= 3 && b.skeleton.bones.notEmpty()) {
                        com.ownProject.rigflow.editor.model.BoneModel target = b.skeleton.bones.first();
                        com.ownProject.rigflow.editor.physics.FabrikChainHelper.createFabrikChain(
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
            com.ownProject.rigflow.editor.model.SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
            com.ownProject.rigflow.editor.model.AnimationModel anim = skel.getSelectedAnimation(true);
            if (anim != null) {
                java.util.List<com.ownProject.rigflow.editor.physics.SpringPhysicsConfig> configs =
                        com.ownProject.rigflow.editor.physics.SpringPhysicsManager.forSkeleton(skel.name);
                float endFrame = Math.max(30.0f, anim.getLastKeyTime());
                com.ownProject.rigflow.editor.physics.PhysicsBaker.BakeResult res =
                        com.ownProject.rigflow.editor.physics.PhysicsBaker.bakeToKeyframes(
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
        String trailMarker = com.ownProject.rigflow.editor.viewport.MotionTrailSettings.isEnabled() ? "* " : "  ";
        menu.addCallbackItem(trailMarker + "Motion Trails", null, () -> {
            boolean on = com.ownProject.rigflow.editor.viewport.MotionTrailSettings.toggle();
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast(on ? "Motion trails enabled." : "Motion trails hidden.");
            }
        });
        menu.addCallbackItem("Pose Library", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.poseLibrary");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Rig Validator", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.rigValidator");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Physics Studio", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.physicsStudio");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Warp & Sculpt Studio", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.warpStudio");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Puppet Studio", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView("rigflow.view.puppetStudio");
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Motion Studio (NLA & Lip-Sync)", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView(
                            com.ownProject.rigflow.editor.nla.MotionStudioPanel.VIEW_ID);
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("Live Studio (Tracking & Stage)", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView(
                            com.ownProject.rigflow.editor.live.LiveStudioPanel.VIEW_ID);
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        menu.addCallbackItem("AI Agent / MCP Studio", null, () -> {
            com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor desc =
                    com.ownProject.rigflow.editor.ui.pane.ViewRegistry.findDynamicView(
                            com.ownProject.rigflow.editor.agent.AgentStudioPanel.VIEW_ID);
            if (desc != null) {
                EditorViewManager.showDynamicView(desc);
            }
        });
        String heatMarker = com.ownProject.rigflow.editor.deform.WeightHeatmapOverlay.isEnabled() ? "* " : "  ";
        menu.addCallbackItem(heatMarker + "Weight Heatmap Overlay", null, () -> {
            boolean on = com.ownProject.rigflow.editor.deform.WeightHeatmapOverlay.toggle();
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
            this.activeMenu.hideImmediately();
            this.activeMenu = null;
            this.activeKind = null;
        }
    }
}
