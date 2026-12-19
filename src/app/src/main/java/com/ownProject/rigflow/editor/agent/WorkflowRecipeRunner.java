package com.ownProject.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Executes declarative multi-step JSON automation recipes with ${variable} substitution,
 * assertOk failure halting, and built-in VTuber/Game/Lip-Sync workflow templates.
 */
public final class WorkflowRecipeRunner {
    public record StepOutcome(int index, String tool, boolean ok, String error, List<String> artifacts) {}

    public record RecipeReport(String name, boolean ok, List<StepOutcome> steps) {
        public String toJson() {
            StringBuilder sb = new StringBuilder(256);
            sb.append("{\"name\":\"").append(AgentToolResult.escape(this.name))
                    .append("\",\"ok\":").append(this.ok).append(",\"steps\":[");
            for (int i = 0; i < this.steps.size(); i++) {
                if (i > 0) sb.append(',');
                StepOutcome st = this.steps.get(i);
                sb.append("{\"index\":").append(st.index())
                        .append(",\"tool\":\"").append(AgentToolResult.escape(st.tool()))
                        .append("\",\"ok\":").append(st.ok())
                        .append(",\"error\":\"").append(AgentToolResult.escape(st.error())).append("\"}");
            }
            sb.append("]}");
            return sb.toString();
        }
    }

    private WorkflowRecipeRunner() {}

    public static RecipeReport runFile(AgentSession session, Path recipeFile, Map<String, String> overrides) throws IOException {
        return runJson(session, Files.readString(recipeFile, StandardCharsets.UTF_8), overrides);
    }

    public static RecipeReport runJson(AgentSession session, String recipeJson, Map<String, String> overrides) {
        JsonValue root = new JsonReader().parse(recipeJson);
        String name = root.getString("name", "workflow");
        Map<String, String> vars = new LinkedHashMap<>();
        JsonValue vNode = root.get("variables");
        if (vNode != null && vNode.isObject()) {
            for (JsonValue c = vNode.child; c != null; c = c.next) {
                vars.put(c.name, c.asString());
            }
        }
        if (overrides != null) {
            vars.putAll(overrides);
        }

        List<StepOutcome> outcomes = new ArrayList<>();
        boolean allOk = true;
        JsonValue steps = root.get("steps");
        if (steps != null && steps.isArray()) {
            int idx = 0;
            for (JsonValue step = steps.child; step != null; step = step.next) {
                String tool = step.getString("tool", "");
                boolean assertOk = step.getBoolean("assertOk", true);
                String rawArgs = step.has("args")
                        ? step.get("args").toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json)
                        : "{}";
                String substituted = substitute(rawArgs, vars);
                JsonValue parsedArgs = new JsonReader().parse(substituted);
                AgentToolResult res = AgentToolRegistry.invoke(session, tool, parsedArgs);
                outcomes.add(new StepOutcome(idx++, tool, res.ok(), res.error(), res.artifacts()));
                if (!res.ok() && assertOk) {
                    allOk = false;
                    break;
                }
            }
        }
        return new RecipeReport(name, allOk, outcomes);
    }

    public static String builtInRecipe(String templateName) {
        return switch (templateName == null ? "" : templateName) {
            case "psd_to_vtuber_inp" -> """
                    {
                      "name": "psd_to_vtuber_inp",
                      "variables": { "psdPath": "input.psd", "outInp": "puppet.inp", "previewPng": "preview.png" },
                      "steps": [
                        { "tool": "project.create", "args": { "name": "VtuberHero", "fps": 60 } },
                        { "tool": "import.psd_or_kra", "args": { "path": "${psdPath}", "imagesDir": "layers" } },
                        { "tool": "rig.apply_template", "args": { "template": "VTUBER_BUST_25D", "bindSlots": true, "attachPhysics": true } },
                        { "tool": "puppet.bind_keyforms", "args": { "param": "ParamAngleX", "targetBone": "head" } },
                        { "tool": "rig.validate_and_autofix", "args": { "autoFix": true } },
                        { "tool": "render.preview_snapshot", "args": { "outputPath": "${previewPng}" } },
                        { "tool": "export.asset", "args": { "format": "inochi2d_inp", "outputPath": "${outInp}" } }
                      ]
                    }
                    """;
            case "psd_to_game_glb" -> """
                    {
                      "name": "psd_to_game_glb",
                      "variables": { "psdPath": "input.psd", "outGlb": "hero.glb" },
                      "steps": [
                        { "tool": "project.create", "args": { "name": "GameHero", "fps": 30 } },
                        { "tool": "import.psd_or_kra", "args": { "path": "${psdPath}", "imagesDir": "layers" } },
                        { "tool": "rig.apply_template", "args": { "template": "HUMANOID_GAME_2D", "bindSlots": true, "attachPhysics": false } },
                        { "tool": "mesh.generate_smart_mesh", "args": { "slot": "body" } },
                        { "tool": "weights.auto_bind", "args": { "slot": "body" } },
                        { "tool": "export.asset", "args": { "format": "glb", "outputPath": "${outGlb}" } }
                      ]
                    }
                    """;
            case "audio_to_lipsync_puppet" -> """
                    {
                      "name": "audio_to_lipsync_puppet",
                      "variables": { "outInp": "talker.inp" },
                      "steps": [
                        { "tool": "project.create", "args": { "name": "Talker", "fps": 30 } },
                        { "tool": "puppet.init_vtuber_params", "args": {} },
                        { "tool": "lipsync.import_or_analyze", "args": { "playheadSec": 0.5 } },
                        { "tool": "export.asset", "args": { "format": "inochi2d_inp", "outputPath": "${outInp}" } }
                      ]
                    }
                    """;
            default -> "";
        };
    }

    private static String substitute(String text, Map<String, String> vars) {
        String out = text;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            out = out.replace("${" + e.getKey() + "}", AgentToolResult.escape(e.getValue()));
        }
        return out;
    }
}
