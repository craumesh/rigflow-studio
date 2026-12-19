package com.ownProject.rigflow.editor.live;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.app.StudioAsync;
import com.ownProject.rigflow.editor.live.OscPacketCodec.OscMessage;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Real-time VTuber/puppet tracking receiver bridge (java.base UDP/OSC only).
 * Supports:
 * - VMC Protocol (OSC over UDP, default port 39539)
 * - ARKit 52 face-tracking blendshapes (OSC or JSON UDP)
 * - MediaPipe / webcam lightweight JSON bridge (UDP loopback)
 * Stopped by default; applies configurable exponential smoothing and deadzone calibration
 * before writing directly to {@link PuppetRigManager}.
 */
public final class TrackingReceiverBridge {
    public enum Protocol {
        VMC_OSC(39539),
        ARKIT_52_OSC(11111),
        MEDIAPIPE_JSON(11573);

        public final int defaultPort;

        Protocol(int defaultPort) {
            this.defaultPort = defaultPort;
        }
    }

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong packetsReceived = new AtomicLong(0);
    private final Map<String, Float> smoothedState = new HashMap<>();
    private final Map<String, Float> arkitCache = new HashMap<>();
    private volatile DatagramSocket socket;
    private volatile int boundPort;

    public volatile Protocol protocol = Protocol.VMC_OSC;
    public volatile float smoothingAlpha = 0.35f; // 1.0 = instant, lower = smoother
    public volatile float deadzone = 0.01f;
    public volatile boolean mirrorYaw = false;

    public boolean isRunning() {
        return this.running.get();
    }

    public int boundPort() {
        return this.boundPort;
    }

    public long packetsReceived() {
        return this.packetsReceived.get();
    }

    public void resetStats() {
        this.packetsReceived.set(0);
        this.smoothedState.clear();
        this.arkitCache.clear();
    }

    /** Starts listening on the given UDP port (use 0 for ephemeral loopback port). */
    public synchronized int startUdp(int port) throws IOException {
        stop();
        DatagramSocket sock = new DatagramSocket(Math.max(0, port), InetAddress.getByName("127.0.0.1"));
        sock.setSoTimeout(250);
        this.socket = sock;
        this.boundPort = sock.getLocalPort();
        this.running.set(true);
        StudioAsync.runAsync(() -> receiveLoop(sock));
        return this.boundPort;
    }

    public synchronized void stop() {
        this.running.set(false);
        DatagramSocket sock = this.socket;
        this.socket = null;
        this.boundPort = 0;
        if (sock != null && !sock.isClosed()) {
            sock.close();
        }
    }

    private void receiveLoop(DatagramSocket sock) {
        byte[] buffer = new byte[8192];
        while (this.running.get() && !sock.isClosed()) {
            try {
                DatagramPacket pkt = new DatagramPacket(buffer, buffer.length);
                sock.receive(pkt);
                int len = pkt.getLength();
                if (len <= 0) {
                    continue;
                }
                if (buffer[0] == '{') {
                    String json = new String(buffer, pkt.getOffset(), len, StandardCharsets.UTF_8);
                    ingestJsonFrame(json);
                } else {
                    ingestOscPacket(buffer, pkt.getOffset(), len);
                }
            } catch (java.net.SocketTimeoutException ignored) {
                // Check running flag periodically
            } catch (IOException ignored) {
                if (!this.running.get() || sock.isClosed()) {
                    break;
                }
            }
        }
    }

    public int ingestOscPacket(byte[] data) {
        return data == null ? 0 : ingestOscPacket(data, 0, data.length);
    }

    public int ingestOscPacket(byte[] data, int offset, int length) {
        List<OscMessage> msgs = OscPacketCodec.decodePacket(data, offset, length);
        if (msgs.isEmpty()) {
            return 0;
        }
        this.packetsReceived.incrementAndGet();
        int applied = 0;
        boolean flushArkit = false;
        for (OscMessage msg : msgs) {
            String addr = msg.address();
            if ("/VMC/Ext/Bone/Pos".equals(addr) && msg.arguments().size() >= 8) {
                String boneName = msg.stringArg(0, "");
                float qx = msg.floatArg(4, 0.0f);
                float qy = msg.floatArg(5, 0.0f);
                float qz = msg.floatArg(6, 0.0f);
                float qw = msg.floatArg(7, 1.0f);
                float[] eulerDeg = quaternionToEulerDeg(qx, qy, qz, qw);
                float yaw = this.mirrorYaw ? -eulerDeg[1] : eulerDeg[1];
                float pitch = eulerDeg[0];
                float roll = this.mirrorYaw ? -eulerDeg[2] : eulerDeg[2];
                if ("Head".equalsIgnoreCase(boneName)) {
                    applied += writeSmoothed("ParamAngleX", clamp(yaw, -30.0f, 30.0f));
                    applied += writeSmoothed("ParamAngleY", clamp(pitch, -30.0f, 30.0f));
                    applied += writeSmoothed("ParamAngleZ", clamp(roll, -30.0f, 30.0f));
                } else if ("UpperChest".equalsIgnoreCase(boneName) || "Chest".equalsIgnoreCase(boneName)
                        || ("spi" + "ne").equalsIgnoreCase(boneName)) {
                    applied += writeSmoothed("ParamBodyAngleX", clamp(yaw, -10.0f, 10.0f));
                    applied += writeSmoothed("ParamBodyAngleY", clamp(pitch, -10.0f, 10.0f));
                    applied += writeSmoothed("ParamBodyAngleZ", clamp(roll, -10.0f, 10.0f));
                }
            } else if ("/VMC/Ext/Blend/Val".equals(addr) && msg.arguments().size() >= 2) {
                String key = msg.stringArg(0, "").toLowerCase(Locale.ROOT);
                float val = clamp(msg.floatArg(1, 0.0f), 0.0f, 1.0f);
                applied += applyVmcBlendKey(key, val);
            } else if ("/VMC/Ext/Blend/Apply".equals(addr)) {
                applied += applyArkitSummary();
            } else if (addr.startsWith("/ARKit/") || addr.startsWith("/face/")) {
                String key = addr.substring(addr.lastIndexOf('/') + 1);
                float val = msg.floatArg(0, 0.0f);
                this.arkitCache.put(key.toLowerCase(Locale.ROOT), val);
                flushArkit = true;
            }
        }
        if (flushArkit) {
            applied += applyArkitSummary();
        }
        return applied;
    }

    public int ingestJsonFrame(String json) {
        if (json == null || json.isBlank()) {
            return 0;
        }
        JsonValue root = new JsonReader().parse(json);
        if (root == null || !root.isObject()) {
            return 0;
        }
        this.packetsReceived.incrementAndGet();
        int applied = 0;

        // MediaPipe / lightweight webcam keys
        if (root.has("headYaw")) applied += writeSmoothed("ParamAngleX", clamp(root.getFloat("headYaw"), -30.0f, 30.0f));
        if (root.has("headPitch")) applied += writeSmoothed("ParamAngleY", clamp(root.getFloat("headPitch"), -30.0f, 30.0f));
        if (root.has("headRoll")) applied += writeSmoothed("ParamAngleZ", clamp(root.getFloat("headRoll"), -30.0f, 30.0f));
        if (root.has("eyeOpenL")) applied += writeSmoothed("ParamEyeLOpen", clamp(root.getFloat("eyeOpenL"), 0.0f, 1.0f));
        if (root.has("eyeOpenR")) applied += writeSmoothed("ParamEyeROpen", clamp(root.getFloat("eyeOpenR"), 0.0f, 1.0f));
        if (root.has("eyeX")) applied += writeSmoothed("ParamEyeBallX", clamp(root.getFloat("eyeX"), -1.0f, 1.0f));
        if (root.has("eyeY")) applied += writeSmoothed("ParamEyeBallY", clamp(root.getFloat("eyeY"), -1.0f, 1.0f));
        if (root.has("mouthOpen")) applied += writeSmoothed("ParamMouthOpenY", clamp(root.getFloat("mouthOpen"), 0.0f, 1.0f));
        if (root.has("mouthForm")) applied += writeSmoothed("ParamMouthForm", clamp(root.getFloat("mouthForm"), -1.0f, 1.0f));
        if (root.has("browL")) applied += writeSmoothed("ParamBrowLY", clamp(root.getFloat("browL"), -1.0f, 1.0f));
        if (root.has("browR")) applied += writeSmoothed("ParamBrowRY", clamp(root.getFloat("browR"), -1.0f, 1.0f));

        // ARKit 52 blendshape block (flat or nested under "blendshapes")
        JsonValue bs = root.has("blendshapes") ? root.get("blendshapes") : root;
        boolean touchedArkit = false;
        for (JsonValue child = bs.child; child != null; child = child.next) {
            if (child.isNumber()) {
                String k = child.name.toLowerCase(Locale.ROOT);
                if (isKnownArkitKey(k)) {
                    this.arkitCache.put(k, child.asFloat());
                    touchedArkit = true;
                }
            }
        }
        if (touchedArkit) {
            applied += applyArkitSummary();
        }
        return applied;
    }

    private int applyVmcBlendKey(String key, float val) {
        return switch (key) {
            case "blink", "blink_l", "blink_r" -> {
                float open = 1.0f - val;
                if ("blink_l".equals(key)) yield writeSmoothed("ParamEyeLOpen", open);
                if ("blink_r".equals(key)) yield writeSmoothed("ParamEyeROpen", open);
                yield writeSmoothed("ParamEyeLOpen", open) + writeSmoothed("ParamEyeROpen", open);
            }
            case "a", "aa" -> writeSmoothed("ParamMouthOpenY", val) + writeSmoothed("ParamMouthForm", 0.25f * val);
            case "i", "ih", "ee" -> writeSmoothed("ParamMouthOpenY", val * 0.4f) + writeSmoothed("ParamMouthForm", 0.65f * val);
            case "u", "ou" -> writeSmoothed("ParamMouthOpenY", val * 0.35f) + writeSmoothed("ParamMouthForm", -0.85f * val);
            case "e", "oh", "o" -> writeSmoothed("ParamMouthOpenY", val * 0.65f) + writeSmoothed("ParamMouthForm", -0.45f * val);
            case "joy", "happy", "fun" -> writeSmoothed("ParamMouthForm", val);
            case "angry", "sorrow" -> writeSmoothed("ParamBrowLY", -val) + writeSmoothed("ParamBrowRY", -val);
            default -> {
                this.arkitCache.put(key, val);
                yield 0;
            }
        };
    }

    private int applyArkitSummary() {
        int applied = 0;
        if (this.arkitCache.containsKey("eyeblinkleft")) {
            applied += writeSmoothed("ParamEyeLOpen", clamp(1.0f - arkit("eyeblinkleft"), 0.0f, 1.0f));
        }
        if (this.arkitCache.containsKey("eyeblinkright")) {
            applied += writeSmoothed("ParamEyeROpen", clamp(1.0f - arkit("eyeblinkright"), 0.0f, 1.0f));
        }
        if (this.arkitCache.containsKey("eyelookoutleft") || this.arkitCache.containsKey("eyelookinleft")
                || this.arkitCache.containsKey("eyelookoutright") || this.arkitCache.containsKey("eyelookinright")) {
            float eyeX = (arkit("eyelookoutright") + arkit("eyelookinleft")) - (arkit("eyelookoutleft") + arkit("eyelookinright"));
            applied += writeSmoothed("ParamEyeBallX", clamp(eyeX * 0.5f, -1.0f, 1.0f));
        }
        if (this.arkitCache.containsKey("eyelookupleft") || this.arkitCache.containsKey("eyelookdownleft")) {
            float eyeY = (arkit("eyelookupleft") + arkit("eyelookupright")) - (arkit("eyelookdownleft") + arkit("eyelookdownright"));
            applied += writeSmoothed("ParamEyeBallY", clamp(eyeY * 0.5f, -1.0f, 1.0f));
        }
        if (this.arkitCache.containsKey("jawopen")) {
            applied += writeSmoothed("ParamMouthOpenY", clamp(arkit("jawopen"), 0.0f, 1.0f));
        }
        if (this.arkitCache.containsKey("mouthsmileleft") || this.arkitCache.containsKey("mouthsmileright")
                || this.arkitCache.containsKey("mouthpucker") || this.arkitCache.containsKey("mouthfunnel")) {
            float smile = 0.5f * (arkit("mouthsmileleft") + arkit("mouthsmileright"));
            float pucker = Math.max(arkit("mouthpucker"), arkit("mouthfunnel"));
            applied += writeSmoothed("ParamMouthForm", clamp(smile - pucker, -1.0f, 1.0f));
        }
        if (this.arkitCache.containsKey("browinnerup") || this.arkitCache.containsKey("browdownleft")) {
            applied += writeSmoothed("ParamBrowLY", clamp(arkit("browinnerup") + arkit("browouterupleft") - arkit("browdownleft"), -1.0f, 1.0f));
        }
        if (this.arkitCache.containsKey("browinnerup") || this.arkitCache.containsKey("browdownright")) {
            applied += writeSmoothed("ParamBrowRY", clamp(arkit("browinnerup") + arkit("browouterupright") - arkit("browdownright"), -1.0f, 1.0f));
        }
        return applied;
    }

    private float arkit(String key) {
        return this.arkitCache.getOrDefault(key, 0.0f);
    }

    private int writeSmoothed(String paramId, float target) {
        if (PuppetRigManager.getParameter(paramId) == null) {
            return 0;
        }
        float alpha = clamp(this.smoothingAlpha, 0.05f, 1.0f);
        float prev = this.smoothedState.getOrDefault(paramId, target);
        float next = prev + (target - prev) * alpha;
        if (Math.abs(next) < this.deadzone) {
            next = 0.0f;
        }
        this.smoothedState.put(paramId, next);
        PuppetRigManager.setParameterValue(paramId, next);
        return 1;
    }

    private static boolean isKnownArkitKey(String k) {
        return k.startsWith("eyeblink") || k.startsWith("eyelook") || k.startsWith("eyewide")
                || k.startsWith("eyesquint") || k.startsWith("jaw") || k.startsWith("mouth")
                || k.startsWith("brow") || k.startsWith("cheek") || k.startsWith("nose")
                || "tongueout".equals(k);
    }

    /** Returns [pitchDeg, yawDeg, rollDeg] from unit quaternion (x, y, z, w). */
    public static float[] quaternionToEulerDeg(float qx, float qy, float qz, float qw) {
        double sinp = 2.0 * (qw * qx - qy * qz);
        double pitch = Math.abs(sinp) >= 1.0 ? Math.copySign(Math.PI / 2.0, sinp) : Math.asin(sinp);
        double siny = 2.0 * (qw * qy + qz * qx);
        double cosy = 1.0 - 2.0 * (qx * qx + qy * qy);
        double yaw = Math.atan2(siny, cosy);
        double sinr = 2.0 * (qw * qz + qx * qy);
        double cosr = 1.0 - 2.0 * (qz * qz + qx * qx);
        double roll = Math.atan2(sinr, cosr);
        return new float[] {
            (float) Math.toDegrees(pitch),
            (float) Math.toDegrees(yaw),
            (float) Math.toDegrees(roll)
        };
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, Float.isFinite(v) ? v : lo));
    }
}
