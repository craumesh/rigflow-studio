package com.ownProject.rigflow.editor.ui.inspector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Central registry for extensible sections rendered in {@link InspectorPanel}.
 */
public final class InspectorSectionRegistry {
    private static final List<InspectorSection> SECTIONS = new ArrayList<>();

    private InspectorSectionRegistry() {
    }

    public static synchronized void register(InspectorSection section) {
        Objects.requireNonNull(section, "section");
        SECTIONS.removeIf(existing -> existing.id().equals(section.id()));
        SECTIONS.add(section);
        Collections.sort(SECTIONS);
    }

    public static synchronized boolean unregister(String id) {
        if (id == null) {
            return false;
        }
        return SECTIONS.removeIf(existing -> existing.id().equals(id));
    }

    public static synchronized List<InspectorSection> matchingSections(Object selection) {
        if (SECTIONS.isEmpty()) {
            return Collections.emptyList();
        }
        List<InspectorSection> matches = new ArrayList<>(SECTIONS.size());
        for (InspectorSection section : SECTIONS) {
            if (section.appliesTo().test(selection)) {
                matches.add(section);
            }
        }
        return Collections.unmodifiableList(matches);
    }

    public static synchronized List<InspectorSection> allSections() {
        return Collections.unmodifiableList(new ArrayList<>(SECTIONS));
    }

    public static synchronized void clear() {
        SECTIONS.clear();
    }
}
