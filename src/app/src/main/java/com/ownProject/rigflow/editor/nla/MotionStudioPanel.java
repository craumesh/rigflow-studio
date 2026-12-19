package com.ownProject.rigflow.editor.nla;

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
import com.ownProject.rigflow.editor.graph.modifiers.CurveModifier;
import com.ownProject.rigflow.editor.graph.modifiers.CurveModifierStack;
import com.ownProject.rigflow.editor.lipsync.MouthCue;
import com.ownProject.rigflow.editor.lipsync.RhubarbLipSyncImporter;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Dockable Obsidian Studio panel unifying Motion Studio tools:
 * multi-track NLA clip sequencing, procedural curve modifiers, Rhubarb/audio lip-sync cues,
 * and beat marker tracking with direct puppet mouth parameter sync.
 */
public final class MotionStudioPanel extends Table {
    public static final String VIEW_ID = "rigflow.view.motionStudio";
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private static final Color ACCENT_GREEN = new Color(0x34D399FF);

    private static final NlaSequencer SEQUENCER = new NlaSequencer();
    private static final CurveModifierStack CURVE_MODIFIERS = new CurveModifierStack();
    private static final List<MouthCue> MOUTH_CUES = new ArrayList<>();
    private static final List<Float> BEAT_MARKERS = new ArrayList<>();
    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static float playheadSec = 0.0f;
    private static int nextSeqId = 1;

    private final Table contentTable;
    private final Label summaryLbl;
    private final Label visemeLbl;
    private final Slider playheadSlider;
    private boolean updatingSlider;
    private final Runnable refreshListener = this::rebuildContent;

    public static NlaSequencer sequencer() {
        return SEQUENCER;
    }

    public static CurveModifierStack curveModifiers() {
        return CURVE_MODIFIERS;
    }

    public static List<MouthCue> mouthCues() {
        return Collections.unmodifiableList(MOUTH_CUES);
    }

    public static void setMouthCues(List<MouthCue> cues) {
        MOUTH_CUES.clear();
        if (cues != null) {
            MOUTH_CUES.addAll(cues);
        }
        notifyChanged();
    }

    public static List<Float> beatMarkers() {
        return Collections.unmodifiableList(BEAT_MARKERS);
    }

    public static void setBeatMarkers(float[] beats) {
        BEAT_MARKERS.clear();
        if (beats != null) {
            for (float b : beats) {
                if (Float.isFinite(b) && b >= 0.0f) {
                    BEAT_MARKERS.add(b);
                }
            }
        }
        notifyChanged();
    }

    public static float playheadSec() {
        return playheadSec;
    }

    public static void setPlayheadSec(float timeSec) {
        playheadSec = Math.max(0.0f, Float.isFinite(timeSec) ? timeSec : 0.0f);
    }

    public static MouthCue currentMouthCue() {
        return RhubarbLipSyncImporter.sampleAt(MOUTH_CUES, playheadSec);
    }

    public static int syncPuppetMouthAtPlayhead() {
        MouthCue cue = currentMouthCue();
        int updated = 0;
        if (PuppetRigManager.getParameter("ParamMouthOpenY") != null) {
            PuppetRigManager.setParameterValue("ParamMouthOpenY", cue.mouthOpenAmount());
            updated++;
        }
        if (PuppetRigManager.getParameter("ParamMouthForm") != null) {
            PuppetRigManager.setParameterValue("ParamMouthForm", cue.mouthFormAmount());
            updated++;
        }
        return updated;
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    public static void clearAll() {
        SEQUENCER.clear();
        CURVE_MODIFIERS.clear();
        MOUTH_CUES.clear();
        BEAT_MARKERS.clear();
        playheadSec = 0.0f;
        notifyChanged();
    }

    private static void notifyChanged() {
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            r.run();
        }
    }

    public MotionStudioPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(8.0f);

        TextButtonStyle btnStyle = createButtonStyle(theme);
        Label title = new Label("Motion Studio", EditorGlobals.skin);
        title.setColor(theme.textPrimary);

        TextButton clearBtn = new TextButton("Clear", btnStyle);
        clearBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        clearBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                clearAll();
            }
        });

        Table header = new Table();
        header.add(title).left().expandX();
        header.add(clearBtn).right().height(21.0f);
        this.add(header).growX().padBottom(4.0f).row();

        this.summaryLbl = new Label("", EditorGlobals.skin);
        this.summaryLbl.setColor(MUTED_TEXT);
        this.visemeLbl = new Label("Viseme: X", EditorGlobals.skin);
        this.visemeLbl.setColor(ACCENT_GREEN);
        Table statusRow = new Table();
        statusRow.add(this.summaryLbl).left().expandX();
        statusRow.add(this.visemeLbl).right();
        this.add(statusRow).growX().padBottom(4.0f).row();

        this.playheadSlider = new Slider(0.0f, 4.0f, 0.02f, false, EditorGlobals.skin);
        this.playheadSlider.setValue(playheadSec);
        this.playheadSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (updatingSlider) return;
                setPlayheadSec(playheadSlider.getValue());
                updateStatusLabels();
            }
        });
        this.add(this.playheadSlider).growX().padBottom(6.0f).row();

        Table nlaTools = new Table();
        nlaTools.defaults().growX().uniformX().minWidth(0.0f).height(21.0f);
        TextButton addTrackBtn = new TextButton("+ Track", btnStyle);
        addTrackBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        addTrackBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                int id = nextSeqId++;
                SEQUENCER.addTrack(new NlaTrack("track-" + id, "Track " + id));
                notifyChanged();
            }
        });
        TextButton addClipBtn = new TextButton("+ Clip", btnStyle);
        addClipBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        addClipBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                List<NlaTrack> tracks = SEQUENCER.tracks();
                NlaTrack target;
                if (tracks.isEmpty()) {
                    target = new NlaTrack("track-" + nextSeqId, "Base Track");
                    SEQUENCER.addTrack(target);
                } else {
                    target = tracks.get(tracks.size() - 1);
                }
                int id = nextSeqId++;
                float start = target.endTimeSec();
                target.addClip(new NlaClip(
                        "clip-" + id,
                        "idle",
                        start,
                        2.0f,
                        1.0f,
                        0.2f,
                        0.2f,
                        1.0f,
                        true,
                        NlaClip.MixMode.OVERRIDE));
                notifyChanged();
            }
        });
        TextButton syncMouthBtn = new TextButton("Sync Mouth", btnStyle);
        syncMouthBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        syncMouthBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                int n = syncPuppetMouthAtPlayhead();
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast(n > 0
                            ? "Synced " + n + " mouth parameter(s) to viseme " + currentMouthCue().viseme()
                            : "Init Puppet parameters first to sync mouth cues.");
                }
            }
        });
        nlaTools.add(addTrackBtn).padRight(2.0f);
        nlaTools.add(addClipBtn).padRight(2.0f);
        nlaTools.add(syncMouthBtn);
        this.add(nlaTools).growX().padBottom(4.0f).row();

        Table modTools = new Table();
        modTools.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        addModButton(modTools, "+ Sine", CurveModifier.Type.SINE_WAVE, btnStyle, 2.0f);
        addModButton(modTools, "+ Noise", CurveModifier.Type.NOISE, btnStyle, 2.0f);
        addModButton(modTools, "+ Spring", CurveModifier.Type.SPRING_OVERSHOOT, btnStyle, 2.0f);
        addModButton(modTools, "+ Cycle", CurveModifier.Type.CYCLE, btnStyle, 0.0f);
        this.add(modTools).growX().padBottom(6.0f).row();

        this.contentTable = new Table();
        this.contentTable.top().left();
        EditorScrollPane scroll = new EditorScrollPane(this.contentTable);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        this.add(scroll).grow().minSize(0.0f, 0.0f);

        addListener(this.refreshListener);
        this.rebuildContent();
    }

    private void addModButton(
            Table row, String label, CurveModifier.Type type, TextButtonStyle style, float padRight) {
        TextButton btn = new TextButton(label, style);
        btn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        btn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                int id = nextSeqId++;
                CURVE_MODIFIERS.add(new CurveModifier(
                        "mod-" + id,
                        type,
                        true,
                        type == CurveModifier.Type.CYCLE ? 0.0f : 5.0f,
                        1.0f,
                        0.0f,
                        2.5f,
                        2.0f,
                        id * 37,
                        1.0f));
                notifyChanged();
            }
        });
        row.add(btn).padRight(padRight);
    }

    private void rebuildContent() {
        UiTheme theme = UiTheme.current();
        TextButtonStyle btnStyle = createButtonStyle(theme);
        this.contentTable.clearChildren();

        float maxDur = Math.max(4.0f, SEQUENCER.totalDurationSec());
        this.updatingSlider = true;
        this.playheadSlider.setRange(0.0f, maxDur);
        this.playheadSlider.setValue(Math.min(playheadSec, maxDur));
        this.updatingSlider = false;
        this.updateStatusLabels();

        Label nlaHdr = new Label("NLA Tracks", EditorGlobals.skin);
        nlaHdr.setColor(theme.textPrimary);
        this.contentTable.add(nlaHdr).left().padBottom(3.0f).row();

        List<NlaTrack> tracks = SEQUENCER.tracks();
        if (tracks.isEmpty()) {
            Label empty = new Label("No NLA tracks. Add a track/clip to layer animations.", EditorGlobals.skin);
            empty.setColor(MUTED_TEXT);
            empty.setWrap(true);
            this.contentTable.add(empty).growX().left().padBottom(6.0f).row();
        } else {
            for (NlaTrack track : tracks) {
                Table card = new Table();
                card.setBackground(EditorGlobals.skin.getDrawable("bg-card"));
                card.pad(4.0f);
                Label nameLbl = new Label(track.name + " (" + track.clips.size() + ")", EditorGlobals.skin);
                nameLbl.setColor(theme.textPrimary);
                TextButton muteBtn = new TextButton(track.muted ? "M*" : "M", btnStyle);
                muteBtn.addListener(new ClickListener() {
                    @Override
                    public void clicked(InputEvent event, float x, float y) {
                        track.muted = !track.muted;
                        notifyChanged();
                    }
                });
                TextButton soloBtn = new TextButton(track.solo ? "S*" : "S", btnStyle);
                soloBtn.addListener(new ClickListener() {
                    @Override
                    public void clicked(InputEvent event, float x, float y) {
                        track.solo = !track.solo;
                        notifyChanged();
                    }
                });
                Table top = new Table();
                top.add(nameLbl).left().expandX();
                top.add(muteBtn).width(24.0f).height(19.0f).padRight(2.0f);
                top.add(soloBtn).width(24.0f).height(19.0f);
                card.add(top).growX().row();
                for (NlaClip clip : track.clips) {
                    String tag = clip.mixMode() == NlaClip.MixMode.ADDITIVE ? "ADD" : "OVR";
                    Label clipLbl = new Label(
                            String.format(Locale.ROOT, "  [%s] %s  %.2f–%.2fs",
                                    tag, clip.animationName(), clip.startTimeSec(), clip.endTimeSec()),
                            EditorGlobals.skin);
                    clipLbl.setColor(MUTED_TEXT);
                    card.add(clipLbl).left().row();
                }
                this.contentTable.add(card).growX().padBottom(3.0f).row();
            }
        }

        Label modHdr = new Label("Curve Modifiers", EditorGlobals.skin);
        modHdr.setColor(theme.textPrimary);
        this.contentTable.add(modHdr).left().padTop(6.0f).padBottom(3.0f).row();

        List<CurveModifier> mods = CURVE_MODIFIERS.all();
        if (mods.isEmpty()) {
            Label empty = new Label("No procedural modifiers active.", EditorGlobals.skin);
            empty.setColor(MUTED_TEXT);
            this.contentTable.add(empty).left().padBottom(6.0f).row();
        } else {
            for (CurveModifier m : mods) {
                Table card = new Table();
                card.setBackground(EditorGlobals.skin.getDrawable("bg-card"));
                card.pad(3.0f);
                Label lbl = new Label(
                        String.format(Locale.ROOT, "%s  amp=%.1f f=%.1f", m.type().name(), m.amplitude(), m.frequency()),
                        EditorGlobals.skin);
                lbl.setColor(m.enabled() ? theme.textPrimary : MUTED_TEXT);
                TextButton delBtn = new TextButton("X", btnStyle);
                delBtn.addListener(new ClickListener() {
                    @Override
                    public void clicked(InputEvent event, float x, float y) {
                        CURVE_MODIFIERS.remove(m.id());
                        notifyChanged();
                    }
                });
                card.add(lbl).left().expandX();
                card.add(delBtn).width(22.0f).height(18.0f);
                this.contentTable.add(card).growX().padBottom(2.0f).row();
            }
        }

        Label lipHdr = new Label(
                "Lip-Sync (" + MOUTH_CUES.size() + " cues, " + BEAT_MARKERS.size() + " beats)",
                EditorGlobals.skin);
        lipHdr.setColor(theme.textPrimary);
        this.contentTable.add(lipHdr).left().padTop(6.0f).padBottom(2.0f).row();
    }

    private void updateStatusLabels() {
        MouthCue cue = currentMouthCue();
        this.summaryLbl.setText(String.format(
                Locale.ROOT, "t=%.2fs / %.2fs | %d trk | %d mod",
                playheadSec,
                SEQUENCER.totalDurationSec(),
                SEQUENCER.tracks().size(),
                CURVE_MODIFIERS.all().size()));
        this.visemeLbl.setText(String.format(
                Locale.ROOT, "Viseme: %s (%.2f)", cue.viseme(), cue.mouthOpenAmount()));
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
