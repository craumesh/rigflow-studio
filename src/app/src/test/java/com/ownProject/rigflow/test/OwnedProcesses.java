package com.ownProject.rigflow.test;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.TimeUnit;

/**
 * The processes a test JVM leaves behind, ended by {@link TestRunner} just before the JVM ends: its descendants, and
 * the processes whose executable is under a folder a test registered as its own. A program started with
 * {@code cmd /c start} (RigFlow.bat starts the editor that way) is no longer in the process tree once cmd ends, so
 * the folder it runs from is what marks it as the test's. Only folders this JVM made are registered, so a program
 * of the user or of another test run elsewhere in %TEMP% is never ended. With {@code -Drigflow.test.ownedTmp=true}
 * (a regression unit, whose java.io.tmpdir is its own) the whole java.io.tmpdir counts as registered.
 * <p>
 * Uses only the JDK, as Regress, TestRunner, OwnedProcesses and Test do: build.sh compiles Regress alone, without the
 * jars, to check the arguments of ./build.sh regress before it builds.
 */
public final class OwnedProcesses {
    /** How long the ended processes get to go away before the ones still there are reported. */
    private static final long END_WAIT_MS = 5000;
    private static final Set<String> FOLDERS = new CopyOnWriteArraySet<>();

    private OwnedProcesses() {
    }

    /** Marks a folder this JVM made: a process running an executable under it is ended when the JVM ends. */
    public static void registerFolder(File folder) {
        FOLDERS.add(key(folder.toPath()));
    }

    /**
     * Ends the descendants of this JVM (except a console host) and the processes running an executable under a
     * registered folder, waits up to {@link #END_WAIT_MS} for them, and reports what it ended and what is still
     * there. Prints nothing when there is nothing to end.
     */
    public static void endAll(PrintStream out) {
        if (Boolean.getBoolean("rigflow.test.ownedTmp")) {
            registerFolder(new File(System.getProperty("java.io.tmpdir")));
        }
        long self = ProcessHandle.current().pid();
        Map<Long, ProcessHandle> targets = new LinkedHashMap<>();
        ProcessHandle.current().descendants().forEach(p -> {
            if (!executableName(p).equals("conhost.exe")) targets.put(p.pid(), p);
        });
        if (!FOLDERS.isEmpty()) {
            ProcessHandle.allProcesses().forEach(p -> {
                if (p.pid() != self && underRegisteredFolder(p)) targets.put(p.pid(), p);
            });
        }
        end(targets, "process(es) left by the tests", out);
    }

    /**
     * Ends every process whose executable is under folder (a regression unit's folder) and, when root is given (a unit
     * that went past its limit), that process and its descendants; waits up to {@link #END_WAIT_MS} and reports them.
     * Prints nothing when there is nothing to end.
     */
    public static void endUnit(ProcessHandle root, File folder, PrintStream out) {
        String key = key(folder.toPath());
        Map<Long, ProcessHandle> targets = new LinkedHashMap<>();
        if (root != null) {
            root.descendants().forEach(p -> targets.put(p.pid(), p));
            if (root.isAlive()) targets.put(root.pid(), root);
        }
        long self = ProcessHandle.current().pid();
        ProcessHandle.allProcesses().forEach(p -> {
            String command = commandKey(p);
            if (p.pid() != self && command != null && command.startsWith(key)) targets.put(p.pid(), p);
        });
        end(targets, "process(es) of " + folder.getName(), out);
    }

    private static void end(Map<Long, ProcessHandle> targets, String what, PrintStream out) {
        if (targets.isEmpty()) return;
        List<String> ended = new ArrayList<>();
        for (ProcessHandle p : targets.values()) {
            ended.add(p.pid() + " " + p.info().command().orElse("?"));
            p.destroyForcibly();
        }
        out.println("ended " + ended.size() + " " + what + ":");
        for (String line : ended) out.println("  " + line);
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(END_WAIT_MS);
        List<String> left = new ArrayList<>();
        for (ProcessHandle p : targets.values()) {
            long rest = deadline - System.nanoTime();
            try {
                if (rest > 0) p.onExit().get(rest, TimeUnit.NANOSECONDS);
            } catch (Exception notYet) {
                // reported below if it is still there
            }
            if (p.isAlive()) left.add(p.pid() + " " + p.info().command().orElse("?"));
        }
        for (String line : left) out.println("  still running after " + END_WAIT_MS + " ms: " + line);
    }

    private static String executableName(ProcessHandle p) {
        String command = p.info().command().orElse("");
        return command.substring(Math.max(command.lastIndexOf('\\'), command.lastIndexOf('/')) + 1).toLowerCase(Locale.ROOT);
    }

    /** The key of the process's executable, or null when the system does not say it or it is not a path. */
    private static String commandKey(ProcessHandle p) {
        String command = p.info().command().orElse(null);
        if (command == null) return null;
        try {
            return key(Paths.get(command));
        } catch (java.nio.file.InvalidPathException notAPath) {
            return null; // not a file under any folder
        }
    }

    private static boolean underRegisteredFolder(ProcessHandle p) {
        String path = commandKey(p);
        if (path == null) return false;
        for (String folder : FOLDERS) {
            if (path.startsWith(folder)) return true;
        }
        return false;
    }

    /** The real path (long names, resolved links), lower case, ending with a separator, to compare paths by prefix. */
    private static String key(Path path) {
        Path real;
        try {
            real = path.toRealPath();
        } catch (IOException | RuntimeException gone) {
            real = path.toAbsolutePath().normalize();
        }
        String s = real.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
        return s.endsWith("/") ? s : s + "/";
    }
}
