package org.rigflow.editor.deform;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import org.rigflow.editor.app.EditorCursor;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.puppet.ParameterBinding;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.ui.theme.UiStyleNames;
import org.rigflow.editor.ui.theme.UiTheme;
import org.rigflow.editor.ui.widget.EditorScrollPane;
import org.rigflow.editor.ui.widget.HoverCursorInputListener;
import java.util.List;
import java.util.UUID;

/**
 * Dockable Obsidian Studio panel for hierarchical M×N Warp Deformers, sculpting brush presets,
 * weight heatmap overlay toggle, and one-click GPU 4-bone weight pruning.
 */
public final class WarpDeformerStudioPanel extends Table {
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private final Table listTable;
    private final TextButton heatmapBtn;
    private SculptBrushEngine.BrushType activeBrush = SculptBrushEngine.BrushType.GRAB;
    private final Runnable listener = this::refreshList;

    public WarpDeformerStudioPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(8.0f);

        TextButtonStyle btnStyle = createButtonStyle(theme);
        Label title = new Label("Warp & Sculpt Studio", EditorGlobals.skin);
        title.setColor(theme.textPrimary);

        this.heatmapBtn = new TextButton(WeightHeatmapOverlay.isEnabled() ? "Heatmap: ON" : "Heatmap: OFF", btnStyle);
        this.heatmapBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.heatmapBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                boolean on = WeightHeatmapOverlay.toggle();
                heatmapBtn.setText(on ? "Heatmap: ON" : "Heatmap: OFF");
            }
        });

        Table header = new Table();
        header.add(title).left().expandX();
        header.add(this.heatmapBtn).right().height(22.0f);
        this.add(header).growX().padBottom(6.0f).row();

        Table createRow = new Table();
        createRow.defaults().growX().uniformX().minWidth(0.0f).height(22.0f);
        TextButton cage3 = new TextButton("+ 3x3 Cage", btnStyle);
        cage3.addListener(new HoverCursorInputListener(EditorCursor.hand));
        cage3.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                createWarpOnSelection(3, 3);
            }
        });
        TextButton cage4 = new TextButton("+ 4x4 Cage", btnStyle);
        cage4.addListener(new HoverCursorInputListener(EditorCursor.hand));
        cage4.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                createWarpOnSelection(4, 4);
            }
        });
        TextButton pruneBtn = new TextButton("Prune <= 4", btnStyle);
        pruneBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        pruneBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                pruneSelectedOrAllMeshes();
            }
        });
        createRow.add(cage3).padRight(3.0f);
        createRow.add(cage4).padRight(3.0f);
        createRow.add(pruneBtn);
        this.add(createRow).growX().padBottom(6.0f).row();

        Label brushHeader = new Label("Sculpt Brush: " + this.activeBrush.name(), EditorGlobals.skin);
        brushHeader.setColor(MUTED_TEXT);
        Table brushRow = new Table();
        brushRow.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        for (SculptBrushEngine.BrushType bt : SculptBrushEngine.BrushType.values()) {
            TextButton bBtn = new TextButton(bt.name(), btnStyle);
            bBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
            bBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    activeBrush = bt;
                    brushHeader.setText("Sculpt Brush: " + bt.name());
                }
            });
            brushRow.add(bBtn).padRight(bt.ordinal() < 3 ? 2.0f : 0.0f);
        }
        this.add(brushHeader).left().padBottom(3.0f).row();
        this.add(brushRow).growX().padBottom(8.0f).row();

        this.listTable = new Table();
        this.listTable.top().left();
        EditorScrollPane scroll = new EditorScrollPane(this.listTable);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        this.add(scroll).grow().minSize(0.0f, 0.0f);

        WarpDeformerManager.addListener(this.listener);
        this.refreshList();
    }

    private void createWarpOnSelection(int cols, int rows) {
        if (EditorGlobals.editor == null || EditorGlobals.editor.selectionMgr == null) {
            return;
        }
        SlotModel target = null;
        for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems()) {
            if (item instanceof SlotModel s) {
                target = s;
                break;
            }
        }
        if (target == null && EditorGlobals.editor.project != null
                && EditorGlobals.editor.project.skeletons.notEmpty()
                && EditorGlobals.editor.project.skeletons.first().slots.notEmpty()) {
            target = EditorGlobals.editor.project.skeletons.first().slots.first();
        }
        if (target == null) {
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.showToast("Select a slot first.");
            }
            return;
        }
        String skelName = target.skeleton != null && target.skeleton.name != null ? target.skeleton.name : "";
        String id = "warp-" + UUID.randomUUID().toString().substring(0, 8);
        WarpDeformer d = WarpDeformer.createUniform(id, target.name + "_warp", skelName, cols, rows,
                -100.0f, -100.0f, 200.0f, 200.0f, List.of(target.name));
        WarpDeformerManager.addOrUpdate(d);
    }

    private void pruneSelectedOrAllMeshes() {
        if (EditorGlobals.editor == null || EditorGlobals.editor.project == null) {
            return;
        }
        int modified = 0;
        for (int i = 0; i < EditorGlobals.editor.project.skeletons.size; i++) {
            SkeletonModel skel = EditorGlobals.editor.project.skeletons.get(i);
            for (int j = 0; j < skel.attachments.size; j++) {
                AttachmentModel att = skel.attachments.get(j);
                if (att instanceof MeshAttachmentModel mesh && mesh.weighted && mesh.weights != null) {
                    modified += WeightBrushAndSymmetryEngine.pruneToMaxBones(mesh.weights, 4);
                }
            }
        }
        if (EditorGlobals.ui != null) {
            EditorGlobals.ui.showToast("Pruned " + modified + " vertex weight list(s) to <= 4 bones.");
        }
    }

    private void refreshList() {
        this.listTable.clearChildren();
        UiTheme theme = UiTheme.current();
        TextButtonStyle btnStyle = createButtonStyle(theme);
        List<WarpDeformer> all = WarpDeformerManager.all();
        if (all.isEmpty()) {
            Label empty = new Label("No warp deformers yet. Select a slot and click '+ 3x3 Cage' or '+ 4x4 Cage'.", EditorGlobals.skin);
            empty.setColor(MUTED_TEXT);
            empty.setWrap(true);
            this.listTable.add(empty).growX().left().padTop(6.0f);
            return;
        }
        for (WarpDeformer d : all) {
            Table row = new Table(EditorGlobals.skin);
            row.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
            row.pad(5.0f, 7.0f, 5.0f, 7.0f);
            Label nameLbl = new Label(d.name + " (" + d.cols + "x" + d.rows + ")", EditorGlobals.skin);
            nameLbl.setColor(d.enabled ? theme.textPrimary : MUTED_TEXT);
            nameLbl.setEllipsis(true);

            TextButton subBtn = new TextButton("Sub+", btnStyle);
            subBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
            subBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    if (PuppetRigManager.isGenerated(ParameterBinding.TargetKind.WARP_DEFORMER, d.id)) {
                        EditorGlobals.ui.showToast("Head Turn made this lattice; its keyforms fit only this size.");
                        return;
                    }
                    d.subdivide(Math.min(8, d.cols + 1), Math.min(8, d.rows + 1));
                    WarpDeformerManager.addOrUpdate(d);
                }
            });
            TextButton resetBtn = new TextButton("Rst", btnStyle);
            resetBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
            resetBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    d.resetToRest();
                    WarpDeformerManager.addOrUpdate(d);
                }
            });
            TextButton delBtn = new TextButton("X", btnStyle);
            delBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
            delBtn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    WarpDeformerManager.remove(d.id);
                }
            });
            row.add(nameLbl).left().expandX().fillX().minWidth(0.0f).padRight(5.0f);
            row.add(subBtn).width(38.0f).height(20.0f).padRight(2.0f);
            row.add(resetBtn).width(30.0f).height(20.0f).padRight(2.0f);
            row.add(delBtn).width(22.0f).height(20.0f);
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
