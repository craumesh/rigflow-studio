package org.rigflow.editor.live;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic animation state machine with typed parameters (Float/Int/Bool/Trigger),
 * conditional transitions, crossfade blending, exit-time auto-transitions, and JSON round-trip.
 */
public final class AnimationStateMachine {
    public enum ParamType {
        FLOAT,
        INT,
        BOOL,
        TRIGGER
    }

    public enum CompareOp {
        GT,
        LT,
        EQ,
        NEQ,
        TRIGGER
    }

    public record StateNode(String id, String animationName, boolean loop, float speed, float durationSec) {
        public StateNode {
            Objects.requireNonNull(id, "id must not be null");
            animationName = (animationName == null || animationName.isBlank()) ? id : animationName.trim();
            speed = Math.max(0.05f, Float.isFinite(speed) ? speed : 1.0f);
            durationSec = Math.max(0.05f, Float.isFinite(durationSec) ? durationSec : 1.0f);
        }
    }

    public record Condition(String paramName, CompareOp op, float threshold) {
        public Condition {
            paramName = paramName == null ? "" : paramName;
            op = op == null ? CompareOp.TRIGGER : op;
            threshold = Float.isFinite(threshold) ? threshold : 0.0f;
        }
    }

    public record StateTransition(
            String fromStateId,
            String toStateId,
            float crossfadeSec,
            boolean hasExitTime,
            float exitTimeNormalized,
            List<Condition> conditions) {
        public StateTransition {
            fromStateId = fromStateId == null ? "" : fromStateId;
            toStateId = Objects.requireNonNull(toStateId, "toStateId must not be null");
            crossfadeSec = Math.max(0.0f, Float.isFinite(crossfadeSec) ? crossfadeSec : 0.2f);
            exitTimeNormalized = Math.max(0.0f, Math.min(1.0f, Float.isFinite(exitTimeNormalized) ? exitTimeNormalized : 1.0f));
            conditions = conditions == null ? List.of() : List.copyOf(conditions);
        }
    }

    public record StepSnapshot(
            String activeStateId,
            String activeAnimation,
            String previousStateId,
            float blendAlpha,
            float stateTimeSec) {}

    private final Map<String, ParamType> paramTypes = new LinkedHashMap<>();
    private final Map<String, Float> paramValues = new LinkedHashMap<>();
    private final Map<String, Boolean> pendingTriggers = new LinkedHashMap<>();
    private final Map<String, StateNode> states = new LinkedHashMap<>();
    private final List<StateTransition> transitions = new ArrayList<>();

    private String entryStateId;
    private String activeStateId;
    private String previousStateId;
    private float stateTimeSec;
    private float transitionElapsedSec;
    private float transitionDurationSec;

    public void defineParam(String name, ParamType type, float initialValue) {
        if (name == null || name.isBlank()) return;
        ParamType t = type == null ? ParamType.FLOAT : type;
        this.paramTypes.put(name, t);
        this.paramValues.put(name, initialValue);
        if (t == ParamType.TRIGGER) {
            this.pendingTriggers.put(name, false);
        }
    }

    public void setFloat(String name, float value) {
        this.paramTypes.putIfAbsent(name, ParamType.FLOAT);
        this.paramValues.put(name, value);
    }

    public void setInt(String name, int value) {
        this.paramTypes.putIfAbsent(name, ParamType.INT);
        this.paramValues.put(name, (float) value);
    }

    public void setBool(String name, boolean value) {
        this.paramTypes.putIfAbsent(name, ParamType.BOOL);
        this.paramValues.put(name, value ? 1.0f : 0.0f);
    }

    public void fireTrigger(String name) {
        this.paramTypes.putIfAbsent(name, ParamType.TRIGGER);
        this.pendingTriggers.put(name, true);
    }

    public void addState(StateNode node) {
        if (node == null) return;
        this.states.put(node.id(), node);
        if (this.entryStateId == null) {
            this.entryStateId = node.id();
        }
        if (this.activeStateId == null) {
            this.activeStateId = node.id();
        }
    }

    public void setEntryState(String stateId) {
        if (this.states.containsKey(stateId)) {
            this.entryStateId = stateId;
            if (this.activeStateId == null) {
                this.activeStateId = stateId;
            }
        }
    }

    public void addTransition(StateTransition transition) {
        if (transition != null) {
            this.transitions.add(transition);
        }
    }

    public String activeStateId() {
        return this.activeStateId;
    }

    public List<StateNode> states() {
        return new ArrayList<>(this.states.values());
    }

    public List<StateTransition> transitions() {
        return new ArrayList<>(this.transitions);
    }

    public void reset() {
        this.activeStateId = this.entryStateId;
        this.previousStateId = null;
        this.stateTimeSec = 0.0f;
        this.transitionElapsedSec = 0.0f;
        this.transitionDurationSec = 0.0f;
        this.pendingTriggers.replaceAll((k, v) -> false);
    }

    public StepSnapshot step(float dt) {
        float safeDt = Math.max(0.0f, Float.isFinite(dt) ? dt : 0.0f);
        if (this.activeStateId == null || !this.states.containsKey(this.activeStateId)) {
            return new StepSnapshot("", "", null, 1.0f, 0.0f);
        }
        StateNode current = this.states.get(this.activeStateId);
        this.stateTimeSec += safeDt * current.speed();

        if (this.previousStateId != null) {
            this.transitionElapsedSec += safeDt;
            if (this.transitionDurationSec <= 1.0E-5f || this.transitionElapsedSec >= this.transitionDurationSec) {
                this.previousStateId = null;
                this.transitionElapsedSec = 0.0f;
                this.transitionDurationSec = 0.0f;
            }
        }

        float normTime = current.durationSec() > 1.0E-5f ? this.stateTimeSec / current.durationSec() : 1.0f;
        for (StateTransition tr : this.transitions) {
            if (!tr.fromStateId().isEmpty() && !tr.fromStateId().equals(this.activeStateId)) {
                continue;
            }
            if (!this.states.containsKey(tr.toStateId()) || tr.toStateId().equals(this.activeStateId)) {
                continue;
            }
            if (tr.hasExitTime() && normTime < tr.exitTimeNormalized()) {
                continue;
            }
            if (allConditionsMet(tr.conditions())) {
                consumeTriggers(tr.conditions());
                this.previousStateId = this.activeStateId;
                this.activeStateId = tr.toStateId();
                this.stateTimeSec = 0.0f;
                this.transitionElapsedSec = 0.0f;
                this.transitionDurationSec = tr.crossfadeSec();
                current = this.states.get(this.activeStateId);
                break;
            }
        }

        if (current.loop() && current.durationSec() > 1.0E-5f && this.stateTimeSec > current.durationSec()) {
            this.stateTimeSec %= current.durationSec();
        }
        float alpha = (this.previousStateId == null || this.transitionDurationSec <= 1.0E-5f)
                ? 1.0f
                : Math.max(0.0f, Math.min(1.0f, this.transitionElapsedSec / this.transitionDurationSec));
        return new StepSnapshot(this.activeStateId, current.animationName(), this.previousStateId, alpha, this.stateTimeSec);
    }

    private boolean allConditionsMet(List<Condition> conditions) {
        for (Condition c : conditions) {
            if (c.op() == CompareOp.TRIGGER) {
                if (!Boolean.TRUE.equals(this.pendingTriggers.get(c.paramName()))) {
                    return false;
                }
            } else {
                float val = this.paramValues.getOrDefault(c.paramName(), 0.0f);
                boolean ok = switch (c.op()) {
                    case GT -> val > c.threshold();
                    case LT -> val < c.threshold();
                    case EQ -> Math.abs(val - c.threshold()) <= 1.0E-4f;
                    case NEQ -> Math.abs(val - c.threshold()) > 1.0E-4f;
                    case TRIGGER -> true;
                };
                if (!ok) return false;
            }
        }
        return true;
    }

    private void consumeTriggers(List<Condition> conditions) {
        for (Condition c : conditions) {
            if (c.op() == CompareOp.TRIGGER) {
                this.pendingTriggers.put(c.paramName(), false);
            }
        }
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"entry\":\"").append(escape(this.entryStateId)).append("\",\"params\":[");
        int pi = 0;
        for (Map.Entry<String, ParamType> e : this.paramTypes.entrySet()) {
            if (pi++ > 0) sb.append(',');
            sb.append("{\"name\":\"").append(escape(e.getKey()))
                    .append("\",\"type\":\"").append(e.getValue().name())
                    .append("\",\"value\":").append(this.paramValues.getOrDefault(e.getKey(), 0.0f)).append('}');
        }
        sb.append("],\"states\":[");
        int si = 0;
        for (StateNode s : this.states.values()) {
            if (si++ > 0) sb.append(',');
            sb.append("{\"id\":\"").append(escape(s.id()))
                    .append("\",\"anim\":\"").append(escape(s.animationName()))
                    .append("\",\"loop\":").append(s.loop())
                    .append(",\"speed\":").append(s.speed())
                    .append(",\"duration\":").append(s.durationSec()).append('}');
        }
        sb.append("],\"transitions\":[");
        for (int ti = 0; ti < this.transitions.size(); ti++) {
            if (ti > 0) sb.append(',');
            StateTransition tr = this.transitions.get(ti);
            sb.append("{\"from\":\"").append(escape(tr.fromStateId()))
                    .append("\",\"to\":\"").append(escape(tr.toStateId()))
                    .append("\",\"fade\":").append(tr.crossfadeSec())
                    .append(",\"hasExit\":").append(tr.hasExitTime())
                    .append(",\"exit\":").append(tr.exitTimeNormalized())
                    .append(",\"conds\":[");
            for (int ci = 0; ci < tr.conditions().size(); ci++) {
                if (ci > 0) sb.append(',');
                Condition c = tr.conditions().get(ci);
                sb.append("{\"param\":\"").append(escape(c.paramName()))
                        .append("\",\"op\":\"").append(c.op().name())
                        .append("\",\"val\":").append(c.threshold()).append('}');
            }
            sb.append("]}");
        }
        sb.append("]}");
        return sb.toString();
    }

    public void replaceFrom(AnimationStateMachine other) {
        this.paramTypes.clear();
        this.paramValues.clear();
        this.pendingTriggers.clear();
        this.states.clear();
        this.transitions.clear();
        this.entryStateId = null;
        this.activeStateId = null;
        this.previousStateId = null;
        if (other != null) {
            this.paramTypes.putAll(other.paramTypes);
            this.paramValues.putAll(other.paramValues);
            this.pendingTriggers.putAll(other.pendingTriggers);
            this.states.putAll(other.states);
            this.transitions.addAll(other.transitions);
            this.entryStateId = other.entryStateId;
        }
        this.reset();
    }

    public static AnimationStateMachine fromJson(String json) {
        AnimationStateMachine sm = new AnimationStateMachine();
        JsonValue root = new JsonReader().parse(json);
        JsonValue params = root.get("params");
        if (params != null && params.isArray()) {
            for (JsonValue p = params.child; p != null; p = p.next) {
                sm.defineParam(
                        p.getString("name", ""),
                        ParamType.valueOf(p.getString("type", "FLOAT")),
                        p.getFloat("value", 0.0f));
            }
        }
        JsonValue states = root.get("states");
        if (states != null && states.isArray()) {
            for (JsonValue s = states.child; s != null; s = s.next) {
                String sid = s.getString("id", "state");
                String anim = s.has("anim") ? s.getString("anim", sid) : s.getString("animation", sid);
                sm.addState(new StateNode(
                        sid,
                        anim,
                        s.getBoolean("loop", true),
                        s.getFloat("speed", 1.0f),
                        s.getFloat("duration", 1.0f)));
            }
        }
        String entry = root.getString("entry", null);
        if (entry != null) {
            sm.setEntryState(entry);
        } else if (!sm.states.isEmpty()) {
            sm.setEntryState(sm.states.keySet().iterator().next());
        }
        sm.reset();
        JsonValue trs = root.get("transitions");
        if (trs != null && trs.isArray()) {
            for (JsonValue t = trs.child; t != null; t = t.next) {
                List<Condition> conds = new ArrayList<>();
                JsonValue cs = t.get("conds");
                if (cs != null && cs.isArray()) {
                    for (JsonValue c = cs.child; c != null; c = c.next) {
                        conds.add(new Condition(
                                c.getString("param", ""),
                                CompareOp.valueOf(c.getString("op", "TRIGGER")),
                                c.getFloat("val", 0.0f)));
                    }
                } else if (t.has("param")) {
                    String pName = t.getString("param", "");
                    JsonValue vNode = t.get("value");
                    float threshold = (vNode != null && vNode.isBoolean())
                            ? (vNode.asBoolean() ? 1.0f : 0.0f)
                            : (vNode != null && vNode.isNumber() ? vNode.asFloat() : 1.0f);
                    if (!sm.paramTypes.containsKey(pName)) {
                        sm.defineParam(pName, (vNode != null && vNode.isBoolean()) ? ParamType.BOOL : ParamType.FLOAT, 0.0f);
                    }
                    conds.add(new Condition(pName, CompareOp.EQ, threshold));
                }
                sm.addTransition(new StateTransition(
                        t.getString("from", ""),
                        t.getString("to", ""),
                        t.getFloat("fade", 0.2f),
                        t.getBoolean("hasExit", false),
                        t.getFloat("exit", 1.0f),
                        conds));
            }
        }
        return sm;
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
