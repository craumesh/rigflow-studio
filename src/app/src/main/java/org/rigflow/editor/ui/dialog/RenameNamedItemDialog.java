package org.rigflow.editor.ui.dialog;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.EventModel;
import org.rigflow.editor.model.IkConstraintModel;
import org.rigflow.editor.model.NamedItem;
import org.rigflow.editor.model.PathConstraintModel;
import org.rigflow.editor.model.SelectableModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SkinModel;
import org.rigflow.editor.model.TransformConstraintModel;
import org.rigflow.editor.project.ProjectActions;
import org.rigflow.editor.puppet.RigNameLink;
import java.util.function.Consumer;

/**
 * Unified rename dialog for simple {@link SelectableModel} items without extra rename options.
 */
public final class RenameNamedItemDialog extends NameInputDialog {
    private final SelectableModel uniqueTarget;
    private final boolean disallowSlash;
    private final String reservedName;
    private final String reservedMessage;
    private final String conflictMessage;
    private final Consumer<String> applyAction;

    private RenameNamedItemDialog(
        String title,
        String message,
        NamedItem namedItem,
        SelectableModel uniqueTarget,
        boolean disallowSlash,
        String reservedName,
        String reservedMessage,
        String conflictMessage,
        Consumer<String> applyAction
    ) {
        super(title, message, namedItem);
        this.uniqueTarget = uniqueTarget;
        this.disallowSlash = disallowSlash;
        this.reservedName = reservedName;
        this.reservedMessage = reservedMessage;
        this.conflictMessage = conflictMessage;
        this.applyAction = applyAction;
    }

    public static EventModel resolveEventRenameTarget(boolean animateMode, EventModel selectedEventModel, EventModel panelEvent) {
        return animateMode && selectedEventModel != null ? selectedEventModel : panelEvent;
    }

    public static RenameNamedItemDialog forAnimation(ProjectActions actions, AnimationModel animation) {
        return new RenameNamedItemDialog(
            EditorGlobals.localize("Rename Animation"),
            EditorGlobals.localize("Enter a new name for the animation:"),
            animation,
            animation,
            true,
            null,
            null,
            EditorGlobals.localize("An animation with this name already exists.\nPlease enter a unique animation name."),
            name -> {
                animation.setItemName(name, true);
                actions.treePanel.rebuildSkeletonTree(animation.skeleton, true, true);
                EditorGlobals.ui.updateToolbar();
                EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            }
        );
    }

    public static RenameNamedItemDialog forEvent(EventModel event) {
        EventModel targetEvent = resolveEventRenameTarget(EditorGlobals.editor.animateMode, EditorGlobals.tree.selectedEventModel, event);
        return new RenameNamedItemDialog(
            EditorGlobals.localize("Rename Event"),
            EditorGlobals.localize("Enter a new name for the event:"),
            targetEvent,
            targetEvent,
            true,
            null,
            null,
            EditorGlobals.localize("An event with this name already exists.\nPlease enter a unique event name."),
            name -> {
                targetEvent.setItemName(name, true);
                if (event != targetEvent) {
                    event.name = name;
                }
                EditorGlobals.tree.rebuildSkeletonTree(targetEvent.skeleton);
                EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            }
        );
    }

    public static RenameNamedItemDialog forIkConstraint(IkConstraintModel ikConstraint) {
        return new RenameNamedItemDialog(
            EditorGlobals.localize("Rename IK Constraint"),
            EditorGlobals.localize("Enter a new name for the IK constraint:"),
            ikConstraint,
            ikConstraint,
            false,
            null,
            null,
            EditorGlobals.localize("An IK constraint with this name already exists.\nPlease enter a unique IK constraint name."),
            name -> {
                ikConstraint.name = name;
                EditorGlobals.tree.rebuildSkeletonTree(ikConstraint.skeleton, true, true);
                EditorGlobals.ui.updateToolbar();
            }
        );
    }

    public static RenameNamedItemDialog forPathConstraint(PathConstraintModel pathConstraint) {
        return new RenameNamedItemDialog(
            EditorGlobals.localize("Rename Path Constraint"),
            EditorGlobals.localize("Enter a new name for the path constraint:"),
            pathConstraint,
            pathConstraint,
            false,
            null,
            null,
            EditorGlobals.localize("A path constraint with this name already exists.\nPlease enter a unique path constraint name."),
            name -> {
                pathConstraint.name = name;
                EditorGlobals.tree.rebuildSkeletonTree(pathConstraint.skeleton, true, true);
                EditorGlobals.ui.updateToolbar();
            }
        );
    }

    public static RenameNamedItemDialog forSkeleton(SkeletonModel skeleton) {
        return new RenameNamedItemDialog(
            EditorGlobals.localize("Rename Skeleton"),
            EditorGlobals.localize("Enter a new name for the skeleton:"),
            skeleton,
            skeleton,
            false,
            null,
            null,
            EditorGlobals.localize("A skeleton with this name already exists.\nPlease enter a unique skeleton name."),
            name -> {
                String oldName = skeleton.name;
                skeleton.name = name;
                RigNameLink.follow(skeleton, oldName);
                EditorGlobals.tree.rebuildSkeletonTree(skeleton);
                EditorGlobals.ui.updateToolbar();
            }
        );
    }

    public static RenameNamedItemDialog forSkin(ProjectActions actions, SkinModel skin) {
        return new RenameNamedItemDialog(
            EditorGlobals.localize("Rename Skin"),
            EditorGlobals.localize("Enter a new name for the skin:"),
            skin,
            skin,
            true,
            "default",
            EditorGlobals.localize("The skin name \"default\" is reserved.\nPlease enter a different name."),
            EditorGlobals.localize("A skin with this name already exists.\nPlease enter a unique skin name."),
            name -> {
                skin.setItemName(name, true);
                actions.treePanel.rebuildSkeletonTree(skin.skeleton, true, true);
                EditorGlobals.ui.updateToolbar();
            }
        );
    }

    public static RenameNamedItemDialog forTransformConstraint(TransformConstraintModel constraint) {
        return new RenameNamedItemDialog(
            EditorGlobals.localize("Rename Transform Constraint"),
            EditorGlobals.localize("Enter a new name for the transform constraint:"),
            constraint,
            constraint,
            false,
            null,
            null,
            EditorGlobals.localize("A transform constraint with this name already exists.\nPlease enter a unique transform constraint name."),
            name -> {
                constraint.name = name;
                EditorGlobals.tree.rebuildSkeletonTree(constraint.skeleton, true, true);
                EditorGlobals.ui.updateToolbar();
            }
        );
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String name = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, name)) {
            return;
        }
        if (this.disallowSlash && this.containsSlash(this, name)) {
            return;
        }
        if (this.reservedName != null && name.equalsIgnoreCase(this.reservedName)) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name reserved"), this.reservedMessage, this);
            return;
        }
        if (!validateUniqueName(this, name, this.uniqueTarget, this.conflictMessage)) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        this.applyAction.accept(name);
    }
}
