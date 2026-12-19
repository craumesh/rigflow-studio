package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.ParallelAction;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.ExportDialog;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.importer.ImportProjectDialog;
import com.ownProject.rigflow.editor.packer.ui.TexturePackerDialog;
import com.ownProject.rigflow.editor.packer.ui.TextureUnpackerDialog;
import com.ownProject.rigflow.editor.project.OpenProjectDialog;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.NewSkeletonNameDialog;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.settings.SettingsDialog;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.RecentPath;
import com.ownProject.rigflow.editor.utils.RecentPaths;
import com.ownProject.rigflow.editor.viewport.ViewportZoomPanel;

public final class MainMenu extends PopupMenuTable {
    public final MainMenuSection recentProjectsMenu;
    public final Array<FileHandle> recentProjectFiles = new Array<>();
    public final TextButton newSkeletonButton;
    public final TextButton openProjectButton;
    public final TextButton saveProjectButton;
    public final TextButton saveProjectAsButton;
    public final TextButton exportButton;
    private TextButton recentProjectsButton;
    public final TextButton newProjectStartcapsButton;
    public final TextButton importProjectButton;
    public final TextButton importDataButton;
    public final TextButton texturePackerButton;
    public final TextButton textureUnpackerButton;
    public final TextButton settingsButton;
    public Runnable afterSaveTask;
    public TexturePackerDialog texturePackerDialog;
    public TextureUnpackerDialog textureUnpackerDialog;
    private Table menuTable;
    private ExportDialog exportDialog;
    private Stack logoStack;
    private ImageWidget logoImage;
    private ImageWidget logoGlowImage;

    public MainMenu() {
        this.setBackground(EditorGlobals.skin.getDrawable("bg-mainMenu"));
        this.texturePackerDialog = new TexturePackerDialog();
        this.textureUnpackerDialog = new TextureUnpackerDialog();
        Table versionTable = new Table(EditorGlobals.skin);
        Drawable versionBackground = EditorGlobals.skin.getDrawable("bg-version");
        versionTable.setBackground(versionBackground);
        versionTable.add("1.0.0").pad(-6.0f, 0.0f, -2.0f, 0.0f);
        this.logoImage = new ImageWidget(EditorGlobals.skin, "logo") {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                super.draw(batch, parentAlpha > 0.05f ? 1.0f : parentAlpha);
            }
        };
        this.logoImage.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                hideMenu();
                inputEvent.stop();
            }
        });
        this.logoGlowImage = new ImageWidget(EditorGlobals.skin, "logoGlow");
        this.logoGlowImage.setTouchable(Touchable.disabled);
        this.logoGlowImage.getColor().a = 0.0f;
        this.logoStack = new Stack();
        this.logoStack.addActor(this.logoImage);
        this.logoStack.addActor(this.logoGlowImage);
        this.menuTable = new Table() {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                alignToLogo();
                super.draw(batch, parentAlpha);
            }
        };
        this.menuTable.setBackground(EditorGlobals.skin.getDrawable("bg-mainMenu"));
        this.menuTable.add(this.logoStack).expandX().left().pad(-1.0f, -4.0f, 0.0f, 1.0f);
        this.menuTable.add(versionTable).padTop(1.0f);
        this.menuTable.pack();
        this.recentProjectsMenu = new MainMenuSection(this);
        this.recentProjectsMenu.setTransform(true);
        this.recentProjectsMenu.setBackground(EditorGlobals.skin.getDrawable("bg-mainMenu"));
        this.recentProjectsMenu.addListener(new RecentProjectListener(this));
        this.addSeparator();
        this.newProjectStartcapsButton = this.addIconItem("newProject", EditorGlobals.localize("New Project#startcaps"), EditorGlobals.editor.hotkeyManager.getShortcut("New Project"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
                EditorGlobals.ui.runIfSaved(new Runnable() {
                    @Override
                    public void run() {
                        EditorGlobals.editor.project.updateSkeletons();
                        EditorGlobals.editor.project = Project.createDefault();
                        MainMenu.this.finishProjectLoad(null, false, true);
                        EditorGlobals.ui.showToast(EditorGlobals.localize("New project created."));
                    }
                });
            }
        });
        this.openProjectButton = this.addIconItem("folder", EditorGlobals.localize("Open Project..."), EditorGlobals.editor.hotkeyManager.getShortcut("Open Project"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                boolean autoBrowse = EditorGlobals.isShiftDown();
                EditorGlobals.ui.runIfSaved(new Runnable() {
                    @Override
                    public void run() {
                        new OpenProjectDialog(autoBrowse);
                    }
                });
            }
        });
        this.openProjectButton.addListener(new ClickListener(1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                hideMenu();
                EditorGlobals.ui.runIfSaved(new Runnable() {
                    @Override
                    public void run() {
                        new OpenProjectDialog(true);
                    }
                });
            }
        });
        this.recentProjectsButton = this.addSubmenu("recentProjects", EditorGlobals.localize("Recent Projects"), "mainMenu", this.recentProjectsMenu);
        this.saveProjectButton = this.addIconItem("save", EditorGlobals.localize("Save Project"), EditorGlobals.editor.hotkeyManager.getShortcut("Save Project"), "mainMenu", new MainMenuSaveProjectListener(this));
        this.saveProjectButton.setDisabled(false);
        this.saveProjectAsButton = this.addIconItem("saveAs", EditorGlobals.localize("Save Project As..."), EditorGlobals.editor.hotkeyManager.getShortcut("Save Project As"), "mainMenu", new SaveProjectAsListener(this));
        this.saveProjectAsButton.getCell(this.saveProjectAsButton.getChild(0)).padRight(4.0f);
        this.saveProjectAsButton.setDisabled(false);
        this.addSeparator();
        this.newSkeletonButton = this.addIconItem("newSkeleton", EditorGlobals.localize("New Skeleton"), EditorGlobals.editor.hotkeyManager.getShortcut("New Skeleton"), "mainMenu", new NewSkeletonChangeListener(this));
        this.newSkeletonButton.getCell(this.newSkeletonButton.getChild(0)).padRight(7.0f).padLeft(-1.0f);
        this.addSeparator();
        this.importProjectButton = this.addIconItem("importProject", EditorGlobals.localize("Import Project..."), EditorGlobals.editor.hotkeyManager.getShortcut("Import Project"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
                new ImportProjectDialog().show(EditorGlobals.stage);
            }
        });
        this.importDataButton = this.addIconItem("importData", EditorGlobals.localize("Import Data..."), EditorGlobals.editor.hotkeyManager.getShortcut("Import Data"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
                EditorGlobals.ui.importDataDialog.show(EditorGlobals.stage);
            }
        });
        this.exportButton = this.addIconItem("export", EditorGlobals.localize("Export..."), EditorGlobals.editor.hotkeyManager.getShortcut("Export"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                EditorGlobals.ui.welcomeScreen.hideWelcome(true, null);
                getExportDialog().show(EditorGlobals.stage);
            }
        });
        this.addSeparator();
        this.texturePackerButton = this.addIconItem("pack", EditorGlobals.localize("Texture Packer..."), EditorGlobals.editor.hotkeyManager.getShortcut("Texture Packer"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
                texturePackerDialog.show(EditorGlobals.stage);
            }
        });
        this.texturePackerButton.getCell(this.texturePackerButton.getChild(0)).padRight(7.0f);
        this.textureUnpackerButton = this.addIconItem("unpack", EditorGlobals.localize("Texture Unpacker..."), EditorGlobals.editor.hotkeyManager.getShortcut("Texture Unpacker"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
                textureUnpackerDialog.show(EditorGlobals.stage);
            }
        });
        this.textureUnpackerButton.getCell(this.textureUnpackerButton.getChild(0)).padRight(7.0f);
        this.addSeparator();
        this.settingsButton = this.addIconItem("packSettings", EditorGlobals.localize("Settings..."), EditorGlobals.editor.hotkeyManager.getShortcut("Settings"), "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                hideMenu();
                if (SettingsDialog.settingsDialog == null) {
                    SettingsDialog.settingsDialog = new SettingsDialog();
                    SettingsDialog.settingsDialog.show(EditorGlobals.stage);
                    SettingsDialog.settingsDialog.autoCenter = false;
                    SettingsDialog.settingsDialog.savePosition = false;
                } else {
                    SettingsDialog.settingsDialog.show(EditorGlobals.stage);
                }
            }
        });
        this.setSize(Math.max(200.0f, Math.max(this.menuTable.getPrefWidth(), this.getPrefWidth())), this.getPrefHeight());
        this.menuTable.setWidth(this.getWidth());
        this.validate();
        this.setLayoutEnabled(false);
    }

    public boolean openProject(FileHandle fileHandle) {
        EditorGlobals.editor.project.updateSkeletons();
        EditorGlobals.editor.project = Project.createDefault();
        this.resetEditorState();
        try {
            EditorGlobals.editor.project = EditorGlobals.editor.projectIO.loadProject(fileHandle);
        }
        catch (Throwable throwable) {
            try {
                RecentPaths.removeRecentPath(RecentPathType.projectFile, false, fileHandle.file().getAbsolutePath());
                this.finishProjectLoad(null, false, true);
                EditorGlobals.logWarning("Error opening project:", throwable);
                if (!fileHandle.extension().equalsIgnoreCase("rigflow")) {
                    if (fileHandle.extension().isEmpty()) {
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error opening project"), EditorGlobals.localize("Sorry, an error occurred while reading the project file.") + "\n" + EditorGlobals.localizeFormat("Please be sure to choose a \".rigflow\" file.", "." + fileHandle.extension()));
                    } else {
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error opening project"), EditorGlobals.localize("Sorry, an error occurred while reading the project file.") + "\n" + EditorGlobals.localizeFormat("This file has a \"%1\" file extension.", "." + fileHandle.extension()) + "\n" + EditorGlobals.localize("Please be sure to choose a \".rigflow\" file."));
                    }
                } else {
                    String causeMessage = throwable.getCause() == null ? null : throwable.getCause().getMessage();
                    if (causeMessage == null) {
                        causeMessage = "";
                    }
                    if (causeMessage.startsWith("Unknown Rigflow project version")) {
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error opening project"), EditorGlobals.localize("Sorry, an error occurred while reading the project file.") + "\n\n" + EditorGlobals.localize("Please note that projects which have been saved with a newer version of Rigflow cannot be opened by an older Rigflow version."));
                    } else if (EditorGlobals.editor.projectIO.versionString != null && !EditorGlobals.editor.projectIO.versionString.equals("1.0.0")) {
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error opening project"), EditorGlobals.localize("Sorry, an error occurred while reading the project file.") + "\n\n" + EditorGlobals.localizeFormat("Project version: %1\n\nRigflow version: %2", EditorGlobals.editor.projectIO.versionString, "1.0.0"));
                    } else {
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error opening project"), EditorGlobals.localize("Sorry, an error occurred while reading the project file."));
                    }
                }
                return false;
            }
            finally {
                EditorGlobals.ui.welcomeScreen.hideScreen(false);
            }
        }
        EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
        EditorGlobals.editor.projectIO.showWarnings();
        return true;
    }

    private void resetEditorState() {
        EditorGlobals.editor.audioManager.stop();
        UndoManager.clearHistory();
        EditorGlobals.editor.cancelMode();
        EditorGlobals.editor.selectionMgr.clearSelection();
        EditorGlobals.ui.mainToolbar.toolSelections.clear();
        EditorGlobals.ui.mainToolbar.bonesButton.setChecked(false);
        EditorGlobals.ui.mainToolbar.imagesButton.setChecked(false);
        EditorGlobals.ui.topBar.setupButton.setChecked(false);
        EditorGlobals.tree.reset();
        EditorGlobals.editor.invalidateActiveSkeleton();
        EditorGlobals.editor.invalidateActiveSkinSkeleton();
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.setChecked(false);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.setCurrentFrame(0.0f);
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.forceGarbageCollection();
    }

    public void finishProjectLoad(FileHandle fileHandle, boolean fitView, boolean resetView) {
        this.resetEditorState();
        com.ownProject.rigflow.editor.project.io.ProjectSidecarStore.activateProject(EditorGlobals.editor.project);
        EditorGlobals.ui.scheduleAutoBackup();
        this.applyProjectSettings();
        AssetFolderTreeNode.reloadAll(500, 1000);
        if (fileHandle != null) {
            EditorGlobals.editor.project.setFilePath(fileHandle.toString());
            RecentPaths.addRecentPath(RecentPathType.projectFile, false, fileHandle.toString(), false);
        }
        EditorGlobals.tree.rebuildAllTrees(false);
        EditorGlobals.tree.expandSingleSkeleton();
        EditorGlobals.ui.updateToolbar();
        EditorGlobals.ui.dopesheet.dopesheet.timeline.setScrollOffset(0.0f);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.scrollPane.updateVisualScroll();
        EditorGlobals.ui.dopesheet.dopesheet.scrollPane.setScrollX(0.0f);
        EditorGlobals.ui.dopesheet.dopesheet.scrollPane.setScrollY(0.0f);
        EditorGlobals.ui.dopesheet.dopesheet.scrollPane.updateVisualScroll();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.resetSelectionAndRebuild();
        EditorGlobals.ui.dopesheet.dopesheet.refresh();
        int n = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < n; ++j) {
            EditorGlobals.editor.project.skeletons.get(j).updateBounds();
        }
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                restoreViewState(true, fitView, resetView);
            }
        });
        UndoManager.markClean();
        EditorGlobals.ui.titleBarPanel.setProjectTitle(fileHandle != null ? fileHandle.nameWithoutExtension() : EditorGlobals.localize("Untitled"));
        EditorGlobals.forceGarbageCollection();
    }

    public void applyProjectSettings() {
        UndoManager.setDisabled(true);
        EditorGlobals.ui.playbackPanel.playbackfpsSlider.setValue(EditorGlobals.editor.project.fps);
        EditorGlobals.ui.dopesheet.dopesheet.timeline.updateRepeatButton();
        UndoManager.setDisabled(false);
        UndoManager.markClean();
    }

    public void restoreViewState(boolean animate, boolean fitView, boolean resetView) {
        EditorGlobals.ui.viewportContainer.setupCamera.position.set(EditorGlobals.editor.project.setupCameraPosition);
        EditorGlobals.ui.viewportContainer.setupCamera.zoom = EditorGlobals.editor.project.setupCameraZoom;
        EditorGlobals.ui.viewportContainer.animateCamera.position.set(EditorGlobals.editor.project.animateCameraPosition);
        EditorGlobals.ui.viewportContainer.animateCamera.zoom = EditorGlobals.editor.project.animateCameraZoom;
        EditorGlobals.ui.viewportContainer.viewportZoomPanel.setZoom(EditorGlobals.editor.project.setupCameraZoom);
        EditorGlobals.ui.previewPanel.setupCamera.position.set(EditorGlobals.editor.project.previewSetupCameraPosition);
        EditorGlobals.ui.previewPanel.setupCamera.zoom = EditorGlobals.editor.project.previewSetupCameraZoom;
        EditorGlobals.ui.previewPanel.animateCamera.position.set(EditorGlobals.editor.project.previewAnimateCameraPosition);
        EditorGlobals.ui.previewPanel.animateCamera.zoom = EditorGlobals.editor.project.previewAnimateCameraZoom;
        EditorGlobals.ui.previewPanel.viewportZoomPanel.setZoom(EditorGlobals.editor.project.previewSetupCameraZoom);
        if (resetView) {
            if (fitView) {
                EditorGlobals.ui.topBar.viewportZoomPanel.zoomFitButton.toggle();
            } else {
                EditorGlobals.ui.topBar.viewportZoomPanel.zoomResetButton.toggle();
            }
            return;
        }
        Vector3 targetPosition = new Vector3(EditorGlobals.editor.project.viewportCameraPosition);
        Vector2 viewCenter = EditorViewManager.getViewportCenter();
        EditorGlobals.stage.stageToScreenCoordinates(viewCenter);
        targetPosition.x += ((Gdx.graphics.getWidth() / 2) - viewCenter.x) * EditorGlobals.editor.project.viewportCameraZoom;
        targetPosition.y += (viewCenter.y - (Gdx.graphics.getHeight() / 2)) * EditorGlobals.editor.project.viewportCameraZoom;
        Vector3 savedPosition = new Vector3(EditorGlobals.viewport.camera.position);
        float savedZoom = EditorGlobals.viewport.camera.zoom;
        EditorGlobals.viewport.camera.position.set(targetPosition);
        EditorGlobals.viewport.camera.zoom = EditorGlobals.editor.project.viewportCameraZoom;
        EditorGlobals.viewport.camera.update();
        Vector2 minCorner = EditorGlobals.ui.topBar.stack.localToStageCoordinates(EditorGlobals.tempVec2A.set(0.0f, 0.0f));
        EditorGlobals.stage.stageToScreenCoordinates(minCorner);
        Vector3 visibleMin = EditorGlobals.viewport.camera.unproject(EditorGlobals.legacyScreenCoords(new Vector3().set(minCorner.x, minCorner.y, 0.0f)));
        Vector2 maxCorner = EditorGlobals.ui.topBar.stack.localToStageCoordinates(EditorGlobals.tempVec2B.set(EditorGlobals.ui.topBar.stack.getWidth(), EditorGlobals.ui.topBar.stack.getHeight()));
        EditorGlobals.stage.stageToScreenCoordinates(maxCorner);
        Vector3 visibleMax = EditorGlobals.viewport.camera.unproject(EditorGlobals.legacyScreenCoords(new Vector3().set(maxCorner.x, maxCorner.y, 0.0f)));
        EditorGlobals.viewport.camera.position.set(savedPosition);
        EditorGlobals.editor.project.viewportCameraZoom = EditorGlobals.viewport.camera.zoom;
        EditorGlobals.viewport.camera.update();
        ViewportZoomPanel zoomPanel = EditorGlobals.ui.topBar.viewportZoomPanel;
        Editor editor = EditorGlobals.editor;
        float[] skeletonBounds = editor.computeSelectionBounds(editor.project.skeletons, false, true, true, true, true, false);
        Rectangle skeletonRect = new Rectangle(skeletonBounds[0], skeletonBounds[1], skeletonBounds[2], skeletonBounds[3]);
        Rectangle visibleRect = new Rectangle(visibleMin.x, visibleMin.y, visibleMax.x - visibleMin.x, visibleMax.y - visibleMin.y);
        if (!visibleRect.overlaps(skeletonRect)) {
            zoomPanel.zoomFitButton.toggle();
            return;
        }
        if (!animate) {
            EditorGlobals.viewport.camera.position.set(targetPosition);
            EditorGlobals.viewport.camera.zoom = EditorGlobals.editor.project.viewportCameraZoom;
            zoomPanel.targetZoom = EditorGlobals.editor.project.viewportCameraZoom;
            zoomPanel.setZoom(EditorGlobals.editor.project.viewportCameraZoom);
            zoomPanel.zoomAnimTime = 0.0f;
            return;
        }
        float startX = EditorGlobals.viewport.camera.position.x;
        float startY = EditorGlobals.viewport.camera.position.y;
        float targetX = targetPosition.x;
        float targetY = targetPosition.y;
        zoomPanel.adjustPositionOnZoom = false;
        zoomPanel.setZoom(EditorGlobals.editor.project.viewportCameraZoom);
        if (zoomPanel.zoomAnimTime > 0.0f) {
            zoomPanel.zoomAnimTime = 0.5f;
        }
        EditorGlobals.ui.topBar.stack.addAction(new TemporalAction(0.5f, Interpolation.pow2Out) {
            @Override
            public void update(float percent) {
                float cameraX = Interpolation.linear.apply(startX, targetX, percent);
                float cameraY = Interpolation.linear.apply(startY, targetY, percent);
                EditorGlobals.viewport.camera.position.set(cameraX, cameraY, 0.0f);
            }

            @Override
            public void end() {
                zoomPanel.adjustPositionOnZoom = true;
            }
        });
    }

     void alignToLogo() {
        this.menuTable.setPosition(0.0f, EditorGlobals.stage.getHeight());
        Vector2 logoPosition = EditorGlobals.ui.titleBarPanel.logoImage.localToStageCoordinates(EditorGlobals.tempVec2A.set(0.0f, 0.0f));
        Vector2 menuPosition = this.menuTable.localToActorCoordinates(this.logoImage, EditorGlobals.tempVec2B.set(0.0f, 0.0f));
        menuPosition.add(logoPosition);
        this.menuTable.setPosition(menuPosition.x, menuPosition.y);
        this.setPosition(menuPosition.x, menuPosition.y - this.getHeight() + 12.0f);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.alignToLogo();
        super.draw(batch, parentAlpha);
    }

    public void rebuildRecentProjects() {
        this.recentProjectsMenu.anchorActor = null;
        this.recentProjectsMenu.remove();
        this.recentProjectsMenu.clearActions();
        this.recentProjectsMenu.clearChildren();
        this.recentProjectFiles.clear();
        for (RecentPath entry : RecentPaths.listRecentPaths(RecentPathType.projectFile, null, false, true, false, null, 20)) {
            this.recentProjectFiles.add(entry.file);
            ImageTextButton imageTextButton = new ImageTextButton(entry.text, EditorGlobals.skin, "mainMenuProject");
            imageTextButton.clearChildren();
            imageTextButton.add(imageTextButton.getImage()).padRight(3.0f).padTop(3.0f).minWidth(Value.prefWidth);
            imageTextButton.add(imageTextButton.getLabel()).expandX().left();
            imageTextButton.pad(0.0f, 5.0f, 2.0f, 5.0f);
            this.recentProjectsMenu.add(imageTextButton).fillX().row();
        }
        this.recentProjectsButton.setDisabled(this.recentProjectFiles.isEmpty());
        ImageWidget arrowIcon = (ImageWidget)this.recentProjectsButton.getChild(2);
        Button recentButton = (Button)this.recentProjectsButton;
        arrowIcon.setDrawable(EditorGlobals.skin.newDrawable("icon-arrowRight", 1.0f, 1.0f, 1.0f, recentButton.isDisabled() ? 0.1f : 0.6f));
        this.recentProjectsMenu.pack();
    }

    @Override
    public boolean showMenu() {
        if (this.getActions().notEmpty()) {
            return false;
        }
        if (!super.showMenu()) {
            return false;
        }
        this.logoGlowImage.clearActions();
        this.logoGlowImage.getColor().a = 1.0f;
        this.logoGlowImage.addAction(Actions.forever(Actions.sequence(Actions.delay(0.1f), Actions.alpha(0.25f, 1.0f, Interpolation.pow2In), Actions.alpha(0.7f, 0.55f, Interpolation.pow2Out))));
        EditorGlobals.ui.menuTooltip.hide(true);
        this.rebuildRecentProjects();
        EditorGlobals.finishActions(this.menuTable);
        EditorGlobals.stage.getRoot().addActorBefore(this, this.menuTable);
        this.getColor().a = 0.0f;
        this.menuTable.getColor().a = 0.0f;
        this.menuTable.addAction(Actions.fadeIn(0.1f, Interpolation.pow2Out));
        if (EditorGlobals.advancedPrefs.animations) {
            this.setOrigin(Align.top);
            this.setScale(1.0f, 0.0f);
            ParallelAction showAction = Actions.parallel(Actions.fadeIn(0.15f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.2f, submenuInterpolation));
            PooledSequenceAction pooledAction = PooledSequenceAction.obtain();
            pooledAction.addAction(showAction);
            this.addAction(pooledAction);
        } else {
            this.setScale(1.0f);
            this.addAction(Actions.fadeIn(0.1f, Interpolation.pow2Out));
        }
        return true;
    }

    @Override
    public boolean hideMenu() {
        if (!super.hideMenu()) {
            return false;
        }
        EditorGlobals.finishActions(this.menuTable);
        this.logoGlowImage.clearActions();
        this.logoGlowImage.addAction(Actions.alpha(0.0f, 0.3f, null));
        if (EditorGlobals.advancedPrefs.animations) {
            this.menuTable.addAction(Actions.sequence(Actions.delay(0.1f), Actions.fadeOut(0.2f, Interpolation.pow2In), Actions.removeActor()));
            this.setOrigin(Align.top);
            this.setScale(1.0f, 1.0f);
            this.addAction(Actions.sequence(Actions.scaleTo(1.0f, 0.0f, 0.2f, PopupMenuTable.hideInterpolation), Actions.removeActor()));
            float fadeDuration = 0.2f;
            this.addAction(Actions.alpha(0.5f, fadeDuration, null));
        } else {
            this.menuTable.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
            this.setScale(1.0f);
            this.getColor().a = 1.0f;
            this.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
        }
        return true;
    }

    @Override
    public boolean handleKeyDown(int keycode) {
        switch (keycode) {
            case Keys.O:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        openProjectButton.toggle();
                    }
                });
                return true;
            case Keys.S:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        saveProjectButton.toggle();
                    }
                });
                return true;
            case Keys.A:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        saveProjectAsButton.toggle();
                    }
                });
                return true;
            case Keys.N:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        newSkeletonButton.toggle();
                    }
                });
                return true;
            case Keys.J:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        importProjectButton.toggle();
                    }
                });
                return true;
            case Keys.D:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        importDataButton.toggle();
                    }
                });
                return true;
            case Keys.E:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        exportButton.toggle();
                    }
                });
                return true;
            case Keys.P:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        texturePackerButton.toggle();
                    }
                });
                return true;
            case Keys.U:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        textureUnpackerButton.toggle();
                    }
                });
                return true;
            case Keys.X:
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        Editor.window.requestExit();
                    }
                });
                return true;
        }
        return false;
    }

    public ExportDialog getExportDialog() {
        if (this.exportDialog == null) {
            this.exportDialog = new ExportDialog();
        }
        return this.exportDialog;
    }

    public static final class NewSkeletonChangeListener extends ChangeListener {
        private MainMenu mainMenu;

        NewSkeletonChangeListener(MainMenu mainMenu) {
            this.mainMenu = mainMenu;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            this.mainMenu.hideMenu();
            EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
            new NewSkeletonNameDialog(EditorGlobals.localize("New Skeleton"), EditorGlobals.localize("Enter a name for the new skeleton:"), null).show(EditorGlobals.stage);
        }
    }

    static final class RecentProjectListener extends ChangeListener {
        final MainMenu mainMenu;

        RecentProjectListener(MainMenu mainMenu) {
            this.mainMenu = mainMenu;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            this.mainMenu.recentProjectsMenu.setTouchable(Touchable.disabled);
            this.mainMenu.hideMenu();
            EditorGlobals.ui.runIfSaved(new Runnable() {
                @Override
                public void run() {
                    int index = mainMenu.recentProjectsMenu.getChildren().indexOf(actor, true);
                    if (index == -1 || index >= mainMenu.recentProjectFiles.size) {
                        return;
                    }
                    FileHandle file = mainMenu.recentProjectFiles.get(index);
                    EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Open Project"), EditorGlobals.localize("Loading project, please wait..."), true, true, new Runnable() {
                        @Override
                        public void run() {
                            if (RecentProjectListener.this.mainMenu.openProject(file)) {
                                RecentProjectListener.this.mainMenu.finishProjectLoad(file, false, false);
                            }
                        }
                    });
                }
            });
        }
    }
}
