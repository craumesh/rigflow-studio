package com.ownProject.rigflow.editor.app;

public final class SemanticVersion implements Comparable<SemanticVersion> {
    private String text;
    private int major;
    private int minor;
    private int patch;
    private int beta;

    public SemanticVersion(String version) {
        if (version == null) {
            this.text = "<unknown>";
            return;
        }
        this.text = version;
        this.beta = version.contains("-beta") ? 1 : 0;
        if (this.beta != 0) {
            version = version.replace("-beta", "");
        }
        int firstDot = version.indexOf('.');
        int lastDot = version.lastIndexOf('.');
        if (firstDot == -1) {
            return;
        }
        if (firstDot == lastDot) {
            return;
        }
        try {
            this.major = Integer.parseInt(version.substring(0, firstDot));
            this.minor = Integer.parseInt(version.substring(firstDot + 1, lastDot));
            this.patch = Integer.parseInt(version.substring(lastDot + 1));
        }
        catch (NumberFormatException e) {
            this.major = 0;
            this.minor = 0;
            this.patch = 0;
        }
    }

    public int compareTo(SemanticVersion other) {
        int diff = this.major - other.major;
        if (diff != 0) {
            return diff;
        }
        diff = this.minor - other.minor;
        if (diff != 0) {
            return diff;
        }
        diff = this.patch - other.patch;
        if (diff != 0) {
            return diff;
        }
        return this.beta - other.beta;
    }

    public String toString() {
        return this.text;
    }
}

