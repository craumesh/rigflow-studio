package com.ownProject.rigflow.editor.utils;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.ModelField;

public class RecentPath implements Comparable {
    @ModelField(id=5001, group="settings")
    public String path;
    @ModelField(id=5002, group="settings")
    public long time;
    @ModelField(id=5003, group="settings")
    public boolean favorite;
    public transient String resolved;
    public transient FileHandle file;
    public transient String text;
    transient int parents;

    final boolean includeParentInDisplayText() {
        if (this.parents == 5) {
            return false;
        }
        ++this.parents;
        this.text = RecentPaths.stripProjectExtension(this.file.name());
        FileHandle parentFile = this.file;
        for (int j = 0; j < this.parents; ++j) {
            parentFile = parentFile.parent();
            if (parentFile.name().length() == 0) {
                break;
            }
            this.text = parentFile.name() + (EditorGlobals.isWindows ? '\\' : '/') + this.text;
        }
        return true;
    }

    public String toString() {
        return this.resolved != null ? this.resolved : this.path;
    }

    public int compareTo(Object obj) {
        RecentPath other = (RecentPath)obj;
        long timeDiff = other.time - this.time;
        return timeDiff == 0L ? 0 : (timeDiff < 0L ? -1 : 1);
    }
}
