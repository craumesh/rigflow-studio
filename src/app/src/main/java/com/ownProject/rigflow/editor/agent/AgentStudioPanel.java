package com.ownProject.rigflow.editor.agent;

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
import java.nio.file.Path;
import java.util.List;

/**
 * Dockable Obsidian Studio panel for AI Agent & MCP Automation:
 * shows loopback MCP HTTP server toggle (default stopped), complete 39-tool catalog,
 * schema bundle exporter, and live audit log.
 */
public final class AgentStudioPanel extends Table {
    public static final String VIEW_ID = "rigflow.view.agentStudio";
    private static final Color MUTED_TEXT = new Color(0x94A3B8FF);
    private static final Color ACCENT_GREEN = new Color(0x34D399FF);

    private static final AgentSession SHARED_SESSION = new AgentSession(Path.of("."));
    private static final McpJsonRpcServer SHARED_SERVER = new McpJsonRpcServer(SHARED_SESSION);

    private final Label statusLbl;
    private final TextButton httpBtn;
    private final Table listTable;

    public static McpJsonRpcServer server() {
        return SHARED_SERVER;
    }

    public static AgentSession session() {
        return SHARED_SESSION;
    }

    public AgentStudioPanel() {
        super(EditorGlobals.skin);
        UiTheme theme = UiTheme.current();
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(8.0f);

        TextButtonStyle btnStyle = createButtonStyle(theme);
        Label title = new Label("AI Agent / MCP Studio", EditorGlobals.skin);
        title.setColor(theme.textPrimary);

        this.httpBtn = new TextButton(SHARED_SERVER.isHttpRunning() ? "Stop MCP" : "Start MCP", btnStyle);
        this.httpBtn.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.httpBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                toggleHttpServer();
                refresh();
            }
        });

        Table header = new Table();
        header.add(title).left().expandX();
        header.add(this.httpBtn).right().height(21.0f);
        this.add(header).growX().padBottom(4.0f).row();

        this.statusLbl = new Label("", EditorGlobals.skin);
        this.statusLbl.setColor(ACCENT_GREEN);
        this.add(this.statusLbl).left().padBottom(4.0f).row();

        Table toolsRow = new Table();
        toolsRow.defaults().growX().uniformX().minWidth(0.0f).height(20.0f);
        TextButton schemaBtn = new TextButton("Export Schemas", btnStyle);
        schemaBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                try {
                    Path out = Path.of("rigflow-schemas");
                    AgentToolRegistry.exportSchemaBundle(out);
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Exported MCP/OpenAI/Gemini schemas to " + out);
                    }
                } catch (IOException ex) {
                    if (EditorGlobals.ui != null) {
                        EditorGlobals.ui.showToast("Schema export failed: " + ex.getMessage());
                    }
                }
            }
        });
        TextButton refreshBtn = new TextButton("Refresh", btnStyle);
        refreshBtn.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                refresh();
            }
        });
        toolsRow.add(schemaBtn).padRight(2.0f);
        toolsRow.add(refreshBtn);
        this.add(toolsRow).growX().padBottom(6.0f).row();

        this.listTable = new Table();
        this.listTable.top().left();
        EditorScrollPane scroll = new EditorScrollPane(this.listTable);
        scroll.setScrollingDisabled(true, false);
        scroll.setFlickScroll(false);
        this.add(scroll).grow().minSize(0.0f, 0.0f);

        refresh();
    }

    private void toggleHttpServer() {
        if (SHARED_SERVER.isHttpRunning()) {
            SHARED_SERVER.stopHttp();
        } else {
            try {
                SHARED_SERVER.startLoopbackHttp(8765);
            } catch (IOException ex) {
                if (EditorGlobals.ui != null) {
                    EditorGlobals.ui.showToast("MCP HTTP start failed: " + ex.getMessage());
                }
            }
        }
    }

    private void refresh() {
        UiTheme theme = UiTheme.current();
        List<AgentTool> tools = AgentToolRegistry.all();
        this.httpBtn.setText(SHARED_SERVER.isHttpRunning() ? "Stop MCP" : "Start MCP");
        this.statusLbl.setText(SHARED_SERVER.isHttpRunning()
                ? "LIVE http://127.0.0.1:" + SHARED_SERVER.httpPort() + "/mcp (" + tools.size() + " tools)"
                : "IDLE (" + tools.size() + " MCP/LLM tools ready)");
        this.listTable.clearChildren();
        for (AgentTool t : tools) {
            Table card = new Table();
            card.setBackground(EditorGlobals.skin.getDrawable("bg-card"));
            card.pad(3.0f);
            Label name = new Label(t.name(), EditorGlobals.skin);
            name.setColor(theme.textPrimary);
            Label cat = new Label(t.category(), EditorGlobals.skin);
            cat.setColor(MUTED_TEXT);
            card.add(name).left().expandX();
            card.add(cat).right();
            this.listTable.add(card).growX().padBottom(2.0f).row();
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
