package com.ownProject.rigflow.editor.model;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * RigFlow v2.0 domain-namespaced serialization schema annotation for model fields.
 *
 * ID ranges:
 *   1000..1999  Identity, hierarchy, visibility, flags, metadata
 *   2000..2999  Setup pose, static geometry, constraint setup
 *   3000..3999  Animate pose, runtime channel state, timeline keyframes
 *   4000..4999  Collections and model relations
 *   5000..5999  Project, export, packer, and editor settings
 *   9000..9999  Deprecated legacy migration fields
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ModelField {
    int id();
    String group() default "";
}
