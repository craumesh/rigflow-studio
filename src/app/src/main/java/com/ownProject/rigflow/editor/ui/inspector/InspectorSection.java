package com.ownProject.rigflow.editor.ui.inspector;

import com.badlogic.gdx.scenes.scene2d.Actor;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Immutable extension descriptor for modular cards inside the right-hand {@link InspectorPanel}.
 */
public record InspectorSection(
        String id,
        String title,
        int order,
        Predicate<Object> appliesTo,
        Function<Object, Actor> actorFactory) implements Comparable<InspectorSection> {

    public InspectorSection {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(appliesTo, "appliesTo");
        Objects.requireNonNull(actorFactory, "actorFactory");
    }

    @Override
    public int compareTo(InspectorSection other) {
        int byOrder = Integer.compare(this.order, other.order);
        return byOrder != 0 ? byOrder : this.id.compareTo(other.id);
    }
}
