package org.rigflow.runtime;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.autorig.DrivenKeyEngine;
import org.rigflow.editor.deform.WarpAnchors;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.live.AnimationStateMachine;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.nla.NlaSequencer;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.project.io.SplitProjectBundleIO;
import org.rigflow.editor.puppet.PuppetRigManager;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Headless runtime playback facade for RigFlow split bundles and sidecar JSON.
 * Steps state machines, NLA sequences, puppet drivers, driven keys, and spring physics
 * deterministically without initializing any editor UI or graphics context.
 */
public final class RigFlowRuntimeFacade {
    public record StepReport(
            float elapsedSec,
            String activeStateId,
            int nlaActiveClips,
            int puppetParamCount,
            int physicsConfigCount,
            int warpDeformerCount,
            int drivenKeyRuleCount) {}

    private SkeletonModel skeleton;
    private AnimationStateMachine stateMachine = new AnimationStateMachine();
    private NlaSequencer nlaSequencer = new NlaSequencer();
    private DrivenKeyEngine drivenKeys = new DrivenKeyEngine();
    private Map<String, Float> nlaSourceDurations = new LinkedHashMap<>();
    private float elapsedSec;
    private boolean applyPhysics = true;
    private boolean applyPuppet = true;

    public RigFlowRuntimeFacade() {
    }

    public static RigFlowRuntimeFacade loadFromBundle(Path bundleDir) throws Exception {
        SplitProjectBundleIO.RuntimeBundle loaded = SplitProjectBundleIO.loadRuntimeBundle(bundleDir);
        RigFlowRuntimeFacade facade = new RigFlowRuntimeFacade();
        facade.skeleton = loaded.skeleton();
        Map<String, String> sidecars = loaded.sidecars();
        if (sidecars != null) {
            facade.loadSidecarMap(sidecars);
        }
        return facade;
    }

    public static RigFlowRuntimeFacade loadFromSidecarJson(String sidecarJson) {
        RigFlowRuntimeFacade facade = new RigFlowRuntimeFacade();
        facade.applySidecarJson(sidecarJson);
        return facade;
    }

    public void setSkeleton(SkeletonModel skeleton) {
        this.skeleton = skeleton;
        this.resolveWarpAnchors();
    }

    /** Bundles of earlier versions name the bone of a warp deformer only; its rest pose comes from the skeleton. */
    private void resolveWarpAnchors() {
        if (this.skeleton != null) {
            WarpAnchors.resolve(List.of(this.skeleton));
        }
    }

    public SkeletonModel skeleton() {
        return this.skeleton;
    }

    public AnimationStateMachine stateMachine() {
        return this.stateMachine;
    }

    public NlaSequencer nlaSequencer() {
        return this.nlaSequencer;
    }

    public DrivenKeyEngine drivenKeys() {
        return this.drivenKeys;
    }

    public void setApplyPhysics(boolean applyPhysics) {
        this.applyPhysics = applyPhysics;
    }

    public void setApplyPuppet(boolean applyPuppet) {
        this.applyPuppet = applyPuppet;
    }

    public void setSourceDuration(String animationName, float durationSec) {
        if (animationName != null && !animationName.isBlank()) {
            this.nlaSourceDurations.put(animationName, Math.max(0.0f, durationSec));
        }
    }

    public void setParamFloat(String name, float value) {
        this.stateMachine.setFloat(name, value);
    }

    public void setParamBool(String name, boolean value) {
        this.stateMachine.setBool(name, value);
    }

    public void fireTrigger(String name) {
        this.stateMachine.fireTrigger(name);
    }

    public void setPuppetParameter(String id, float value) {
        PuppetRigManager.setParameterValue(id, value);
    }

    public void resetClock() {
        this.elapsedSec = 0.0f;
        this.stateMachine.reset();
        if (this.skeleton != null) {
            SpringPhysicsManager.resetSkeleton(this.skeleton);
        }
    }

    public void applySidecarJson(String json) {
        if (json == null || json.isBlank()) {
            return;
        }
        JsonValue root = new JsonReader().parse(json);
        if (root == null) {
            return;
        }
        JsonValue physics = root.get("physics");
        if (physics != null && physics.isString()) {
            SpringPhysicsManager.importJson(physics.asString());
        } else if (physics != null) {
            SpringPhysicsManager.importJson(physics.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        }
        JsonValue puppet = root.get("puppet");
        if (puppet != null && puppet.isString()) {
            PuppetRigManager.importJson(puppet.asString());
        } else if (puppet != null) {
            PuppetRigManager.importJson(puppet.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        }
        JsonValue warps = root.get("warps");
        if (warps != null && warps.isString()) {
            WarpDeformerManager.importJson(warps.asString());
        } else if (warps != null) {
            WarpDeformerManager.importJson(warps.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        }
        this.resolveWarpAnchors();
        JsonValue nla = root.get("nla");
        if (nla != null) {
            String nlaJson = nla.isString() ? nla.asString() : nla.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json);
            this.nlaSequencer = NlaSequencer.fromJson(nlaJson);
        }
        JsonValue sm = root.get("stateMachine");
        if (sm != null) {
            String smJson = sm.isString() ? sm.asString() : sm.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json);
            this.stateMachine = AnimationStateMachine.fromJson(smJson);
        }
        JsonValue dk = root.get("drivenKeys");
        if (dk != null) {
            String dkJson = dk.isString() ? dk.asString() : dk.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json);
            this.drivenKeys = DrivenKeyEngine.fromJson(dkJson);
        }
    }

    public void loadSidecarMap(Map<String, String> sidecars) {
        if (sidecars == null || sidecars.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> entry : sidecars.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            if (key == null || val == null || val.isBlank()) {
                continue;
            }
            if (key.contains("physics")) {
                SpringPhysicsManager.importJson(val);
            } else if (key.contains("puppet")) {
                PuppetRigManager.importJson(val);
            } else if (key.contains("warp")) {
                WarpDeformerManager.importJson(val);
            } else if (key.contains("nla")) {
                this.nlaSequencer = NlaSequencer.fromJson(val);
            } else if (key.contains("state")) {
                this.stateMachine = AnimationStateMachine.fromJson(val);
            } else if (key.contains("driven")) {
                this.drivenKeys = DrivenKeyEngine.fromJson(val);
            }
        }
        this.resolveWarpAnchors();
    }

    /** Advances all attached runtime subsystems by {@code deltaSeconds} deterministically. */
    public StepReport step(float deltaSeconds) {
        float dt = Float.isFinite(deltaSeconds) && deltaSeconds > 0.0f ? deltaSeconds : 0.0f;
        this.elapsedSec += dt;

        AnimationStateMachine.StepSnapshot smSnap = this.stateMachine.step(dt);
        List<NlaSequencer.EvaluatedClipSample> nlaSamples =
                this.nlaSequencer.evaluateAt(this.elapsedSec, Collections.unmodifiableMap(this.nlaSourceDurations));

        if (this.applyPuppet && dt > 0.0f) {
            PuppetRigManager.step(dt);
        }
        if (this.skeleton != null) {
            if (this.applyPuppet) {
                PuppetRigManager.evaluateAndApply(this.skeleton);
            }
            if (!this.drivenKeys.all().isEmpty()) {
                this.drivenKeys.applyToSkeleton(this.skeleton);
            }
            if (this.applyPhysics && dt > 0.0f) {
                SpringPhysicsManager.stepSkeleton(this.skeleton, dt);
            }
        }

        return new StepReport(
                this.elapsedSec,
                smSnap != null ? smSnap.activeStateId() : this.stateMachine.activeStateId(),
                nlaSamples.size(),
                PuppetRigManager.allParameters().size(),
                SpringPhysicsManager.all().size(),
                WarpDeformerManager.all().size(),
                this.drivenKeys.all().size());
    }

    public float elapsedSec() {
        return this.elapsedSec;
    }
}
