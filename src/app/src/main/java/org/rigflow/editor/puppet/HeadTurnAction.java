package org.rigflow.editor.puppet;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;
import java.util.Map;

/** "Head Turn" of Puppet Studio and the command palette, for the skeleton that Puppet Studio poses. */
public final class HeadTurnAction {
    private HeadTurnAction() {
    }

    public static HeadTurnRigBuilder.Report run(HeadTurnRigBuilder.Settings settings) {
        SkeletonModel skeleton = EditorGlobals.editor.project == null || EditorGlobals.editor.project.skeletons.isEmpty()
                ? null : EditorGlobals.editor.project.skeletons.first();
        EditorGlobals.editor.cancelMode();
        HeadTurnRigBuilder.Report report = HeadTurnRigBuilder.build(skeleton, settings, Map.of());
        if (!report.ok()) {
            EditorGlobals.ui.showToast(report.error());
            return report;
        }
        EditorGlobals.actions.clearSelection(); // it may hold images that are meshes now
        EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
        EditorGlobals.ui.updateToolbar();
        String message = "Head Turn: " + report.parts().size() + " parts on bone '" + report.headBone() + "'.";
        if (report.notes().isEmpty()) {
            EditorGlobals.ui.showToast(message + " Move Head X/Y to see it.");
        } else {
            for (String note : report.notes()) EditorGlobals.logInfo("Head Turn: " + note);
            EditorGlobals.ui.showStickyToast(message + " The log says what was guessed.");
        }
        return report;
    }
}
