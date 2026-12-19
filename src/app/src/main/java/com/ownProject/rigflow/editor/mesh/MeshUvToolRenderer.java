package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.viewport.ViewportRenderer;
import com.ownProject.rigflow.editor.viewport.ViewportToolRenderer;

public final class MeshUvToolRenderer extends ViewportToolRenderer {
    public float originX;
    public float originY;
    private float[] regionUvs;

    @Override
    public void setAttachment(VertexAttachmentModel attachment) {
        MeshAttachmentModel mesh = (MeshAttachmentModel)attachment;
        boolean changed = this.vertexAttachmentModel != mesh;
        super.setAttachment(mesh);
        if (mesh == null) {
            return;
        }
        this.regionUvs = mesh.regionUvs.items;
        if (changed) {
            Vector2 center = mesh.getCenter(EditorGlobals.tempVec2A);
            this.originX = center.x - mesh.getImageWidth() / 2.0f;
            this.originY = center.y - mesh.getImageHeight() / 2.0f;
        }
    }

    @Override
    public void draw(boolean hullOnly) {
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.vertexAttachmentModel;
        float imageWidth = mesh.getImageWidth();
        float imageHeight = mesh.getImageHeight();
        if (MeshEditMode.meshEditDialog.meshEditToolbar.dimCheckBox.isChecked()) {
            this.lineRenderer.setColor(0.3f, 0.3f, 0.3f, 1.0f);
        } else {
            this.lineRenderer.setColor(Color.WHITE);
        }
        this.lineRenderer.begin();
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        TextureRegion region = mesh.runtimeAttachment.getRegion();
        this.lineRenderer.draw(region.getTexture(), this.originX, this.originY, imageWidth, imageHeight);
        this.lineRenderer.flush();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glDisable(GL20.GL_TEXTURE_2D);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        EditorGlobals.viewport.drawBoundsBox(this.originX, this.originY, imageWidth, imageHeight, ViewportRenderer.HOVER_OUTLINE_COLOR, 1.0f);
        this.lineRenderer.end();
        super.draw(hullOnly);
    }

    @Override
    public Vector2 getVertexPosition(int vertexIndex, Vector2 outPos) {
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.vertexAttachmentModel;
        float imageWidth = mesh.getImageWidth();
        float imageHeight = mesh.getImageHeight();
        return outPos.set(this.originX + this.regionUvs[vertexIndex] * imageWidth, this.originY + imageHeight - this.regionUvs[vertexIndex + 1] * imageHeight);
    }
}

