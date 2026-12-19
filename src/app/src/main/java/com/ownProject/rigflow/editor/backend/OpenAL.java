package com.ownProject.rigflow.editor.backend;

import java.nio.IntBuffer;
import java.util.List;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.ALUtil;

/**
 * OpenAL device and context management on LWJGL 3, with the same behavior as LWJGL 2's
 * {@code org.lwjgl.openal.AL} that the editor was written against: one device and one context
 * at a time, made current for the whole process so AL calls work from any thread.
 */
public final class OpenAL {
    private static boolean libraryLoaded;
    private static long device;
    private static long context;

    private OpenAL() {
    }

    /** Loads the OpenAL library (OpenAL Soft, bundled with LWJGL). Throws when it cannot be loaded. */
    public static synchronized void loadLibrary() {
        if (!libraryLoaded) {
            // Loading the ALC class already loads the library unless Configuration.OPENAL_EXPLICIT_INIT is set.
            if (ALC.getFunctionProvider() == null) {
                ALC.create();
            }
            libraryLoaded = true;
        }
    }

    /** Opens the default device with LWJGL 2's defaults (44100 Hz, 60 Hz refresh, not synchronized). */
    public static void create() {
        create(null, 44100, 60, false);
    }

    /**
     * Opens a device and makes a new context current.
     *
     * @param deviceName device to open, or null for the default device
     * @throws IllegalStateException if a context already exists or the device/context cannot be created
     */
    public static synchronized void create(String deviceName, int frequency, int refresh, boolean synchronize) {
        if (context != 0) {
            throw new IllegalStateException("Only one OpenAL context may be instantiated at any one time.");
        }
        loadLibrary();
        long newDevice = ALC10.alcOpenDevice(deviceName);
        if (newDevice == 0) {
            throw new IllegalStateException("Could not open ALC device" + (deviceName == null ? "" : ": " + deviceName));
        }
        IntBuffer attributes = BufferUtils.createIntBuffer(7);
        attributes.put(ALC10.ALC_FREQUENCY).put(frequency)
            .put(ALC10.ALC_REFRESH).put(refresh)
            .put(ALC10.ALC_SYNC).put(synchronize ? ALC10.ALC_TRUE : ALC10.ALC_FALSE)
            .put(0).flip();
        long newContext = ALC10.alcCreateContext(newDevice, attributes);
        if (newContext == 0 || !ALC10.alcMakeContextCurrent(newContext)) {
            if (newContext != 0) {
                ALC10.alcDestroyContext(newContext);
            }
            ALC10.alcCloseDevice(newDevice);
            throw new IllegalStateException("Could not create OpenAL context.");
        }
        ALCCapabilities deviceCapabilities = ALC.createCapabilities(newDevice);
        AL.createCapabilities(deviceCapabilities);
        device = newDevice;
        context = newContext;
    }

    public static synchronized void destroy() {
        if (context == 0) {
            return;
        }
        ALC10.alcMakeContextCurrent(0L);
        AL.setCurrentProcess(null);
        ALC10.alcDestroyContext(context);
        ALC10.alcCloseDevice(device);
        context = 0;
        device = 0;
    }

    public static synchronized boolean isCreated() {
        return context != 0;
    }

    /** The open device handle, or 0 when no context exists. */
    public static synchronized long getDevice() {
        return device;
    }

    /**
     * Same as LWJGL 2's {@code ALC10.alcGetString(null, token)}: list tokens (device specifiers) are
     * returned as one string with the entries separated by '\0'. Works before a device is opened.
     */
    public static synchronized String getString(int token) {
        loadLibrary();
        // Only the device-list tokens are double-null-terminated lists.
        boolean isList = token == ALC10.ALC_DEVICE_SPECIFIER || token == 0x1013 /* ALC_ALL_DEVICES_SPECIFIER */
            || token == 0x310 /* ALC_CAPTURE_DEVICE_SPECIFIER */;
        List<String> list = isList ? ALUtil.getStringList(0L, token) : null;
        if (list == null) {
            return ALC10.alcGetString(0L, token);
        }
        StringBuilder joined = new StringBuilder();
        for (String entry : list) {
            if (joined.length() > 0) {
                joined.append('\0');
            }
            joined.append(entry);
        }
        return joined.toString();
    }

    public static synchronized boolean isExtensionPresent(String extension) {
        loadLibrary();
        return ALC10.alcIsExtensionPresent(0L, extension);
    }
}
