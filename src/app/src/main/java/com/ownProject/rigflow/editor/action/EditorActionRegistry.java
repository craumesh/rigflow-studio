package com.ownProject.rigflow.editor.action;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedMap;
import com.ownProject.rigflow.editor.action.animation.AdjustKeysAction;
import com.ownProject.rigflow.editor.action.animation.AutoKeyAction;
import com.ownProject.rigflow.editor.action.animation.FirstKeyAction;
import com.ownProject.rigflow.editor.action.animation.KeyActiveAction;
import com.ownProject.rigflow.editor.action.animation.KeyAttachmentAction;
import com.ownProject.rigflow.editor.action.animation.KeyColorAction;
import com.ownProject.rigflow.editor.action.animation.KeyDopesheetAction;
import com.ownProject.rigflow.editor.action.animation.KeyEditedAction;
import com.ownProject.rigflow.editor.action.animation.KeyRotationAction;
import com.ownProject.rigflow.editor.action.animation.KeyScaleAction;
import com.ownProject.rigflow.editor.action.animation.KeySelectedAction;
import com.ownProject.rigflow.editor.action.animation.KeyShearAction;
import com.ownProject.rigflow.editor.action.animation.KeyShiftAction;
import com.ownProject.rigflow.editor.action.animation.KeyTranslationAction;
import com.ownProject.rigflow.editor.action.animation.LastKeyAction;
import com.ownProject.rigflow.editor.action.animation.LoopEndAction;
import com.ownProject.rigflow.editor.action.animation.LoopStartAction;
import com.ownProject.rigflow.editor.action.animation.NextAnimationAction;
import com.ownProject.rigflow.editor.action.animation.NextFrameAction;
import com.ownProject.rigflow.editor.action.animation.NextKeyAction;
import com.ownProject.rigflow.editor.action.animation.NextSkinAction;
import com.ownProject.rigflow.editor.action.animation.NextTenFramesAction;
import com.ownProject.rigflow.editor.action.animation.OffsetKeysAction;
import com.ownProject.rigflow.editor.action.animation.PlayBackwardAction;
import com.ownProject.rigflow.editor.action.animation.PlayForwardAction;
import com.ownProject.rigflow.editor.action.animation.PreviousAnimationAction;
import com.ownProject.rigflow.editor.action.animation.PreviousFrame10Action;
import com.ownProject.rigflow.editor.action.animation.PreviousFrameAction;
import com.ownProject.rigflow.editor.action.animation.PreviousKeyAction;
import com.ownProject.rigflow.editor.action.animation.PreviousSkinAction;
import com.ownProject.rigflow.editor.action.animation.RepeatAction;
import com.ownProject.rigflow.editor.action.animation.SetLoopEndAction;
import com.ownProject.rigflow.editor.action.animation.SetLoopStartAction;
import com.ownProject.rigflow.editor.action.animation.SetupAnimateModeAction;
import com.ownProject.rigflow.editor.action.animation.Speed100Action;
import com.ownProject.rigflow.editor.action.animation.SpeedFasterAction;
import com.ownProject.rigflow.editor.action.animation.SpeedSlowerAction;
import com.ownProject.rigflow.editor.action.animation.SteppedAction;
import com.ownProject.rigflow.editor.action.animation.StopAction;
import com.ownProject.rigflow.editor.action.edit.CopyAction;
import com.ownProject.rigflow.editor.action.edit.CutAction;
import com.ownProject.rigflow.editor.action.edit.DeleteAction;
import com.ownProject.rigflow.editor.action.edit.DuplicateAction;
import com.ownProject.rigflow.editor.action.edit.ExportAction;
import com.ownProject.rigflow.editor.action.edit.ImportDataAction;
import com.ownProject.rigflow.editor.action.edit.ImportProjectAction;
import com.ownProject.rigflow.editor.action.edit.NewAnimationAction;
import com.ownProject.rigflow.editor.action.edit.NewBoneAction;
import com.ownProject.rigflow.editor.action.edit.NewBoundingBoxAction;
import com.ownProject.rigflow.editor.action.edit.NewClippingAction;
import com.ownProject.rigflow.editor.action.edit.NewEventAction;
import com.ownProject.rigflow.editor.action.edit.NewFolderAction;
import com.ownProject.rigflow.editor.action.edit.NewIKConstraintAction;
import com.ownProject.rigflow.editor.action.edit.NewPathAction;
import com.ownProject.rigflow.editor.action.edit.NewPathConstraintAction;
import com.ownProject.rigflow.editor.action.edit.NewProjectAction;
import com.ownProject.rigflow.editor.action.edit.NewSkeletonAction;
import com.ownProject.rigflow.editor.action.edit.NewSkinAction;
import com.ownProject.rigflow.editor.action.edit.NewSkinPlaceholderAction;
import com.ownProject.rigflow.editor.action.edit.NewSlotAction;
import com.ownProject.rigflow.editor.action.edit.NewTransformConstraintAction;
import com.ownProject.rigflow.editor.action.edit.OpenProjectAction;
import com.ownProject.rigflow.editor.action.edit.OpenProjectBrowseAction;
import com.ownProject.rigflow.editor.action.edit.PasteAction;
import com.ownProject.rigflow.editor.action.edit.RedoAction;
import com.ownProject.rigflow.editor.action.edit.RenameAction;
import com.ownProject.rigflow.editor.action.edit.RepeatLastExportAction;
import com.ownProject.rigflow.editor.action.edit.RepeatLastTexturePackerAction;
import com.ownProject.rigflow.editor.action.edit.ReplaceAction;
import com.ownProject.rigflow.editor.action.edit.SaveProjectAction;
import com.ownProject.rigflow.editor.action.edit.SaveProjectAsAction;
import com.ownProject.rigflow.editor.action.edit.SetParentAction;
import com.ownProject.rigflow.editor.action.edit.TextureUnpackerAction;
import com.ownProject.rigflow.editor.action.edit.UndoAction;
import com.ownProject.rigflow.editor.action.selection.AddSelectionAction;
import com.ownProject.rigflow.editor.action.selection.ChildAction;
import com.ownProject.rigflow.editor.action.selection.ChildBoneAction;
import com.ownProject.rigflow.editor.action.selection.CurrentAction;
import com.ownProject.rigflow.editor.action.selection.DeselectAction;
import com.ownProject.rigflow.editor.action.selection.HideSelectionAction;
import com.ownProject.rigflow.editor.action.selection.NextSelectionAction;
import com.ownProject.rigflow.editor.action.selection.NextSiblingAction;
import com.ownProject.rigflow.editor.action.selection.NextSiblingBoneAction;
import com.ownProject.rigflow.editor.action.selection.ParentAction;
import com.ownProject.rigflow.editor.action.selection.ParentBoneAction;
import com.ownProject.rigflow.editor.action.selection.PreviousSelectionAction;
import com.ownProject.rigflow.editor.action.selection.PreviousSiblingAction;
import com.ownProject.rigflow.editor.action.selection.PreviousSiblingBoneAction;
import com.ownProject.rigflow.editor.action.selection.SearchAction;
import com.ownProject.rigflow.editor.action.selection.SearchClearAction;
import com.ownProject.rigflow.editor.action.selection.SearchNextAction;
import com.ownProject.rigflow.editor.action.selection.SearchPreviousAction;
import com.ownProject.rigflow.editor.action.selection.SearchSelectAllAction;
import com.ownProject.rigflow.editor.action.selection.SelectBonesAction;
import com.ownProject.rigflow.editor.action.selection.SelectDopesheetBonesAction;
import com.ownProject.rigflow.editor.action.selection.SelectImagesAction;
import com.ownProject.rigflow.editor.action.selection.SelectOthersAction;
import com.ownProject.rigflow.editor.action.selection.SetSelectionAction;
import com.ownProject.rigflow.editor.action.selection.StoreSelectionAction;
import com.ownProject.rigflow.editor.action.selection.TreeDownAction;
import com.ownProject.rigflow.editor.action.selection.TreeUpAction;
import com.ownProject.rigflow.editor.action.tool.BoneCompensationAction;
import com.ownProject.rigflow.editor.action.tool.ColorEditorAction;
import com.ownProject.rigflow.editor.action.tool.CreateToolAction;
import com.ownProject.rigflow.editor.action.tool.DrawOrderDownAction;
import com.ownProject.rigflow.editor.action.tool.DrawOrderDownFiveAction;
import com.ownProject.rigflow.editor.action.tool.DrawOrderUpAction;
import com.ownProject.rigflow.editor.action.tool.DrawOrderUpFiveAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshCreateAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshDeformedAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshDeleteAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshDimAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshGenerateAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshIsolateAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshModifyAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshNewAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshResetAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshTraceAction;
import com.ownProject.rigflow.editor.action.tool.EditMeshTrianglesAction;
import com.ownProject.rigflow.editor.action.tool.ImageCompensationAction;
import com.ownProject.rigflow.editor.action.tool.LastToolAction;
import com.ownProject.rigflow.editor.action.tool.MeshEditMeshAction;
import com.ownProject.rigflow.editor.action.tool.MeshFreezeAction;
import com.ownProject.rigflow.editor.action.tool.MeshResetAction;
import com.ownProject.rigflow.editor.action.tool.NudgeDownAction;
import com.ownProject.rigflow.editor.action.tool.NudgeDownByTenAction;
import com.ownProject.rigflow.editor.action.tool.NudgeLeftAction;
import com.ownProject.rigflow.editor.action.tool.NudgeLeftByTenAction;
import com.ownProject.rigflow.editor.action.tool.NudgeRightAction;
import com.ownProject.rigflow.editor.action.tool.NudgeRightByTenAction;
import com.ownProject.rigflow.editor.action.tool.NudgeUpAction;
import com.ownProject.rigflow.editor.action.tool.NudgeUpByTenAction;
import com.ownProject.rigflow.editor.action.tool.PoseToolAction;
import com.ownProject.rigflow.editor.action.tool.RotateToolAction;
import com.ownProject.rigflow.editor.action.tool.ScaleToolAction;
import com.ownProject.rigflow.editor.action.tool.ShearToolAction;
import com.ownProject.rigflow.editor.action.tool.TranslateToolAction;
import com.ownProject.rigflow.editor.action.tool.WeightsToolAction;
import com.ownProject.rigflow.editor.action.view.AlwaysOnTopAction;
import com.ownProject.rigflow.editor.action.view.AnimationsViewAction;
import com.ownProject.rigflow.editor.action.view.AudioViewAction;
import com.ownProject.rigflow.editor.action.view.AutoScrollAction;
import com.ownProject.rigflow.editor.action.view.BoneNamesAction;
import com.ownProject.rigflow.editor.action.view.CollapseAction;
import com.ownProject.rigflow.editor.action.view.DopesheetFilterAction;
import com.ownProject.rigflow.editor.action.view.DopesheetViewAction;
import com.ownProject.rigflow.editor.action.view.ExpandAction;
import com.ownProject.rigflow.editor.action.view.ExpandCollapseAction;
import com.ownProject.rigflow.editor.action.view.FullscreenAction;
import com.ownProject.rigflow.editor.action.view.GhostingAction;
import com.ownProject.rigflow.editor.action.view.GhostingViewAction;
import com.ownProject.rigflow.editor.action.view.GraphViewAction;
import com.ownProject.rigflow.editor.action.view.ImageNamesAction;
import com.ownProject.rigflow.editor.action.view.InspectorViewAction;
import com.ownProject.rigflow.editor.action.view.InstantTooltipsAction;
import com.ownProject.rigflow.editor.action.view.LocalAxesAction;
import com.ownProject.rigflow.editor.action.view.LockDopesheetAction;
import com.ownProject.rigflow.editor.action.view.LockZoomAction;
import com.ownProject.rigflow.editor.action.view.MeshToolsViewAction;
import com.ownProject.rigflow.editor.action.view.MetricsViewAction;
import com.ownProject.rigflow.editor.action.view.MinimizeViewsAction;
import com.ownProject.rigflow.editor.action.view.OutlineViewAction;
import com.ownProject.rigflow.editor.action.view.PanDragAction;
import com.ownProject.rigflow.editor.action.view.PanMoveAction;
import com.ownProject.rigflow.editor.action.view.ParentAxesAction;
import com.ownProject.rigflow.editor.action.view.PlaybackViewAction;
import com.ownProject.rigflow.editor.action.view.PreviewViewAction;
import com.ownProject.rigflow.editor.action.view.RefreshDopesheetAction;
import com.ownProject.rigflow.editor.action.view.RulersAction;
import com.ownProject.rigflow.editor.action.view.ScrollToSelectedAction;
import com.ownProject.rigflow.editor.action.view.SettingsAction;
import com.ownProject.rigflow.editor.action.view.ShowAllBonesSlotsAction;
import com.ownProject.rigflow.editor.action.view.ShowBonesAction;
import com.ownProject.rigflow.editor.action.view.ShowImagesAction;
import com.ownProject.rigflow.editor.action.view.ShowOthersAction;
import com.ownProject.rigflow.editor.action.view.SkinsViewAction;
import com.ownProject.rigflow.editor.action.view.SlotColorViewAction;
import com.ownProject.rigflow.editor.action.view.TimelineViewAction;
import com.ownProject.rigflow.editor.action.view.ToggleMainMenuAction;
import com.ownProject.rigflow.editor.action.view.ToggleOthersNamesAction;
import com.ownProject.rigflow.editor.action.view.ToggleTexturePackerAction;
import com.ownProject.rigflow.editor.action.view.TreeFilterAction;
import com.ownProject.rigflow.editor.action.view.TreeViewAction;
import com.ownProject.rigflow.editor.action.view.VisibilityAction;
import com.ownProject.rigflow.editor.action.view.WeightsViewAction;
import com.ownProject.rigflow.editor.action.view.WorldAxesAction;
import com.ownProject.rigflow.editor.action.view.ZoomDragAction;
import com.ownProject.rigflow.editor.action.view.ZoomMoveAction;
import com.ownProject.rigflow.editor.action.view.ZoomToActualSizeAction;
import com.ownProject.rigflow.editor.action.view.ZoomToFitAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyPopupsAction;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.model.SlotDrawOrderComparator;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.StoredSelectionItem;
import com.ownProject.rigflow.editor.tool.StoredVertexSelection;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import java.util.Locale;

public final class EditorActionRegistry {
    private OrderedMap<String, EditorAction> actionsByName = new OrderedMap<>(512);
    private OrderedMap<String, EditorAction> actionsByAlias = new OrderedMap<>(512);

    public EditorActionRegistry() {
        this.registerAction("Undo", new UndoAction());
        this.registerAction("Redo", new RedoAction());
        this.registerAction("Instant Tooltips", new InstantTooltipsAction(true));
        this.registerAction("Setup/Animate Mode", new SetupAnimateModeAction());
        this.registerAction("Hotkey Popups", new HotkeyPopupsAction(true));
        this.registerAction("Fullscreen", new FullscreenAction(true));
        this.registerAction("Always On Top", new AlwaysOnTopAction(true));
        this.registerAction("Rulers", new RulersAction());
        this.registerAction("Zoom To Fit", new ZoomToFitAction());
        this.registerAction("Zoom To 100%", new ZoomToActualSizeAction());
        this.registerAction("Lock Zoom", new LockZoomAction());
        this.registerAction("Pan Drag", new PanDragAction());
        this.registerAction("Zoom Drag", new ZoomDragAction());
        this.registerAction("Pan Move", new PanMoveAction());
        this.registerAction("Zoom Move", new ZoomMoveAction());
        this.registerAction("Minimize Views", new MinimizeViewsAction());
        this.registerAction("Animations View", new AnimationsViewAction());
        this.registerAction("Audio View", new AudioViewAction(ActionContextFlags.ANIMATE));
        this.registerAction("Dopesheet View", new DopesheetViewAction());
        this.registerAction("Ghosting View", new GhostingViewAction(ActionContextFlags.ANIMATE));
        this.registerAction("Graph View", new GraphViewAction(ActionContextFlags.ANIMATE));
        this.registerAction("Mesh Tools View", new MeshToolsViewAction());
        this.registerAction("Metrics View", new MetricsViewAction());
        this.registerAction("Outline View", new OutlineViewAction());
        this.registerAction("Playback View", new PlaybackViewAction(ActionContextFlags.ANIMATE));
        this.registerAction("Preview View", new PreviewViewAction());
        this.registerAction("Skins View", new SkinsViewAction());
        this.registerAction("Slot Color View", new SlotColorViewAction());
        this.registerAction("Timeline View", new TimelineViewAction());
        this.registerAction("Tree View", new TreeViewAction());
        this.registerAction("Inspector View", new InspectorViewAction());
        this.registerAction("Weights View", new WeightsViewAction());
        this.registerAction("Scale Tool", new ScaleToolAction());
        this.registerAction("Rotate Tool", new RotateToolAction());
        this.registerAction("Translate Tool", new TranslateToolAction());
        this.registerAction("Shear Tool", new ShearToolAction());
        this.registerAction("Pose Tool", new PoseToolAction());
        this.registerAction("Create Tool", new CreateToolAction(ActionContextFlags.SETUP));
        this.registerAction("Weights Tool", new WeightsToolAction());
        this.registerAction("Last Tool", new LastToolAction());
        this.registerAction("Local Axes", new LocalAxesAction());
        this.registerAction("Parent Axes", new ParentAxesAction());
        this.registerAction("World Axes", new WorldAxesAction());
        this.registerAction("Nudge Up", new NudgeUpAction());
        this.registerAction("Nudge Down", new NudgeDownAction());
        this.registerAction("Nudge Left", new NudgeLeftAction());
        this.registerAction("Nudge Right", new NudgeRightAction());
        this.registerAction("Nudge Up (10)", new NudgeUpByTenAction());
        this.registerAction("Nudge Down (10)", new NudgeDownByTenAction());
        this.registerAction("Nudge Left (10)", new NudgeLeftByTenAction());
        this.registerAction("Nudge Right (10)", new NudgeRightByTenAction());
        this.registerAction("Bone Compensation", new BoneCompensationAction());
        this.registerAction("Image Compensation", new ImageCompensationAction(ActionContextFlags.SETUP));
        this.registerAction("Hide Selection", new HideSelectionAction());
        this.registerAction("Select Bones", new SelectBonesAction());
        this.registerAction("Show Bones", new ShowBonesAction());
        this.registerAction("Bone Names", new BoneNamesAction());
        this.registerAction("Select Images", new SelectImagesAction());
        this.registerAction("Show Images", new ShowImagesAction());
        this.registerAction("Image Names", new ImageNamesAction());
        this.registerAction("Select Others", new SelectOthersAction());
        this.registerAction("Show Others", new ShowOthersAction());
        this.registerAction("Other Names", new ToggleOthersNamesAction());
        this.registerAction("Auto Scroll", new AutoScrollAction());
        this.registerAction("Scroll To Selected", new ScrollToSelectedAction());
        this.registerAction("Deselect", new DeselectAction());
        int nextSlot = 0;
        int slot;
        while (nextSlot <= 9) {
            slot = nextSlot++;
            this.registerAction("Store Selection " + slot, new StoreSelectionAction(slot));
        }
        nextSlot = 0;
        while (nextSlot <= 9) {
            slot = nextSlot++;
            this.registerAction("Set Selection " + slot, new SetSelectionAction(this, slot));
        }
        nextSlot = 0;
        while (nextSlot <= 9) {
            slot = nextSlot++;
            this.registerAction("Add Selection " + slot, new AddSelectionAction(this, slot));
        }
        this.registerAction("Previous Selection", new PreviousSelectionAction());
        this.registerAction("Next Selection", new NextSelectionAction());
        this.registerAction("Cut", new CutAction());
        this.registerAction("Copy", new CopyAction());
        this.registerAction("Paste", new PasteAction());
        this.registerAction("Delete", new DeleteAction());
        this.registerAction("Rename", new RenameAction());
        this.registerAction("Duplicate", new DuplicateAction());
        this.registerAction("Visibility", new VisibilityAction(), "Toggle Visibility");
        this.registerAction("Show All Bones/Slots", new ShowAllBonesSlotsAction());
        this.registerAction("Draw Order Down", new DrawOrderDownAction(this));
        this.registerAction("Draw Order Down (5)", new DrawOrderDownFiveAction(this));
        this.registerAction("Draw Order Up", new DrawOrderUpAction(this));
        this.registerAction("Draw Order Up (5)", new DrawOrderUpFiveAction(this));
        this.registerAction("Replace", new ReplaceAction());
        this.registerAction("Previous Sibling Bone", new PreviousSiblingBoneAction());
        this.registerAction("Next Sibling Bone", new NextSiblingBoneAction());
        this.registerAction("Parent Bone", new ParentBoneAction());
        this.registerAction("Child Bone", new ChildBoneAction());
        this.registerAction("Previous Sibling", new PreviousSiblingAction());
        this.registerAction("Next Sibling", new NextSiblingAction());
        this.registerAction("Parent", new ParentAction());
        this.registerAction("Child", new ChildAction());
        this.registerAction("Tree Up", new TreeUpAction());
        this.registerAction("Tree Down", new TreeDownAction());
        this.registerAction("Expand", new ExpandAction());
        this.registerAction("Collapse", new CollapseAction());
        this.registerAction("Expand/Collapse", new ExpandCollapseAction());
        this.registerAction("Search", new SearchAction());
        this.registerAction("Search - Select All", new SearchSelectAllAction());
        this.registerAction("Search - Next", new SearchNextAction());
        this.registerAction("Search - Previous", new SearchPreviousAction());
        this.registerAction("Search - Clear", new SearchClearAction());
        this.registerAction("Tree Filter", new TreeFilterAction());
        this.registerAction("Main Menu", new ToggleMainMenuAction(true));
        this.registerAction("New Project", new NewProjectAction(true));
        this.registerAction("Open Project", new OpenProjectAction(true));
        this.registerAction("Open Project (Browse)", new OpenProjectBrowseAction(true));
        this.registerAction("Save Project", new SaveProjectAction(true), "Save");
        this.registerAction("Save Project As", new SaveProjectAsAction(true));
        this.registerAction("New Skeleton", new NewSkeletonAction(true));
        this.registerAction("Import Project", new ImportProjectAction(true));
        this.registerAction("Import Data", new ImportDataAction(true));
        this.registerAction("Export", new ExportAction(true));
        this.registerAction("Repeat Last Export", new RepeatLastExportAction(true));
        this.registerAction("Texture Packer", new ToggleTexturePackerAction(true));
        this.registerAction("Repeat Last Texture Packer", new RepeatLastTexturePackerAction(true));
        this.registerAction("Texture Unpacker", new TextureUnpackerAction(true));
        this.registerAction("Settings", new SettingsAction(true));
        this.registerAction("Next Skin", new NextSkinAction(ActionContextFlags.BOTH));
        this.registerAction("Previous Skin", new PreviousSkinAction(ActionContextFlags.BOTH));
        this.registerAction("Set Parent", new SetParentAction(ActionContextFlags.SETUP));
        this.registerAction("New Bone", new NewBoneAction(ActionContextFlags.SETUP));
        this.registerAction("New Slot", new NewSlotAction(ActionContextFlags.SETUP));
        this.registerAction("New Skin Placeholder", new NewSkinPlaceholderAction(ActionContextFlags.SETUP));
        this.registerAction("New Bounding Box", new NewBoundingBoxAction(ActionContextFlags.SETUP));
        this.registerAction("New Path", new NewPathAction(ActionContextFlags.SETUP));
        this.registerAction("New Clipping", new NewClippingAction(ActionContextFlags.SETUP));
        this.registerAction("New IK Constraint", new NewIKConstraintAction(ActionContextFlags.BOTH));
        this.registerAction("New Path Constraint", new NewPathConstraintAction(ActionContextFlags.BOTH));
        this.registerAction("New Transform Constraint", new NewTransformConstraintAction(ActionContextFlags.BOTH));
        this.registerAction("New Skin", new NewSkinAction(ActionContextFlags.BOTH));
        this.registerAction("New Animation", new NewAnimationAction(ActionContextFlags.BOTH));
        this.registerAction("New Event", new NewEventAction(ActionContextFlags.BOTH));
        this.registerAction("New Folder", new NewFolderAction(ActionContextFlags.BOTH));
        this.registerAction("Color", new ColorEditorAction(ActionContextFlags.BOTH));
        this.registerAction("Mesh - Freeze", new MeshFreezeAction(ActionContextFlags.SETUP));
        this.registerAction("Mesh - Reset", new MeshResetAction(ActionContextFlags.SETUP));
        this.registerAction("Mesh - Edit Mesh", new MeshEditMeshAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Modify", new EditMeshModifyAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Create", new EditMeshCreateAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Delete", new EditMeshDeleteAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Deformed", new EditMeshDeformedAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Reset", new EditMeshResetAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Generate", new EditMeshGenerateAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Trace", new EditMeshTraceAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - New", new EditMeshNewAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Triangles", new EditMeshTrianglesAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Dim", new EditMeshDimAction(ActionContextFlags.SETUP));
        this.registerAction("Edit Mesh - Isolate", new EditMeshIsolateAction(ActionContextFlags.SETUP));
        this.registerAction("Next Animation", new NextAnimationAction(ActionContextFlags.BOTH));
        this.registerAction("Previous Animation", new PreviousAnimationAction(ActionContextFlags.BOTH));
        this.registerAction("Auto Key", new AutoKeyAction(ActionContextFlags.ANIMATE));
        this.registerAction("Lock Dopesheet", new LockDopesheetAction(ActionContextFlags.ANIMATE));
        this.registerAction("Refresh Dopesheet", new RefreshDopesheetAction(ActionContextFlags.ANIMATE));
        this.registerAction("Select Dopesheet Bones", new SelectDopesheetBonesAction(ActionContextFlags.ANIMATE));
        this.registerAction("Dopesheet Filter", new DopesheetFilterAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Shift", new KeyShiftAction(ActionContextFlags.ANIMATE));
        this.registerAction("Adjust Keys", new AdjustKeysAction(ActionContextFlags.ANIMATE));
        this.registerAction("Offset Keys", new OffsetKeysAction(ActionContextFlags.ANIMATE));
        this.registerAction("Current", new CurrentAction(ActionContextFlags.ANIMATE));
        this.registerAction("Set Loop Start", new SetLoopStartAction(ActionContextFlags.ANIMATE));
        this.registerAction("Set Loop End", new SetLoopEndAction(ActionContextFlags.ANIMATE));
        this.registerAction("Ghosting", new GhostingAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Dopesheet", new KeyDopesheetAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Edited", new KeyEditedAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Selected", new KeySelectedAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Active", new KeyActiveAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Translation", new KeyTranslationAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Rotation", new KeyRotationAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Scale", new KeyScaleAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Shear", new KeyShearAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Color", new KeyColorAction(ActionContextFlags.ANIMATE));
        this.registerAction("Key Attachment", new KeyAttachmentAction(ActionContextFlags.ANIMATE));
        this.registerAction("Play Forward", new PlayForwardAction(ActionContextFlags.ANIMATE));
        this.registerAction("Play Backward", new PlayBackwardAction(ActionContextFlags.ANIMATE));
        this.registerAction("Stop", new StopAction(ActionContextFlags.ANIMATE));
        this.registerAction("Repeat", new RepeatAction(ActionContextFlags.ANIMATE), "Toggle Repeat");
        this.registerAction("Stepped", new SteppedAction(ActionContextFlags.ANIMATE));
        this.registerAction("First Key", new FirstKeyAction(ActionContextFlags.ANIMATE));
        this.registerAction("Last Key", new LastKeyAction(ActionContextFlags.ANIMATE));
        this.registerAction("Next Key", new NextKeyAction(ActionContextFlags.ANIMATE));
        this.registerAction("Previous Key", new PreviousKeyAction(ActionContextFlags.ANIMATE));
        this.registerAction("Next Frame", new NextFrameAction(ActionContextFlags.ANIMATE));
        this.registerAction("Next Frame (10)", new NextTenFramesAction(ActionContextFlags.ANIMATE));
        this.registerAction("Previous Frame", new PreviousFrameAction(ActionContextFlags.ANIMATE));
        this.registerAction("Previous Frame (10)", new PreviousFrame10Action(ActionContextFlags.ANIMATE));
        this.registerAction("Loop Start", new LoopStartAction(ActionContextFlags.ANIMATE));
        this.registerAction("Loop End", new LoopEndAction(ActionContextFlags.ANIMATE));
        this.registerAction("Speed - Slower", new SpeedSlowerAction(ActionContextFlags.ANIMATE));
        this.registerAction("Speed - Faster", new SpeedFasterAction(ActionContextFlags.ANIMATE));
        this.registerAction("Speed - 100%", new Speed100Action(ActionContextFlags.ANIMATE));
    }

    private void registerAction(String name, EditorAction action, String ... aliases) {
        action.name = name;
        if (this.actionsByName.containsKey(name.toUpperCase(Locale.ROOT))) {
            throw new RuntimeException(name);
        }
        this.actionsByName.put(name.toUpperCase(Locale.ROOT), action);
        for (String alias : aliases) {
            if (this.actionsByAlias.containsKey(alias.toUpperCase(Locale.ROOT))) {
                throw new RuntimeException(alias);
            }
            this.actionsByAlias.put(alias.toUpperCase(Locale.ROOT), action);
        }
    }

    public EditorAction findAction(String name) {
        EditorAction editorAction = this.actionsByName.get(name.toUpperCase(Locale.ROOT));
        if (editorAction != null) {
            return editorAction;
        }
        return this.actionsByAlias.get(name.toUpperCase(Locale.ROOT));
    }

    private Array<SlotModel> getSelectedSlots(boolean reverse) {
        UnstableOrderedSet<SlotModel> slots = new UnstableOrderedSet<>();
        Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
        int selectedCount = EditorGlobals.actions.selected.size;
        for (int j = 0; j < selectedCount; ++j) {
            SlotModel slotModel = SelectionBox.findSlot(selectedItems[j]);
            if (slotModel == null) continue;
            slots.add(slotModel);
        }
        for (ItemTreeNode node : EditorGlobals.tree.uiSelection.toArray()) {
            SlotModel slotModel = SelectionBox.findSlot(node.getValue());
            if (slotModel == null) continue;
            slots.add(slotModel);
        }
        Array<SlotModel> sortedSlots = slots.iterator().toArray();
        EditorGlobals.sort.sort(sortedSlots, new SlotDrawOrderComparator(reverse));
        return sortedSlots;
    }

    public boolean moveDrawOrderDown(int steps) {
        Array<SlotModel> slots = this.getSelectedSlots(false);
        if (slots.isEmpty()) {
            return false;
        }
        UndoManager.beginGroup();
        UnstableOrderedSet<SkeletonModel> changedSkeletons = new UnstableOrderedSet<>();
        for (int j = 0; j < steps; ++j) {
            for (SlotModel slotModel : slots) {
                Array<SlotModel> drawOrder = slotModel.skeleton.getActiveDrawOrder();
                int slotIndex = drawOrder.indexOf(slotModel, true);
                if (slotIndex == 0) break;
                UndoManager.record(drawOrder);
                drawOrder.removeIndex(slotIndex);
                drawOrder.insert(slotIndex - 1, slotModel);
                changedSkeletons.add(slotModel.skeleton);
            }
        }
        for (SkeletonModel skeleton : changedSkeletons) {
            EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
        }
        if (changedSkeletons.notEmpty()) {
            AnimationKeyStateManager.scheduleAutoKey(true);
        }
        return changedSkeletons.notEmpty();
    }

    public boolean moveDrawOrderUp(int steps) {
        Array<SlotModel> slots = this.getSelectedSlots(true);
        if (slots.isEmpty()) {
            return false;
        }
        UndoManager.beginGroup();
        UnstableOrderedSet<SkeletonModel> changedSkeletons = new UnstableOrderedSet<>();
        for (int j = 0; j < steps; ++j) {
            for (SlotModel slotModel : slots) {
                Array<SlotModel> drawOrder = slotModel.skeleton.getActiveDrawOrder();
                int slotIndex = drawOrder.indexOf(slotModel, true);
                if (slotIndex == drawOrder.size - 1) break;
                UndoManager.record(drawOrder);
                drawOrder.removeIndex(slotIndex);
                drawOrder.insert(slotIndex + 1, slotModel);
                changedSkeletons.add(slotModel.skeleton);
            }
        }
        for (SkeletonModel skeleton : changedSkeletons) {
            EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
        }
        if (changedSkeletons.notEmpty()) {
            AnimationKeyStateManager.scheduleAutoKey(true);
        }
        return changedSkeletons.notEmpty();
    }

    public boolean restoreSelection(int slot, boolean replace) {
        Array<?> storedItems = EditorGlobals.editor.project.storedSelections[slot];
        if (storedItems == null) {
            return true;
        }
        boolean isFirstKey = true;
        for (Object item : storedItems) {
            if (!(item instanceof AnimationKey)) continue;
            if (isFirstKey && replace) {
                EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.clearSelection();
            }
            isFirstKey = false;
            AnimationKey animationKey = (AnimationKey)item;
            EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectKey(animationKey);
        }
        boolean isFirstItem = true;
        boolean noTreeNodes = true;
        for (Object item : storedItems) {
            if (!(item instanceof BoneModel) && !(item instanceof AttachmentModel) && !(item instanceof StoredVertexSelection)) continue;
            if (isFirstItem) {
                isFirstItem = false;
                if (isFirstKey && replace) {
                    EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.clearSelection();
                }
                isFirstKey = false;
                if (replace) {
                    EditorGlobals.actions.clearSelection();
                }
            }
            if (item instanceof BoneModel) {
                BoneModel boneModel = (BoneModel)item;
                if (!this.matchesSelectedType(item) || !boneModel.skeleton.bones.contains(boneModel, true)) continue;
                EditorGlobals.actions.selected.add(item, 0);
                continue;
            }
            if (item instanceof AttachmentModel) {
                AttachmentModel attachmentModel = (AttachmentModel)item;
                if (!this.matchesSelectedType(item) || !attachmentModel.getActiveSkeleton().attachments.contains(attachmentModel, true)) continue;
                EditorGlobals.actions.selected.add(item, 0);
                continue;
            }
            StoredVertexSelection entry = (StoredVertexSelection)item;
            if (!this.matchesSelectedType(entry.vertexStates.first().vertexAttachmentModel)) continue;
            int stateCount = entry.vertexStates.size;
            for (int j = 0; j < stateCount; ++j) {
                VertexSelection transformState = entry.vertexStates.get(j);
                VertexAttachmentModel vertexAttachment = transformState.vertexAttachmentModel;
                if (!EditorGlobals.editor.isSelected(vertexAttachment)) continue;
                EditorGlobals.editor.selectionMgr.selectVertex(transformState.vertexAttachmentModel, transformState.vertexIndex, transformState.weight, true);
            }
        }
        for (Object stored : storedItems) {
            if (!(stored instanceof StoredSelectionItem)) continue;
            Object item = ((StoredSelectionItem)stored).item;
            ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(item);
            if (itemTreeNode == null && item instanceof SlotModel) {
                itemTreeNode = EditorGlobals.selectionHistory.findNode(((SlotModel)item).drawOrderPart);
            }
            if (itemTreeNode == null) continue;
            if (noTreeNodes && replace) {
                EditorGlobals.tree.uiSelection.clear();
            }
            noTreeNodes = false;
            EditorGlobals.tree.addSelectedNode(itemTreeNode);
        }
        if (noTreeNodes) {
            for (Object item : storedItems) {
                ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(item);
                if (itemTreeNode == null && item instanceof SlotModel) {
                    itemTreeNode = EditorGlobals.selectionHistory.findNode(((SlotModel)item).drawOrderPart);
                }
                if (itemTreeNode == null) continue;
                if (noTreeNodes && replace) {
                    EditorGlobals.tree.uiSelection.clear();
                }
                noTreeNodes = false;
                EditorGlobals.tree.addSelectedNode(itemTreeNode);
            }
        }
        EditorGlobals.tree.syncSelectionState();
        EditorGlobals.actions.onSelectionChanged();
        EditorGlobals.tree.scrollToSelection(false);
        EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.refreshKeyState();
        return true;
    }

    public OrderedMap<String, EditorAction> getAllActions() {
        return this.actionsByName;
    }

    private boolean matchesSelectedType(Object candidate) {
        return EditorGlobals.actions.selected.isEmpty() || EditorGlobals.actions.selected.orderedItems().first().getClass() == candidate.getClass();
    }
}

