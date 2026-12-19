package com.ownProject.rigflow.editor.ui.studio;

import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;

/**
 * Immutable Java 25 event hierarchy for decoupled communication across RigFlow Studio panels.
 */
public sealed interface StudioEvent permits
        StudioEvent.SelectionChanged,
        StudioEvent.TransformUpdated,
        StudioEvent.ModeChanged,
        StudioEvent.LayoutPresetApplied,
        StudioEvent.KeySelectionChanged {

    record SelectionChanged(Object primaryItem, int selectionCount, TreePropertyContainer activePanel) implements StudioEvent {}

    record TransformUpdated(String source) implements StudioEvent {}

    record ModeChanged(boolean animateMode) implements StudioEvent {}

    record LayoutPresetApplied(WorkspaceLayoutPreset preset) implements StudioEvent {}

    record KeySelectionChanged(int keyCount, CurveType curveType, float cx1, float cy1, float cx2, float cy2) implements StudioEvent {}
}
