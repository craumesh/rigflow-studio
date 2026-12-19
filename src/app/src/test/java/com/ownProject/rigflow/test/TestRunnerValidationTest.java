package com.ownProject.rigflow.test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.ownProject.rigflow.test.Assert.*;

/** Verifies {@link TestRunner} detects invalid {@code @Test} signatures instead of silently skipping them. */
public class TestRunnerValidationTest {
    private static class InvalidFixture {
        @Test
        void packagePrivateTest() {
        }

        @Test
        private void privateTest() {
        }

        @Test
        public static void staticTest() {
        }

        @Test
        public void parameterizedTest(int value) {
        }

        @Test
        public void validTest() {
        }
    }

    @Test
    public void detectsInvalidTestSignaturesAndKeepsValidOnes() throws Exception {
        List<String> invalid = TestRunner.invalidTestMethods(InvalidFixture.class);
        assertEquals("four invalid @Test methods detected: " + invalid, 4, invalid.size());
        String joined = String.join("\n", invalid);
        for (String name : Arrays.asList("packagePrivateTest", "privateTest", "staticTest", "parameterizedTest")) {
            assertTrue("expected " + name + " in " + joined, joined.contains("InvalidFixture." + name));
        }
        List<java.lang.reflect.Method> valid = TestRunner.testMethods(InvalidFixture.class, Collections.emptySet());
        assertEquals("only validTest is runnable", 1, valid.size());
        assertEquals("valid test method name", "validTest", valid.get(0).getName());
    }
}
