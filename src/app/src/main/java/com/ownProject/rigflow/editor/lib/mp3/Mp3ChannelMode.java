package com.ownProject.rigflow.editor.lib.mp3;

public enum Mp3ChannelMode {
    STEREO(0),
    JOINT_STEREO(1),
    DUAL_CHANNEL(2),
    MONO(3),
    NOT_SET(-1);

    public int modeId;

    private Mp3ChannelMode(int id) {
        this.modeId = id;
    }

}

