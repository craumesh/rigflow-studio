package org.rigflow.editor.dopesheet;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.model.AnimationKey;
import org.rigflow.editor.model.TimelineModel;

final class TimelineKeysBackup {
    TimelineModel timeline;
    Array<AnimationKey> keys = new Array<>();
    Array<AnimationKey> originalKeys = new Array<>();
}

