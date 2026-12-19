package com.ownProject.rigflow.editor.utils;

import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/** Recent project names are shown without the .rigflow extension (the recovered code cut 6 characters, leaving ".r"). */
public class RecentPathsTest {
    @Test
    public void projectExtensionIsStripped() {
        assertEquals("project", "Sample Character", RecentPaths.stripProjectExtension("Sample Character.rigflow"));
        assertEquals("other file", "atlas.png", RecentPaths.stripProjectExtension("atlas.png"));
        assertEquals("only the extension", "", RecentPaths.stripProjectExtension(".rigflow"));
    }
}
