package com.ownProject.rigflow.test;

import java.lang.ProcessBuilder.Redirect;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Like {@link RegressHangProbe}, and b_hang first starts a child process (ping, 600 pings) of this JVM. After the timeout
 * {@link TestRunner} ends the JVM and, before that, {@link OwnedProcesses#endAll} ends the descendants: the process whose id
 * the test prints as {@code PROBE-PID <pid>} must be gone when the run is over. Its name does not end with Test, so no run
 * finds it by walking a folder: start it with {@code TestRunner <test classes> --classes <list file naming this class>}.
 */
public class RegressHangChildProbe {
    @Test(timeout = 3000)
    public void a_before() {
    }

    @Test(timeout = 3000)
    public void b_hang() throws Exception {
        ProcessBuilder builder = new ProcessBuilder("ping", "-n", "600", "127.0.0.1");
        builder.redirectOutput(Redirect.DISCARD);
        builder.redirectError(Redirect.DISCARD);
        Process child = builder.start();
        assertTrue("the child process runs", child.isAlive());
        System.out.println("PROBE-PID " + child.pid());
        System.out.flush();
        Thread.sleep(Long.MAX_VALUE);
    }

    @Test(timeout = 3000)
    public void c_after() {
    }
}
