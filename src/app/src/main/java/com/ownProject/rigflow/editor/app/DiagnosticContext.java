package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;
import com.badlogic.gdx.utils.ObjectIntMap;
import com.badlogic.gdx.utils.ObjectIntMap.Entry;
import com.badlogic.gdx.utils.Queue;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.tree.ItemTree;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.ItemTreeNodeEditWidget;
import com.ownProject.rigflow.editor.tree.ItemTreeNodeLabel;
import com.ownProject.rigflow.editor.tree.SelectionHistory;
import com.ownProject.rigflow.editor.ui.color.ColorPickerSquare;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.widget.IconListWidget;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBoxList;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import java.util.Iterator;

public final class DiagnosticContext {
    public static final DiagnosticTypeFilter inputLogger = new DiagnosticTypeFilter();
    private static final Queue<String> breadcrumbs = new Queue<>();
    public static boolean isLoggingSuspended;
    private static Object breadcrumbLock = new Object();

    public static String getMemoryInfo() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        long maxMemory = runtime.maxMemory();
        long availableMemory = freeMemory + (maxMemory - totalMemory);
        return "Available / max: " + EditorGlobals.formatBytes(availableMemory) + " / " + EditorGlobals.formatBytes(maxMemory) + " (" + EditorGlobals.roundToString((float)((double)availableMemory / (double)maxMemory * 100.0), 1) + "%)\nAllocated / max: " + EditorGlobals.formatBytes(totalMemory) + " / " + EditorGlobals.formatBytes(maxMemory) + " (" + EditorGlobals.roundToString((float)((double)totalMemory / (double)maxMemory * 100.0), 1) + "%)\nUsed / allocated: " + EditorGlobals.formatBytes(usedMemory) + " / " + EditorGlobals.formatBytes(totalMemory) + " (" + EditorGlobals.roundToString((float)((double)usedMemory / (double)totalMemory * 100.0), 1) + "%)";
    }

    public static String summarizeNodeTypes(Array<ItemTreeNode> gdxArray) {
        ObjectIntMap<String> classCounts = new ObjectIntMap<>(gdxArray.size);
        for (ItemTreeNode node : gdxArray) {
            UndoableModel model = (UndoableModel)node.getValue();
            classCounts.getAndIncrement(model == null ? "null" : model.getClass().getName(), 0, 1);
        }
        return DiagnosticContext.formatCounts(classCounts);
    }

    private static String formatCounts(ObjectIntMap<String> counts) {
        CharArray builder = new CharArray(64);
        Iterator<Entry<String>> entries = counts.entries();
        while (entries.hasNext()) {
            Entry<String> entry = entries.next();
            if (builder.notEmpty()) {
                builder.append(", ");
            }
            builder.append(entry.key);
            builder.append(" x");
            builder.append(entry.value, 0);
        }
        return "[" + builder.toString() + "]";
    }

    public static void addBreadcrumb(String message) {
        if (isLoggingSuspended) {
            return;
        }
        synchronized (breadcrumbLock) {
            if (breadcrumbs.notEmpty()) {
                String lastMessage = breadcrumbs.last();
                if (lastMessage.startsWith(message)) {
                    try {
                        int countIndex = lastMessage.lastIndexOf(" x");
                        message = countIndex == -1 ? message + " x2" : message + " x" + (Integer.parseInt(lastMessage.substring(countIndex + 2)) + 1);
                        breadcrumbs.removeLast();
                    }
                    catch (Exception ignored) {
                        // the text after the last " x" is not a repeat count: add the message as a new entry
                    }
                }
            }
            breadcrumbs.addLast(message);
            if (DiagnosticContext.breadcrumbs.size > 40) {
                breadcrumbs.removeFirst();
            }
        }
    }

    public static void removeLastBreadcrumb() {
        synchronized (breadcrumbLock) {
            if (breadcrumbs.notEmpty()) {
                breadcrumbs.removeLast();
            }
        }
    }

    private static String describeTreeNode(ItemTreeNode itemTreeNode) {
        if (itemTreeNode == null) {
            return "[null]";
        }
        ItemTreeNodeLabel label = (ItemTreeNodeLabel)itemTreeNode.getActor();
        return label.getText() + " [" + itemTreeNode.getIcon() + "] (" + ((UndoableModel)itemTreeNode.getValue()).getClass().getName() + ")";
    }

    public static void logActorClick(Actor actor, float x, float y) {
        boolean appendClassName = true;
        String description;
        if (actor.getName() != null) {
            description = actor.getName();
        } else if (actor instanceof ImageTextButton) {
            ImageTextButton imageTextButton = (ImageTextButton)actor;
            Actor imageActor = imageTextButton.getImage();
            Drawable gdxDrawable = imageActor instanceof Image ? ((Image)imageActor).getDrawable() : ((ImageWidget)imageActor).drawable;
            String drawableName = gdxDrawable == null ? "" : gdxDrawable.toString();
            if (drawableName.isEmpty()) {
                drawableName = imageTextButton.getClass().getName();
            }
            description = "imgtxtbutton|" + imageTextButton.getText() + " [" + drawableName + "]";
        } else if (actor instanceof ItemTreeNodeEditWidget) {
            SelectionHistory eyeHistory = EditorGlobals.selectionHistory;
            ItemTreeNode eyeNode = (ItemTreeNode)eyeHistory.getNodeAt(eyeHistory.stageToLocalCoordinates(EditorGlobals.tempVec2A.set(x, y)).y);
            description = "eye|" + DiagnosticContext.describeTreeNode(eyeNode);
            appendClassName = false;
        } else if (actor instanceof ImageButton) {
            ImageButton imageButton = (ImageButton)actor;
            Actor buttonImage = imageButton.getImage();
            Drawable buttonDrawable = buttonImage instanceof Image ? ((Image)buttonImage).getDrawable() : ((ImageWidget)buttonImage).drawable;
            String drawableName = buttonDrawable == null ? "" : buttonDrawable.toString();
            if (drawableName.isEmpty()) {
                drawableName = "[" + imageButton.getClass().getName() + "]";
            }
            description = "imgbutton|" + drawableName;
        } else if (actor instanceof CheckBox) {
            description = "check|" + ((CheckBox)actor).getText().toString();
        } else if (actor instanceof TextButton) {
            description = "txtbutton|" + ((TextButton)actor).getText().toString();
        } else if (actor instanceof ColorPreviewButton) {
            description = "colorbutton";
        } else if (actor instanceof SelectBox) {
            SelectBox<?> selectBox = (SelectBox<?>)actor;
            description = "select|" + selectBox.getSelectedIndex() + "|" + selectBox.getSelected();
        } else if (actor instanceof IconSelectBox) {
            IconSelectBox iconSelectBox = (IconSelectBox)actor;
            description = "iconselect|" + iconSelectBox.getSelectedIndex() + "|" + iconSelectBox.getSelected();
        } else if (actor instanceof IconSelectBoxList) {
            IconSelectBoxList iconSelectBoxList = (IconSelectBoxList)actor;
            description = "iconlist|" + iconSelectBoxList.selectedIndex + "|" + iconSelectBoxList.getSelected();
        } else if (actor instanceof IconListWidget) {
            IconListWidget iconListWidget = (IconListWidget)actor;
            description = "langselect|" + iconListWidget.getSelectedIndex() + "|" + iconListWidget.first();
        } else if (actor instanceof List) {
            List<?> list = (List<?>)actor;
            description = "list|" + list.getSelectedIndex() + "|" + list.getSelected();
        } else if (actor instanceof SelectionHistory) {
            SelectionHistory treeHistory = EditorGlobals.selectionHistory;
            ItemTreeNode treeRowNode = (ItemTreeNode)treeHistory.getNodeAt(treeHistory.stageToLocalCoordinates(EditorGlobals.tempVec2A.set(x, y)).y);
            description = "tree|" + DiagnosticContext.describeTreeNode(treeRowNode);
            appendClassName = false;
        } else if (actor instanceof ItemTree) {
            ItemTree itemTree = (ItemTree)actor;
            Node<?, ?, ?> treeNode = itemTree.getNodeAt(itemTree.stageToLocalCoordinates(EditorGlobals.tempVec2A.set(x, y)).y);
            if (treeNode == null) {
                description = "itemtree [null]";
            } else {
                String text = "itemtree|";
                Actor nodeActor = treeNode.getActor();
                String nodeText;
                if (nodeActor instanceof Label) {
                    Label treeNodeActor = (Label)treeNode.getActor();
                    nodeText = text + treeNodeActor.getText();
                } else {
                    String labelText = null;
                    if (nodeActor instanceof Group) {
                        for (Actor child : ((Group)nodeActor).getChildren()) {
                            if (child instanceof Label) {
                                Label label = (Label)child;
                                labelText = label.getText().toString();
                                break;
                            }
                        }
                    }
                    nodeText = labelText != null ? text + labelText : text + " [" + nodeActor.getClass().getName() + "]";
                }
                description = nodeText + " [" + treeNode.getIcon() + "]";
            }
        } else if (actor instanceof TextField) {
            description = "text|" + ((TextField)actor).getText();
        } else if (actor instanceof Slider) {
            Slider slider = (Slider)actor;
            description = "slider|" + slider.getValue();
        } else {
            description = actor instanceof Button ? "button|" + ((Button)actor).getBackground() : (actor instanceof Disableable || !(actor instanceof Group) ? actor.toString() : "");
        }
        if (appendClassName) {
            if (!description.isEmpty()) {
                description += ' ';
            }
            description = description + "(" + actor.getClass().getName() + ")";
        }
        DiagnosticContext.addBreadcrumb(description);
    }

    public static final class DiagnosticTypeFilter extends InputAdapter {
        private Actor actor;
        private int touchPointer;
        private Vector2 touchPosition = new Vector2();
        private float tapSquareSize = 14.0f;

        DiagnosticTypeFilter() {
        }

        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (button != Input.Buttons.LEFT || this.actor != null) {
                return false;
            }
            EditorGlobals.stage.screenToStageCoordinates(this.touchPosition.set(screenX, screenY));
            this.actor = EditorGlobals.stage.hit(this.touchPosition.x, this.touchPosition.y, true);
            if (this.actor == null) {
                return false;
            }
            Actor clickableActor = this.findClickableActor(this.actor);
            if (clickableActor == null) {
                this.actor = null;
            }
            if (this.actor == null) {
                return false;
            }
            if (this.actor instanceof Slider || this.actor instanceof ColorPickerSquare) {
                DiagnosticContext.logActorClick(this.actor, this.touchPosition.x, this.touchPosition.y);
                this.actor = null;
            }
            this.touchPointer = pointer;
            return false;
        }

        private Actor findClickableActor(Actor current) {
            do {
                if (!current.isTouchable() || current instanceof Disableable && ((Disableable)current).isDisabled()) continue;
                Class<?> actorClass = current.getClass();
                if (Disableable.class.isAssignableFrom(actorClass) || Button.class.isAssignableFrom(actorClass) || Tree.class.isAssignableFrom(actorClass) || Slider.class.isAssignableFrom(actorClass) || List.class.isAssignableFrom(actorClass) || SelectBox.class.isAssignableFrom(actorClass) || TextField.class.isAssignableFrom(actorClass)) {
                    return current;
                }
                if (current.getName() == null) continue;
                // Iterate by index: libGDX 1.14 listener arrays are Object[]-backed, so their typed .items cannot be cast.
                Array<?> listeners = current.getListeners();
                for (int i = 0; i < listeners.size; i++) {
                    Object listener = listeners.get(i);
                    if (!(listener instanceof ClickListener) && !(listener instanceof ChangeListener)) continue;
                    return current;
                }
            } while ((current = current.getParent()) != null);
            return null;
        }

        @Override
        public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            if (this.actor == null || pointer != this.touchPointer || button != Input.Buttons.LEFT) {
                return false;
            }
            Vector2 stagePosition = EditorGlobals.stage.screenToStageCoordinates(EditorGlobals.tempVec2(screenX, screenY));
            if (Math.abs(stagePosition.x - this.touchPosition.x) < this.tapSquareSize && Math.abs(stagePosition.y - this.touchPosition.y) < this.tapSquareSize) {
                DiagnosticContext.logActorClick(this.actor, this.touchPosition.x, this.touchPosition.y);
            }
            this.actor = null;
            return false;
        }
    }
}
