package com.ownProject.rigflow.editor.compositing;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.ArrayList;
import java.util.List;

/**
 * Contextual Inspector card for extended blend modes, multi-source &amp; inverted clipping masks,
 * and emissive / normal multi-pass material map hooks on the selected slot.
 */
public final class InspectorCompositingCard extends Table {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private final SlotModel slot;
    private boolean updating;

    public InspectorCompositingCard(SlotModel slot) {
        super(EditorGlobals.skin);
        this.slot = slot;
        this.rebuild();
    }

    private void rebuild() {
        this.clearChildren();
        if (this.slot == null || this.slot.skeleton == null) {
            return;
        }
        UiTheme theme = UiTheme.current();
        String skelName = this.slot.skeleton.name == null ? "" : this.slot.skeleton.name;
        SlotCompositingProfile existing = SlotCompositingManager.getProfile(skelName, this.slot.name);
        SlotCompositingProfile profile = existing != null
                ? existing
                : new SlotCompositingProfile(skelName, this.slot.name, ExtendedBlendMode.NORMAL, List.of(), false, "", 0.0f, "", 0.0f);

        Label blendLbl = new Label("Blend", EditorGlobals.skin);
        blendLbl.setColor(MUTED_TEXT);
        SelectBox<String> blendSelect = new SelectBox<>(EditorGlobals.skin);
        ExtendedBlendMode[] modes = ExtendedBlendMode.values();
        String[] labels = new String[modes.length];
        for (int i = 0; i < modes.length; i++) {
            labels[i] = modes[i].displayName;
        }
        blendSelect.setItems(labels);
        this.updating = true;
        blendSelect.setSelectedIndex(profile.blendMode().ordinal());
        this.updating = false;
        blendSelect.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (updating) {
                    return;
                }
                ExtendedBlendMode nextMode = modes[Math.max(0, blendSelect.getSelectedIndex())];
                slot.blendMode = nextMode.legacyFallback;
                SlotCompositingManager.setProfile(currentProfile(skelName).withBlendMode(nextMode));
            }
        });
        Table blendRow = new Table();
        blendRow.add(blendLbl).width(52.0f).left();
        blendRow.add(blendSelect).growX().minWidth(60.0f);
        this.add(blendRow).growX().padBottom(5.0f).row();

        CheckBox invertCheck = new CheckBox(" Invert Mask", EditorGlobals.skin);
        this.updating = true;
        invertCheck.setChecked(profile.invertMask());
        this.updating = false;
        invertCheck.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (updating) {
                    return;
                }
                SlotCompositingProfile cur = currentProfile(skelName);
                SlotCompositingManager.setProfile(cur.withMasks(cur.maskSourceSlots(), invertCheck.isChecked()));
            }
        });
        this.add(invertCheck).left().padBottom(4.0f).row();

        TextButtonStyle chipStyle = createChipStyle(theme);
        if (!profile.maskSourceSlots().isEmpty()) {
            for (String src : profile.maskSourceSlots()) {
                Table maskRow = new Table(EditorGlobals.skin);
                maskRow.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
                maskRow.pad(2.0f, 6.0f, 2.0f, 4.0f);
                Label mLbl = new Label("Mask: " + src, EditorGlobals.skin);
                mLbl.setColor(theme.accentCyan);
                mLbl.setEllipsis(true);
                TextButton rmBtn = new TextButton("X", chipStyle);
                rmBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
                rmBtn.addListener(new ClickListener() {
                    @Override
                    public void clicked(InputEvent event, float x, float y) {
                        SlotCompositingProfile cur = currentProfile(skelName);
                        List<String> next = new ArrayList<>(cur.maskSourceSlots());
                        next.remove(src);
                        SlotCompositingManager.setProfile(cur.withMasks(next, cur.invertMask()));
                        rebuild();
                    }
                });
                maskRow.add(mLbl).left().expandX().fillX().minWidth(0.0f);
                maskRow.add(rmBtn).width(22.0f).height(18.0f);
                this.add(maskRow).growX().padBottom(2.0f).row();
            }
        }

        List<String> candidateSlots = new ArrayList<>();
        for (int i = 0; i < this.slot.skeleton.slots.size; i++) {
            SlotModel s = this.slot.skeleton.slots.get(i);
            if (s != null && !s.name.equals(this.slot.name) && !profile.maskSourceSlots().contains(s.name)) {
                candidateSlots.add(s.name);
            }
        }
        if (!candidateSlots.isEmpty()) {
            SelectBox<String> addMaskBox = new SelectBox<>(EditorGlobals.skin);
            addMaskBox.setItems(candidateSlots.toArray(new String[0]));
            TextButton addMaskBtn = new TextButton("+ Mask", chipStyle);
            addMaskBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
            addMaskBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    String selected = addMaskBox.getSelected();
                    if (selected != null && !selected.isBlank()) {
                        SlotCompositingProfile cur = currentProfile(skelName);
                        List<String> next = new ArrayList<>(cur.maskSourceSlots());
                        next.add(selected);
                        SlotCompositingManager.setProfile(cur.withMasks(next, cur.invertMask()));
                        rebuild();
                    }
                }
            });
            Table addMaskRow = new Table();
            addMaskRow.add(addMaskBox).growX().minWidth(60.0f).padRight(4.0f);
            addMaskRow.add(addMaskBtn).width(54.0f).height(21.0f);
            this.add(addMaskRow).growX().padBottom(6.0f).row();
        }

        Label emLbl = new Label("Emissive", EditorGlobals.skin);
        emLbl.setColor(MUTED_TEXT);
        TextField emField = new TextField(profile.emissiveTexturePath(), EditorGlobals.skin);
        emField.setMessageText("optional_glow.png");
        Slider emSlider = new Slider(0.0f, 2.0f, 0.05f, false, EditorGlobals.skin);
        emSlider.setValue(profile.emissiveStrength());

        Label nmLbl = new Label("Normal", EditorGlobals.skin);
        nmLbl.setColor(MUTED_TEXT);
        TextField nmField = new TextField(profile.normalMapPath(), EditorGlobals.skin);
        nmField.setMessageText("optional_normal.png");

        TextButton applyMapsBtn = new TextButton("Apply Material Maps", chipStyle);
        applyMapsBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        applyMapsBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                SlotCompositingProfile cur = currentProfile(skelName);
                SlotCompositingManager.setProfile(cur.withMaterials(
                        emField.getText(), emSlider.getValue(), nmField.getText(), cur.rimLightStrength()));
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Updated material map hooks for " + slot.name + ".");
                }
            }
        });

        Table emRow = new Table();
        emRow.add(emLbl).width(52.0f).left();
        emRow.add(emField).growX().minWidth(40.0f);
        this.add(emRow).growX().padBottom(2.0f).row();
        this.add(emSlider).growX().padBottom(3.0f).row();

        Table nmRow = new Table();
        nmRow.add(nmLbl).width(52.0f).left();
        nmRow.add(nmField).growX().minWidth(40.0f);
        this.add(nmRow).growX().padBottom(4.0f).row();
        this.add(applyMapsBtn).growX().height(21.0f);
    }

    private SlotCompositingProfile currentProfile(String skelName) {
        SlotCompositingProfile existing = SlotCompositingManager.getProfile(skelName, this.slot.name);
        if (existing != null) {
            return existing;
        }
        return new SlotCompositingProfile(skelName, this.slot.name, ExtendedBlendMode.NORMAL, List.of(), false, "", 0.0f, "", 0.0f);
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
}
