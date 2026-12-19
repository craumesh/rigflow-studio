package com.ownProject.rigflow.editor.validation;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import java.util.List;

/**
 * Obsidian Studio dockable Rig Validator / Linter panel with one-click per-issue and batch auto-fixes.
 */
public final class RigValidatorPanel extends Table {
    private static final Color COL_ERROR = new Color(0xF87171FF);
    private static final Color COL_WARNING = new Color(0xFBBF24FF);
    private static final Color COL_INFO = new Color(0x38BDF8FF);

    private final Label summaryLabel;
    private final Table listTable;
    private List<RigIssue> lastIssues = List.of();

    public RigValidatorPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD));
        this.top().left().pad(8.0f);

        Table bar = new Table(EditorGlobals.skin);
        TextButton scanBtn = new TextButton("Scan Rig", EditorGlobals.skin, UiStyleNames.BTN_PRIMARY);
        TextButton fixAllBtn = new TextButton("Fix All", EditorGlobals.skin, UiStyleNames.BTN_GHOST);
        bar.add(scanBtn).height(26.0f).padRight(4.0f);
        bar.add(fixAllBtn).height(26.0f).padRight(6.0f);
        this.summaryLabel = new Label("Ready", EditorGlobals.skin);
        this.summaryLabel.setColor(new Color(theme.textSecondary));
        bar.add(this.summaryLabel).growX().left();
        this.add(bar).growX().padBottom(8.0f).row();

        this.listTable = new Table(EditorGlobals.skin);
        this.listTable.top().left();
        ScrollPane scroll = new ScrollPane(this.listTable, EditorGlobals.skin);
        scroll.setFadeScrollBars(false);
        this.add(scroll).grow();

        scanBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                runScan();
            }
        });
        fixAllBtn.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                int fixed = RigValidator.fixAll(lastIssues);
                runScan();
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("Applied " + fixed + " auto-fix(es).");
                }
            }
        });

        this.runScan();
    }

    public void runScan() {
        SkeletonModel skel = resolveSkeleton();
        this.lastIssues = RigValidator.validate(skel);
        this.listTable.clearChildren();
        UiTheme theme = UiTheme.current();

        int errors = 0, warnings = 0, infos = 0;
        for (RigIssue issue : this.lastIssues) {
            switch (issue.severity()) {
                case ERROR -> errors++;
                case WARNING -> warnings++;
                case INFO -> infos++;
            }
        }
        this.summaryLabel.setText(errors + " err · " + warnings + " warn · " + infos + " info");

        if (this.lastIssues.isEmpty()) {
            Label clean = new Label(skel == null ? "No skeleton loaded." : "No issues found. Rig is clean.", EditorGlobals.skin);
            clean.setAlignment(Align.center);
            clean.setColor(new Color(theme.textMuted));
            this.listTable.add(clean).growX().padTop(20.0f);
            return;
        }

        for (RigIssue issue : this.lastIssues) {
            Table card = new Table(EditorGlobals.skin);
            card.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD_HOVER));
            card.pad(5.0f, 8.0f, 5.0f, 6.0f);

            Color sevColor = switch (issue.severity()) {
                case ERROR -> COL_ERROR;
                case WARNING -> COL_WARNING;
                case INFO -> COL_INFO;
            };
            Label badge = new Label(issue.severity().name(), EditorGlobals.skin);
            badge.setColor(sevColor);

            Table info = new Table(EditorGlobals.skin);
            Label title = new Label(issue.targetName() + " · " + issue.category().name(), EditorGlobals.skin);
            title.setColor(new Color(theme.textPrimary));
            Label msg = new Label(issue.message(), EditorGlobals.skin);
            msg.setWrap(true);
            msg.setColor(new Color(theme.textSecondary));
            info.add(badge).left().row();
            info.add(title).left().growX().row();
            info.add(msg).left().growX();

            card.add(info).growX().padRight(6.0f);
            if (issue.isFixable()) {
                TextButton fixBtn = new TextButton(issue.fixLabel().isBlank() ? "Fix" : issue.fixLabel(),
                        EditorGlobals.skin, UiStyleNames.BTN_GHOST);
                fixBtn.addListener(new ChangeListener() {
                    @Override
                    public void changed(ChangeEvent event, Actor actor) {
                        issue.autoFix().run();
                        runScan();
                    }
                });
                card.add(fixBtn).height(24.0f);
            }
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
}
