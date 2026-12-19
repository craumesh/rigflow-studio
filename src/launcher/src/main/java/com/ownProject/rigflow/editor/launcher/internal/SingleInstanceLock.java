package com.ownProject.rigflow.editor.launcher.internal;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;

/**
 * OS-kernel NIO FileLock + authenticated loopback TCP IPC handoff for RigFlow Launcher.
 *
 * Replaces fragile .fwd/.fwdtemp file polling with crash-safe exclusive locking and
 * instant loopback forwarding to the active RigFlow Editor instance.
 */
public final class SingleInstanceLock {
    private static final String LOCK_FILE_NAME = ".rigflow.lock";
    private static final String IPC_FILE_NAME = ".rigflow.ipc";
    private static final int CONNECT_TIMEOUT_MS = 1500;
    private static final int READ_TIMEOUT_MS = 1500;

    private static FileChannel lockChannel;
    private static FileLock fileLock;

    private SingleInstanceLock() {
    }

    public static synchronized void acquire(String projectPath) {
        if (lockChannel != null) {
            return;
        }
        File lockFile = LauncherPlatform.getDataFile(LOCK_FILE_NAME, true);
        try {
            lockChannel = FileChannel.open(
                lockFile.toPath(),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE
            );
            try {
                fileLock = lockChannel.tryLock();
            } catch (OverlappingFileLockException ignored) {
                fileLock = null;
            }
            if (fileLock == null) {
                release();
                if (projectPath != null && forwardOverLoopbackIpc(projectPath)) {
                    System.out.println("Forwarded to running RigFlow instance.");
                    Runtime.getRuntime().halt(0);
                }
            }
        } catch (Throwable throwable) {
            System.out.println("WARNING: Unable to acquire single-instance lock: " + throwable.getMessage());
            release();
        }
    }

    public static boolean forwardOverLoopbackIpc(String projectPath) {
        File ipcFile = LauncherPlatform.getDataFile(IPC_FILE_NAME, false);
        if (!ipcFile.isFile()) {
            return false;
        }
        try {
            List<String> lines = Files.readAllLines(ipcFile.toPath(), StandardCharsets.UTF_8);
            if (lines.size() < 2) {
                return false;
            }
            int port = Integer.parseInt(lines.get(0).trim());
            String token = lines.get(1).trim();
            if (port <= 0 || port > 65535 || token.isEmpty()) {
                return false;
            }
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), CONNECT_TIMEOUT_MS);
                socket.setSoTimeout(READ_TIMEOUT_MS);
                PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out.println(token + "\t" + projectPath);
                String reply = in.readLine();
                return "OK".equals(reply);
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static synchronized void release() {
        try {
            if (fileLock != null) {
                fileLock.release();
            }
        } catch (Throwable throwable) {
            System.out.println("Unable to release single-instance lock: " + throwable.getMessage());
        }
        try {
            if (lockChannel != null) {
                lockChannel.close();
            }
        } catch (Throwable throwable) {
            System.out.println("Unable to close single-instance lock channel: " + throwable.getMessage());
        }
        fileLock = null;
        lockChannel = null;
    }
}
