package com.ownProject.rigflow.editor.pose;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import java.util.ArrayList;
import java.util.List;

/**
 * Obsidian Studio dockable Pose Library panel supporting pose capture,
 * 0-100% blend application, relative delta paste, and L/R mirror flip.
 */
public final class PoseLibraryPanel extends Table {
    private final TextField nameField;
    private final Slider blendSlider;
    private final Label blendValueLabel;
    private final CheckBox relativeCheck;
    private final Table listTable;
    private final Runnable listener = this::rebuildList;

    public PoseLibraryPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
        this.top().left().pad(8.0f);

        Table inputRow = new Table(EditorGlobals.skin);
        this.nameField = new TextField("", EditorGlobals.skin);
        this.nameField.setMessageText("Pose name...");
        TextButton captureBtn = new TextButton("Capture", EditorGlobals.skin, UiStyleNames.BTN_PRIMARY);
        TextButton mirrorBtn = new TextButton("Mirror", EditorGlobals.skin, UiStyleNames.BTN_GHOST);
        inputRow.add(this.nameField).growX().height(26.0f).padRight(4.0f);
        inputRow.add(captureBtn).height(26.0f).padRight(4.0f);
        inputRow.add(mirrorBtn).height(26.0f);
        this.add(inputRow).growX().padBottom(6.0f).row();

        Table blendRow = new Table(EditorGlobals.skin);
        Label blendTitle = new Label("Blend", EditorGlobals.skin);
        blendTitle.setColor(theme.textSecondary);
        this.blendSlider = new Slider(0.0f, 100.0f, 1.0f, false, EditorGlobals.skin);
        this.blendSlider.setValue(100.0f);
        this.blendValueLabel = new Label("100%", EditorGlobals.skin);
        this.blendValueLabel.setColor(theme.textPrimary);
        this.relativeCheck = new CheckBox(" Rel", EditorGlobals.skin);
        blendRow.add(blendTitle).padRight(6.0f);
        blendRow.add(this.blendSlider).growX().padRight(6.0f);
        blendRow.add(this.blendValueLabel).width(38.0f).padRight(6.0f);
        blendRow.add(this.relativeCheck);
        this.add(blendRow).growX().padBottom(8.0f).row();

        this.listTable = new Table(EditorGlobals.skin);
        this.listTable.top().left();
        ScrollPane scroll = new ScrollPane(this.listTable, EditorGlobals.skin);
        scroll.setFadeScrollBars(false);
        this.add(scroll).grow();

        this.blendSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                blendValueLabel.setText(Math.round(blendSlider.getValue()) + "%");
            }
        });
        captureBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                SkeletonModel skel = resolveSkeleton();
                if (skel == null) {
                    return;
                }
                List<BoneModel> selected = collectSelectedBones();
                PoseAsset captured = PoseLibraryManager.capturePose(nameField.getText(), "General", skel, selected);
                if (captured != null) {
                    nameField.setText("");
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Captured pose: " + captured.name() + " (" + captured.entries().size() + " bones)");
                    }
                }
            }
        });
        mirrorBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                SkeletonModel skel = resolveSkeleton();
                if (skel == null) {
                    return;
                }
                List<BoneModel> bones = collectSelectedBones();
                if (bones.isEmpty() && skel.bones != null) {
                    for (int i = 0; i < skel.bones.size; i++) {
                        bones.add(skel.bones.get(i));
                    }
                }
                int count = PoseMirrorMapper.mirrorBones(skel, bones, true);
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Mirrored " + count + " bones.");
                }
            }
        });

        PoseLibraryManager.addListener(this.listener);
        this.rebuildList();
    }

    @Override
    public boolean remove() {
        PoseLibraryManager.removeListener(this.listener);
        return super.remove();
    }

    private void rebuildList() {
        this.listTable.clearChildren();
        UiTheme theme = UiTheme.current();
        List<PoseAsset> poses = PoseLibraryManager.allPoses();
        if (poses.isEmpty()) {
            Label empty = new Label("No poses saved.\nSelect bones and click Capture.", EditorGlobals.skin);
            empty.setAlignment(Align.center);
            empty.setColor(new Color(theme.textMuted));
            this.listTable.add(empty).growX().padTop(20.0f);
            return;
        }
        for (PoseAsset pose : poses) {
            Table card = new Table(EditorGlobals.skin);
            card.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD_HOVER));
            card.pad(5.0f, 8.0f, 5.0f, 6.0f);

            Table info = new Table(EditorGlobals.skin);
            Label title = new Label(pose.name(), EditorGlobals.skin);
            title.setColor(new Color(theme.textPrimary));
            Label meta = new Label(pose.entries().size() + " bones", EditorGlobals.skin);
            meta.setColor(new Color(theme.textMuted));
            info.add(title).left().growX().row();
            info.add(meta).left().growX();

            TextButton applyBtn = new TextButton("Apply", EditorGlobals.skin, UiStyleNames.BTN_GHOST);
            applyBtn.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    SkeletonModel skel = resolveSkeleton();
                    if (skel == null) {
                        return;
                    }
                    int count = PoseLibraryManager.applyPose(
                            pose,
                            skel,
                            collectSelectedBones(),
                            blendSlider.getValue() / 100.0f,
                            relativeCheck.isChecked());
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Applied " + pose.name() + " to " + count + " bones.");
                    }
                }
            });

            TextButton delBtn = new TextButton("×", EditorGlobals.skin, UiStyleNames.BTN_GHOST);
            delBtn.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    PoseLibraryManager.removePose(pose.id());
                }
            });

            card.add(info).growX().padRight(6.0f);
            card.add(applyBtn).height(24.0f).padRight(2.0f);
            card.add(delBtn).width(24.0f).height(24.0f);
            this.listTable.add(card).growX().padBottom(4.0f).row();
        }
    }

    private static SkeletonModel resolveSkeleton() {
        if (EditorGlobals.editor == null || EditorGlobals.editor.project == null) {
            return null;
        }
        if (EditorGlobals.editor.selectionMgr != null) {
            for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
                if (item instanceof BoneModel b && b.skeleton != null) {
                    return b.skeleton;
                }
            }
        }
        if (EditorGlobals.editor.project.skeletons != null && EditorGlobals.editor.project.skeletons.notEmpty()) {
            return EditorGlobals.editor.project.skeletons.first();
        }
        return null;
    }

    private static List<BoneModel> collectSelectedBones() {
        List<BoneModel> out = new ArrayList<>();
        if (EditorGlobals.editor == null || EditorGlobals.editor.selectionMgr == null) {
            return out;
        }
        for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
            if (item instanceof BoneModel b) {
                out.add(b);
            }
        }
        return out;
    }
}
