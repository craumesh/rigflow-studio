package com.ownProject.rigflow.test;

import java.io.File;
import java.lang.ProcessBuilder.Redirect;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Like {@link RegressHangProbe}, and b_hang starts a process that is no descendant of this JVM, the way RigFlow.bat starts the
 * editor ({@code cmd /c start}): a copy of PING.EXE in a folder of its own under java.io.tmpdir, started by {@code cmd /c start /B}
 * and left running when cmd ends. The folder is registered with {@link OwnedProcesses#registerFolder}, so {@link
 * OwnedProcesses#endAll} ends what runs from it: the process whose id the test prints as {@code PROBE-PID <pid>} must be gone when the
 * run is over. Its name does not end with Test, so no run finds it by walking a folder: start it with
 * {@code TestRunner <test classes> --classes <list file naming this class>}.
 */
public class RegressHangDetachedProbe {
    /**
     * How long b_hang looks for the started process. cmd has ended, so the process exists, but the process list may show it a
     * moment later, and the list has no event for "a process of that folder has appeared": the test looks every FIND_STEP_MS.
     * The limit only ends the look when the process never comes (the start failed); it is then reported by an assertion.
     */
    private static final long FIND_LIMIT_MS = 5000;
    private static final long FIND_STEP_MS = 100;

    @Test(timeout = 3000)
    public void a_before() {
    }

    /** Longer than FIND_LIMIT_MS, so a process that never comes fails the assertion instead of looking like the hang. */
    @Test(timeout = 10000)
    public void b_hang() throws Exception {
        Path folder = Files.createTempDirectory("rigflow-hang-probe");
        OwnedProcesses.registerFolder(folder.toFile());
        Path ping = folder.resolve("PING.EXE");
        Files.copy(new File("C:\\Windows\\System32\\PING.EXE").toPath(), ping, StandardCopyOption.REPLACE_EXISTING);

        ProcessBuilder builder = new ProcessBuilder("cmd", "/c", "start", "", "/B", ping.toString(), "-n", "600", "127.0.0.1");
        builder.redirectOutput(Redirect.DISCARD);
        builder.redirectError(Redirect.DISCARD);
        Process cmd = builder.start();
        cmd.waitFor();

        String prefix = folder.toRealPath().toString().toLowerCase(Locale.ROOT) + File.separator;
        ProcessHandle found = null;
        long deadline = System.nanoTime() + FIND_LIMIT_MS * 1000000L;
        while (found == null) {
            List<ProcessHandle> candidates = ProcessHandle.allProcesses().filter(p -> runsFrom(p, prefix)).collect(Collectors.toList());
            if (!candidates.isEmpty()) found = candidates.get(0);
            else if (System.nanoTime() > deadline) break;
            else Thread.sleep(FIND_STEP_MS);
        }
        assertNotNull("a process runs " + ping + " (looked for " + FIND_LIMIT_MS + " ms)", found);
        assertTrue("the process " + found.pid() + " is alive", found.isAlive());
        List<Long> descendants = new ArrayList<>();
        ProcessHandle.current().descendants().forEach(p -> descendants.add(p.pid()));
        assertFalse("the process " + found.pid() + " is no descendant of this JVM (descendants: " + descendants + ")", descendants.contains(found.pid()));
        System.out.println("PROBE-PID " + found.pid());
        System.out.flush();
        Thread.sleep(Long.MAX_VALUE);
    }

    @Test(timeout = 3000)
    public void c_after() {
    }

    private static boolean runsFrom(ProcessHandle p, String lowerCasePrefix) {
        Optional<String> command = p.info().command();
        return command.isPresent() && command.get().toLowerCase(Locale.ROOT).startsWith(lowerCasePrefix);
    }
}
