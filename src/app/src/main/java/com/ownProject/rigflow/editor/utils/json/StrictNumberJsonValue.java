package com.ownProject.rigflow.editor.utils.json;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonValue.ValueType;

public final class StrictNumberJsonValue extends JsonValue {
    public StrictNumberJsonValue(boolean value) {
        super(value);
    }

    public StrictNumberJsonValue(double value, String stringValue) {
        super(value, stringValue);
    }

    public StrictNumberJsonValue(long value, String stringValue) {
        super(value, stringValue);
    }

    public StrictNumberJsonValue(String value) {
        super(value);
    }

    public StrictNumberJsonValue(ValueType type) {
        super(type);
    }

    @Override
    public float asFloat() {
        float result = super.asFloat();
        if (Float.isNaN(result)) {
            throw new IllegalStateException("Value cannot be converted to float: " + this.asString());
        }
        return result;
    }

    @Override
    public double asDouble() {
        double result = super.asDouble();
        if (Double.isNaN(result)) {
            throw new IllegalStateException("Value cannot be converted to double: " + this.asString());
        }
        return result;
    }
}

