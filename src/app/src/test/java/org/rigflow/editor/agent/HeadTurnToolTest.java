package org.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.puppet.HeadTurnScenes;
import org.rigflow.test.Test;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.rigflow.test.Assert.assertEquals;
import static org.rigflow.test.Assert.assertFalse;
import static org.rigflow.test.Assert.assertNotNull;
import static org.rigflow.test.Assert.assertNull;
import static org.rigflow.test.Assert.assertTrue;

/** The {@code puppet.build_head_turn} tool, and sessions that work side by side. */
public final class HeadTurnToolTest {
    @Test(timeout = 60000)
    public void reportsPartsAndGuessesAndTakesRoles() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = new AgentSession(ws);
            HeadTurnScenes.load(session, ws, HeadTurnScenes.SECOND);
            AgentToolResult result = HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
            JsonValue parts = new JsonReader().parse(result.dataJson()).get("parts");
            assertNotNull("parts", parts);
            assertEquals("mouth", List.of("입", "이"), Arrays.asList(parts.get("mouth").asStringArray()));
            assertEquals("ornament_2", List.of("레이어_12"), Arrays.asList(parts.get("ornament_2").asStringArray()));
            assertTrue("a warning about the unknown name: " + result.warnings(),
                    result.warnings().stream().anyMatch(w -> w.contains("레이어_12")));

            result = HeadTurnScenes.call(session, "puppet.build_head_turn", "{\"roles\":{\"레이어_12\":\"none\",\"이\":\"nose\"}}");
            parts = new JsonReader().parse(result.dataJson()).get("parts");
            assertNull("ornament_2 without 레이어_12", parts.get("ornament_2"));
            assertEquals("mouth without 이", List.of("입"), Arrays.asList(parts.get("mouth").asStringArray()));
            assertTrue("이 is part of the nose", Arrays.asList(parts.get("nose").asStringArray()).contains("이"));

            AgentToolResult bad = AgentToolRegistry.invoke(session, "puppet.build_head_turn",
                    new JsonReader().parse("{\"roles\":{\"이\":\"elbow\"}}"));
            assertFalse("a role that does not exist fails", bad.ok());
        });
    }

    @Test(timeout = 60000)
    public void exportAfterAHeadTurnHasNoTilt() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession session = new AgentSession(ws);
            HeadTurnScenes.load(session, ws, HeadTurnScenes.SECOND);
            HeadTurnScenes.call(session, "puppet.build_head_turn", "{}");
            HeadTurnScenes.call(session, "export.asset", "{\"format\":\"inochi2d_inx\",\"outputPath\":\"turned.inx\"}");
            JsonValue params = new JsonReader().parse(Files.readString(ws.resolve("turned.inx"))).get("param");
            assertTrue("the file has parameters", params.size > 0);
            for (JsonValue param = params.child; param != null; param = param.next) {
                assertEquals("bindings of " + param.getString("name"), 0, param.get("bindings").size);
            }
        });
    }

    @Test(timeout = 60000)
    public void toolsOfOneSessionLeaveTheRigOfAnotherAlone() throws Exception {
        HeadTurnScenes.isolated(ws -> {
            AgentSession one = new AgentSession(ws);
            HeadTurnScenes.load(one, ws, HeadTurnScenes.FIRST);
            AgentSession two = new AgentSession(ws);
            HeadTurnScenes.load(two, ws, HeadTurnScenes.FIRST);

            HeadTurnScenes.call(one, "puppet.build_head_turn", "{}");
            String warpsOfOne = WarpDeformerManager.exportJson();
            assertTrue("the first session has warps", !WarpDeformerManager.all().isEmpty());

            // The first project is the active one when the second session calls.
            HeadTurnScenes.call(two, "puppet.build_head_turn", "{\"maxVisualDeg\":45}");
            // This tool works on whatever rig is active, so again it is the first one's when it is called.
            ProjectSidecarStore.claimFor(one.project());
            HeadTurnScenes.call(two, "puppet.set_params_and_expression", "{\"param\":\"ParamAngleX\",\"value\":30}");
            String warpsOfTwo = WarpDeformerManager.exportJson();
            assertFalse("the second session has other warps", warpsOfOne.equals(warpsOfTwo));

            ProjectSidecarStore.claimFor(one.project());
            assertEquals("warps of the first project", warpsOfOne, WarpDeformerManager.exportJson());
        });
    }
}
