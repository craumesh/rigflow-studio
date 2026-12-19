package com.ownProject.rigflow.editor.live;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.io.IOException;
import java.util.Locale;

/**
 * Dockable Obsidian Studio panel for Live mode:
 * VMC/ARKit 52/MediaPipe UDP tracking receiver controls, animation state machine previewer,
 * stage camera & parallax reset, and OBS transparent/chroma output + post-process toggles.
 */
public final class LiveStudioPanel extends Table {
    public static final String VIEW_ID = "rigflow.view.liveStudio";
    public static final String MODE_ID = "live";
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private static final Color ACCENT_GREEN = new Color(0x34D399FF);

    private static final TrackingReceiverBridge RECEIVER = new TrackingReceiverBridge();
    private static final AnimationStateMachine STATE_MACHINE = new AnimationStateMachine();
    private static final StageCameraRig CAMERA_RIG = new StageCameraRig();
    private static volatile boolean stateMachinePreviewEnabled = false;

    public static boolean isStateMachinePreviewEnabled() {
        return stateMachinePreviewEnabled;
    }

    public static void setStateMachinePreviewEnabled(boolean enabled) {
        stateMachinePreviewEnabled = enabled;
    }

    private final Label statusLbl;
    private final Label stateLbl;
    private final Label outputLbl;
    private final TextButton rxBtn;
    private final TextButton bloomBtn;
    private final TextButton outlineBtn;

    public static TrackingReceiverBridge receiver() {
        return RECEIVER;
    }

    public static AnimationStateMachine stateMachine() {
        return STATE_MACHINE;
    }

    public static StageCameraRig cameraRig() {
        return CAMERA_RIG;
    }

    public static StagePostProcessConfig.OutputMode cycleOutputMode() {
        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        StagePostProcessConfig.OutputMode[] modes = StagePostProcessConfig.OutputMode.values();
        int next = (cfg.outputMode.ordinal() + 1) % modes.length;
        cfg.outputMode = modes[next];
        return cfg.outputMode;
    }

    public static void ensureDefaultPreviewStates() {
        if (!STATE_MACHINE.states().isEmpty()) {
            return;
        }
        STATE_MACHINE.defineParam("wave", AnimationStateMachine.ParamType.TRIGGER, 0.0f);
        STATE_MACHINE.defineParam("speed", AnimationStateMachine.ParamType.FLOAT, 0.0f);
        STATE_MACHINE.addState(new AnimationStateMachine.StateNode("idle", "idle", true, 1.0f, 2.0f));
        STATE_MACHINE.addState(new AnimationStateMachine.StateNode("wave", "wave", false, 1.0f, 1.2f));
        STATE_MACHINE.addTransition(new AnimationStateMachine.StateTransition(
                "idle", "wave", 0.2f, false, 1.0f,
                java.util.List.of(new AnimationStateMachine.Condition("wave", AnimationStateMachine.CompareOp.TRIGGER, 1.0f))));
        STATE_MACHINE.addTransition(new AnimationStateMachine.StateTransition(
                "wave", "idle", 0.25f, true, 1.0f, java.util.List.of()));
        STATE_MACHINE.setEntryState("idle");
        STATE_MACHINE.reset();
    }

    public LiveStudioPanel() {
        super(EditorGlobals.skin);
        ensureDefaultPreviewStates();
        UiTheme theme = UiTheme.current();
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(8.0f);

        TextButtonStyle btnStyle = createButtonStyle(theme);
        Label title = new Label("Live Studio", EditorGlobals.skin);
        title.setColor(theme.textPrimary);

        this.rxBtn = new TextButton(RECEIVER.isRunning() ? "Stop UDP" : "Start UDP", btnStyle);
        this.rxBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.rxBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                toggleReceiver();
                refreshLabels();
            }
        });

        Table header = new Table();
        header.add(title).left().expandX();
        header.add(this.rxBtn).right().height(21.0f);
        this.add(header).growX().padBottom(4.0f).row();

        Table body = new Table();
        body.top().left();

        this.statusLbl = new Label("", EditorGlobals.skin);
        this.statusLbl.setColor(ACCENT_GREEN);
        body.add(this.statusLbl).left().padBottom(4.0f).row();

        Table protoRow = new Table();
        protoRow.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        addProtoButton(protoRow, "VMC", TrackingReceiverBridge.Protocol.VMC_OSC, btnStyle, 2.0f);
        addProtoButton(protoRow, "ARKit 52", TrackingReceiverBridge.Protocol.ARKIT_52_OSC, btnStyle, 2.0f);
        addProtoButton(protoRow, "MediaPipe", TrackingReceiverBridge.Protocol.MEDIAPIPE_JSON, btnStyle, 0.0f);
        body.add(protoRow).growX().padBottom(6.0f).row();

        Label smHdr = new Label("State Machine Preview", EditorGlobals.skin);
        smHdr.setColor(theme.textPrimary);
        body.add(smHdr).left().padBottom(2.0f).row();

        this.stateLbl = new Label("", EditorGlobals.skin);
        this.stateLbl.setColor(MUTED_TEXT);
        body.add(this.stateLbl).left().padBottom(3.0f).row();

        Table smRow = new Table();
        smRow.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        TextButton waveBtn = new TextButton("Trigger Wave", btnStyle);
        waveBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                STATE_MACHINE.fireTrigger("wave");
                STATE_MACHINE.step(0.016f);
                refreshLabels();
            }
        });
        TextButton resetSmBtn = new TextButton("Reset SM", btnStyle);
        resetSmBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                STATE_MACHINE.reset();
                refreshLabels();
            }
        });
        smRow.add(waveBtn).padRight(2.0f);
        smRow.add(resetSmBtn);
        body.add(smRow).growX().padBottom(6.0f).row();

        Label outHdr = new Label("Stage & Broadcast Output", EditorGlobals.skin);
        outHdr.setColor(theme.textPrimary);
        body.add(outHdr).left().padBottom(2.0f).row();

        this.outputLbl = new Label("", EditorGlobals.skin);
        this.outputLbl.setColor(MUTED_TEXT);
        body.add(this.outputLbl).left().padBottom(3.0f).row();

        Table outRow = new Table();
        outRow.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        TextButton bgCycleBtn = new TextButton("BG Mode", btnStyle);
        bgCycleBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                cycleOutputMode();
                refreshLabels();
            }
        });
        TextButton shakeBtn = new TextButton("Shake", btnStyle);
        shakeBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                CAMERA_RIG.triggerShake(12.0f, 4.5f);
            }
        });
        TextButton camResetBtn = new TextButton("Reset Cam", btnStyle);
        camResetBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                CAMERA_RIG.reset();
            }
        });
        outRow.add(bgCycleBtn).padRight(2.0f);
        outRow.add(shakeBtn).padRight(2.0f);
        outRow.add(camResetBtn);
        body.add(outRow).growX().padBottom(4.0f).row();

        Table fxRow = new Table();
        fxRow.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        this.bloomBtn = new TextButton("Bloom: OFF", btnStyle);
        this.bloomBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                StagePostProcessConfig cfg = StagePostProcessConfig.active();
                cfg.bloomEnabled = !cfg.bloomEnabled;
                cfg.enabled = cfg.bloomEnabled || cfg.outlineEnabled;
                refreshLabels();
            }
        });
        this.outlineBtn = new TextButton("Outline: OFF", btnStyle);
        this.outlineBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                StagePostProcessConfig cfg = StagePostProcessConfig.active();
                cfg.outlineEnabled = !cfg.outlineEnabled;
                cfg.enabled = cfg.bloomEnabled || cfg.outlineEnabled;
                refreshLabels();
            }
        });
        fxRow.add(this.bloomBtn).padRight(2.0f);
        fxRow.add(this.outlineBtn);
        body.add(fxRow).growX();

        EditorScrollPane scroll = new EditorScrollPane(body);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        this.add(scroll).grow().minSize(0.0f, 0.0f);

        refreshLabels();
    }

    private void addProtoButton(
            Table row, String label, TrackingReceiverBridge.Protocol proto, TextButtonStyle style, float padRight) {
        TextButton btn = new TextButton(label, style);
        btn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                RECEIVER.protocol = proto;
                refreshLabels();
            }
        });
        row.add(btn).padRight(padRight);
    }

    private void toggleReceiver() {
        if (RECEIVER.isRunning()) {
            RECEIVER.stop();
        } else {
            try {
                RECEIVER.startUdp(RECEIVER.protocol.defaultPort);
            } catch (IOException ex) {
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("UDP listen failed on port " + RECEIVER.protocol.defaultPort + ": " + ex.getMessage());
                }
            }
        }
    }

    private void refreshLabels() {
        StagePostProcessConfig cfg = StagePostProcessConfig.active();
        this.rxBtn.setText(RECEIVER.isRunning() ? "Stop UDP" : "Start UDP");
        this.statusLbl.setText(String.format(
                Locale.ROOT, "%s :%d | %s (%d pkts)",
                RECEIVER.protocol.name(),
                RECEIVER.isRunning() ? RECEIVER.boundPort() : RECEIVER.protocol.defaultPort,
                RECEIVER.isRunning() ? "LIVE" : "IDLE",
                RECEIVER.packetsReceived()));
        this.stateLbl.setText("Active State: " + STATE_MACHINE.activeStateId());
        this.outputLbl.setText("Output: " + cfg.outputMode.name());
        this.bloomBtn.setText(cfg.bloomEnabled ? "Bloom: ON" : "Bloom: OFF");
        this.outlineBtn.setText(cfg.outlineEnabled ? "Outline: ON" : "Outline: OFF");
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
