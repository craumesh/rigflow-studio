package com.ownProject.rigflow.editor.lib.media;

import java.util.HashMap;
import java.util.Map;

public final class MediaFormat {
    public HashMap<FormatKey, Object> properties;

    private MediaFormat(Map<FormatKey, Object> propertyMap) {
        for (Map.Entry<FormatKey, Object> entry : propertyMap.entrySet()) {
            if (entry.getKey().isAssignable(entry.getValue())) continue;
            FormatKey key = entry.getKey();
            throw new ClassCastException(entry.getValue() + " must be of type " + key.valueClass);
        }
        this.properties = new HashMap<>(propertyMap);
    }

    public MediaFormat(Object ... keyValuePairs) {
        this.properties = new HashMap<>();
        for (int j = 0; j < keyValuePairs.length; j += 2) {
            FormatKey key = (FormatKey)keyValuePairs[j];
            if (!key.isAssignable(keyValuePairs[j + 1])) {
                StringBuilder stringBuilder = new StringBuilder().append(key).append(": ").append(keyValuePairs[j + 1]).append(" must be of type ");
                throw new ClassCastException(stringBuilder.append(key.valueClass).toString());
            }
            this.properties.put(key, keyValuePairs[j + 1]);
        }
    }

    public Object get(FormatKey key) {
        return this.properties.get(key);
    }

    public Object getOrDefault(FormatKey key, Object defaultValue) {
        return this.properties.containsKey(key) ? this.properties.get(key) : defaultValue;
    }

    public boolean matches(MediaFormat other) {
        for (Map.Entry<FormatKey, Object> entry : this.properties.entrySet()) {
            if (!other.properties.containsKey(entry.getKey())) continue;
            Object value = entry.getValue();
            Object otherValue = other.properties.get(entry.getKey());
            if ((value == otherValue || value != null) && value.equals(otherValue)) continue;
            return false;
        }
        return true;
    }

    public MediaFormat append(MediaFormat other) {
        HashMap<FormatKey, Object> merged = new HashMap<>(this.properties);
        for (Map.Entry<FormatKey, Object> entry : other.properties.entrySet()) {
            if (merged.containsKey(entry.getKey())) continue;
            merged.put(entry.getKey(), entry.getValue());
        }
        return new MediaFormat(merged);
    }

    public MediaFormat removeKeys(FormatKey ... keys) {
        HashMap<FormatKey, Object> remaining = new HashMap<>(this.properties);
        for (FormatKey key : keys) {
            remaining.remove(key);
        }
        return new MediaFormat(remaining);
    }

    public String toString() {
        StringBuilder stringBuilder = new StringBuilder("Format{");
        boolean isFirst = true;
        for (Map.Entry<FormatKey, Object> entry : this.properties.entrySet()) {
            if (isFirst) {
                isFirst = false;
            } else {
                stringBuilder.append(',');
            }
            stringBuilder.append(entry.getKey().toString());
            stringBuilder.append(':');
            stringBuilder.append(entry.getValue().toString());
        }
        stringBuilder.append('}');
        return stringBuilder.toString();
    }
}

