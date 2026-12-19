package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.TimelineModel;

final class TimelineKeysBackup {
    TimelineModel timeline;
    Array<AnimationKey> keys = new Array<>();
    Array<AnimationKey> originalKeys = new Array<>();
}

