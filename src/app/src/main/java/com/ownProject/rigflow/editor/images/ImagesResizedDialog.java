package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class ImagesResizedDialog extends EditorDialog {
    public ImagesResizedDialog() {
        super(EditorGlobals.localize("Images Resized"));
        String message = EditorGlobals.editor.project.resizedImagePaths.size == 1 ? EditorGlobals.localize("Rigflow has detected a mesh image file has changed size.") : EditorGlobals.localizeFormat("Rigflow has detected %1 mesh image files have changed size.", EditorGlobals.editor.project.resizedImagePaths.size);
        String text = message + "\n\n" + EditorGlobals.localize("Do you want to scale the texture coordinates to keep the image contents the same size?") + "\n\n" + EditorGlobals.localize("This can be useful if whitespace was added or removed.");
        Label label = new Label(text, EditorGlobals.skin);
        this.text(label).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Open Log"), "log"), null);
        this.getButtonTable().getCells().peek().expandX().left().uniform(false).fill(false);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
    }

    @Override
    public float getPrefWidth() {
        return EditorGlobals.scaleCeil(450.0f);
    }

    @Override
    public void onResult(Object result) {
        if (result == null) {
            EditorGlobals.openInDesktop(EditorGlobals.getUserDataFile("rigflow.log"));
            this.cancel();
            return;
        }
        boolean shouldScale = (Boolean)result;
        for (SkeletonModel skeleton : EditorGlobals.editor.project.skeletons) {
            for (AttachmentModel attachment : skeleton.attachments) {
                if (!(attachment instanceof MeshAttachmentModel)) continue;
                MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)attachment;
                if (shouldScale && meshAttachmentModel.width != 0.0f && meshAttachmentModel.height != 0.0f) {
                    boolean widthChanged = meshAttachmentModel.width != 0.0f && meshAttachmentModel.width != meshAttachmentModel.x;
                    if (widthChanged) {
                        UndoManager.beginAndRecord(meshAttachmentModel.regionUvs);
                        float scale = meshAttachmentModel.width / meshAttachmentModel.x;
                        float offset = (meshAttachmentModel.x - meshAttachmentModel.width) / 2.0f / meshAttachmentModel.x;
                        if (scale > 1.0f) {
                            int uvCount = meshAttachmentModel.regionUvs.size;
                            for (int uvIndex = 0; uvIndex < uvCount; uvIndex += 2) {
                                float scaledUv = meshAttachmentModel.regionUvs.get(uvIndex) * scale;
                                if (!(scaledUv + offset > 1.0f)) continue;
                                offset = Math.min(offset, 1.0f - scaledUv);
                            }
                        }
                        int uvCount = meshAttachmentModel.regionUvs.size;
                        for (int uvIndex = 0; uvIndex < uvCount; uvIndex += 2) {
                            FloatArray uvs = meshAttachmentModel.regionUvs;
                            uvs.set(uvIndex, MathUtils.clamp(uvs.get(uvIndex) * scale + offset, 0.0f, 1.0f));
                        }
                    }
                    if (meshAttachmentModel.height != 0.0f) {
                        if (!widthChanged) {
                            UndoManager.beginAndRecord(meshAttachmentModel.regionUvs);
                        }
                        float scale = meshAttachmentModel.height / meshAttachmentModel.y;
                        float offset = (meshAttachmentModel.y - meshAttachmentModel.height) / 2.0f / meshAttachmentModel.y;
                        if (scale > 1.0f) {
                            int uvCount = meshAttachmentModel.regionUvs.size;
                            for (int uvIndex = 1; uvIndex < uvCount; uvIndex += 2) {
                                float scaledUv = meshAttachmentModel.regionUvs.get(uvIndex) * scale;
                                if (!(scaledUv + offset > 1.0f)) continue;
                                offset = Math.min(offset, 1.0f - scaledUv);
                            }
                        }
                        int uvCount = meshAttachmentModel.regionUvs.size;
                        for (int uvIndex = 1; uvIndex < uvCount; uvIndex += 2) {
                            FloatArray uvs = meshAttachmentModel.regionUvs;
                            uvs.set(uvIndex, MathUtils.clamp(uvs.get(uvIndex) * scale + offset, 0.0f, 1.0f));
                        }
                    }
                }
                meshAttachmentModel.width = 0.0f;
                meshAttachmentModel.height = 0.0f;
            }
        }
        EditorGlobals.editor.project.resizedImagePaths.clear(8);
    }
}

