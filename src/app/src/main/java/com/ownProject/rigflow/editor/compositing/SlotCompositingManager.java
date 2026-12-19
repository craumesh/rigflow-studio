package com.ownProject.rigflow.editor.compositing;

import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;
import com.ownProject.rigflow.editor.runtime.attachment.RegionAttachment;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe Kryo-safe sidecar registry storing per-slot {@link SlotCompositingProfile}s
 * (multi-source masks, inverted masks, extended blend modes, and emissive/normal maps).
 */
public final class SlotCompositingManager {
    private static final Map<String, SlotCompositingProfile> PROFILES = new LinkedHashMap<>();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private SlotCompositingManager() {
    }

    private static String key(String skeletonName, String slotName) {
        return (skeletonName == null ? "" : skeletonName) + "\u0000" + slotName;
    }

    public static synchronized void setProfile(SlotCompositingProfile profile) {
        Objects.requireNonNull(profile, "profile must not be null");
        PROFILES.put(key(profile.skeletonName(), profile.slotName()), profile);
        notifyListeners();
    }

    public static synchronized SlotCompositingProfile getProfile(String skeletonName, String slotName) {
        if (slotName == null) {
            return null;
        }
        SlotCompositingProfile exact = PROFILES.get(key(skeletonName, slotName));
        if (exact != null) {
            return exact;
        }
        return PROFILES.get(key("", slotName));
    }

    public static synchronized boolean removeProfile(String skeletonName, String slotName) {
        SlotCompositingProfile removed = PROFILES.remove(key(skeletonName, slotName));
        if (removed != null) {
            notifyListeners();
            return true;
        }
        return false;
    }

    public static synchronized boolean isEmpty() {
        return PROFILES.isEmpty();
    }

    public static synchronized List<SlotCompositingProfile> all() {
        return new ArrayList<>(PROFILES.values());
    }

    public static synchronized List<SlotCompositingProfile> forSkeleton(String skeletonName) {
        String sk = skeletonName == null ? "" : skeletonName;
        List<SlotCompositingProfile> out = new ArrayList<>();
        for (SlotCompositingProfile p : PROFILES.values()) {
            if (p.skeletonName().isEmpty() || p.skeletonName().equals(sk)) {
                out.add(p);
            }
        }
        return out;
    }

    public static synchronized void clear() {
        PROFILES.clear();
        notifyListeners();
    }

    /**
     * Resolves active drawable mask slots referenced by {@code profile.maskSourceSlots()}
     * inside the given runtime {@link Skeleton}.
     */
    public static List<Slot> resolveMaskSlots(Skeleton skeleton, SlotCompositingProfile profile) {
        List<Slot> result = new ArrayList<>();
        if (skeleton == null || profile == null || !profile.hasMask()) {
            return result;
        }
        for (String maskName : profile.maskSourceSlots()) {
            if (maskName == null || maskName.isBlank()) {
                continue;
            }
            Slot maskSlot = skeleton.findSlot(maskName);
            if (maskSlot == null || maskSlot.color.a <= 0.0f) {
                continue;
            }
            if (maskSlot.attachment instanceof RegionAttachment || maskSlot.attachment instanceof MeshAttachment) {
                result.add(maskSlot);
            }
        }
        return result;
    }

    public static synchronized String exportJson() {
        return SlotCompositingProfile.toJsonArray(all());
    }

    public static synchronized int importJson(String json) {
        List<SlotCompositingProfile> parsed = SlotCompositingProfile.fromJsonArray(json);
        int count = 0;
        for (SlotCompositingProfile p : parsed) {
            if (!p.slotName().isBlank()) {
                PROFILES.put(key(p.skeletonName(), p.slotName()), p);
                count++;
            }
        }
        if (count > 0) {
            notifyListeners();
        }
        return count;
    }

    public static synchronized void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static synchronized void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        List<Runnable> snapshot;
        synchronized (SlotCompositingManager.class) {
            snapshot = new ArrayList<>(LISTENERS);
        }
        for (Runnable r : snapshot) {
            r.run();
        }
    }
}
