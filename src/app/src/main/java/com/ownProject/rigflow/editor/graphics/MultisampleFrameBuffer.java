package com.ownProject.rigflow.editor.graphics;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics.GraphicsType;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.utils.Disposable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.lang.reflect.Method;

public final class MultisampleFrameBuffer implements Disposable {
    private static Class<?> lwjglBlitClass;
    private static Method lwjglBlitMethod;
    private static Class<?> lwjglMultisampleClass;
    private static Method lwjglStorageMultisampleMethod;
    private static Class<?> jglfwGlClass;
    private static Method jglfwBlitMethod;
    private static Method jglfwStorageMultisampleMethod;
    private static boolean isMsaaUnavailable;
    public final int width;
    public final int height;
    private final Format pixmapFormat;
    private int samples;
    private final boolean hasStencil;
    private int framebufferHandle;
    private int colorRenderbufferHandle;
    private int stencilRenderbufferHandle;
    public FrameBuffer resolveFrameBuffer;
    private boolean isMultisampled;

    public MultisampleFrameBuffer(Format format, int bufferWidth, int bufferHeight, int sampleCount, boolean useStencil) {
        this.width = bufferWidth;
        this.height = bufferHeight;
        this.pixmapFormat = format;
        this.samples = sampleCount;
        this.hasStencil = useStencil;
        if (isMsaaUnavailable) {
            this.samples = 0;
        } else {
            try {
                if (Gdx.graphics.getType() == GraphicsType.LWJGL && lwjglBlitClass == null) {
                    lwjglBlitClass = Class.forName("org.lwjgl.opengl.EXTFramebufferBlit");
                    lwjglBlitMethod = lwjglBlitClass.getMethod("glBlitFramebufferEXT", Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE);
                    lwjglMultisampleClass = Class.forName("org.lwjgl.opengl.EXTFramebufferMultisample");
                    lwjglStorageMultisampleMethod = lwjglMultisampleClass.getMethod("glRenderbufferStorageMultisampleEXT", Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE);
                } else if (Gdx.graphics.getType() == GraphicsType.JGLFW && jglfwGlClass == null) {
                    jglfwGlClass = Class.forName("com.badlogic.jglfw.gl.GL");
                    jglfwBlitMethod = jglfwGlClass.getMethod("glBlitFramebufferEXT", Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE);
                    jglfwStorageMultisampleMethod = Class.forName("com.badlogic.jglfw.gl.GL").getMethod("glRenderbufferStorageMultisampleEXT", Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE);
                } else if (Gdx.graphics.getType() != GraphicsType.JGLFW && Gdx.graphics.getType() != GraphicsType.LWJGL) {
                    throw new RuntimeException("Unsupported graphics backend: " + Gdx.graphics.getType());
                }
            }
            catch (Throwable e) {
                EditorGlobals.logError("MSAA frame buffer could not be created:", e);
                this.samples = 0;
                isMsaaUnavailable = true;
            }
        }
        if (this.samples == 0 || !Gdx.graphics.supportsExtension("GL_EXT_framebuffer_multisample")) {
            this.isMultisampled = false;
            this.resolveFrameBuffer = new FrameBuffer(this.pixmapFormat, this.width, this.height, false, this.hasStencil);
        } else {
            this.isMultisampled = true;
            this.colorRenderbufferHandle = Gdx.gl.glGenRenderbuffer();
            Gdx.gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, this.colorRenderbufferHandle);
            this.renderbufferStorageMultisample(GL20.GL_RENDERBUFFER, this.samples, Format.toGlFormat(this.pixmapFormat), this.width, this.height);
            this.framebufferHandle = Gdx.gl.glGenFramebuffer();
            Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, this.framebufferHandle);
            Gdx.gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_RENDERBUFFER, this.colorRenderbufferHandle);
            if (this.hasStencil) {
                this.stencilRenderbufferHandle = Gdx.gl.glGenRenderbuffer();
                Gdx.gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, this.stencilRenderbufferHandle);
                this.renderbufferStorageMultisample(GL20.GL_RENDERBUFFER, this.samples, GL20.GL_STENCIL_INDEX8, this.width, this.height);
            }
            boolean complete = Gdx.gl.glCheckFramebufferStatus(GL20.GL_FRAMEBUFFER) == GL20.GL_FRAMEBUFFER_COMPLETE;
            Gdx.gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, 0);
            Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
            if (!complete) {
                EditorGlobals.logError("MSAA frame buffer could not be configured.");
                this.dispose();
                this.isMultisampled = false;
                this.resolveFrameBuffer = new FrameBuffer(this.pixmapFormat, this.width, this.height, false, this.hasStencil);
            } else {
                try {
                    this.resolveFrameBuffer = new FrameBuffer(this.pixmapFormat, this.width, this.height, false, this.hasStencil);
                }
                catch (Throwable e) {
                    this.dispose();
                    throw e;
                }
                this.isMultisampled = true;
            }
        }
    }

    public void bind() {
        if (this.isMultisampled) {
            Gdx.graphics.getGL20().glBindFramebuffer(GL20.GL_FRAMEBUFFER, this.framebufferHandle);
            Gdx.gl20.glViewport(0, 0, this.width, this.height);
        } else {
            this.resolveFrameBuffer.begin();
        }
    }

    public void resolveBuffer() {
        this.resolveToViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
    }

    private void resolveToViewport(int viewportX, int viewportY, int viewportWidth, int viewportHeight) {
        if (this.isMultisampled) {
            Gdx.gl.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.framebufferHandle);
            Gdx.gl.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.resolveFrameBuffer.getFramebufferHandle());
            this.blitFramebuffer();
            Gdx.gl20.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
            Gdx.gl20.glViewport(viewportX, viewportY, viewportWidth, viewportHeight);
        } else {
            this.resolveFrameBuffer.end(viewportX, viewportY, viewportWidth, viewportHeight);
        }
    }

    private void blitFramebuffer() {
        try {
            if (Gdx.graphics.getType() == GraphicsType.LWJGL) {
                lwjglBlitMethod.invoke(lwjglBlitClass, 0, 0, this.width, this.height, 0, 0, this.width, this.height, GL20.GL_COLOR_BUFFER_BIT, GL20.GL_NEAREST);
            } else {
                jglfwBlitMethod.invoke(jglfwGlClass, 0, 0, this.width, this.height, 0, 0, this.width, this.height, GL20.GL_COLOR_BUFFER_BIT, GL20.GL_NEAREST);
            }
        }
        catch (Throwable e) {
            EditorGlobals.logDebug("", e);
        }
    }

    private void renderbufferStorageMultisample(int target, int sampleCount, int internalFormat, int storageWidth, int storageHeight) {
        try {
            if (Gdx.graphics.getType() == GraphicsType.LWJGL) {
                lwjglStorageMultisampleMethod.invoke(lwjglMultisampleClass, target, sampleCount, internalFormat, storageWidth, storageHeight);
            } else {
                jglfwStorageMultisampleMethod.invoke(jglfwGlClass, target, sampleCount, internalFormat, storageWidth, storageHeight);
            }
        }
        catch (Throwable e) {
            EditorGlobals.logDebug("", e);
        }
    }

    public Texture getColorBufferTexture() {
        return this.resolveFrameBuffer.getColorBufferTexture();
    }

    @Override
    public void dispose() {
        if (this.isMultisampled) {
            Gdx.gl.glDeleteRenderbuffer(this.colorRenderbufferHandle);
            Gdx.gl.glDeleteRenderbuffer(this.stencilRenderbufferHandle);
            Gdx.gl.glDeleteFramebuffer(this.framebufferHandle);
        }
        if (this.resolveFrameBuffer != null) {
            this.resolveFrameBuffer.dispose();
        }
    }
}

