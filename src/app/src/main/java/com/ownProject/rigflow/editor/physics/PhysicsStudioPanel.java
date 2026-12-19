package com.ownProject.rigflow.editor.physics;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.List;

/**
 * Dockable Obsidian Studio panel listing all 2D spring physics chains, global wind controls,
 * live simulation preview toggle, and one-click bake to animation keyframes.
 */
public final class PhysicsStudioPanel extends Table {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private final Table listTable;
    private final TextButton liveToggleBtn;
    private final Label windLabel;
    private final Runnable listener = this::refreshList;

    public PhysicsStudioPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(8.0f);

        TextButtonStyle btnStyle = createButtonStyle(theme);
        Label title = new Label("Physics Studio", EditorGlobals.skin);
        title.setColor(theme.textPrimary);

        this.liveToggleBtn = new TextButton(SpringPhysicsManager.isLivePreviewEnabled() ? "Live: ON" : "Live: OFF", btnStyle);
        this.liveToggleBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.liveToggleBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                boolean next = !SpringPhysicsManager.isLivePreviewEnabled();
                SpringPhysicsManager.setLivePreviewEnabled(next);
                liveToggleBtn.setText(next ? "Live: ON" : "Live: OFF");
            }
        });

        Table header = new Table();
        header.add(title).left().expandX();
        header.add(this.liveToggleBtn).right().height(22.0f);
        this.add(header).growX().padBottom(6.0f).row();

        this.windLabel = new Label("Wind X: " + Math.round(SpringPhysicsManager.getGlobalWindX()), EditorGlobals.skin);
        this.windLabel.setColor(MUTED_TEXT);
        Slider windSlider = new Slider(-400.0f, 400.0f, 10.0f, false, EditorGlobals.skin);
        windSlider.setValue(SpringPhysicsManager.getGlobalWindX());
        windSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                float wx = windSlider.getValue();
                SpringPhysicsManager.setGlobalWind(wx, SpringPhysicsManager.getGlobalWindY());
                windLabel.setText("Wind X: " + Math.round(wx));
            }
        });
        Table windRow = new Table();
        windRow.add(this.windLabel).width(78.0f).left();
        windRow.add(windSlider).growX();
        this.add(windRow).growX().padBottom(6.0f).row();

        Table controls = new Table();
        controls.defaults().growX().uniformX().minWidth(0.0f).height(22.0f);
        TextButton addBtn = new TextButton("+ Hair Chain", btnStyle);
        addBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        addBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                addChainFromSelection();
            }
        });
        TextButton resetBtn = new TextButton("Reset All", btnStyle);
        resetBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        resetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                resetAllSkeletons();
            }
        });
        TextButton bakeBtn = new TextButton("Bake All", btnStyle);
        bakeBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        bakeBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                bakeAll();
            }
        });
        controls.add(addBtn).padRight(3.0f);
        controls.add(resetBtn).padRight(3.0f);
        controls.add(bakeBtn);
        this.add(controls).growX().padBottom(8.0f).row();

        this.listTable = new Table();
        this.listTable.top().left();
        EditorScrollPane scroll = new EditorScrollPane(this.listTable);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        this.add(scroll).grow().minSize(0.0f, 0.0f);

        SpringPhysicsManager.addListener(this.listener);
        this.refreshList();
    }

    private void addChainFromSelection() {
        if (EditorGlobals.editor == null || EditorGlobals.editor.selectionMgr == null) {
            return;
        }
        for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
            if (item instanceof BoneModel bone) {
                SpringPhysicsManager.createChainFromBone(bone, 4, SpringPhysicsConfig.Preset.HAIR_SILKY);
                bone.skeleton.updateWorldTransform();
                return;
            }
        }
        if (EditorGlobals.ui != null) {
            EditorGlobals.ui.showToast("Select a root bone first.");
        }
    }

    private void resetAllSkeletons() {
        if (EditorGlobals.editor == null || EditorGlobals.editor.project == null) {
            return;
        }
        for (int i = 0; i < EditorGlobals.editor.project.skeletons.size; i++) {
            SpringPhysicsManager.resetSkeleton(EditorGlobals.editor.project.skeletons.get(i));
        }
    }

    private void bakeAll() {
        if (EditorGlobals.editor == null || EditorGlobals.editor.project == null
                || EditorGlobals.editor.project.skeletons.isEmpty()) {
            return;
        }
        SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
        AnimationModel anim = skel.getSelectedAnimation(true);
        if (anim == null) {
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast("Select an animation first.");
            }
            return;
        }
        List<SpringPhysicsConfig> configs = SpringPhysicsManager.forSkeleton(skel.name);
        float endFrame = Math.max(30.0f, anim.getLastKeyTime());
        PhysicsBaker.BakeResult result = PhysicsBaker.bakeToKeyframes(skel, anim, configs, 0.0f, endFrame, 1.0f, 0.35f, true);
        if (EditorGlobals.ui != null) {
            EditorGlobals.ui.showToast("Baked " + result.bonesBaked() + " bone(s) ("
                    + (result.keysWritten() - result.keysSimplified()) + " keys).");
        }
    }

    private void refreshList() {
        this.listTable.clearChildren();
        UiTheme theme = UiTheme.current();
        TextButtonStyle btnStyle = createButtonStyle(theme);
        List<SpringPhysicsConfig> configs = SpringPhysicsManager.all();
        this.liveToggleBtn.setText(SpringPhysicsManager.isLivePreviewEnabled() ? "Live: ON" : "Live: OFF");
        if (configs.isEmpty()) {
            Label empty = new Label("No spring physics chains yet. Select a bone and click '+ Hair Chain'.", EditorGlobals.skin);
            empty.setColor(MUTED_TEXT);
            empty.setWrap(true);
            this.listTable.add(empty).growX().left().padTop(8.0f);
            return;
        }
        for (SpringPhysicsConfig cfg : configs) {
            Table row = new Table(EditorGlobals.skin);
            row.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
            row.pad(5.0f, 7.0f, 5.0f, 7.0f);
            Label nameLbl = new Label(cfg.name(), EditorGlobals.skin);
            nameLbl.setColor(cfg.enabled() ? theme.textPrimary : MUTED_TEXT);
            nameLbl.setEllipsis(true);
            Label metaLbl = new Label(cfg.boneNames().size() + " bones", EditorGlobals.skin);
            metaLbl.setColor(MUTED_TEXT);

            TextButton toggleBtn = new TextButton(cfg.enabled() ? "On" : "Off", btnStyle);
            toggleBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
            toggleBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    SpringPhysicsManager.addOrUpdate(cfg.withEnabled(!cfg.enabled()));
                }
            });
            TextButton delBtn = new TextButton("X", btnStyle);
            delBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
            delBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    SpringPhysicsManager.remove(cfg.id());
                }
            });

            row.add(nameLbl).left().expandX().fillX().minWidth(0.0f).padRight(6.0f);
            row.add(metaLbl).right().padRight(6.0f);
            row.add(toggleBtn).width(34.0f).height(20.0f).padRight(3.0f);
            row.add(delBtn).width(24.0f).height(20.0f);
            this.listTable.add(row).growX().padBottom(4.0f).row();
        }
    }

    private static TextButtonStyle createButtonStyle(UiTheme theme) {
        TextButtonStyle style = new TextButtonStyle(EditorGlobals.skin.get(UiStyleNames.BTN_GHOST, TextButtonStyle.class));
        style.up = EditorGlobals.skin.getDrawable("bg-panel");
        style.over = EditorGlobals.skin.getDrawable("button-ghost-over");
        style.down = EditorGlobals.skin.getDrawable("button-ghost-down");
        style.fontColor = new Color(theme.textPrimary);
        style.overFontColor = new Color(theme.accentCyan);
        style.checked = null;
        style.pressedOffsetY = 0.0f;
        return style;
    }
}
