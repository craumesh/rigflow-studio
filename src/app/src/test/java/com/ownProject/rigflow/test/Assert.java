package com.ownProject.rigflow.test;

/** Minimal assertions for the RigFlow tests (no test library is bundled). */
public final class Assert {
    private Assert() {
    }

    public static void fail(String message) {
        throw new AssertionError(message);
    }

    public static void assertTrue(String message, boolean condition) {
        if (!condition) fail(message);
    }

    public static void assertFalse(String message, boolean condition) {
        if (condition) fail(message);
    }

    public static void assertEquals(String message, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) fail(message + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static void assertEquals(String message, long expected, long actual) {
        if (expected != actual) fail(message + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static void assertNotNull(String message, Object value) {
        if (value == null) fail(message + ": was null");
    }

    public static void assertNull(String message, Object value) {
        if (value != null) fail(message + ": expected null but was <" + value + ">");
    }

    public static void assertSame(String message, Object expected, Object actual) {
        if (expected != actual) fail(message + ": expected the same object <" + expected + "> but was <" + actual + ">");
    }

    public interface Block {
        void run() throws Throwable;
    }

    /** Asserts that the block throws an exception of the given type (or a subclass) and returns it. */
    public static <T extends Throwable> T assertThrows(String message, Class<T> type, Block block) {
        try {
            block.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) return type.cast(t);
            AssertionError e = new AssertionError(message + ": expected " + type.getName() + " but got " + t);
            e.initCause(t);
            throw e;
        }
        throw new AssertionError(message + ": expected " + type.getName() + " but nothing was thrown");
    }
}
