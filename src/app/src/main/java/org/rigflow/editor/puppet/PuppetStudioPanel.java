package org.rigflow.editor.puppet;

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
import org.rigflow.editor.app.EditorCursor;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.ui.theme.UiStyleNames;
import org.rigflow.editor.ui.theme.UiTheme;
import org.rigflow.editor.ui.widget.EditorScrollPane;
import org.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dockable Obsidian Studio panel providing VTuber/2.5D Puppet controls: 2D XY Joystick rig pad,
 * 16 standard parameters, Head Turn, 4-Corner Auto-Synthesis, Reflect L→R, Auto-Breath/Blink toggle,
 * and live Expression crossfades.
 */
public final class PuppetStudioPanel extends Table {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private final JoystickPadWidget joystick;
    private final Table paramTable;
    private final TextButton autoBtn;
    private String joyParamX = "ParamAngleX";
    private String joyParamY = "ParamAngleY";
    private HeadTurnRigBuilder.Settings headTurnSettings = HeadTurnRigBuilder.Settings.defaults();
    private boolean updating;
    private final List<PuppetParameter> shownParams = new ArrayList<>();
    private final List<Runnable> rowRefreshers = new ArrayList<>();
    private final Runnable listener = this::refreshParams;

    public PuppetStudioPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(8.0f);

        TextButtonStyle btnStyle = createButtonStyle(theme);
        Label title = new Label("Puppet Studio", EditorGlobals.skin);
        title.setColor(theme.textPrimary);

        this.autoBtn = new TextButton(PuppetRigManager.driver().enabled ? "Auto: ON" : "Auto: OFF", btnStyle);
        this.autoBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.autoBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                boolean next = !PuppetRigManager.driver().enabled;
                PuppetRigManager.driver().enabled = next;
                autoBtn.setText(next ? "Auto: ON" : "Auto: OFF");
            }
        });

        Table header = new Table();
        header.add(title).left().expandX();
        header.add(this.autoBtn).right().height(22.0f);
        this.add(header).growX().padBottom(6.0f).row();

        Table tools = new Table();
        tools.defaults().growX().uniformX().minWidth(0.0f).height(21.0f);
        TextButton initBtn = new TextButton("Init 16", btnStyle);
        initBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        initBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                PuppetRigManager.initializeStandardVtuberRig();
            }
        });
        TextButton synthBtn = new TextButton("4-Corner", btnStyle);
        synthBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        synthBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                int count = PuppetRigManager.synthesizeAllCorners();
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Synthesized " + count + " corner keyform(s).");
                }
            }
        });
        TextButton reflectBtn = new TextButton("Reflect", btnStyle);
        reflectBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        reflectBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                int count = PuppetRigManager.reflectAllHorizontal();
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Reflected " + count + " keyform(s).");
                }
            }
        });
        tools.add(initBtn).padRight(2.0f);
        tools.add(synthBtn).padRight(2.0f);
        tools.add(reflectBtn);
        this.add(tools).growX().padBottom(2.0f).row();

        Table headTurn = new Table();
        headTurn.defaults().growX().uniformX().minWidth(0.0f).height(21.0f);
        TextButton headTurnBtn = new TextButton("Head Turn", btnStyle);
        headTurnBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        headTurnBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                HeadTurnAction.run(headTurnSettings);
            }
        });
        TextButton rangeBtn = new TextButton(headTurnRangeText(), btnStyle);
        rangeBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        rangeBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                headTurnSettings = headTurnSettings.equals(HeadTurnRigBuilder.Settings.wide())
                        ? HeadTurnRigBuilder.Settings.defaults() : HeadTurnRigBuilder.Settings.wide();
                rangeBtn.setText(headTurnRangeText());
            }
        });
        headTurn.add(headTurnBtn).padRight(2.0f);
        headTurn.add(rangeBtn);
        this.add(headTurn).growX().padBottom(6.0f).row();

        this.joystick = new JoystickPadWidget();
        this.joystick.setListener((nx, ny) -> {
            PuppetParameter px = PuppetRigManager.getParameter(this.joyParamX);
            PuppetParameter py = PuppetRigManager.getParameter(this.joyParamY);
            if (px != null) {
                PuppetRigManager.setParameterValue(px.id(), px.fromNormalized((nx + 1.0f) * 0.5f));
            }
            if (py != null) {
                PuppetRigManager.setParameterValue(py.id(), py.fromNormalized((ny + 1.0f) * 0.5f));
            }
            applyToActiveSkeleton();
        });

        Table joyTargetRow = new Table();
        joyTargetRow.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        TextButton headBtn = new TextButton("Head X/Y", btnStyle);
        headBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                joyParamX = "ParamAngleX";
                joyParamY = "ParamAngleY";
                joystick.setNormalized(0.0f, 0.0f);
            }
        });
        TextButton eyeBtn = new TextButton("Eyes X/Y", btnStyle);
        eyeBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                joyParamX = "ParamEyeBallX";
                joyParamY = "ParamEyeBallY";
                joystick.setNormalized(0.0f, 0.0f);
            }
        });
        TextButton resetBtn = new TextButton("Reset", btnStyle);
        resetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                PuppetRigManager.resetAllToDefault();
                joystick.setNormalized(0.0f, 0.0f);
                applyToActiveSkeleton();
            }
        });
        joyTargetRow.add(headBtn).padRight(2.0f);
        joyTargetRow.add(eyeBtn).padRight(2.0f);
        joyTargetRow.add(resetBtn);
        this.add(joyTargetRow).growX().padBottom(4.0f).row();
        this.add(this.joystick).size(120.0f, 120.0f).center().padBottom(8.0f).row();

        this.paramTable = new Table();
        this.paramTable.top().left();
        EditorScrollPane scroll = new EditorScrollPane(this.paramTable);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        this.add(scroll).grow().minSize(0.0f, 0.0f);

        PuppetRigManager.addListener(this.listener);
        this.rebuildParams();
    }

    /**
     * Shows the current values. The rows are made again only when the parameters themselves changed: a slider that
     * leaves the stage while it is dragged jumps to its end.
     */
    private void refreshParams() {
        if (PuppetRigManager.allParameters().equals(this.shownParams)) {
            this.rowRefreshers.forEach(Runnable::run);
        } else {
            this.rebuildParams();
        }
    }

    private String headTurnRangeText() {
        return "Range: " + Math.round(this.headTurnSettings.maxVisualDeg()) + " deg";
    }

    private void rebuildParams() {
        this.paramTable.clearChildren();
        List<PuppetParameter> params = PuppetRigManager.allParameters();
        this.shownParams.clear();
        this.shownParams.addAll(params);
        this.rowRefreshers.clear();
        if (params.isEmpty()) {
            Label empty = new Label("Click 'Init 16' to load the standard VTuber/puppet parameter rig.", EditorGlobals.skin);
            empty.setColor(MUTED_TEXT);
            empty.setWrap(true);
            this.paramTable.add(empty).growX().left().padTop(6.0f);
            return;
        }
        UiTheme theme = UiTheme.current();
        for (PuppetParameter p : params) {
            Label lbl = new Label(p.displayName(), EditorGlobals.skin);
            lbl.setColor(MUTED_TEXT);
            lbl.setEllipsis(true);
            Label valLbl = new Label("", EditorGlobals.skin);
            valLbl.setColor(theme.textPrimary);

            float step = Math.max(0.01f, (p.max() - p.min()) / 100.0f);
            Slider slider = new Slider(p.min(), p.max(), step, false, EditorGlobals.skin);
            Runnable refresher = () -> {
                float cur = PuppetRigManager.getParameterValue(p.id());
                this.updating = true;
                slider.setValue(cur);
                this.updating = false;
                valLbl.setText(String.format(Locale.ROOT, "%.2f", cur));
            };
            refresher.run();
            this.rowRefreshers.add(refresher);
            slider.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    if (updating) return;
                    PuppetRigManager.setParameterValue(p.id(), slider.getValue());
                    applyToActiveSkeleton();
                }
            });

            Table row = new Table();
            row.add(lbl).width(84.0f).left().padRight(4.0f);
            row.add(slider).growX().minWidth(40.0f).padRight(4.0f);
            row.add(valLbl).width(38.0f).right();
            this.paramTable.add(row).growX().padBottom(3.0f).row();
        }
    }

    private static void applyToActiveSkeleton() {
        if (EditorGlobals.editor != null && EditorGlobals.editor.project != null
                && EditorGlobals.editor.project.skeletons.notEmpty()) {
            SkeletonModel skel = EditorGlobals.editor.project.skeletons.first();
            PuppetRigManager.evaluateAndApply(skel);
            skel.updateWorldTransform();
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
