package com.ownProject.rigflow.test;

/**
 * A class for looking at how {@link TestRunner} ends a hung test: a_before passes, b_hang does not finish within its timeout, c_after
 * must be reported as NOT_RUN. Its name does not end with Test, so no run finds it by walking a folder: start it with
 * {@code TestRunner <test classes> --classes <list file naming this class>}.
 */
public class RegressHangProbe {
    @Test(timeout = 3000)
    public void a_before() {
    }

    @Test(timeout = 3000)
    public void b_hang() throws Exception {
        Thread.sleep(Long.MAX_VALUE);
    }

    @Test(timeout = 3000)
    public void c_after() {
    }
}
