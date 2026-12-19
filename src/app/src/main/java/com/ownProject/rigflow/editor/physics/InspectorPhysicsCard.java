package com.ownProject.rigflow.editor.physics;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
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
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.List;

/**
 * Contextual Inspector card for attaching, tuning, and baking 2D spring physics on the selected bone.
 */
public final class InspectorPhysicsCard extends Table {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private final BoneModel bone;
    private boolean updating;

    public InspectorPhysicsCard(BoneModel bone) {
        super(EditorGlobals.skin);
        this.bone = bone;
        this.rebuild();
    }

    private void rebuild() {
        this.clearChildren();
        UiTheme theme = UiTheme.current();
        String skelName = (this.bone != null && this.bone.skeleton != null) ? this.bone.skeleton.name : "";
        SpringPhysicsConfig existing = this.bone != null
                ? SpringPhysicsManager.findForBone(skelName, this.bone.name)
                : null;

        Label badge = new Label(existing == null ? "INACTIVE" : (existing.enabled() ? "ACTIVE" : "PAUSED"), EditorGlobals.skin);
        badge.setColor(existing != null && existing.enabled() ? theme.accentCyan : MUTED_TEXT);
        Container<Label> pill = new Container<>(badge);
        pill.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_BADGE));
        pill.pad(1.0f, 6.0f, 1.0f, 6.0f);

        Label subtitle = new Label(existing == null ? "No chain on bone" : existing.name(), EditorGlobals.skin);
        subtitle.setColor(MUTED_TEXT);
        subtitle.setEllipsis(true);

        Table header = new Table();
        header.add(subtitle).left().expandX().fillX().minWidth(0.0f).padRight(6.0f);
        header.add(pill).right();
        this.add(header).growX().padBottom(6.0f).row();

        TextButtonStyle chipStyle = createChipStyle(theme);
        if (existing == null) {
            Label hint = new Label("Add a spring chain starting from this bone:", EditorGlobals.skin);
            hint.setColor(MUTED_TEXT);
            hint.setWrap(true);
            this.add(hint).growX().left().padBottom(5.0f).row();

            Table row1 = new Table();
            row1.defaults().growX().uniformX().minWidth(0.0f).height(21.0f);
            row1.add(createPresetButton("Hair", SpringPhysicsConfig.Preset.HAIR_SILKY, chipStyle)).padRight(3.0f);
            row1.add(createPresetButton("Ribbon", SpringPhysicsConfig.Preset.RIBBON_CAPE, chipStyle));
            this.add(row1).growX().padBottom(3.0f).row();

            Table row2 = new Table();
            row2.defaults().growX().uniformX().minWidth(0.0f).height(21.0f);
            row2.add(createPresetButton("Jiggle", SpringPhysicsConfig.Preset.SOFT_JIGGLE, chipStyle)).padRight(3.0f);
            row2.add(createPresetButton("Tail", SpringPhysicsConfig.Preset.TAIL_HEAVY, chipStyle));
            this.add(row2).growX();
            return;
        }

        final SpringPhysicsConfig cfg = existing;
        this.addSlider("Strength", 1.0f, 40.0f, 0.5f, cfg.strength(), val ->
                updateConfig(cfg.withParams(cfg.inertia(), val, cfg.damping(), cfg.gravityY(), cfg.windX(), cfg.rotateMix(), cfg.scaleMix())));
        this.addSlider("Damping", 0.0f, 1.0f, 0.02f, cfg.damping(), val ->
                updateConfig(cfg.withParams(cfg.inertia(), cfg.strength(), val, cfg.gravityY(), cfg.windX(), cfg.rotateMix(), cfg.scaleMix())));
        this.addSlider("Inertia", 0.0f, 1.0f, 0.02f, cfg.inertia(), val ->
                updateConfig(cfg.withParams(val, cfg.strength(), cfg.damping(), cfg.gravityY(), cfg.windX(), cfg.rotateMix(), cfg.scaleMix())));
        this.addSlider("Gravity", -800.0f, 200.0f, 10.0f, cfg.gravityY(), val ->
                updateConfig(cfg.withParams(cfg.inertia(), cfg.strength(), cfg.damping(), val, cfg.windX(), cfg.rotateMix(), cfg.scaleMix())));
        this.addSlider("Wind", -500.0f, 500.0f, 10.0f, cfg.windX(), val ->
                updateConfig(cfg.withParams(cfg.inertia(), cfg.strength(), cfg.damping(), cfg.gravityY(), val, cfg.rotateMix(), cfg.scaleMix())));
        this.addSlider("Mix", 0.0f, 1.0f, 0.02f, cfg.rotateMix(), val ->
                updateConfig(cfg.withParams(cfg.inertia(), cfg.strength(), cfg.damping(), cfg.gravityY(), cfg.windX(), val, cfg.scaleMix())));

        Table actions = new Table();
        actions.defaults().growX().uniformX().minWidth(0.0f).height(22.0f);
        TextButton resetBtn = new TextButton("Reset", chipStyle);
        resetBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        resetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                SpringPhysicsManager.resetSkeleton(bone.skeleton);
            }
        });
        TextButton bakeBtn = new TextButton("Bake Keys", chipStyle);
        bakeBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        bakeBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                bakeChain(cfg);
            }
        });
        TextButton removeBtn = new TextButton("Remove", chipStyle);
        removeBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        removeBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                SpringPhysicsManager.remove(cfg.id());
                rebuild();
            }
        });
        actions.add(resetBtn).padRight(3.0f);
        actions.add(bakeBtn).padRight(3.0f);
        actions.add(removeBtn);
        this.add(actions).growX().padTop(5.0f);
    }

    private TextButton createPresetButton(String label, SpringPhysicsConfig.Preset preset, TextButtonStyle style) {
        TextButton button = new TextButton(label, style);
        button.setTouchable(Touchable.enabled);
        button.addListener(new HoverCursorInputListener(EditorCursor.hand));
        button.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                SpringPhysicsManager.createChainFromBone(bone, 4, preset);
                if (bone != null && bone.skeleton != null) {
                    bone.skeleton.updateWorldTransform();
                }
                rebuild();
            }
        });
        return button;
    }

    private void addSlider(String name, float min, float max, float step, float value, FloatConsumer onChange) {
        Label lbl = new Label(name, EditorGlobals.skin);
        lbl.setColor(MUTED_TEXT);
        Label valLbl = new Label(formatValue(value), EditorGlobals.skin);
        valLbl.setColor(UiTheme.current().textPrimary);

        Slider slider = new Slider(min, max, step, false, EditorGlobals.skin);
        this.updating = true;
        slider.setValue(Math.max(min, Math.min(max, value)));
        this.updating = false;
        slider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (updating) {
                    return;
                }
                float next = slider.getValue();
                valLbl.setText(formatValue(next));
                onChange.accept(next);
            }
        });

        Table row = new Table();
        row.add(lbl).width(58.0f).left();
        row.add(slider).growX().minWidth(40.0f).padRight(5.0f);
        row.add(valLbl).width(38.0f).right();
        this.add(row).growX().padBottom(3.0f).row();
    }

    private void updateConfig(SpringPhysicsConfig updated) {
        SpringPhysicsManager.addOrUpdate(updated);
        if (this.bone != null && this.bone.skeleton != null) {
            this.bone.skeleton.updateWorldTransform();
        }
    }

    private void bakeChain(SpringPhysicsConfig cfg) {
        if (this.bone == null || this.bone.skeleton == null) {
            return;
        }
        AnimationModel anim = this.bone.skeleton.getSelectedAnimation(true);
        if (anim == null) {
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast("Select an animation in Animate mode to bake physics.");
            }
            return;
        }
        float endFrame = Math.max(30.0f, anim.getLastKeyTime());
        PhysicsBaker.BakeResult result = PhysicsBaker.bakeToKeyframes(
                this.bone.skeleton, anim, List.of(cfg), 0.0f, endFrame, 1.0f, 0.35f, true);
        if (EditorGlobals.ui != null) {
            EditorGlobals.ui.showToast("Baked " + result.bonesBaked() + " bone(s), "
                    + (result.keysWritten() - result.keysSimplified()) + " keys kept.");
        }
    }

    private static String formatValue(float v) {
        if (Math.abs(v) >= 10.0f) {
            return Integer.toString(Math.round(v));
        }
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    private static TextButtonStyle createChipStyle(UiTheme theme) {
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

    @FunctionalInterface
    private interface FloatConsumer {
        void accept(float value);
    }
}
