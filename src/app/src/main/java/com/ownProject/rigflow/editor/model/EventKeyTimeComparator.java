package com.ownProject.rigflow.editor.model;

import java.util.Comparator;

public final class EventKeyTimeComparator implements Comparator {

    public int compare(Object first, Object second) {
        AnimationKey secondKey = (AnimationKey)second;
        AnimationKey animationKey = (AnimationKey)first;
        return animationKey.time < secondKey.time ? -1 : (animationKey.time > secondKey.time ? 1 : animationKey.eventKey.eventModel.name.compareTo(secondKey.eventKey.eventModel.name));
    }
}

