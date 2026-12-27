package org.rigflow.runtime;

import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.project.Project;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates zero-dependency starter runtime player packages for Unity (C#),
 * Godot 4 (GDScript), and Web (TypeScript + interactive HTML5 Canvas2D viewer)
 * bundled with active RigFlow sidecar metadata.
 */
public final class CrossEngineRuntimeExporter {
    public record ExportSummary(int fileCount, List<String> files) {}

    private CrossEngineRuntimeExporter() {
    }

    public static ExportSummary exportUnity(Project project, Path outDir) throws IOException {
        Files.createDirectories(outDir);
        List<String> written = new ArrayList<>();
        String sidecar = safeSidecarJson();
        String rigName = primarySkeletonName(project);

        Path dataCs = outDir.resolve("RigFlowSidecarData.cs");
        Files.writeString(dataCs, """
                using System;
                using System.Collections.Generic;

                namespace RigFlow.Runtime
                {
                    [Serializable]
                    public class RigFlowPuppetParam
                    {
                        public string id = "";
                        public float min = -1f;
                        public float max = 1f;
                        public float value = 0f;
                    }

                    [Serializable]
                    public class RigFlowSpringChain
                    {
                        public string id = "";
                        public string boneName = "";
                        public float stiffness = 12f;
                        public float damping = 0.25f;
                        public float gravityY = -240f;
                    }

                    [Serializable]
                    public class RigFlowSidecarData
                    {
                        public int formatVersion = 1;
                        public string rigName = "%s";
                        public List<RigFlowPuppetParam> puppetParams = new List<RigFlowPuppetParam>();
                        public List<RigFlowSpringChain> springChains = new List<RigFlowSpringChain>();
                    }
                }
                """.formatted(esc(rigName)), StandardCharsets.UTF_8);
        written.add(dataCs.toString());

        Path playerCs = outDir.resolve("RigFlowRuntimePlayer.cs");
        Files.writeString(playerCs, """
                using System.Collections.Generic;
                using UnityEngine;

                namespace RigFlow.Runtime
                {
                    public class RigFlowRuntimePlayer : MonoBehaviour
                    {
                        public TextAsset sidecarJsonAsset;
                        public RigFlowSidecarData data = new RigFlowSidecarData();
                        public string activeState = "idle";
                        private readonly Dictionary<string, float> _paramValues = new Dictionary<string, float>();
                        private readonly Dictionary<string, float> _springVel = new Dictionary<string, float>();
                        private readonly Dictionary<string, float> _springPos = new Dictionary<string, float>();

                        void Awake()
                        {
                            if (sidecarJsonAsset != null && !string.IsNullOrEmpty(sidecarJsonAsset.text))
                            {
                                JsonUtility.FromJsonOverwrite(sidecarJsonAsset.text, data);
                            }
                            foreach (var p in data.puppetParams)
                            {
                                _paramValues[p.id] = p.value;
                            }
                        }

                        public void SetPuppetParameter(string id, float value) => _paramValues[id] = value;

                        public float GetPuppetParameter(string id) => _paramValues.TryGetValue(id, out var v) ? v : 0f;

                        void LateUpdate()
                        {
                            float dt = Mathf.Clamp(Time.deltaTime, 0.0f, 0.05f);
                            foreach (var chain in data.springChains)
                            {
                                Transform bone = transform.Find(chain.boneName);
                                if (bone == null) continue;
                                float pos = _springPos.TryGetValue(chain.id, out var p) ? p : 0f;
                                float vel = _springVel.TryGetValue(chain.id, out var v) ? v : 0f;
                                float target = GetPuppetParameter("ParamAngleX") * 0.25f;
                                float accel = (target - pos) * chain.stiffness - vel * (chain.damping * 10f);
                                vel += accel * dt;
                                pos += vel * dt;
                                _springVel[chain.id] = vel;
                                _springPos[chain.id] = pos;
                                bone.localRotation = Quaternion.Euler(0f, 0f, pos);
                            }
                        }
                    }
                }
                """, StandardCharsets.UTF_8);
        written.add(playerCs.toString());

        Path scPath = outDir.resolve("sidecar.json");
        Files.writeString(scPath, sidecar, StandardCharsets.UTF_8);
        written.add(scPath.toString());

        Path readme = outDir.resolve("README-Unity.md");
        Files.writeString(readme, "# RigFlow Unity Runtime (" + rigName + ")\n\n"
                + "Drop `RigFlowSidecarData.cs`, `RigFlowRuntimePlayer.cs`, and `sidecar.json` into `Assets/RigFlow/`.\n"
                + "Attach `RigFlowRuntimePlayer` to your imported glTF/GLB rig root and assign `sidecar.json`.\n",
                StandardCharsets.UTF_8);
        written.add(readme.toString());

        return new ExportSummary(written.size(), written);
    }

    public static ExportSummary exportGodot(Project project, Path outDir) throws IOException {
        Files.createDirectories(outDir);
        List<String> written = new ArrayList<>();
        String sidecar = safeSidecarJson();
        String rigName = primarySkeletonName(project);

        Path gd = outDir.resolve("rigflow_runtime_player.gd");
        Files.writeString(gd, """
                extends Node2D
                class_name RigFlowRuntimePlayer

                @export_file("*.json") var sidecar_path: String = "res://rigflow/sidecar.json"
                @export var skeleton_path: NodePath

                var active_state: String = "idle"
                var puppet_params: Dictionary = {}
                var spring_chains: Array = []
                var _spring_pos: Dictionary = {}
                var _spring_vel: Dictionary = {}
                var _skeleton: Skeleton2D = null

                func _ready() -> void:
                \tif skeleton_path != NodePath(""):
                \t\t_skeleton = get_node_or_null(skeleton_path) as Skeleton2D
                \tif FileAccess.file_exists(sidecar_path):
                \t\tvar text := FileAccess.get_file_as_string(sidecar_path)
                \t\tvar parsed = JSON.parse_string(text)
                \t\tif typeof(parsed) == TYPE_DICTIONARY:
                \t\t\t_load_sidecar(parsed)

                func _load_sidecar(data: Dictionary) -> void:
                \tvar physics = data.get("physics", {})
                \tif typeof(physics) == TYPE_DICTIONARY and physics.has("configs"):
                \t\tspring_chains = physics["configs"]

                func set_puppet_parameter(param_id: String, value: float) -> void:
                \tpuppet_params[param_id] = value

                func _process(delta: float) -> void:
                \tvar dt := clampf(delta, 0.0, 0.05)
                \tif _skeleton == null:
                \t\treturn
                \tfor chain in spring_chains:
                \t\tvar cid := str(chain.get("id", ""))
                \t\tvar bones: Array = chain.get("boneNames", [])
                \t\tvar pos := float(_spring_pos.get(cid, 0.0))
                \t\tvar vel := float(_spring_vel.get(cid, 0.0))
                \t\tvar target := float(puppet_params.get("ParamAngleX", 0.0)) * 0.25
                \t\tvar stiffness := float(chain.get("strength", 10.0))
                \t\tvar damping := float(chain.get("damping", 0.25))
                \t\tvel += ((target - pos) * stiffness - vel * damping * 10.0) * dt
                \t\tpos += vel * dt
                \t\t_spring_pos[cid] = pos
                \t\t_spring_vel[cid] = vel
                \t\tfor bname in bones:
                \t\t\tvar bone := _skeleton.find_child(str(bname), true, false) as Bone2D
                \t\t\tif bone != null:
                \t\t\t\tbone.rotation_degrees = pos
                """, StandardCharsets.UTF_8);
        written.add(gd.toString());

        Path scPath = outDir.resolve("sidecar.json");
        Files.writeString(scPath, sidecar, StandardCharsets.UTF_8);
        written.add(scPath.toString());

        Path readme = outDir.resolve("README-Godot.md");
        Files.writeString(readme, "# RigFlow Godot 4 Runtime (" + rigName + ")\n\n"
                + "Copy `rigflow_runtime_player.gd` and `sidecar.json` into `res://rigflow/`.\n"
                + "Attach the script to a `Node2D` and assign `skeleton_path` to your `Skeleton2D`.\n",
                StandardCharsets.UTF_8);
        written.add(readme.toString());

        return new ExportSummary(written.size(), written);
    }

    public static ExportSummary exportWeb(Project project, Path outDir) throws IOException {
        Files.createDirectories(outDir);
        List<String> written = new ArrayList<>();
        String sidecar = safeSidecarJson();
        String rigName = primarySkeletonName(project);
        String bonesJson = buildBonesJson(project);

        Path ts = outDir.resolve("rigflow-web-player.ts");
        Files.writeString(ts, """
                export interface RigFlowBone {
                  name: string;
                  parent: string;
                  x: number;
                  y: number;
                  length: number;
                  rotation: number;
                }

                export class RigFlowWebPlayer {
                  public params: Record<string, number> = { ParamAngleX: 0, ParamAngleY: 0, ParamMouthOpenY: 0 };
                  public bones: RigFlowBone[];
                  public sidecar: Record<string, unknown>;

                  constructor(bones: RigFlowBone[], sidecar: Record<string, unknown> = {}) {
                    this.bones = bones;
                    this.sidecar = sidecar;
                  }

                  setParameter(id: string, value: number): void {
                    this.params[id] = value;
                  }

                  render(ctx: CanvasRenderingContext2D, width: number, height: number): void {
                    ctx.clearRect(0, 0, width, height);
                    const cx = width * 0.5;
                    const cy = height * 0.72;
                    const map = new Map<string, RigFlowBone>(this.bones.map(b => [b.name, b]));
                    const resolve = (b: RigFlowBone): { x: number; y: number; r: number } => {
                      const chain: RigFlowBone[] = [];
                      let cur: RigFlowBone | undefined = b;
                      let guard = 0;
                      while (cur && guard++ < 64) { chain.push(cur); cur = cur.parent ? map.get(cur.parent) : undefined; }
                      chain.reverse();
                      let wx = 0, wy = 0, wr = 0;
                      for (const node of chain) {
                        const rad = (wr * Math.PI) / 180;
                        const c = Math.cos(rad), s = Math.sin(rad);
                        wx += c * node.x - s * node.y;
                        wy += s * node.x + c * node.y;
                        let lr = node.rotation;
                        if (node.name.toLowerCase().includes("head")) lr += (this.params.ParamAngleX ?? 0) * 0.4;
                        wr += lr;
                      }
                      return { x: wx, y: wy, r: wr };
                    };
                    ctx.strokeStyle = "#22d3ee";
                    ctx.lineWidth = 3;
                    for (const b of this.bones) {
                      const w = resolve(b);
                      const rad = (w.r * Math.PI) / 180;
                      const x0 = cx + w.x, y0 = cy - w.y;
                      const x1 = x0 + Math.cos(rad) * Math.max(16, b.length);
                      const y1 = y0 - Math.sin(rad) * Math.max(16, b.length);
                      ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(x1, y1); ctx.stroke();
                      ctx.fillStyle = "#f8fafc";
                      ctx.beginPath(); ctx.arc(x0, y0, 3.5, 0, Math.PI * 2); ctx.fill();
                    }
                  }
                }
                """, StandardCharsets.UTF_8);
        written.add(ts.toString());

        Path html = outDir.resolve("index.html");
        String htmlDoc = """
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8" />
                  <title>RigFlow Web Player - %s</title>
                  <style>
                    body { margin:0; font-family:system-ui,sans-serif; background:#0f172a; color:#e2e8f0; display:flex; flex-direction:column; align-items:center; padding:16px; }
                    canvas { background:#111827; border:1px solid #334155; border-radius:10px; }
                    .controls { display:flex; gap:16px; margin-top:12px; font-size:13px; }
                  </style>
                </head>
                <body>
                  <h3>RigFlow Web Player &mdash; %s</h3>
                  <canvas id="stage" width="512" height="512"></canvas>
                  <div class="controls">
                    <label>AngleX <input id="px" type="range" min="-30" max="30" value="0" /></label>
                    <label>AngleY <input id="py" type="range" min="-30" max="30" value="0" /></label>
                    <label>Mouth <input id="pm" type="range" min="0" max="1" step="0.01" value="0" /></label>
                  </div>
                  <script>
                    const BONES = %s;
                    const SIDECAR = %s;
                    const params = { ParamAngleX: 0, ParamAngleY: 0, ParamMouthOpenY: 0 };
                    const canvas = document.getElementById('stage');
                    const ctx = canvas.getContext('2d');
                    const bind = (id, key) => document.getElementById(id).addEventListener('input', e => { params[key] = parseFloat(e.target.value); draw(); });
                    bind('px', 'ParamAngleX'); bind('py', 'ParamAngleY'); bind('pm', 'ParamMouthOpenY');
                    // Allow external VTuber/LLM hosts (e.g. OBS browser source or iframe bridge) to drive parameters live
                    window.addEventListener('message', ev => {
                      if (ev.data && ev.data.type === 'rigflow.params' && ev.data.params) {
                        Object.assign(params, ev.data.params);
                        draw();
                      }
                    });
                    function draw() {
                      ctx.clearRect(0, 0, canvas.width, canvas.height);
                      const cx = 256, cy = 368;
                      const map = new Map(BONES.map(b => [b.name, b]));
                      for (const b of BONES) {
                        const chain = [];
                        let cur = b, g = 0;
                        while (cur && g++ < 64) { chain.push(cur); cur = cur.parent ? map.get(cur.parent) : null; }
                        chain.reverse();
                        let x = 0, y = 0, r = 0;
                        for (const node of chain) {
                          const prad = r * Math.PI / 180;
                          const pc = Math.cos(prad), ps = Math.sin(prad);
                          x += pc * node.x - ps * node.y;
                          y += ps * node.x + pc * node.y;
                          let lr = node.rotation;
                          if (node.name.toLowerCase().includes('head')) lr += params.ParamAngleX * 0.4;
                          r += lr;
                        }
                        const rad = r * Math.PI / 180;
                        const x0 = cx + x, y0 = cy - y;
                        const len = Math.max(16, b.length);
                        ctx.strokeStyle = '#22d3ee'; ctx.lineWidth = 3;
                        ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(x0 + Math.cos(rad) * len, y0 - Math.sin(rad) * len); ctx.stroke();
                        ctx.fillStyle = '#f8fafc'; ctx.beginPath(); ctx.arc(x0, y0, 3.5, 0, Math.PI * 2); ctx.fill();
                        ctx.fillStyle = '#cbd5e1'; ctx.font = '11px sans-serif'; ctx.fillText(b.name, x0 + 6, y0 - 4);
                      }
                    }
                    draw();
                  </script>
                </body>
                </html>
                """.formatted(escHtml(rigName), escHtml(rigName), bonesJson, sidecar);
        Files.writeString(html, htmlDoc, StandardCharsets.UTF_8);
        written.add(html.toString());

        Path scPath = outDir.resolve("sidecar.json");
        Files.writeString(scPath, sidecar, StandardCharsets.UTF_8);
        written.add(scPath.toString());

        return new ExportSummary(written.size(), written);
    }

    public static ExportSummary exportAll(Project project, Path outDir) throws IOException {
        List<String> files = new ArrayList<>();
        files.addAll(exportUnity(project, outDir.resolve("unity")).files());
        files.addAll(exportGodot(project, outDir.resolve("godot")).files());
        files.addAll(exportWeb(project, outDir.resolve("web")).files());
        return new ExportSummary(files.size(), files);
    }

    private static String primarySkeletonName(Project project) {
        if (project != null && project.skeletons != null && project.skeletons.size > 0
                && project.skeletons.first().name != null) {
            return project.skeletons.first().name;
        }
        return "RigFlowCharacter";
    }

    private static String buildBonesJson(Project project) {
        StringBuilder sb = new StringBuilder("[");
        if (project != null && project.skeletons != null && project.skeletons.size > 0) {
            SkeletonModel sk = project.skeletons.first();
            boolean first = true;
            for (BoneModel b : sk.bones) {
                if (b == null) continue;
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"name\":\"").append(esc(b.name))
                        .append("\",\"parent\":\"").append(esc(b.parent != null ? b.parent.name : ""))
                        .append("\",\"x\":").append(b.setupX)
                        .append(",\"y\":").append(b.setupY)
                        .append(",\"length\":").append(b.length)
                        .append(",\"rotation\":").append(b.setupRotation).append('}');
            }
        }
        return sb.append(']').toString();
    }

    private static String safeSidecarJson() {
        try {
            String json = ProjectSidecarStore.captureCurrentJson();
            return (json == null || json.isBlank()) ? "{}" : json;
        } catch (Throwable ignored) {
            return "{}";
        }
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String escHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
