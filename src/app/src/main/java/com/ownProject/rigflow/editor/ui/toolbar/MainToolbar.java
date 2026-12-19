package com.ownProject.rigflow.editor.ui.toolbar;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.Pools;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.ToolbarPosition;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.action.VertexRotateTool;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;
import com.ownProject.rigflow.editor.i18n.FontMetricsCache;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.tool.BoneRotateTool;
import com.ownProject.rigflow.editor.tool.BoneScaleTool;
import com.ownProject.rigflow.editor.tool.BoneShearTool;
import com.ownProject.rigflow.editor.tool.BoneTransformHelper;
import com.ownProject.rigflow.editor.tool.BoneTranslateTool;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.ToolSelectionSnapshot;
import com.ownProject.rigflow.editor.tool.VertexScaleTool;
import com.ownProject.rigflow.editor.tool.VertexTranslateTool;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.viewport.ViewportTopBar;

public final class MainToolbar extends Table {
    public static final float HUD_BOTTOM_MARGIN = 8.0f;

    private float updateDelay;
    public ImageTextButton createButton;
    public ImageTextButton poseButton;
    public ImageTextButton translateButton;
    public ImageTextButton rotateButton;
    public ImageTextButton scaleButton;
    public ImageTextButton shearButton;
    public ImageTextButton localButton;
    public ImageTextButton worldButton;
    public ImageTextButton parentButton;
    public ImageTextButton imagesButton;
    public ImageTextButton weightsButton;
    public ImageTextButton bonesButton;
    public ImageButton optionsButton;
    public Button mainToolbarDragButton;
    NumericTextField translateXField;
    NumericTextField translateYField;
    NumericTextField scaleXField;
    NumericTextField scaleYField;
    NumericTextField shearXField;
    NumericTextField shearYField;
    public NumericTextField rotateField;
    public ImageButton translateKeyButton;
    public ImageButton scaleKeyButton;
    public ImageButton rotateKeyButton;
    public ImageButton shearKeyButton;
    public DotToggleButton selectBonesButton;
    public DotToggleButton selectRegionsButton;
    public DotToggleButton showBonesButton;
    public DotToggleButton showRegionsButton;
    public DotToggleButton boneNamesButton;
    public DotToggleButton regionNamesButton;
    public DotToggleButton selectOthersButton;
    public DotToggleButton showOthersButton;
    public DotToggleButton othersNamesButton;
    public final IntMap<ToolSelectionSnapshot> toolSelections = new IntMap<>();
    private HotkeyTooltip rotateKeyTooltip;
    private HotkeyTooltip scaleKeyTooltip;
    private HotkeyTooltip translateKeyTooltip;
    private HotkeyTooltip shearKeyTooltip;
    private HotkeyTooltip noAnimRotateTooltip;
    private HotkeyTooltip noAnimScaleTooltip;
    private HotkeyTooltip noAnimTranslateTooltip;
    private HotkeyTooltip noAnimShearTooltip;
    private boolean showingNoAnimationTooltips;

    public ToolRailPanel toolRail;
    public Table optionsPopover;
    private Table rotGroup;
    private Table posGroup;
    private Table scaleGroup;
    private Table shearGroup;
    private Label rotLabel;
    private Label posXLabel;
    private Label posYLabel;
    private Label scaleLabel;
    private Label shearLabel;
    private boolean hudLayoutInitialized;
    private boolean hudSingleRowMode;

    public float cachedPrefWidth;
    public boolean showButtonText;
    public boolean isLayoutDirty = true;
    public ToolbarPosition currentPosition;
    boolean allowZeroScale;

    public MainToolbar(ViewportTopBar viewportTopBar) {
        this.setTouchable(Touchable.enabled);
        this.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_HUD));

        this.mainToolbarDragButton = new Button(EditorGlobals.skin, "mainToolbarDrag");
        this.mainToolbarDragButton.getColor().a = 0.45f;

        this.selectBonesButton = new DotToggleButton();
        this.selectRegionsButton = new DotToggleButton();
        this.selectOthersButton = new DotToggleButton();
        this.selectBonesButton.setChecked(EditorGlobals.prefs.selectBones);
        this.selectRegionsButton.setChecked(EditorGlobals.prefs.selectRegions);
        this.selectOthersButton.setChecked(EditorGlobals.prefs.selectOthers);
        this.showBonesButton = new DotToggleButton();
        this.showRegionsButton = new DotToggleButton();
        this.showOthersButton = new DotToggleButton();
        this.showBonesButton.setChecked(EditorGlobals.prefs.showBones);
        this.showRegionsButton.setChecked(EditorGlobals.prefs.showRegions);
        this.showOthersButton.setChecked(EditorGlobals.prefs.showOthers);
        this.boneNamesButton = new DotToggleButton();
        this.regionNamesButton = new DotToggleButton();
        this.othersNamesButton = new DotToggleButton();
        this.boneNamesButton.setChecked(EditorGlobals.prefs.boneNames);
        this.regionNamesButton.setChecked(EditorGlobals.prefs.regionNames);
        this.othersNamesButton.setChecked(EditorGlobals.prefs.othersNames);

        Drawable checkedDrawable = EditorGlobals.skin.getDrawable("button-ghost-checked");
        Drawable flashDrawable = EditorGlobals.skin.getDrawable("button-default-flash");
        this.bonesButton = EditorGlobals.applyToggleIcons(new ImageTextButton("", EditorGlobals.skin, UiStyleNames.BTN_RAIL_TOGGLE) {
            // set once the superclass constructor has returned (it may call the methods below before)
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public void act(float delta) {
                super.act(delta);
                this.setDisabled(EditorGlobals.editor.animateMode && EditorGlobals.ui.dopesheet.dopesheet.adjustButton.isChecked());
            }

            @Override
            public boolean isChecked() {
                // libGDX 1.14 Button calls isChecked() from its constructor (setStyle -> getBackgroundDrawable),
                // called by the superclass constructor: leave the shared skin style alone until then.
                if (!constructed) return super.isChecked();
                this.getStyle().checked = EditorUi.boneCompFlashTime > 0.0f ? flashDrawable : checkedDrawable;
                return super.isChecked();
            }
        }, "boneComp");
        this.imagesButton = EditorGlobals.applyToggleIcons(new ImageTextButton("", EditorGlobals.skin, UiStyleNames.BTN_RAIL_TOGGLE) {
            // set once the superclass constructor has returned (it may call the methods below before)
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public boolean isChecked() {
                // libGDX 1.14 Button calls isChecked() from its constructor (setStyle -> getBackgroundDrawable),
                // called by the superclass constructor: leave the shared skin style alone until then.
                if (!constructed) return super.isChecked();
                this.getStyle().checked = EditorUi.imageCompFlashTime > 0.0f ? flashDrawable : checkedDrawable;
                return super.isChecked();
            }
        }, "attachmentComp");

        this.scaleButton = EditorGlobals.createToggleImageTextButton("", "scale", UiStyleNames.BTN_RAIL_TOOL);
        this.rotateButton = EditorGlobals.createToggleImageTextButton("", "rotate", UiStyleNames.BTN_RAIL_TOOL);
        this.rotateButton.setChecked(true);
        this.translateButton = EditorGlobals.createToggleImageTextButton("", "translate", UiStyleNames.BTN_RAIL_TOOL);
        this.shearButton = EditorGlobals.createToggleImageTextButton("", "shear", UiStyleNames.BTN_RAIL_TOOL);
        this.poseButton = EditorGlobals.createToggleImageTextButton("", "poseBones", UiStyleNames.BTN_RAIL_TOOL);
        this.weightsButton = EditorGlobals.createToggleImageTextButton("", "weights", UiStyleNames.BTN_RAIL_TOOL);
        this.createButton = EditorGlobals.createToggleImageTextButton("", "drawBones", UiStyleNames.BTN_RAIL_TOOL);
        new EditorButtonGroup(this.shearButton, this.scaleButton, this.rotateButton, this.translateButton, this.poseButton, this.createButton, this.weightsButton);

        Drawable upDrawable = EditorGlobals.skin.getDrawable("button-ghost-up");
        this.localButton = EditorGlobals.applyToggleIcons(new ImageTextButton("", EditorGlobals.skin, UiStyleNames.BTN_RAIL_TOGGLE) {
            // set once the superclass constructor has returned (it may call the methods below before)
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public boolean isChecked() {
                // libGDX 1.14 Button calls isChecked() from its constructor (setStyle -> getBackgroundDrawable),
                // called by the superclass constructor: leave the shared skin style alone until then.
                if (!constructed) return super.isChecked();
                this.getStyle().up = EditorGlobals.stage.getKeyboardFocus() == scaleXField || EditorGlobals.stage.getKeyboardFocus() == scaleYField ? flashDrawable : upDrawable;
                return super.isChecked();
            }
        }, "axisLocal");
        this.localButton.setChecked(EditorGlobals.prefs.axisType == AxisSpace.local);
        this.worldButton = EditorGlobals.createToggleImageTextButton("", "axisWorld", UiStyleNames.BTN_RAIL_TOGGLE);
        this.worldButton.setChecked(EditorGlobals.prefs.axisType == AxisSpace.world);
        this.parentButton = EditorGlobals.createToggleImageTextButton("", "axisParent", UiStyleNames.BTN_RAIL_TOGGLE);
        this.parentButton.setChecked(EditorGlobals.prefs.axisType == AxisSpace.parent);
        new EditorButtonGroup(this.localButton, this.worldButton, this.parentButton);

        this.optionsButton = EditorGlobals.createToggleImageButton("optionsVisibility", UiStyleNames.BTN_RAIL_TOGGLE);
        this.optionsButton.pad(0.0f);
        this.optionsButton.setName("viewportoptions");
        this.optionsButton.setProgrammaticChangeEvents(true);
        new EditorTooltip(this.optionsButton, EditorGlobals.localize("Options"));

        this.translateXField = new NumericTextField(1.0f, "", "square");
        this.translateXField.decimals = 4;
        this.translateXField.maxIntegerDigits = 1;
        this.translateYField = new NumericTextField(1.0f, "", "square");
        this.translateYField.decimals = 4;
        this.translateYField.maxIntegerDigits = 1;
        this.scaleXField = new NumericTextField(0.01f, "", "square");
        this.scaleXField.decimals = 4;
        this.scaleXField.maxIntegerDigits = 1;
        this.scaleYField = new NumericTextField(0.01f, "", "square");
        this.scaleYField.decimals = 4;
        this.scaleYField.maxIntegerDigits = 1;
        this.rotateField = new NumericTextField(0.6f, "", "square") {
            @Override
            public void setValue(float value) {
                super.setValue(EditorGlobals.positiveAngle(value));
            }
        };
        this.rotateField.decimals = 3;
        this.shearXField = new NumericTextField(0.6f, "", "square");
        this.shearXField.decimals = 3;
        this.shearXField.maxIntegerDigits = 2;
        this.shearYField = new NumericTextField(0.6f, "", "square");
        this.shearYField.decimals = 3;
        this.shearYField.maxIntegerDigits = 2;

        this.translateKeyButton = new ImageButton(EditorGlobals.skin, "keyLeftNone");
        this.scaleKeyButton = new ImageButton(EditorGlobals.skin, "keyLeftNone");
        this.rotateKeyButton = new ImageButton(EditorGlobals.skin, "keyLeftNone");
        this.shearKeyButton = new ImageButton(EditorGlobals.skin, "keyLeftNone");
        this.translateKeyButton.getImage().setScaling(Scaling.none);
        this.scaleKeyButton.getImage().setScaling(Scaling.none);
        this.rotateKeyButton.getImage().setScaling(Scaling.none);
        this.shearKeyButton.getImage().setScaling(Scaling.none);
        this.translateKeyButton.setDisabled(true);
        this.scaleKeyButton.setDisabled(true);
        this.rotateKeyButton.setDisabled(true);
        this.shearKeyButton.setDisabled(true);

        this.scaleButton.setName("scaletool");
        this.rotateButton.setName("rotatetool");
        this.translateButton.setName("translatetool");
        this.shearButton.setName("sheartool");
        this.poseButton.setName("posetool");
        this.weightsButton.setName("weightstool");
        this.createButton.setName("createtool");
        this.localButton.setName("localaxes");
        this.parentButton.setName("parentaxes");
        this.worldButton.setName("worldaxes");
        this.translateXField.setName("xtext");
        this.translateYField.setName("ytext");
        this.rotateField.setName("rotationtext");
        this.scaleXField.setName("scalextext");
        this.scaleYField.setName("scaleytext");
        this.shearXField.setName("shearxtext");
        this.shearYField.setName("shearytext");
        this.translateKeyButton.setName("translatekey");
        this.scaleKeyButton.setName("scalekey");
        this.rotateKeyButton.setName("rotationkey");
        this.shearKeyButton.setName("shearkey");
        this.bonesButton.setName("bonecomp");
        this.imagesButton.setName("attachmentcomp");
        this.selectBonesButton.setName("selectbones");
        this.selectRegionsButton.setName("selectregions");
        this.selectOthersButton.setName("selectothers");
        this.showBonesButton.setName("showbones");
        this.showRegionsButton.setName("showregions");
        this.showOthersButton.setName("showothers");
        this.boneNamesButton.setName("bonenames");
        this.regionNamesButton.setName("regionnames");
        this.othersNamesButton.setName("othernames");

        new EditorTooltip(this.mainToolbarDragButton, EditorGlobals.localizeTooltip("Click to unlock, drag to reposition the toolbar, right click to reset"));
        new EditorTooltip(this.selectBonesButton, EditorGlobals.localizeTooltip("Enable selecting bones"), "Select Bones");
        new EditorTooltip(this.selectRegionsButton, EditorGlobals.localizeTooltip("Enable selecting images"), "Select Images");
        new EditorTooltip(this.selectOthersButton, EditorGlobals.localizeTooltip("Enable selecting other attachments"), "Select Others");
        new EditorTooltip(this.showBonesButton, EditorGlobals.localizeTooltip("Show bones"), "Show Bones");
        new EditorTooltip(this.showRegionsButton, EditorGlobals.localizeTooltip("Show images"), "Show Images");
        new EditorTooltip(this.showOthersButton, EditorGlobals.localizeTooltip("Show other attachments"), "Show Others");
        new EditorTooltip(this.boneNamesButton, EditorGlobals.localizeTooltip("Show bone names"), "Bone Names");
        new EditorTooltip(this.regionNamesButton, EditorGlobals.localizeTooltip("Show image names"), "Image Names");
        new EditorTooltip(this.othersNamesButton, EditorGlobals.localizeTooltip("Show other attachment names"), "Other Names");
        new EditorTooltip(this.bonesButton, EditorGlobals.localizeTooltip("Child bones won't be affected by the parent bone"));
        new EditorTooltip(this.imagesButton, EditorGlobals.localize("Attachments won't be affected by the parent bone\nIn animate mode, only applies to meshes"));
        new EditorTooltip(this.shearButton, EditorGlobals.localizeTooltip("Shear bones"), "Shear Tool");
        new EditorTooltip(this.scaleButton, EditorGlobals.localizeTooltip("Scale bones and images"), "Scale Tool");
        new EditorTooltip(this.rotateButton, EditorGlobals.localizeTooltip("Rotate bones and images"), "Rotate Tool");
        new EditorTooltip(this.translateButton, EditorGlobals.localizeTooltip("Translate bones and images"), "Translate Tool");
        new EditorTooltip(this.poseButton, EditorGlobals.localizeTooltip("Pose one or more bones using inverse kinematics"), "Pose Tool");
        new EditorTooltip(this.weightsButton, EditorGlobals.localizeTooltip("Adjust mesh vertex weights"), "Weights Tool");
        new EditorTooltip(this.createButton, EditorGlobals.localizeTooltip("Create new bones"), "Create Tool");
        new EditorTooltip(this.localButton, EditorGlobals.localizeTooltip("Show values relative to the local axis"));
        new EditorTooltip(this.parentButton, EditorGlobals.localizeTooltip("Show values relative to the parent axis"));
        new EditorTooltip(this.worldButton, EditorGlobals.localizeTooltip("Show values relative to the world axis"));

        this.buildTransformGroups();
        this.buildOptionsPopover();
        this.toolRail = new ToolRailPanel(this);
        this.clearChildren();
        this.rebuildLayout();

        this.rotateKeyTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Set a rotation key"), "Key Edited");
        this.rotateKeyButton.addListener(this.rotateKeyTooltip);
        this.scaleKeyTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Set a scale key"), "Key Edited");
        this.scaleKeyButton.addListener(this.scaleKeyTooltip);
        this.translateKeyTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Set a translation key"), "Key Edited");
        this.translateKeyButton.addListener(this.translateKeyTooltip);
        this.shearKeyTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Set a shear key"), "Key Edited");
        this.shearKeyButton.addListener(this.shearKeyTooltip);
        this.noAnimRotateTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("No animation is visible"), null);
        this.noAnimScaleTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("No animation is visible"), null);
        this.noAnimTranslateTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("No animation is visible"), null);
        this.noAnimShearTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("No animation is visible"), null);
        this.noAnimRotateTooltip.isAlwaysShown = true;
        this.noAnimScaleTooltip.isAlwaysShown = true;
        this.noAnimTranslateTooltip.isAlwaysShown = true;
        this.noAnimShearTooltip.isAlwaysShown = true;

        this.optionsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                optionsPopover.setVisible(optionsButton.isChecked());
                if (optionsPopover.isVisible()) {
                    optionsPopover.toFront();
                }
            }
        });

        if (EditorGlobals.stage != null) {
            EditorGlobals.stage.getRoot().addCaptureListener(new InputListener() {
                @Override
                public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                    if (!optionsPopover.isVisible()) {
                        return false;
                    }
                    Actor target = event.getTarget();
                    if (target != null && (target.isDescendantOf(optionsPopover) || target.isDescendantOf(optionsButton))) {
                        return false;
                    }
                    optionsButton.setChecked(false);
                    return false;
                }

                @Override
                public boolean keyDown(InputEvent event, int keycode) {
                    if (keycode == Keys.ESCAPE && optionsPopover.isVisible()) {
                        optionsButton.setChecked(false);
                        return true;
                    }
                    return false;
                }
            });
        }

        Stack viewportStack = viewportTopBar.stack;
        this.mainToolbarDragButton.addListener(new ClickListener(-1) {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                super.enter(inputEvent, x, y, pointer, actor);
                if (pointer == -1) {
                    EditorGlobals.editor.setCursor(mainToolbarDragButton.isChecked() ? EditorCursor.ew : EditorCursor.hand);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (pointer == -1) {
                    EditorGlobals.editor.setCursor(EditorCursor.none);
                }
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (this.getTapCount() == 2 && EditorGlobals.advancedPrefs.doubleClick || this.getPressedButton() == Input.Buttons.RIGHT) {
                    EditorGlobals.prefs.toolbarPosition = 0.5f;
                    EditorGlobals.prefs.save();
                    viewportTopBar.invalidateHierarchy();
                    mainToolbarDragButton.setChecked(false);
                    mainToolbarDragButton.getColor().a = 0.45f;
                    mainToolbarDragButton.clearActions();
                } else {
                    mainToolbarDragButton.getColor().a = 1.0f;
                }
                EditorGlobals.editor.setCursor(mainToolbarDragButton.isChecked() ? EditorCursor.ew : EditorCursor.hand);
            }
        });
        this.mainToolbarDragButton.addListener(new ToolbarDragListener(this, viewportStack));
        FocusListener focusListener = new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (focused) {
                    UndoManager.setBatching(true);
                } else {
                    UndoManager.setBatching(false);
                    refreshTransformFields();
                }
            }
        };
        this.rotateField.addListener(focusListener);
        this.translateXField.addListener(focusListener);
        this.translateYField.addListener(focusListener);
        this.scaleXField.addListener(focusListener);
        this.scaleYField.addListener(focusListener);
        this.shearXField.addListener(focusListener);
        this.shearYField.addListener(focusListener);
        EventListener enterKeyListener = new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode != Keys.ENTER) return false;
                if (inputEvent.getTarget() == scaleXField || inputEvent.getTarget() == scaleYField) {
                    allowZeroScale = true;
                    ChangeEvent changeEvent = Pools.obtain(ChangeEvent.class);
                    inputEvent.getTarget().fire(changeEvent);
                    Pools.free(changeEvent);
                    allowZeroScale = false;
                }
                EditorGlobals.stage.setKeyboardFocus((Actor)null);
                refreshTransformFields();
                return true;
            }
        };
        this.rotateField.addListener(enterKeyListener);
        this.translateXField.addListener(enterKeyListener);
        this.translateYField.addListener(enterKeyListener);
        this.scaleXField.addListener(enterKeyListener);
        this.scaleYField.addListener(enterKeyListener);
        this.shearXField.addListener(enterKeyListener);
        this.shearYField.addListener(enterKeyListener);
        this.rotateField.addListener(new ChangeListener() {
            private boolean isUpdating;

            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                rotateField.setProgrammaticChangeEvents(false);
                if (this.isUpdating) {
                    return;
                }
                if (rotateField.getText().equals("+")) {
                    return;
                }
                this.isUpdating = true;
                try {
                    float rotation = EditorGlobals.normalizeAngle(rotateField.getValue());
                    EditorActionManager editorActionManager = EditorGlobals.actions;
                    if (UndoManager.getStateHash() != editorActionManager.rotateStateHash) {
                        UndoManager.beginGroup();
                    }
                    UnstableOrderedSet<SkeletonModel> skeletons = new UnstableOrderedSet<>();
                    Object[] objectArray = editorActionManager.selected.orderedItems().items;
                    for (int j = 0; j < editorActionManager.selected.size; ++j) {
                        Object item = objectArray[j];
                        float targetRotation = rotation;
                        float baseRotation;
                        if (item instanceof BoneModel) {
                            BoneModel boneModel = (BoneModel)item;
                            if (boneModel.isFullyConstrained(false, true, false, false, false)) continue;
                            UndoManager.record(boneModel);
                            baseRotation = boneModel.getActiveRotation();
                            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                                targetRotation = boneModel.runtimeBone.worldToLocalRotation(targetRotation);
                            }
                            if (!EditorGlobals.isEqual(boneModel.getActiveRotation(), targetRotation, ToolbarTransformSupport.ROTATE_EPSILON)) {
                                boneModel.setActiveRotation(targetRotation);
                            }
                            boneModel.updateRuntimeBones();
                            BoneTransformHelper.compensateRotation(boneModel, boneModel.getActiveRotation() - baseRotation);
                            BoneRotateTool.adjustSelectedRotateKeys(boneModel, boneModel.getActiveRotation() - baseRotation);
                            skeletons.add(boneModel.skeleton);
                            continue;
                        }
                        if (item instanceof RegionAttachmentModel) {
                            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)item;
                            UndoManager.record(regionAttachmentModel);
                            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                                targetRotation = ToolbarTransformSupport.attachmentWorldToLocalRotation(
                                    targetRotation,
                                    regionAttachmentModel.slot.bone.getWorldRotationX(),
                                    regionAttachmentModel.slot.bone.getWorldScaleX());
                            }
                            if (!EditorGlobals.isEqual(regionAttachmentModel.rotation, targetRotation, ToolbarTransformSupport.ROTATE_EPSILON)) {
                                regionAttachmentModel.rotation = targetRotation;
                            }
                            regionAttachmentModel.updateAttachment();
                            continue;
                        }
                        if (item instanceof PointAttachmentModel) {
                            PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)item;
                            UndoManager.record(pointAttachmentModel);
                            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                                targetRotation = ToolbarTransformSupport.attachmentWorldToLocalRotation(
                                    targetRotation,
                                    pointAttachmentModel.slot.bone.getWorldRotationX(),
                                    pointAttachmentModel.slot.bone.getWorldScaleX());
                            }
                            if (!EditorGlobals.isEqual(pointAttachmentModel.rotation, targetRotation, ToolbarTransformSupport.ROTATE_EPSILON)) {
                                pointAttachmentModel.rotation = targetRotation;
                            }
                            pointAttachmentModel.updateAttachment();
                            continue;
                        }
                        if (!(item instanceof VertexAttachmentModel)) continue;
                        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)item;
                        UndoManager.record(vertexAttachmentModel);
                        baseRotation = EditorGlobals.prefs.axisType == AxisSpace.world ? targetRotation - vertexAttachmentModel.slot.bone.getWorldRotationX() - vertexAttachmentModel.getActiveRotation() : targetRotation - vertexAttachmentModel.getActiveRotation();
                        Vector2 origin = vertexAttachmentModel.getCenter(EditorGlobals.tempVec2A);
                        if (EditorGlobals.isEqual(vertexAttachmentModel.getActiveRotation(), vertexAttachmentModel.getActiveRotation() + baseRotation, ToolbarTransformSupport.ROTATE_EPSILON)) continue;
                        VertexRotateTool.rotateVertices(vertexAttachmentModel, baseRotation, origin.x, origin.y);
                        vertexAttachmentModel.updateAttachment();
                        UndoManager.record(vertexAttachmentModel);
                        vertexAttachmentModel.setRotation(EditorGlobals.normalizeAngle(vertexAttachmentModel.getActiveRotation() + baseRotation));
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    for (SkeletonModel skeleton : skeletons) {
                        skeleton.updateWorldTransform();
                    }
                    editorActionManager.rotateStateHash = UndoManager.getStateHash();
                }
                catch (NumberFormatException ignored) {
                    // not a number: leave the selection unchanged
                }
                finally {
                    this.isUpdating = false;
                }
            }
        });
        this.translateXField.addListener(this.createTranslateListener(this.translateXField, true));
        this.translateYField.addListener(this.createTranslateListener(this.translateYField, false));
        this.scaleXField.addListener(this.createScaleListener(this.scaleXField, true));
        this.scaleYField.addListener(this.createScaleListener(this.scaleYField, false));
        this.shearXField.addListener(this.createShearListener(this.shearXField, true));
        this.shearYField.addListener(this.createShearListener(this.shearYField, false));
        focusListener = new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (!focused) {
                    return;
                }
                AxisSpace previousAxisType = EditorGlobals.prefs.axisType;
                EditorGlobals.prefs.axisType = AxisSpace.local;
                updateTransformFields(true, false, false, false, true);
                EditorGlobals.prefs.axisType = previousAxisType;
            }
        };
        this.scaleXField.addListener(focusListener);
        this.scaleYField.addListener(focusListener);
        this.localButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.axisType = AxisSpace.local;
                EditorGlobals.prefs.save();
                refreshTransformFields();
            }
        });
        this.worldButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.axisType = AxisSpace.world;
                EditorGlobals.prefs.save();
                refreshTransformFields();
            }
        });
        this.parentButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.axisType = AxisSpace.parent;
                EditorGlobals.prefs.save();
                refreshTransformFields();
            }
        });
        this.shearButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!shearButton.isChecked()) {
                    return;
                }
                switchTool(EditorGlobals.actions.shearTool);
            }
        });
        this.scaleButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!scaleButton.isChecked()) {
                    return;
                }
                switchTool(EditorGlobals.actions.scaleTool);
            }
        });
        this.rotateButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!rotateButton.isChecked()) {
                    return;
                }
                switchTool(EditorGlobals.actions.rotateTool);
            }
        });
        this.translateButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!translateButton.isChecked()) {
                    return;
                }
                switchTool(EditorGlobals.actions.translateTool);
            }
        });
        this.poseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!poseButton.isChecked()) {
                    return;
                }
                switchTool(EditorGlobals.actions.poseTool);
            }
        });
        this.weightsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!weightsButton.isChecked()) {
                    return;
                }
                switchTool(EditorGlobals.actions.weightsTool);
            }
        });
        this.createButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!createButton.isChecked()) {
                    return;
                }
                if (EditorGlobals.actions.selected.isEmpty() && EditorGlobals.editor.project.skeletons.size == 1 && EditorGlobals.editor.project.skeletons.first().bones.size == 1) {
                    EditorGlobals.actions.selectOnly(EditorGlobals.editor.project.skeletons.first().bones.first());
                }
                switchTool(EditorGlobals.actions.createTool);
            }
        });
        EventListener previousToolListener = new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                ImageTextButton listenerActor = (ImageTextButton)inputEvent.getListenerActor();
                if (!listenerActor.isChecked()) {
                    return;
                }
                switchTool(EditorGlobals.actions.previousTool);
                EditorGlobals.stage.cancelTouchFocusExcept((EventListener)null, (Actor)null);
                if (EditorGlobals.editor.animateMode && EditorGlobals.ui.dopesheet.dopesheet.dopesheetFilterPanel.currentToolItem.isChecked() && EditorGlobals.ui.dopesheet.dopesheet.dopesheetFilterPanel.currentToolItem.isChecked()) {
                    EditorGlobals.ui.dopesheet.dopesheet.dopesheetFilterPanel.onFilterChanged();
                }
            }
        };
        this.shearButton.addCaptureListener(previousToolListener);
        this.scaleButton.addCaptureListener(previousToolListener);
        this.rotateButton.addCaptureListener(previousToolListener);
        this.translateButton.addCaptureListener(previousToolListener);
        this.poseButton.addCaptureListener(previousToolListener);
        this.weightsButton.addCaptureListener(previousToolListener);
        this.createButton.addCaptureListener(previousToolListener);
        EventListener selectBonesListener = new SelectBonesChangeListener(this);
        this.shearButton.addListener(selectBonesListener);
        this.scaleButton.addListener(selectBonesListener);
        this.rotateButton.addListener(selectBonesListener);
        this.translateButton.addListener(selectBonesListener);
        this.poseButton.addListener(selectBonesListener);
        this.weightsButton.addListener(selectBonesListener);
        this.createButton.addListener(selectBonesListener);
        this.imagesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.compensateAttachments = imagesButton.isChecked();
            }
        });
        this.boneNamesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.boneNames = boneNamesButton.isChecked();
                EditorGlobals.prefs.save();
            }
        });
        this.regionNamesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.regionNames = regionNamesButton.isChecked();
                EditorGlobals.prefs.save();
            }
        });
        this.othersNamesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.othersNames = othersNamesButton.isChecked();
                EditorGlobals.prefs.save();
            }
        });
        this.selectBonesButton.addListener(new SelectBonesChangeListener(this));
        this.selectRegionsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.selectRegions = selectRegionsButton.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.editor.selectionMgr.onSelectionChanged();
            }
        });
        this.selectOthersButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.selectOthers = selectOthersButton.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.editor.selectionMgr.onSelectionChanged();
            }
        });
        this.showBonesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.showBones = showBonesButton.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.editor.selectionMgr.onSelectionChanged();
            }
        });
        this.showRegionsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.showRegions = showRegionsButton.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.editor.selectionMgr.onSelectionChanged();
            }
        });
        this.showOthersButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.showOthers = showOthersButton.isChecked();
                EditorGlobals.prefs.save();
                EditorGlobals.editor.selectionMgr.onSelectionChanged();
            }
        });
        this.rotateKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < selectedCount; ++j) {
                    Object item = selectedItems[j];
                    BoneModel bone = (BoneModel)item;
                    if (!(item instanceof BoneModel)) continue;
                    AnimationKeyStateManager.keyBoneRotate(bone);
                }
                EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.shearKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int i = 0; i < selectedCount; ++i) {
                    Object item = selectedItems[i];
                    if (!(item instanceof BoneModel)) continue;
                    AnimationKeyStateManager.keyBoneShear((BoneModel)item);
                }
                EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.translateKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < selectedCount; ++j) {
                    Object item = selectedItems[j];
                    if (!(item instanceof BoneModel)) continue;
                    AnimationKeyStateManager.keyBoneTranslate((BoneModel)item);
                }
                EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.scaleKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < selectedCount; ++j) {
                    Object item = selectedItems[j];
                    if (!(item instanceof BoneModel)) continue;
                    AnimationKeyStateManager.keyBoneScale((BoneModel)item);
                }
                EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.pack();
    }

    private ChangeListener createTranslateListener(final NumericTextField field, final boolean xAxis) {
        return new ChangeListener() {
            private boolean isUpdating;

            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                field.setProgrammaticChangeEvents(false);
                if (this.isUpdating) {
                    return;
                }
                this.isUpdating = true;
                try {
                    float newValue = field.getValue();
                    EditorActionManager editorActionManager = EditorGlobals.actions;
                    long prevHash = xAxis ? editorActionManager.translateXStateHash : editorActionManager.translateYStateHash;
                    if (UndoManager.getStateHash() != prevHash) {
                        UndoManager.beginGroup();
                    }
                    boolean isFirst = true;
                    AxisSpace axisSpace = EditorGlobals.prefs.axisType;
                    Object[] objectArray = editorActionManager.selected.orderedItems().items;
                    for (int j = 0; j < editorActionManager.selected.size; ++j) {
                        Object item = objectArray[j];
                        if (item instanceof BoneModel) {
                            BoneModel model = (BoneModel)item;
                            if (model.isFullyConstrained(false, false, true, false, false)) continue;
                            UndoManager.record(model);
                            Vector2 position = EditorGlobals.setTempVec2B(model.getActiveX(), model.getActiveY());
                            Vector2 targetPosition = ToolbarTransformSupport.computeAxisTranslateTarget(
                                axisSpace,
                                xAxis,
                                newValue,
                                model.getActiveX(),
                                model.getActiveY(),
                                model.getActiveRotation(),
                                axisSpace == AxisSpace.world ? model.getWorldX() : 0.0f,
                                axisSpace == AxisSpace.world ? model.getWorldY() : 0.0f,
                                axisSpace == AxisSpace.world && model.parent != null ? model.parent.getWorldMatrix() : null,
                                EditorGlobals.tempVec2A);
                            if (!EditorGlobals.isEqual(model.getActiveX(), targetPosition.x, ToolbarTransformSupport.TRANSLATE_EPSILON)) {
                                model.setActiveX(targetPosition.x);
                            }
                            if (!EditorGlobals.isEqual(model.getActiveY(), targetPosition.y, ToolbarTransformSupport.TRANSLATE_EPSILON)) {
                                model.setActiveY(targetPosition.y);
                            }
                            position.set(model.getActiveX() - position.x, model.getActiveY() - position.y);
                            BoneTransformHelper.compensateTranslation(model, position);
                            BoneTranslateTool.adjustSelectedTranslateKeys(model, position);
                            model.updateRuntimeBones();
                        } else if (item instanceof RegionAttachmentModel) {
                            RegionAttachmentModel model = (RegionAttachmentModel)item;
                            UndoManager.record(model);
                            Vector2 worldPos = axisSpace == AxisSpace.world ? model.getWorldPosition(EditorGlobals.tempVec2B) : null;
                            Vector2 targetPosition = ToolbarTransformSupport.computeAxisTranslateTarget(
                                axisSpace,
                                xAxis,
                                newValue,
                                model.x,
                                model.y,
                                model.rotation,
                                worldPos != null ? worldPos.x : 0.0f,
                                worldPos != null ? worldPos.y : 0.0f,
                                axisSpace == AxisSpace.world ? model.slot.bone.getWorldMatrix() : null,
                                EditorGlobals.tempVec2A);
                            if (!EditorGlobals.isEqual(model.x, targetPosition.x, ToolbarTransformSupport.TRANSLATE_EPSILON)) {
                                model.x = targetPosition.x;
                            }
                            if (!EditorGlobals.isEqual(model.y, targetPosition.y, ToolbarTransformSupport.TRANSLATE_EPSILON)) {
                                model.y = targetPosition.y;
                            }
                            model.updateAttachment();
                        } else if (item instanceof PointAttachmentModel) {
                            PointAttachmentModel model = (PointAttachmentModel)item;
                            UndoManager.record(model);
                            Vector2 worldPos = axisSpace == AxisSpace.world ? model.getWorldPosition(EditorGlobals.tempVec2B) : null;
                            Vector2 targetPosition = ToolbarTransformSupport.computeAxisTranslateTarget(
                                axisSpace,
                                xAxis,
                                newValue,
                                model.x,
                                model.y,
                                model.rotation,
                                worldPos != null ? worldPos.x : 0.0f,
                                worldPos != null ? worldPos.y : 0.0f,
                                axisSpace == AxisSpace.world ? model.slot.bone.getWorldMatrix() : null,
                                EditorGlobals.tempVec2A);
                            if (!EditorGlobals.isEqual(model.x, targetPosition.x, ToolbarTransformSupport.TRANSLATE_EPSILON)) {
                                model.x = targetPosition.x;
                            }
                            if (!EditorGlobals.isEqual(model.y, targetPosition.y, ToolbarTransformSupport.TRANSLATE_EPSILON)) {
                                model.y = targetPosition.y;
                            }
                            model.updateAttachment();
                        } else if (item instanceof VertexAttachmentModel) {
                            VertexAttachmentModel model = (VertexAttachmentModel)item;
                            UndoManager.record(model);
                            Vector2 position = model.getCenter(EditorGlobals.tempVec2B);
                            if (axisSpace != AxisSpace.world) {
                                model.toLocal(position);
                            }
                            Vector2 targetDelta = ToolbarTransformSupport.computeVertexTranslateDelta(
                                axisSpace,
                                xAxis,
                                newValue,
                                position.x,
                                position.y,
                                model.getActiveRotation(),
                                EditorGlobals.tempVec2C);
                            if (isFirst) {
                                if (editorActionManager.selectedVertices.notEmpty()) {
                                    editorActionManager.clear();
                                }
                                VertexTranslateTool translateTool = item instanceof PathAttachmentModel ? editorActionManager.pathTranslateTool : editorActionManager.meshTranslateTool;
                                translateTool.activeTarget = model;
                                translateTool.nudge(targetDelta.x, targetDelta.y, false);
                            }
                            model.updateAttachment();
                        }
                        isFirst = false;
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    long stateHash = UndoManager.getStateHash();
                    if (xAxis) {
                        editorActionManager.translateXStateHash = stateHash;
                    } else {
                        editorActionManager.translateYStateHash = stateHash;
                    }
                }
                catch (NumberFormatException ignored) {
                    // not a number: leave the selection unchanged
                }
                finally {
                    this.isUpdating = false;
                }
            }
        };
    }

    private ChangeListener createScaleListener(final NumericTextField field, final boolean xAxis) {
        return new ChangeListener() {
            private boolean isUpdating;

            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                field.setProgrammaticChangeEvents(false);
                if (this.isUpdating) {
                    return;
                }
                float inputScale = field.getValue();
                if (inputScale == 0.0f && !allowZeroScale) {
                    return;
                }
                this.isUpdating = true;
                try {
                    EditorActionManager editorActionManager = EditorGlobals.actions;
                    long prevHash = xAxis ? editorActionManager.scaleXStateHash : editorActionManager.scaleYStateHash;
                    if (UndoManager.getStateHash() != prevHash) {
                        UndoManager.beginGroup();
                    }
                    Object[] objectArray = editorActionManager.selected.orderedItems().items;
                    for (int j = 0; j < editorActionManager.selected.size; ++j) {
                        Object item = objectArray[j];
                        if (item instanceof BoneModel) {
                            BoneModel boneModel = (BoneModel)item;
                            float setupScale = xAxis ? boneModel.setupScaleX : boneModel.setupScaleY;
                            if (EditorGlobals.editor.animateMode && setupScale == 0.0f || boneModel.isFullyConstrained(true, false, false, false, false)) continue;
                            float oldScale = xAxis ? boneModel.getActiveScaleX() : boneModel.getActiveScaleY();
                            if (EditorGlobals.isEqual(oldScale, inputScale, ToolbarTransformSupport.SCALE_EPSILON)) continue;
                            UndoManager.record(boneModel);
                            if (xAxis) {
                                boneModel.setActiveScaleX(inputScale);
                                BoneTransformHelper.compensateScale(boneModel, oldScale, boneModel.getActiveScaleY());
                                BoneScaleTool.adjustSelectedScaleKeys(boneModel, boneModel.getActiveScaleX() - oldScale, 0.0f);
                            } else {
                                boneModel.setActiveScaleY(inputScale);
                                BoneTransformHelper.compensateScale(boneModel, boneModel.getActiveScaleX(), oldScale);
                                BoneScaleTool.adjustSelectedScaleKeys(boneModel, 0.0f, boneModel.getActiveScaleY() - oldScale);
                            }
                            boneModel.updateRuntimeBones();
                            continue;
                        }
                        if (item instanceof RegionAttachmentModel) {
                            UndoManager.record(item);
                            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)item;
                            float currentScale = xAxis ? regionAttachmentModel.scaleX : regionAttachmentModel.scaleY;
                            if (EditorGlobals.isEqual(currentScale, inputScale, ToolbarTransformSupport.SCALE_EPSILON)) continue;
                            if (xAxis) {
                                regionAttachmentModel.scaleX = inputScale;
                            } else {
                                regionAttachmentModel.scaleY = inputScale;
                            }
                            continue;
                        }
                        if (!(item instanceof VertexAttachmentModel)) continue;
                        UndoManager.record(item);
                        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)item;
                        float oldScale = xAxis ? vertexAttachmentModel.getScaleX() : vertexAttachmentModel.getScaleY();
                        if (EditorGlobals.isEqual(oldScale, inputScale, ToolbarTransformSupport.SCALE_EPSILON)) continue;
                        float scaleFactor = ToolbarTransformSupport.computeVertexScaleFactor(oldScale, inputScale);
                        VertexScaleTool.scaleVertices(
                            vertexAttachmentModel,
                            xAxis ? scaleFactor : 1.0f,
                            xAxis ? 1.0f : scaleFactor,
                            vertexAttachmentModel.getCenter(EditorGlobals.tempVec2A),
                            EditorGlobals.prefs.axisType);
                        UndoManager.record(vertexAttachmentModel);
                        if (xAxis) {
                            vertexAttachmentModel.setScaleX(inputScale);
                        } else {
                            vertexAttachmentModel.setScaleY(inputScale);
                        }
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    long stateHash = UndoManager.getStateHash();
                    if (xAxis) {
                        editorActionManager.scaleXStateHash = stateHash;
                    } else {
                        editorActionManager.scaleYStateHash = stateHash;
                    }
                }
                catch (NumberFormatException ignored) {
                    // not a number: leave the selection unchanged
                }
                finally {
                    this.isUpdating = false;
                }
            }
        };
    }

    private ChangeListener createShearListener(final NumericTextField field, final boolean xAxis) {
        return new ChangeListener() {
            private boolean isUpdating;

            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                field.setProgrammaticChangeEvents(false);
                if (this.isUpdating) {
                    return;
                }
                this.isUpdating = true;
                try {
                    float shear = ToolbarTransformSupport.wrapShearAngle(field.getValue());
                    EditorActionManager editorActionManager = EditorGlobals.actions;
                    long prevHash = xAxis ? editorActionManager.shearXStateHash : editorActionManager.shearYStateHash;
                    if (UndoManager.getStateHash() != prevHash) {
                        UndoManager.beginGroup();
                    }
                    UnstableOrderedSet<SkeletonModel> skeletons = new UnstableOrderedSet<>();
                    Object[] objectArray = editorActionManager.selected.orderedItems().items;
                    for (int j = 0; j < editorActionManager.selected.size; ++j) {
                        Object item = objectArray[j];
                        if (!(item instanceof BoneModel)) continue;
                        BoneModel bone = (BoneModel)item;
                        if (bone.isFullyConstrained(false, false, false, false, true)) continue;
                        UndoManager.record(bone);
                        float oldShearX = bone.getActiveShearX();
                        float oldShearY = bone.getActiveShearY();
                        float oldShear = xAxis ? oldShearX : oldShearY;
                        if (!EditorGlobals.isEqual(oldShear, shear, ToolbarTransformSupport.SHEAR_EPSILON)) {
                            if (xAxis) {
                                bone.setActiveShearX(shear);
                            } else {
                                bone.setActiveShearY(shear);
                            }
                        }
                        bone.updateRuntimeBones();
                        float appliedShear = xAxis ? bone.getActiveShearX() : bone.getActiveShearY();
                        float shearDelta = ToolbarTransformSupport.computeAxisShearDelta(oldShearX, oldShearY, appliedShear, xAxis);
                        BoneShearTool.adjustSelectedShearKeys(bone, xAxis ? shearDelta : 0.0f, xAxis ? 0.0f : shearDelta);
                        skeletons.add(bone.skeleton);
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    for (SkeletonModel skeleton : skeletons) {
                        skeleton.updateWorldTransform();
                    }
                    long stateHash = UndoManager.getStateHash();
                    if (xAxis) {
                        editorActionManager.shearXStateHash = stateHash;
                    } else {
                        editorActionManager.shearYStateHash = stateHash;
                    }
                }
                catch (NumberFormatException ignored) {
                    // not a number: leave the selection unchanged
                }
                finally {
                    this.isUpdating = false;
                }
            }
        };
    }

    private void buildTransformGroups() {
        float fieldWidth = MathUtils.clamp(FontMetricsCache.getNumberFieldWidth(5, this.translateXField), 40.0f, 46.0f);
        float fieldH = Math.max(22.0f, EditorGlobals.buttonHeight - 1.0f);
        float keyBtnW = 18.0f;

        this.rotLabel = this.createHudLabel("Rot", this.rotateButton);
        this.posXLabel = this.createHudLabel("X", this.translateButton);
        this.posYLabel = this.createHudLabel("Y", this.translateButton);
        this.scaleLabel = this.createHudLabel(EditorGlobals.localize("Scale"), this.scaleButton);
        this.shearLabel = this.createHudLabel(EditorGlobals.localize("Shear"), this.shearButton);

        this.rotGroup = new Table();
        this.rotGroup.add(this.rotLabel).padRight(2.0f);
        this.rotGroup.add(this.rotateField).size(fieldWidth, fieldH);
        this.rotGroup.add(this.rotateKeyButton).size(keyBtnW, fieldH).padLeft(-1.0f);

        this.posGroup = new Table();
        this.posGroup.add(this.posXLabel).padRight(2.0f);
        this.posGroup.add(this.translateXField).size(fieldWidth, fieldH);
        this.posGroup.add(this.posYLabel).padLeft(3.0f).padRight(2.0f);
        this.posGroup.add(this.translateYField).size(fieldWidth, fieldH);
        this.posGroup.add(this.translateKeyButton).size(keyBtnW, fieldH).padLeft(-1.0f);

        this.scaleGroup = new Table();
        this.scaleGroup.add(this.scaleLabel).padRight(2.0f);
        this.scaleGroup.add(this.scaleXField).size(fieldWidth, fieldH);
        this.scaleGroup.add(this.scaleYField).size(fieldWidth, fieldH).padLeft(-1.0f);
        this.scaleGroup.add(this.scaleKeyButton).size(keyBtnW, fieldH).padLeft(-1.0f);

        this.shearGroup = new Table();
        this.shearGroup.add(this.shearLabel).padRight(2.0f);
        this.shearGroup.add(this.shearXField).size(fieldWidth, fieldH);
        this.shearGroup.add(this.shearYField).size(fieldWidth, fieldH).padLeft(-1.0f);
        this.shearGroup.add(this.shearKeyButton).size(keyBtnW, fieldH).padLeft(-1.0f);

        this.refreshHudLabelHighlights();
    }

    private Label createHudLabel(String text, final ImageTextButton toolButton) {
        Label label = new Label(text, EditorGlobals.skin, "tooltip");
        label.setColor(UiTheme.current().textMuted);
        label.setTouchable(Touchable.enabled);
        label.addListener(new HoverCursorInputListener(EditorCursor.hand));
        label.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                toolButton.setChecked(true);
            }
        });
        return label;
    }

    private void refreshHudLabelHighlights() {
        if (this.rotLabel == null) {
            return;
        }
        UiTheme theme = UiTheme.current();
        this.rotLabel.setColor(this.rotateButton.isChecked() ? theme.accentCyan : theme.textMuted);
        Color posColor = this.translateButton.isChecked() ? theme.accentCyan : theme.textMuted;
        this.posXLabel.setColor(posColor);
        this.posYLabel.setColor(posColor);
        this.scaleLabel.setColor(this.scaleButton.isChecked() ? theme.accentCyan : theme.textMuted);
        this.shearLabel.setColor(this.shearButton.isChecked() ? theme.accentCyan : theme.textMuted);
    }

    private void buildOptionsPopover() {
        this.optionsPopover = new Table(EditorGlobals.skin);
        this.optionsPopover.setBackground(UiStyleNames.BG_HUD);
        this.optionsPopover.setTouchable(Touchable.enabled);
        this.optionsPopover.setVisible(false);
        this.optionsPopover.pad(8.0f, 10.0f, 8.0f, 10.0f);

        Label header = new Label(EditorGlobals.localize("Options").toUpperCase(), EditorGlobals.skin, UiStyleNames.LABEL_SECTION);
        ImageWidget selectIcon = new ImageWidget(EditorGlobals.skin.getDrawable("icon-optionsSelect"), Scaling.none);
        ImageWidget visIcon = new ImageWidget(EditorGlobals.skin.getDrawable("icon-optionsVisibility"), Scaling.none);
        ImageWidget nameIcon = new ImageWidget(EditorGlobals.skin.getDrawable("icon-optionsName"), Scaling.none);
        new EditorTooltip(selectIcon, EditorGlobals.localize("Select"));
        new EditorTooltip(visIcon, EditorGlobals.localize("Visibility"));
        new EditorTooltip(nameIcon, EditorGlobals.localize("Names"));

        this.optionsPopover.columnDefaults(0).left().padRight(10.0f);
        this.optionsPopover.columnDefaults(1).size(22.0f, 20.0f).center().padLeft(2.0f);
        this.optionsPopover.columnDefaults(2).size(22.0f, 20.0f).center().padLeft(2.0f);
        this.optionsPopover.columnDefaults(3).size(22.0f, 20.0f).center().padLeft(2.0f);

        this.optionsPopover.add(header).left().height(16.0f);
        this.optionsPopover.add(selectIcon).height(16.0f);
        this.optionsPopover.add(visIcon).height(16.0f);
        this.optionsPopover.add(nameIcon).height(16.0f).row();

        this.optionsPopover.add(new ImageWidget(EditorGlobals.skin.newDrawable("white", UiTheme.current().borderDefault)))
                .colspan(4).growX().height(1.0f).padTop(4.0f).padBottom(4.0f).row();

        Color rowTextColor = UiTheme.current().textSecondary;
        this.optionsPopover.add(EditorGlobals.localize("Bones"), "default", rowTextColor);
        this.optionsPopover.add(this.selectBonesButton);
        this.optionsPopover.add(this.showBonesButton);
        this.optionsPopover.add(this.boneNamesButton).row();

        this.optionsPopover.add(EditorGlobals.localize("Images"), "default", rowTextColor).padTop(2.0f);
        this.optionsPopover.add(this.selectRegionsButton).padTop(2.0f);
        this.optionsPopover.add(this.showRegionsButton).padTop(2.0f);
        this.optionsPopover.add(this.regionNamesButton).padTop(2.0f).row();

        this.optionsPopover.add(EditorGlobals.localize("Others"), "default", rowTextColor).padTop(2.0f);
        this.optionsPopover.add(this.selectOthersButton).padTop(2.0f);
        this.optionsPopover.add(this.showOthersButton).padTop(2.0f);
        this.optionsPopover.add(this.othersNamesButton).padTop(2.0f);

        this.optionsPopover.pack();
    }

    public static boolean shouldUseSingleRowHud(float canvasWidth, float singleRowPrefWidth) {
        return canvasWidth >= singleRowPrefWidth + 16.0f;
    }

    public void rebuildLayout() {
        this.rebuildHudRows(true);
        this.cachedPrefWidth = this.getPrefWidth();
        this.hudLayoutInitialized = true;
        this.hudSingleRowMode = true;
        this.pack();
    }

    public void updateResponsiveLayout(float canvasWidth) {
        boolean singleRow = shouldUseSingleRowHud(canvasWidth, this.cachedPrefWidth);
        if (!this.hudLayoutInitialized || this.isLayoutDirty || singleRow != this.hudSingleRowMode) {
            this.hudLayoutInitialized = true;
            this.isLayoutDirty = false;
            this.hudSingleRowMode = singleRow;
            this.rebuildHudRows(singleRow);
            this.pack();
        }
    }

    private void rebuildHudRows(boolean singleRow) {
        this.reset();
        this.pad(4.0f, 7.0f, 4.0f, 7.0f);
        this.defaults().center();
        if (singleRow) {
            this.add(this.mainToolbarDragButton).center().padRight(3.0f);
            this.add(this.rotGroup);
            this.add(this.hudDivider()).width(1.0f).growY().pad(2.0f, 3.0f, 2.0f, 3.0f);
            this.add(this.posGroup);
            this.add(this.hudDivider()).width(1.0f).growY().pad(2.0f, 3.0f, 2.0f, 3.0f);
            this.add(this.scaleGroup);
            this.add(this.hudDivider()).width(1.0f).growY().pad(2.0f, 3.0f, 2.0f, 3.0f);
            this.add(this.shearGroup);
        } else {
            Table topRow = new Table();
            topRow.add(this.rotGroup);
            topRow.add(this.hudDivider()).width(1.0f).growY().pad(2.0f, 4.0f, 2.0f, 4.0f);
            topRow.add(this.posGroup);
            Table bottomRow = new Table();
            bottomRow.add(this.scaleGroup);
            bottomRow.add(this.hudDivider()).width(1.0f).growY().pad(2.0f, 4.0f, 2.0f, 4.0f);
            bottomRow.add(this.shearGroup);
            this.add(topRow).center().row();
            this.add(bottomRow).center().padTop(3.0f);
        }
    }

    private ImageWidget hudDivider() {
        return new ImageWidget(EditorGlobals.skin.newDrawable("white", UiTheme.current().borderDefault));
    }

    public String getRotateText() {
        return this.rotateField != null ? this.rotateField.getText() : "";
    }

    public String getTranslateXText() {
        return this.translateXField != null ? this.translateXField.getText() : "";
    }

    public String getTranslateYText() {
        return this.translateYField != null ? this.translateYField.getText() : "";
    }

    public String getScaleXText() {
        return this.scaleXField != null ? this.scaleXField.getText() : "";
    }

    public String getScaleYText() {
        return this.scaleYField != null ? this.scaleYField.getText() : "";
    }

    public String getShearXText() {
        return this.shearXField != null ? this.shearXField.getText() : "";
    }

    public String getShearYText() {
        return this.shearYField != null ? this.shearYField.getText() : "";
    }

    public boolean hasActiveTransformValues() {
        return (this.rotateField != null && !this.rotateField.isDisabled())
                || (this.translateXField != null && !this.translateXField.isDisabled())
                || (this.scaleXField != null && !this.scaleXField.isDisabled())
                || (this.shearXField != null && !this.shearXField.isDisabled());
    }

    public String getActiveAxesLabel() {
        if (this.localButton != null && this.localButton.isChecked()) {
            return EditorGlobals.localize("Local");
        }
        if (this.parentButton != null && this.parentButton.isChecked()) {
            return EditorGlobals.localize("Parent");
        }
        return EditorGlobals.localize("World");
    }

    public void focusTransformControl(String key) {
        if (key == null) {
            return;
        }
        switch (key) {
            case "rotate" -> {
                if (this.rotateButton != null && !this.rotateButton.isDisabled()) {
                    this.rotateButton.setChecked(true);
                }
                if (this.rotateField != null && !this.rotateField.isDisabled() && EditorGlobals.stage != null) {
                    EditorGlobals.stage.setKeyboardFocus(this.rotateField);
                    this.rotateField.selectAll();
                }
            }
            case "translate" -> {
                if (this.translateButton != null && !this.translateButton.isDisabled()) {
                    this.translateButton.setChecked(true);
                }
                if (this.translateXField != null && !this.translateXField.isDisabled() && EditorGlobals.stage != null) {
                    EditorGlobals.stage.setKeyboardFocus(this.translateXField);
                    this.translateXField.selectAll();
                }
            }
            case "scale" -> {
                if (this.scaleButton != null && !this.scaleButton.isDisabled()) {
                    this.scaleButton.setChecked(true);
                }
                if (this.scaleXField != null && !this.scaleXField.isDisabled() && EditorGlobals.stage != null) {
                    EditorGlobals.stage.setKeyboardFocus(this.scaleXField);
                    this.scaleXField.selectAll();
                }
            }
            case "shear" -> {
                if (this.shearButton != null && !this.shearButton.isDisabled()) {
                    this.shearButton.setChecked(true);
                }
                if (this.shearXField != null && !this.shearXField.isDisabled() && EditorGlobals.stage != null) {
                    EditorGlobals.stage.setKeyboardFocus(this.shearXField);
                    this.shearXField.selectAll();
                }
            }
            default -> {
            }
        }
    }

     void switchTool(SelectionBox tool) {
        SelectionBox currentTool = EditorGlobals.actions.selectionBox;
        if (tool == currentTool) {
            return;
        }
        int previousModeKey = currentTool == EditorGlobals.actions.weightsTool ? 1 : 0;
        int nextModeKey = tool == EditorGlobals.actions.weightsTool ? 1 : 0;
        ToolSelectionSnapshot snapshot = this.toolSelections.get(previousModeKey);
        if (snapshot == null) {
            snapshot = new ToolSelectionSnapshot();
            this.toolSelections.put(previousModeKey, snapshot);
        }
        snapshot.selectedItems.clear();
        snapshot.selectedItems.addAll(EditorGlobals.actions.selected.orderedItems());
        snapshot.selectedVertices.clear();
        EditorGlobals.actions.copyVertexSelection(snapshot.selectedVertices, null, false);
        EditorGlobals.editor.cancelMode();
        if (previousModeKey != nextModeKey && nextModeKey == 0) {
            EditorGlobals.actions.clearSelection();
        }
        EditorGlobals.actions.setTool(tool);
        if (previousModeKey != nextModeKey) {
            EditorGlobals.actions.clear();
        }
        if (previousModeKey != nextModeKey && EditorGlobals.actions.selected.isEmpty()) {
            ToolSelectionSnapshot nextSnapshot = this.toolSelections.get(nextModeKey);
            if (nextSnapshot != null) {
                EditorGlobals.actions.selected.clear(64);
                EditorGlobals.actions.selectedVertices.clear();
                if (nextSnapshot.selectedItems.notEmpty()) {
                    EditorActionManager editorActionManager = EditorGlobals.actions;
                    if (editorActionManager.supportsTarget(editorActionManager.selectionBox, nextSnapshot.selectedItems.first())) {
                        for (Object item : nextSnapshot.selectedItems) {
                            EditorGlobals.actions.selected.add(item);
                        }
                        EditorGlobals.actions.restoreVertexSelection(nextSnapshot.selectedVertices);
                    }
                }
                EditorGlobals.actions.onSelectionChanged();
            }
        }
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (this.updateDelay > 0.0f) {
            this.updateDelay -= delta;
            Gdx.graphics.requestRendering();
            if (this.updateDelay <= 0.0f) {
                AnimationKeyStateManager.refreshKeyStates();
            }
        }
    }

    public void refreshTransformFields() {
        this.updateTransformFields(true, true, true, true, false);
    }

    public void updateTransformFields(boolean updateScale, boolean updateRotation, boolean updateTranslate, boolean updateShear, boolean includeFocused) {
        if (this.updateDelay <= 0.0f) {
            AnimationKeyStateManager.refreshKeyStates();
        } else {
            this.updateDelay = 0.1f;
            Gdx.graphics.requestRendering();
        }
        boolean hasVisibleAnimation = false;
        if (EditorGlobals.editor.animateMode) {
            int skeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int j = 0; j < skeletonCount; ++j) {
                SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
                if (skeletonModel.visible && skeletonModel.getSelectedAnimation(true) != null) {
                    hasVisibleAnimation = true;
                    break;
                }
            }
        }
        if (EditorGlobals.editor.animateMode && !hasVisibleAnimation) {
            if (!this.showingNoAnimationTooltips) {
                this.showingNoAnimationTooltips = true;
                this.rotateKeyButton.addListener(this.noAnimRotateTooltip);
                this.scaleKeyButton.addListener(this.noAnimScaleTooltip);
                this.translateKeyButton.addListener(this.noAnimTranslateTooltip);
                this.shearKeyButton.addListener(this.noAnimShearTooltip);
                this.rotateKeyButton.removeListener(this.rotateKeyTooltip);
                this.scaleKeyButton.removeListener(this.scaleKeyTooltip);
                this.translateKeyButton.removeListener(this.translateKeyTooltip);
                this.shearKeyButton.removeListener(this.shearKeyTooltip);
            }
        } else if (this.showingNoAnimationTooltips) {
            this.showingNoAnimationTooltips = false;
            this.rotateKeyButton.removeListener(this.noAnimRotateTooltip);
            this.scaleKeyButton.removeListener(this.noAnimScaleTooltip);
            this.translateKeyButton.removeListener(this.noAnimTranslateTooltip);
            this.shearKeyButton.removeListener(this.noAnimShearTooltip);
            this.rotateKeyButton.addListener(this.rotateKeyTooltip);
            this.scaleKeyButton.addListener(this.scaleKeyTooltip);
            this.translateKeyButton.addListener(this.translateKeyTooltip);
            this.shearKeyButton.addListener(this.shearKeyTooltip);
        }
        boolean updateTranslateX = updateTranslate;
        boolean updateTranslateY = updateTranslate;
        boolean updateScaleX = updateScale;
        boolean updateShearX = updateShear;
        boolean updateScaleY = updateScale;
        boolean updateShearY = updateShear;
        if (!includeFocused) {
            Actor focusedActor = EditorGlobals.stage.getKeyboardFocus();
            if (focusedActor == this.translateXField) {
                updateTranslateX = false;
            } else if (focusedActor == this.translateYField) {
                updateTranslateY = false;
            } else if (focusedActor == this.scaleXField) {
                updateScaleX = false;
            } else if (focusedActor == this.scaleYField) {
                updateScaleY = false;
            } else if (focusedActor == this.rotateField) {
                updateRotation = false;
            } else if (focusedActor == this.shearXField) {
                updateShearX = false;
            } else if (focusedActor == this.shearYField) {
                updateShearY = false;
            }
        }
        Object selectedItem = EditorGlobals.editor.hasSelection() ? EditorGlobals.editor.selectionMgr.selected.orderedItems().first() : null;
        if (selectedItem == null || EditorGlobals.editor.selectionMgr instanceof MeshEditMode || EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            if (updateTranslateX) {
                this.translateXField.setText("");
            }
            if (updateTranslateY) {
                this.translateYField.setText("");
            }
            if (updateScaleX) {
                this.scaleXField.setText("");
            }
            if (updateScaleY) {
                this.scaleYField.setText("");
            }
            if (updateRotation) {
                this.rotateField.setText("");
            }
            if (updateShearX) {
                this.shearXField.setText("");
            }
            if (updateShearY) {
                this.shearYField.setText("");
            }
        } else if (selectedItem instanceof VertexAttachmentModel) {
            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)selectedItem;
            Vector2 position = vertexAttachmentModel.getCenter(EditorGlobals.tempVec2A);
            if (updateScaleX) {
                this.scaleXField.setValue(vertexAttachmentModel.getScaleX());
            }
            if (updateScaleY) {
                this.scaleYField.setValue(vertexAttachmentModel.getScaleY());
            }
            if (updateShearX) {
                this.shearXField.setText("");
            }
            if (updateShearY) {
                this.shearYField.setText("");
            }
            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                if (updateTranslateX) {
                    this.translateXField.setValue(position.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(position.y);
                }
                if (updateRotation) {
                    this.rotateField.setValue(vertexAttachmentModel.getActiveRotation() + vertexAttachmentModel.slot.bone.getWorldRotationX());
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int vertexWorldCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < vertexWorldCount; ++j) {
                    VertexAttachmentModel worldVertexCandidate = (VertexAttachmentModel)objectArray[j];
                    if (worldVertexCandidate == vertexAttachmentModel) continue;
                    Vector2 worldVertexPos = worldVertexCandidate.getCenter(EditorGlobals.tempVec2B);
                    if (updateTranslateX && worldVertexPos.x != position.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && worldVertexPos.y != position.y) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && worldVertexCandidate.getScaleX() != vertexAttachmentModel.getScaleX()) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && worldVertexCandidate.getScaleY() != vertexAttachmentModel.getScaleY()) {
                        this.scaleYField.setText("");
                    }
                    if (!updateRotation || worldVertexCandidate.getActiveRotation() == vertexAttachmentModel.getActiveRotation()) continue;
                    this.rotateField.setText("");
                }
            } else if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                EditorGlobals.rotateVector(vertexAttachmentModel.toLocal(position), -vertexAttachmentModel.getActiveRotation());
                if (updateTranslateX) {
                    this.translateXField.setValue(position.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(position.y);
                }
                if (updateRotation) {
                    this.rotateField.setValue(vertexAttachmentModel.getActiveRotation());
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int vertexLocalCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < vertexLocalCount; ++j) {
                    VertexAttachmentModel localVertexCandidate = (VertexAttachmentModel)objectArray[j];
                    if (localVertexCandidate == vertexAttachmentModel) continue;
                    Vector2 localVertexPos = EditorGlobals.rotateVector(localVertexCandidate.toLocal(localVertexCandidate.getCenter(EditorGlobals.tempVec2B)), -localVertexCandidate.getActiveRotation());
                    if (updateTranslateX && localVertexPos.x != position.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && localVertexPos.y != position.y) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && localVertexCandidate.getScaleX() != vertexAttachmentModel.getScaleX()) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && localVertexCandidate.getScaleY() != vertexAttachmentModel.getScaleY()) {
                        this.scaleYField.setText("");
                    }
                    if (!updateRotation || localVertexCandidate.getActiveRotation() == vertexAttachmentModel.getActiveRotation()) continue;
                    this.rotateField.setText("");
                }
            } else {
                vertexAttachmentModel.toLocal(position);
                if (updateTranslateX) {
                    this.translateXField.setValue(position.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(position.y);
                }
                if (updateRotation) {
                    this.rotateField.setValue(vertexAttachmentModel.getActiveRotation());
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int vertexParentCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < vertexParentCount; ++j) {
                    VertexAttachmentModel parentVertexCandidate = (VertexAttachmentModel)objectArray[j];
                    if (parentVertexCandidate == vertexAttachmentModel) continue;
                    Vector2 parentVertexPos = parentVertexCandidate.toLocal(parentVertexCandidate.getCenter(EditorGlobals.tempVec2B));
                    if (updateTranslateX && parentVertexPos.x != position.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && parentVertexPos.y != position.y) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && parentVertexCandidate.getScaleX() != vertexAttachmentModel.getScaleX()) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && parentVertexCandidate.getScaleY() != vertexAttachmentModel.getScaleY()) {
                        this.scaleYField.setText("");
                    }
                    if (!updateRotation || parentVertexCandidate.getActiveRotation() == vertexAttachmentModel.getActiveRotation()) continue;
                    this.rotateField.setText("");
                }
            }
        } else if (selectedItem instanceof BoneModel) {
            BoneModel bone = (BoneModel)selectedItem;
            if (updateShearX) {
                this.shearXField.setValue(bone.getActiveShearX());
            }
            if (updateShearY) {
                this.shearYField.setValue(bone.getActiveShearY());
            }
            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                if (updateTranslateX) {
                    this.translateXField.setValue(bone.getWorldX());
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(bone.getWorldY());
                }
                if (updateScaleX) {
                    this.scaleXField.setValue(bone.getWorldScaleX());
                }
                if (updateScaleY) {
                    this.scaleYField.setValue(bone.getWorldScaleY());
                }
                if (updateRotation) {
                    this.rotateField.setValue(bone.getWorldRotationX());
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int boneWorldCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < boneWorldCount; ++j) {
                    BoneModel worldBoneCandidate = (BoneModel)objectArray[j];
                    if (worldBoneCandidate == bone) continue;
                    if (updateTranslateX && worldBoneCandidate.getWorldX() != bone.getWorldX()) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && worldBoneCandidate.getWorldY() != bone.getWorldY()) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && worldBoneCandidate.getWorldScaleX() != bone.getWorldScaleX()) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && worldBoneCandidate.getWorldScaleY() != bone.getWorldScaleY()) {
                        this.scaleYField.setText("");
                    }
                    if (updateRotation && worldBoneCandidate.getWorldRotationX() != bone.getWorldRotationX()) {
                        this.rotateField.setText("");
                    }
                    if (updateShearX && worldBoneCandidate.getActiveShearX() != bone.getActiveShearX()) {
                        this.shearXField.setText("");
                    }
                    if (!updateShearY || worldBoneCandidate.getActiveShearY() == bone.getActiveShearY()) continue;
                    this.shearYField.setText("");
                }
            } else if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                Vector2 bonePosition = EditorGlobals.rotateVector(EditorGlobals.tempVec2(bone.getActiveX(), bone.getActiveY()), -bone.getActiveRotation());
                if (updateTranslateX) {
                    this.translateXField.setValue(bonePosition.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(bonePosition.y);
                }
                if (updateScaleX) {
                    this.scaleXField.setValue(bone.getActiveScaleX());
                }
                if (updateScaleY) {
                    this.scaleYField.setValue(bone.getActiveScaleY());
                }
                if (updateRotation) {
                    this.rotateField.setValue(bone.getActiveRotation());
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int boneLocalCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < boneLocalCount; ++j) {
                    BoneModel localBoneCandidate = (BoneModel)objectArray[j];
                    if (localBoneCandidate == bone) continue;
                    Vector2 localBonePos = EditorGlobals.rotateVector(EditorGlobals.setTempVec2B(localBoneCandidate.getActiveX(), localBoneCandidate.getActiveY()), -localBoneCandidate.getActiveRotation());
                    if (updateTranslateX && localBonePos.x != bonePosition.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && localBonePos.y != bonePosition.y) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && localBoneCandidate.getActiveScaleX() != bone.getActiveScaleX()) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && localBoneCandidate.getActiveScaleY() != bone.getActiveScaleY()) {
                        this.scaleYField.setText("");
                    }
                    if (updateRotation && localBoneCandidate.getActiveRotation() != bone.getActiveRotation()) {
                        this.rotateField.setText("");
                    }
                    if (updateShearX && localBoneCandidate.getActiveShearX() != bone.getActiveShearX()) {
                        this.shearXField.setText("");
                    }
                    if (!updateShearY || localBoneCandidate.getActiveShearY() == bone.getActiveShearY()) continue;
                    this.shearYField.setText("");
                }
            } else {
                if (updateTranslateX) {
                    this.translateXField.setValue(bone.getActiveX());
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(bone.getActiveY());
                }
                if (updateScaleX) {
                    this.scaleXField.setValue(bone.getActiveScaleX());
                }
                if (updateScaleY) {
                    this.scaleYField.setValue(bone.getActiveScaleY());
                }
                if (updateRotation) {
                    this.rotateField.setValue(bone.getActiveRotation());
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int boneParentCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < boneParentCount; ++j) {
                    BoneModel parentBoneCandidate = (BoneModel)objectArray[j];
                    if (parentBoneCandidate == bone) continue;
                    if (updateTranslateX && parentBoneCandidate.getActiveX() != bone.getActiveX()) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && parentBoneCandidate.getActiveY() != bone.getActiveY()) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && parentBoneCandidate.getActiveScaleX() != bone.getActiveScaleX()) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && parentBoneCandidate.getActiveScaleY() != bone.getActiveScaleY()) {
                        this.scaleYField.setText("");
                    }
                    if (updateRotation && parentBoneCandidate.getActiveRotation() != bone.getActiveRotation()) {
                        this.rotateField.setText("");
                    }
                    if (updateShearX && parentBoneCandidate.getActiveShearX() != bone.getActiveShearX()) {
                        this.shearXField.setText("");
                    }
                    if (!updateShearY || parentBoneCandidate.getActiveShearY() == bone.getActiveShearY()) continue;
                    this.shearYField.setText("");
                }
            }
        } else if (selectedItem instanceof RegionAttachmentModel) {
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)selectedItem;
            if (updateShearX) {
                this.shearXField.setText("");
            }
            if (updateShearY) {
                this.shearYField.setText("");
            }
            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                Vector2 worldPosition = regionAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
                if (updateTranslateX) {
                    this.translateXField.setValue(worldPosition.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(worldPosition.y);
                }
                if (updateScaleX) {
                    this.scaleXField.setValue(regionAttachmentModel.scaleX);
                }
                if (updateScaleY) {
                    this.scaleYField.setValue(regionAttachmentModel.scaleY);
                }
                float firstWorldRotation = 0.0f;
                if (updateRotation) {
                    float worldRotation = ToolbarTransformSupport.attachmentLocalToWorldRotation(
                        regionAttachmentModel.rotation,
                        regionAttachmentModel.slot.bone.getWorldRotationX(),
                        regionAttachmentModel.slot.bone.getWorldScaleX());
                    this.rotateField.setValue(worldRotation);
                    firstWorldRotation = EditorGlobals.positiveAngle(worldRotation);
                }
                Object[] regionWorldItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int regionWorldCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < regionWorldCount; ++j) {
                    RegionAttachmentModel worldRegionCandidate = (RegionAttachmentModel)regionWorldItems[j];
                    if (worldRegionCandidate == regionAttachmentModel) continue;
                    Vector2 worldRegionPos = worldRegionCandidate.getWorldPosition(EditorGlobals.tempVec2B);
                    if (updateTranslateX && worldRegionPos.x != worldPosition.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && worldRegionPos.y != worldPosition.y) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && worldRegionCandidate.scaleX != regionAttachmentModel.scaleX) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && worldRegionCandidate.scaleY != regionAttachmentModel.scaleY) {
                        this.scaleYField.setText("");
                    }
                    if (!updateRotation || ToolbarTransformSupport.worldAttachmentRotationsMatch(
                        firstWorldRotation,
                        worldRegionCandidate.rotation,
                        worldRegionCandidate.slot.bone.getWorldRotationX(),
                        worldRegionCandidate.slot.bone.getWorldScaleX(),
                        1.0E-4f)) continue;
                    this.rotateField.setText("");
                }
            } else if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                Vector2 vector = EditorGlobals.rotateVector(EditorGlobals.tempVec2(regionAttachmentModel.x, regionAttachmentModel.y), -regionAttachmentModel.rotation);
                if (updateTranslateX) {
                    this.translateXField.setValue(vector.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(vector.y);
                }
                if (updateScaleX) {
                    this.scaleXField.setValue(regionAttachmentModel.scaleX);
                }
                if (updateScaleY) {
                    this.scaleYField.setValue(regionAttachmentModel.scaleY);
                }
                if (updateRotation) {
                    this.rotateField.setValue(regionAttachmentModel.rotation);
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int regionLocalCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < regionLocalCount; ++j) {
                    RegionAttachmentModel localRegionCandidate = (RegionAttachmentModel)objectArray[j];
                    if (localRegionCandidate == regionAttachmentModel) continue;
                    Vector2 localRegionPos = EditorGlobals.rotateVector(EditorGlobals.setTempVec2B(localRegionCandidate.x, localRegionCandidate.y), -localRegionCandidate.rotation);
                    if (updateTranslateX && localRegionPos.x != vector.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && localRegionPos.y != vector.y) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && localRegionCandidate.scaleX != regionAttachmentModel.scaleX) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && localRegionCandidate.scaleY != regionAttachmentModel.scaleY) {
                        this.scaleYField.setText("");
                    }
                    if (!updateRotation || localRegionCandidate.rotation == regionAttachmentModel.rotation) continue;
                    this.rotateField.setText("");
                }
            } else {
                if (updateTranslateX) {
                    this.translateXField.setValue(regionAttachmentModel.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(regionAttachmentModel.y);
                }
                if (updateScaleX) {
                    this.scaleXField.setValue(regionAttachmentModel.scaleX);
                }
                if (updateScaleY) {
                    this.scaleYField.setValue(regionAttachmentModel.scaleY);
                }
                if (updateRotation) {
                    this.rotateField.setValue(regionAttachmentModel.rotation);
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int regionParentCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < regionParentCount; ++j) {
                    RegionAttachmentModel parentRegionCandidate = (RegionAttachmentModel)objectArray[j];
                    if (parentRegionCandidate == regionAttachmentModel) continue;
                    if (updateTranslateX && parentRegionCandidate.x != regionAttachmentModel.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && parentRegionCandidate.y != regionAttachmentModel.y) {
                        this.translateYField.setText("");
                    }
                    if (updateScaleX && parentRegionCandidate.scaleX != regionAttachmentModel.scaleX) {
                        this.scaleXField.setText("");
                    }
                    if (updateScaleY && parentRegionCandidate.scaleY != regionAttachmentModel.scaleY) {
                        this.scaleYField.setText("");
                    }
                    if (!updateRotation || parentRegionCandidate.rotation == regionAttachmentModel.rotation) continue;
                    this.rotateField.setText("");
                }
            }
        } else if (selectedItem instanceof PointAttachmentModel) {
            PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)selectedItem;
            if (updateShearX) {
                this.shearXField.setText("");
            }
            if (updateShearY) {
                this.shearYField.setText("");
            }
            if (updateScaleX) {
                this.scaleXField.setText("");
            }
            if (updateScaleY) {
                this.scaleYField.setText("");
            }
            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                Vector2 worldPosition = pointAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
                if (updateTranslateX) {
                    this.translateXField.setValue(worldPosition.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(worldPosition.y);
                }
                float firstWorldRotation = 0.0f;
                if (updateRotation) {
                    float worldRotation = ToolbarTransformSupport.attachmentLocalToWorldRotation(
                        pointAttachmentModel.rotation,
                        pointAttachmentModel.slot.bone.getWorldRotationX(),
                        pointAttachmentModel.slot.bone.getWorldScaleX());
                    this.rotateField.setValue(worldRotation);
                    firstWorldRotation = EditorGlobals.positiveAngle(worldRotation);
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int pointWorldCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < pointWorldCount; ++j) {
                    PointAttachmentModel worldPointCandidate = (PointAttachmentModel)objectArray[j];
                    if (worldPointCandidate == pointAttachmentModel) continue;
                    Vector2 worldPointPos = worldPointCandidate.getWorldPosition(EditorGlobals.tempVec2B);
                    if (updateTranslateX && worldPointPos.x != worldPosition.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && worldPointPos.y != worldPosition.y) {
                        this.translateYField.setText("");
                    }
                    if (!updateRotation || ToolbarTransformSupport.worldAttachmentRotationsMatch(
                        firstWorldRotation,
                        worldPointCandidate.rotation,
                        worldPointCandidate.slot.bone.getWorldRotationX(),
                        worldPointCandidate.slot.bone.getWorldScaleX(),
                        1.0E-5f)) continue;
                    this.rotateField.setText("");
                }
            } else if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                Vector2 vector = EditorGlobals.rotateVector(EditorGlobals.tempVec2(pointAttachmentModel.x, pointAttachmentModel.y), -pointAttachmentModel.rotation);
                if (updateTranslateX) {
                    this.translateXField.setValue(vector.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(vector.y);
                }
                if (updateRotation) {
                    this.rotateField.setValue(pointAttachmentModel.rotation);
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int pointLocalCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < pointLocalCount; ++j) {
                    PointAttachmentModel localPointCandidate = (PointAttachmentModel)objectArray[j];
                    if (localPointCandidate == pointAttachmentModel) continue;
                    Vector2 localPointPos = EditorGlobals.rotateVector(EditorGlobals.setTempVec2B(localPointCandidate.x, localPointCandidate.y), -localPointCandidate.rotation);
                    if (updateTranslateX && localPointPos.x != vector.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && localPointPos.y != vector.y) {
                        this.translateYField.setText("");
                    }
                    if (!updateRotation || localPointCandidate.rotation == pointAttachmentModel.rotation) continue;
                    this.rotateField.setText("");
                }
            } else {
                if (updateTranslateX) {
                    this.translateXField.setValue(pointAttachmentModel.x);
                }
                if (updateTranslateY) {
                    this.translateYField.setValue(pointAttachmentModel.y);
                }
                if (updateRotation) {
                    this.rotateField.setValue(pointAttachmentModel.rotation);
                }
                Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                int pointParentCount = EditorGlobals.editor.selectionMgr.selected.size;
                for (int j = 0; j < pointParentCount; ++j) {
                    PointAttachmentModel parentPointCandidate = (PointAttachmentModel)objectArray[j];
                    if (parentPointCandidate == pointAttachmentModel) continue;
                    if (updateTranslateX && parentPointCandidate.x != pointAttachmentModel.x) {
                        this.translateXField.setText("");
                    }
                    if (updateTranslateY && parentPointCandidate.y != pointAttachmentModel.y) {
                        this.translateYField.setText("");
                    }
                    if (!updateRotation || parentPointCandidate.rotation == pointAttachmentModel.rotation) continue;
                    this.rotateField.setText("");
                }
            }
        }
        ImageTextButton toolButton = this.getToolButton(EditorGlobals.editor.selectionMgr.selectionBox);
        if (toolButton != null) {
            toolButton.setChecked(true);
        }
        boolean keysDisabled;
        updateScaleY = keysDisabled = !EditorGlobals.editor.animateMode || !(selectedItem instanceof BoneModel) || ((BoneModel)selectedItem).skeleton.getSelectedAnimation(true) == null || EditorGlobals.editor.isPlayingAnimation();
        this.translateKeyButton.setDisabled(updateScaleY);
        updateScaleY = keysDisabled;
        this.scaleKeyButton.setDisabled(updateScaleY);
        updateScaleY = keysDisabled;
        this.rotateKeyButton.setDisabled(updateScaleY);
        updateScaleY = keysDisabled;
        this.shearKeyButton.setDisabled(updateScaleY);
        if (!keysDisabled) {
            this.translateKeyButton.setStyle(EditorGlobals.ui.keyLeftStyles[AnimationKeyStateManager.getSelectedBonesState(TranslateTimeline.class) - 1]);
            this.scaleKeyButton.setStyle(EditorGlobals.ui.keyLeftStyles[AnimationKeyStateManager.getSelectedBonesState(ScaleTimeline.class) - 1]);
            this.rotateKeyButton.setStyle(EditorGlobals.ui.keyLeftStyles[AnimationKeyStateManager.getSelectedBonesState(RotateTimeline.class) - 1]);
            this.shearKeyButton.setStyle(EditorGlobals.ui.keyLeftStyles[AnimationKeyStateManager.getSelectedBonesState(ShearTimeline.class) - 1]);
        }
        this.refreshHudLabelHighlights();
        if (EditorGlobals.ui != null && EditorGlobals.ui.statusBarPanel != null) {
            EditorGlobals.ui.statusBarPanel.refreshToolAndAxis();
        }
    }

    public ImageTextButton getToolButton(SelectionBox tool) {
        if (tool == EditorGlobals.actions.shearTool) {
            return this.shearButton;
        }
        if (tool == EditorGlobals.actions.scaleTool || tool == EditorGlobals.actions.regionScaleTool || tool instanceof VertexScaleTool) {
            return this.scaleButton;
        }
        if (tool == EditorGlobals.actions.rotateTool || tool == EditorGlobals.actions.regionRotateTool || tool instanceof VertexRotateTool) {
            return this.rotateButton;
        }
        if (tool == EditorGlobals.actions.translateTool || tool == EditorGlobals.actions.regionTranslateTool || tool instanceof VertexTranslateTool) {
            return this.translateButton;
        }
        if (tool == EditorGlobals.actions.poseTool) {
            return this.poseButton;
        }
        if (tool == EditorGlobals.actions.weightsTool) {
            return this.weightsButton;
        }
        if (tool == EditorGlobals.actions.createTool) {
            return this.createButton;
        }
        return null;
    }

    static final class SelectBonesChangeListener extends ChangeListener {
        private MainToolbar mainToolbar;

        SelectBonesChangeListener(MainToolbar mainToolbar) {
            this.mainToolbar = mainToolbar;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            EditorGlobals.prefs.selectBones = this.mainToolbar.selectBonesButton.isChecked();
            EditorGlobals.prefs.save();
            EditorGlobals.editor.selectionMgr.onSelectionChanged();
        }
    }

    static final class ToolbarDragListener extends DragListener {
        private float dragOffset;
        private Stack stack;
        private MainToolbar mainToolbar;

        ToolbarDragListener(MainToolbar mainToolbar, Stack stack) {
            this.mainToolbar = mainToolbar;
            this.stack = stack;
            this.setTapSquareSize(0.0f);
        }

        @Override
        public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
            if (this.mainToolbar.mainToolbarDragButton.isChecked()) {
                return;
            }
            EditorGlobals.finishActions(this.mainToolbar.mainToolbarDragButton);
            this.mainToolbar.mainToolbarDragButton.getColor().a = 0.45f;
            this.mainToolbar.mainToolbarDragButton.addAction(Actions.sequence(Actions.delay(0.2f), Actions.fadeIn(1.0f, Interpolation.pow2In)));
        }

        @Override
        public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
            if (this.mainToolbar.mainToolbarDragButton.isChecked()) {
                return;
            }
            this.mainToolbar.mainToolbarDragButton.clearActions();
            this.mainToolbar.mainToolbarDragButton.addAction(Actions.alpha(0.45f, 1.0f, Interpolation.pow2Out));
        }

        @Override
        public void dragStart(InputEvent inputEvent, float x, float y, int pointer) {
            if (!this.mainToolbar.mainToolbarDragButton.isChecked()) {
                return;
            }
            float maxSlide = this.stack.getWidth() - EditorGlobals.ui.mainToolbar.getWidth() - 12.0f;
            if (maxSlide <= 0.0f) {
                return;
            }
            EditorGlobals.stage.cancelTouchFocusExcept(this, this.mainToolbar.mainToolbarDragButton);
            float localX = this.stack.stageToLocalCoordinates(EditorGlobals.tempVec2A.set(inputEvent.getStageX(), 0.0f)).x;
            this.dragOffset = EditorGlobals.prefs.toolbarPosition - (localX - 6.0f) / maxSlide;
        }

        @Override
        public void drag(InputEvent inputEvent, float x, float y, int pointer) {
            if (this.mainToolbar.mainToolbarDragButton.isDisabled() || !this.mainToolbar.mainToolbarDragButton.isChecked()) {
                return;
            }
            float maxSlide = this.stack.getWidth() - EditorGlobals.ui.mainToolbar.getWidth() - 12.0f;
            if (maxSlide <= 0.0f) {
                return;
            }
            float localX = this.stack.stageToLocalCoordinates(EditorGlobals.tempVec2A.set(inputEvent.getStageX(), 0.0f)).x;
            EditorGlobals.prefs.toolbarPosition = MathUtils.clamp((localX - 6.0f) / maxSlide + this.dragOffset, 0.0f, 1.0f);
            this.stack.invalidateHierarchy();
        }
    }
}
