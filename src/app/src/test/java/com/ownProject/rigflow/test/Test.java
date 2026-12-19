package com.ownProject.rigflow.test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a public no-argument method of a {@code *Test} class as a test (run by {@link TestRunner}). Uses only the JDK, as
 * Regress, TestRunner and OwnedProcesses do: build.sh compiles Regress alone, without the jars, before it builds.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Test {
    /** Milliseconds before the test is reported as hung. */
    long timeout() default 20000L;
}
