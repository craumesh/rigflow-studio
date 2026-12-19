package com.ownProject.rigflow.editor.model;

public final class EventKey extends EditorModelBase {
    @ModelField(id=3001, group="animate")
    public EventModel eventModel;
    @ModelField(id=3002, group="animate")
    public int intValue;
    @ModelField(id=3003, group="animate")
    public float floatValue;
    @ModelField(id=3004, group="animate")
    public String stringValue = "";
    @ModelField(id=3005, group="animate")
    public float volume = 1.0f;
    @ModelField(id=3006, group="animate")
    public float balance;
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public boolean legacyFlag;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public int legacyId;
    public final MutableSkeletonEvent mutableSkeletonEvent = new MutableSkeletonEvent(this);

    public EventKey() {
    }

    public EventKey(EventKey eventKey, TimelineGroupModel timelineGroupModel) {
        this.eventModel = (EventModel)timelineGroupModel.animation.skeleton.eventsRoot.findItemByPath(eventKey.eventModel.getFullPath());
        if (this.eventModel == null) {
            throw new RuntimeException("Event data not found: " + eventKey.eventModel.name);
        }
        this.intValue = eventKey.intValue;
        this.floatValue = eventKey.floatValue;
        this.stringValue = eventKey.stringValue;
        this.volume = eventKey.volume;
        this.balance = eventKey.balance;
    }

    public void update() {
        this.mutableSkeletonEvent.eventData = this.eventModel.eventData;
        int intValue = this.intValue;
        this.mutableSkeletonEvent.intValue = intValue;
        float floatValue = this.floatValue;
        this.mutableSkeletonEvent.floatValue = floatValue;
        String stringValue = this.stringValue;
        if (stringValue == null) {
            throw new IllegalArgumentException("stringValue cannot be null.");
        }
        this.mutableSkeletonEvent.text = stringValue;
        float audioValue = this.volume;
        this.mutableSkeletonEvent.volume = audioValue;
        audioValue = this.balance;
        this.mutableSkeletonEvent.balance = audioValue;
    }

    public void setEventModel(EventModel event) {
        this.eventModel = event;
        this.intValue = event.intValue;
        this.floatValue = event.floatValue;
        this.stringValue = event.stringValue;
        this.volume = event.volume;
        this.balance = event.balance;
    }

    public int hashCode() {
        int hash = 1;
        hash = hash * 31 + (this.eventModel == null ? 0 : this.eventModel.hashCode());
        hash = hash * 31 + Float.floatToIntBits(this.floatValue);
        hash = hash * 31 + this.intValue;
        hash = hash * 31 + (this.stringValue == null ? 0 : this.stringValue.hashCode());
        if (this.eventModel.hasAudioPath()) {
            hash = hash * 31 + Float.floatToIntBits(this.volume);
            hash = hash * 31 + Float.floatToIntBits(this.balance);
        }
        return hash;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null) {
            return false;
        }
        if (this.getClass() != other.getClass()) {
            return false;
        }
        EventKey eventKey = (EventKey)other;
        if (this.eventModel == null) {
            if (eventKey.eventModel != null) {
                return false;
            }
        } else if (!this.eventModel.equals(eventKey.eventModel)) {
            return false;
        }
        if (Float.floatToIntBits(this.floatValue) != Float.floatToIntBits(eventKey.floatValue)) {
            return false;
        }
        if (this.intValue != eventKey.intValue) {
            return false;
        }
        if (this.stringValue == null) {
            if (eventKey.stringValue != null) {
                return false;
            }
        } else if (!this.stringValue.equals(eventKey.stringValue)) {
            return false;
        }
        if (this.eventModel.hasAudioPath()) {
            if (Float.floatToIntBits(this.volume) != Float.floatToIntBits(eventKey.volume)) {
                return false;
            }
            if (Float.floatToIntBits(this.balance) != Float.floatToIntBits(eventKey.balance)) {
                return false;
            }
        }
        return true;
    }

    public boolean matchesEventModel(EventModel event) {
        if (this.intValue != event.intValue) {
            return false;
        }
        if (this.floatValue != event.floatValue) {
            return false;
        }
        if (!this.stringValue.equals(event.stringValue)) {
            return false;
        }
        if (this.eventModel.hasAudioPath()) {
            if (this.volume != event.volume) {
                return false;
            }
            if (this.balance != event.balance) {
                return false;
            }
        }
        return true;
    }
}

