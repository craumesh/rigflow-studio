package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3GL32;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import java.nio.charset.StandardCharsets;

class LwjglGL20 implements com.badlogic.gdx.graphics.GL20 {
    /** Upstream libGDX GL implementation used for the GL calls this backend does not implement itself. */
    static final Lwjgl3GL32 GL_FALLBACK = new Lwjgl3GL32();
    private ByteBuffer tempByteBuffer = null;
    private FloatBuffer tempFloatBuffer = null;

    private FloatBuffer toFloatBuffer(float[] values, int offset, int count) {
        int byteCount = count << 2;
        if (this.tempByteBuffer == null || this.tempByteBuffer.capacity() < byteCount) {
            this.tempByteBuffer = BufferUtils.newByteBuffer(byteCount);
            this.tempFloatBuffer = this.tempByteBuffer.asFloatBuffer();
            this.tempByteBuffer.asIntBuffer();
        }
        this.tempFloatBuffer.clear();
        BufferUtils.copy(values, this.tempFloatBuffer, count, offset);
        return this.tempFloatBuffer;
    }

    @Override
    public final void glAttachShader(int program, int shader) {
        GL20.glAttachShader(program, shader);
    }

    @Override
    public final void glBindBuffer(int target, int buffer) {
        GL15.glBindBuffer(target, buffer);
    }

    @Override
    public void glBindFramebuffer(int target, int framebuffer) {
        EXTFramebufferObject.glBindFramebufferEXT(target, framebuffer);
    }

    @Override
    public void glBindRenderbuffer(int target, int renderbuffer) {
        EXTFramebufferObject.glBindRenderbufferEXT(target, renderbuffer);
    }

    @Override
    public final void glBindTexture(int target, int texture) {
        GL11.glBindTexture(target, texture);
    }

    @Override
    public final void glBlendFunc(int sfactor, int dfactor) {
        GL11.glBlendFunc(sfactor, dfactor);
    }

    @Override
    public final void glBlendFuncSeparate(int srcRGB, int dstRGB, int srcAlpha, int dstAlpha) {
        GL14.glBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha);
    }

    @Override
    public final void glBufferData(int target, int size, Buffer buffer, int usage) {
        if (buffer == null) {
            GL15.glBufferData(target, size, usage);
        } else if (buffer instanceof ByteBuffer) {
            GL15.glBufferData(target, (ByteBuffer)buffer, usage);
        } else if (buffer instanceof IntBuffer) {
            GL15.glBufferData(target, (IntBuffer)buffer, usage);
        } else if (buffer instanceof FloatBuffer) {
            GL15.glBufferData(target, (FloatBuffer)buffer, usage);
        } else if (buffer instanceof DoubleBuffer) {
            GL15.glBufferData(target, (DoubleBuffer)buffer, usage);
        } else if (buffer instanceof ShortBuffer) {
            GL15.glBufferData(target, (ShortBuffer)buffer, usage);
        }
    }

    @Override
    public final void glBufferSubData(int target, int offset, int size, Buffer buffer) {
        if (buffer == null) {
            throw new GdxRuntimeException("Using null for the data not possible, blame LWJGL");
        }
        if (buffer instanceof ByteBuffer) {
            GL15.glBufferSubData(target, offset, (ByteBuffer)buffer);
        } else if (buffer instanceof IntBuffer) {
            GL15.glBufferSubData(target, offset, (IntBuffer)buffer);
        } else if (buffer instanceof FloatBuffer) {
            GL15.glBufferSubData(target, offset, (FloatBuffer)buffer);
        } else if (buffer instanceof DoubleBuffer) {
            GL15.glBufferSubData(target, offset, (DoubleBuffer)buffer);
        } else if (buffer instanceof ShortBuffer) {
            GL15.glBufferSubData(target, offset, (ShortBuffer)buffer);
        }
    }

    @Override
    public int glCheckFramebufferStatus(int target) {
        return EXTFramebufferObject.glCheckFramebufferStatusEXT(target);
    }

    @Override
    public final void glClear(int mask) {
        GL11.glClear(mask);
    }

    @Override
    public final void glClearColor(float red, float green, float blue, float alpha) {
        GL11.glClearColor(red, green, blue, alpha);
    }

    @Override
    public final void glClearStencil(int s) {
        GL11.glClearStencil(s);
    }

    @Override
    public final void glColorMask(boolean red, boolean green, boolean blue, boolean alpha) {
        GL11.glColorMask(red, green, blue, alpha);
    }

    @Override
    public final void glCompileShader(int shader) {
        GL20.glCompileShader(shader);
    }

    @Override
    public final void glCompressedTexImage2D(int target, int level, int internalformat, int width, int height, int border, int imageSize, Buffer buffer) {
        if (!(buffer instanceof ByteBuffer)) {
            throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with this method. Use ByteBuffer instead.");
        }
        GL13.glCompressedTexImage2D(target, level, internalformat, width, height, border, (ByteBuffer)buffer);
    }

    @Override
    public final int glCreateProgram() {
        return GL20.glCreateProgram();
    }

    @Override
    public final int glCreateShader(int type) {
        return GL20.glCreateShader(type);
    }

    @Override
    public final void glCullFace(int mode) {
        GL11.glCullFace(mode);
    }

    @Override
    public final void glDeleteBuffer(int buffer) {
        GL15.glDeleteBuffers(buffer);
    }

    @Override
    public void glDeleteFramebuffer(int framebuffer) {
        EXTFramebufferObject.glDeleteFramebuffersEXT(framebuffer);
    }

    @Override
    public final void glDeleteProgram(int program) {
        GL20.glDeleteProgram(program);
    }

    @Override
    public void glDeleteRenderbuffer(int renderbuffer) {
        EXTFramebufferObject.glDeleteRenderbuffersEXT(renderbuffer);
    }

    @Override
    public final void glDeleteShader(int shader) {
        GL20.glDeleteShader(shader);
    }

    @Override
    public final void glDeleteTexture(int texture) {
        GL11.glDeleteTextures(texture);
    }

    @Override
    public final void glDepthMask(boolean enabled) {
        GL11.glDepthMask(enabled);
    }

    @Override
    public final void glDisable(int cap) {
        GL11.glDisable(cap);
    }

    @Override
    public final void glDisableVertexAttribArray(int index) {
        GL20.glDisableVertexAttribArray(index);
    }

    @Override
    public final void glDrawArrays(int mode, int first, int count) {
        GL11.glDrawArrays(mode, first, count);
    }

    @Override
    public final void glDrawElements(int mode, int count, int type, Buffer buffer) {
        // LWJGL draws buffer.remaining() indices; limit the buffer to count like libGDX's Lwjgl3GL20 does
        // (Mesh.render(shader, type, offset, count) with a vertex array drew every index after offset).
        if (buffer instanceof ShortBuffer && type == GL_UNSIGNED_SHORT) {
            ShortBuffer indices = (ShortBuffer)buffer;
            int oldLimit = indices.limit();
            indices.limit(indices.position() + count);
            GL11.glDrawElements(mode, indices);
            indices.limit(oldLimit);
        } else if (buffer instanceof ByteBuffer && type == GL_UNSIGNED_SHORT) {
            ShortBuffer indices = ((ByteBuffer)buffer).asShortBuffer();
            indices.limit(indices.position() + count);
            GL11.glDrawElements(mode, indices);
        } else if (buffer instanceof ByteBuffer && type == GL_UNSIGNED_BYTE) {
            ByteBuffer indices = (ByteBuffer)buffer;
            int oldLimit = indices.limit();
            indices.limit(indices.position() + count);
            GL11.glDrawElements(mode, indices);
            indices.limit(oldLimit);
        } else {
            throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with this method. Use ShortBuffer or ByteBuffer instead. Blame LWJGL");
        }
    }

    @Override
    public final void glEnable(int cap) {
        GL11.glEnable(cap);
    }

    @Override
    public final void glEnableVertexAttribArray(int index) {
        GL20.glEnableVertexAttribArray(index);
    }

    @Override
    public void glFramebufferRenderbuffer(int target, int attachment, int renderbuffertarget, int renderbuffer) {
        EXTFramebufferObject.glFramebufferRenderbufferEXT(target, attachment, renderbuffertarget, renderbuffer);
    }

    @Override
    public void glFramebufferTexture2D(int target, int attachment, int textarget, int texture, int level) {
        EXTFramebufferObject.glFramebufferTexture2DEXT(target, attachment, textarget, texture, level);
    }

    @Override
    public final int glGenBuffer() {
        return GL15.glGenBuffers();
    }

    @Override
    public int glGenFramebuffer() {
        return EXTFramebufferObject.glGenFramebuffersEXT();
    }

    @Override
    public int glGenRenderbuffer() {
        return EXTFramebufferObject.glGenRenderbuffersEXT();
    }

    @Override
    public final int glGenTexture() {
        return GL11.glGenTextures();
    }

    @Override
    public void glGenerateMipmap(int target) {
        EXTFramebufferObject.glGenerateMipmapEXT(target);
    }

    @Override
    public final String glGetActiveAttrib(int program, int index, IntBuffer size, IntBuffer type) {
        IntBuffer sizeBuffer = org.lwjgl.BufferUtils.createIntBuffer(1);
        IntBuffer typeBuffer = org.lwjgl.BufferUtils.createIntBuffer(1);
        String name = GL20.glGetActiveAttrib(program, index, 256, sizeBuffer, typeBuffer);
        size.put(sizeBuffer.get(0));
        if (type instanceof IntBuffer) {
            type.put(typeBuffer.get(0));
        }
        return name;
    }

    @Override
    public final String glGetActiveUniform(int program, int index, IntBuffer size, IntBuffer type) {
        IntBuffer sizeBuffer = org.lwjgl.BufferUtils.createIntBuffer(1);
        IntBuffer typeBuffer = org.lwjgl.BufferUtils.createIntBuffer(1);
        String name = GL20.glGetActiveUniform(program, index, 256, sizeBuffer, typeBuffer);
        size.put(sizeBuffer.get(0));
        if (type instanceof IntBuffer) {
            type.put(typeBuffer.get(0));
        }
        return name;
    }

    @Override
    public final int glGetAttribLocation(int program, String name) {
        return GL20.glGetAttribLocation(program, name);
    }

    @Override
    public final void glGetFloatv(int pname, FloatBuffer params) {
        GL11.glGetFloatv(pname, params);
    }

    @Override
    public final void glGetIntegerv(int pname, IntBuffer params) {
        GL11.glGetIntegerv(pname, params);
    }

    @Override
    public final String glGetProgramInfoLog(int program) {
        ByteBuffer logBuffer = ByteBuffer.allocateDirect(10240);
        logBuffer.order(ByteOrder.nativeOrder());
        ByteBuffer lengthBytes = ByteBuffer.allocateDirect(4);
        lengthBytes.order(ByteOrder.nativeOrder());
        IntBuffer lengthBuffer = lengthBytes.asIntBuffer();
        GL20.glGetProgramInfoLog(program, lengthBuffer, logBuffer);
        int logLength = lengthBuffer.get(0);
        byte[] logBytes = new byte[logLength];
        logBuffer.get(logBytes);
        return new String(logBytes, StandardCharsets.UTF_8);
    }

    @Override
    public final void glGetProgramiv(int program, int pname, IntBuffer params) {
        GL20.glGetProgramiv(program, pname, params);
    }

    @Override
    public final String glGetShaderInfoLog(int shader) {
        ByteBuffer logBuffer = ByteBuffer.allocateDirect(10240);
        logBuffer.order(ByteOrder.nativeOrder());
        ByteBuffer lengthBytes = ByteBuffer.allocateDirect(4);
        lengthBytes.order(ByteOrder.nativeOrder());
        IntBuffer lengthBuffer = lengthBytes.asIntBuffer();
        GL20.glGetShaderInfoLog(shader, lengthBuffer, logBuffer);
        int logLength = lengthBuffer.get(0);
        byte[] logBytes = new byte[logLength];
        logBuffer.get(logBytes);
        return new String(logBytes, StandardCharsets.UTF_8);
    }

    @Override
    public final void glGetShaderiv(int shader, int pname, IntBuffer params) {
        GL20.glGetShaderiv(shader, pname, params);
    }

    @Override
    public final int glGetUniformLocation(int program, String name) {
        return GL20.glGetUniformLocation(program, name);
    }

    @Override
    public final void glLineWidth(float width) {
        GL11.glLineWidth(width);
    }

    @Override
    public final void glLinkProgram(int program) {
        GL20.glLinkProgram(program);
    }

    @Override
    public final void glPixelStorei(int pname, int param) {
        GL11.glPixelStorei(pname, param);
    }

    @Override
    public final void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer buffer) {
        if (buffer instanceof ByteBuffer) {
            GL11.glReadPixels(x, y, width, height, format, type, (ByteBuffer)buffer);
        } else if (buffer instanceof ShortBuffer) {
            GL11.glReadPixels(x, y, width, height, format, type, (ShortBuffer)buffer);
        } else if (buffer instanceof IntBuffer) {
            GL11.glReadPixels(x, y, width, height, format, type, (IntBuffer)buffer);
        } else if (buffer instanceof FloatBuffer) {
            GL11.glReadPixels(x, y, width, height, format, type, (FloatBuffer)buffer);
        } else {
            throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with this method. Use ByteBuffer, ShortBuffer, IntBuffer or FloatBuffer instead. Blame LWJGL");
        }
    }

    @Override
    public void glRenderbufferStorage(int target, int internalformat, int width, int height) {
        EXTFramebufferObject.glRenderbufferStorageEXT(target, internalformat, width, height);
    }

    @Override
    public final void glScissor(int x, int y, int width, int height) {
        GL11.glScissor(x, y, width, height);
    }

    @Override
    public final void glShaderSource(int shader, String source) {
        GL20.glShaderSource(shader, source);
    }

    @Override
    public final void glStencilFunc(int func, int ref, int mask) {
        GL11.glStencilFunc(func, ref, mask);
    }

    @Override
    public final void glStencilOp(int fail, int zfail, int zpass) {
        GL11.glStencilOp(fail, zfail, zpass);
    }

    @Override
    public final void glTexImage2D(int target, int level, int internalformat, int width, int height, int border, int format, int type, Buffer buffer) {
        if (buffer == null) {
            GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, (ByteBuffer)null);
        } else if (buffer instanceof ByteBuffer) {
            GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, (ByteBuffer)buffer);
        } else if (buffer instanceof ShortBuffer) {
            GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, (ShortBuffer)buffer);
        } else if (buffer instanceof IntBuffer) {
            GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, (IntBuffer)buffer);
        } else if (buffer instanceof FloatBuffer) {
            GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, (FloatBuffer)buffer);
        } else if (buffer instanceof DoubleBuffer) {
            GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, (DoubleBuffer)buffer);
        } else {
            throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with this method. Use ByteBuffer, ShortBuffer, IntBuffer, FloatBuffer or DoubleBuffer instead. Blame LWJGL");
        }
    }

    @Override
    public final void glTexParameterf(int target, int pname, float param) {
        GL11.glTexParameterf(target, pname, param);
    }

    @Override
    public final void glTexParameteri(int target, int pname, int param) {
        GL11.glTexParameteri(target, pname, param);
    }

    @Override
    public final void glTexSubImage2D(int target, int level, int xoffset, int yoffset, int width, int height, int format, int type, Buffer buffer) {
        if (buffer instanceof ByteBuffer) {
            GL11.glTexSubImage2D(target, level, xoffset, yoffset, width, height, format, type, (ByteBuffer)buffer);
        } else if (buffer instanceof ShortBuffer) {
            GL11.glTexSubImage2D(target, level, xoffset, yoffset, width, height, format, type, (ShortBuffer)buffer);
        } else if (buffer instanceof IntBuffer) {
            GL11.glTexSubImage2D(target, level, xoffset, yoffset, width, height, format, type, (IntBuffer)buffer);
        } else if (buffer instanceof FloatBuffer) {
            GL11.glTexSubImage2D(target, level, xoffset, yoffset, width, height, format, type, (FloatBuffer)buffer);
        } else if (buffer instanceof DoubleBuffer) {
            GL11.glTexSubImage2D(target, level, xoffset, yoffset, width, height, format, type, (DoubleBuffer)buffer);
        } else {
            throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with this method. Use ByteBuffer, ShortBuffer, IntBuffer, FloatBuffer or DoubleBuffer instead. Blame LWJGL");
        }
    }

    @Override
    public final void glUniform1f(int location, float x) {
        GL20.glUniform1f(location, x);
    }

    @Override
    public final void glUniform1i(int location, int x) {
        GL20.glUniform1i(location, x);
    }

    @Override
    public final void glUniform2fv(int location, int uniformCount, float[] values, int offset) {
        GL20.glUniform2fv(location, this.toFloatBuffer(values, offset, uniformCount << 1));
    }

    @Override
    public final void glUniform4f(int location, float x, float y, float z, float w) {
        GL20.glUniform4f(location, x, y, z, w);
    }

    @Override
    public final void glUniformMatrix4fv(int location, int matrixCount, boolean transpose, float[] values, int offset) {
        GL20.glUniformMatrix4fv(location, transpose, this.toFloatBuffer(values, offset, matrixCount << 4));
    }

    @Override
    public final void glUseProgram(int program) {
        GL20.glUseProgram(program);
    }

    @Override
    public final void glVertexAttribPointer(int indx, int size, int type, boolean normalized, int stride, Buffer buffer) {
        if (buffer instanceof ByteBuffer) {
            // GL_BYTE, GL_UNSIGNED_BYTE, GL_SHORT, GL_UNSIGNED_SHORT and GL_FLOAT data, read from the buffer's position.
            if (type != GL_BYTE && type != GL_UNSIGNED_BYTE && type != GL_SHORT && type != GL_UNSIGNED_SHORT && type != GL_FLOAT) {
                throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with type " + type + " with this method. Use ByteBuffer and one of GL_BYTE, GL_UNSIGNED_BYTE, GL_SHORT, GL_UNSIGNED_SHORT or GL_FLOAT for type.");
            }
            GL20.glVertexAttribPointer(indx, size, type, normalized, stride, (ByteBuffer)buffer);
        } else {
            if (!(buffer instanceof FloatBuffer)) throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with this method. Use ByteBuffer instead. Blame LWJGL");
            if (type != GL_FLOAT) throw new GdxRuntimeException("Can't use " + buffer.getClass().getName() + " with type " + type + " with this method.");
            GL20.glVertexAttribPointer(indx, size, type, normalized, stride, (FloatBuffer)buffer);
        }
    }

    @Override
    public final void glViewport(int x, int y, int width, int height) {
        GL11.glViewport(x, y, width, height);
    }

    @Override
    public final void glDrawElements(int mode, int count, int type, int indices) {
        GL11.glDrawElements(mode, count, type, indices);
    }

    @Override
    public final void glVertexAttribPointer(int indx, int size, int type, boolean normalized, int stride, int ptr) {
        GL20.glVertexAttribPointer(indx, size, type, normalized, stride, ptr);
    }

    @Override
    public void glActiveTexture(int texture) {
        GL_FALLBACK.glActiveTexture(texture);
    }

    @Override
    public void glBindAttribLocation(int program, int index, String name) {
        GL_FALLBACK.glBindAttribLocation(program, index, name);
    }

    @Override
    public void glBlendColor(float red, float green, float blue, float alpha) {
        GL_FALLBACK.glBlendColor(red, green, blue, alpha);
    }

    @Override
    public void glBlendEquation(int mode) {
        GL_FALLBACK.glBlendEquation(mode);
    }

    @Override
    public void glBlendEquationSeparate(int modeRGB, int modeAlpha) {
        GL_FALLBACK.glBlendEquationSeparate(modeRGB, modeAlpha);
    }

    @Override
    public void glClearDepthf(float depth) {
        GL_FALLBACK.glClearDepthf(depth);
    }

    @Override
    public void glCompressedTexSubImage2D(int target, int level, int xoffset, int yoffset, int width, int height, int format, int imageSize, Buffer data) {
        GL_FALLBACK.glCompressedTexSubImage2D(target, level, xoffset, yoffset, width, height, format, imageSize, data);
    }

    @Override
    public void glCopyTexImage2D(int target, int level, int internalformat, int x, int y, int width, int height, int border) {
        GL_FALLBACK.glCopyTexImage2D(target, level, internalformat, x, y, width, height, border);
    }

    @Override
    public void glCopyTexSubImage2D(int target, int level, int xoffset, int yoffset, int x, int y, int width, int height) {
        GL_FALLBACK.glCopyTexSubImage2D(target, level, xoffset, yoffset, x, y, width, height);
    }

    @Override
    public void glDeleteBuffers(int n, IntBuffer buffers) {
        GL_FALLBACK.glDeleteBuffers(n, buffers);
    }

    @Override
    public void glDeleteFramebuffers(int n, IntBuffer framebuffers) {
        GL_FALLBACK.glDeleteFramebuffers(n, framebuffers);
    }

    @Override
    public void glDeleteRenderbuffers(int n, IntBuffer renderbuffers) {
        GL_FALLBACK.glDeleteRenderbuffers(n, renderbuffers);
    }

    @Override
    public void glDeleteTextures(int n, IntBuffer textures) {
        GL_FALLBACK.glDeleteTextures(n, textures);
    }

    @Override
    public void glDepthFunc(int func) {
        GL_FALLBACK.glDepthFunc(func);
    }

    @Override
    public void glDepthRangef(float zNear, float zFar) {
        GL_FALLBACK.glDepthRangef(zNear, zFar);
    }

    @Override
    public void glDetachShader(int program, int shader) {
        GL_FALLBACK.glDetachShader(program, shader);
    }

    @Override
    public void glFinish() {
        GL_FALLBACK.glFinish();
    }

    @Override
    public void glFlush() {
        GL_FALLBACK.glFlush();
    }

    @Override
    public void glFrontFace(int mode) {
        GL_FALLBACK.glFrontFace(mode);
    }

    @Override
    public void glGenBuffers(int n, IntBuffer buffers) {
        GL_FALLBACK.glGenBuffers(n, buffers);
    }

    @Override
    public void glGenFramebuffers(int n, IntBuffer framebuffers) {
        GL_FALLBACK.glGenFramebuffers(n, framebuffers);
    }

    @Override
    public void glGenRenderbuffers(int n, IntBuffer renderbuffers) {
        GL_FALLBACK.glGenRenderbuffers(n, renderbuffers);
    }

    @Override
    public void glGenTextures(int n, IntBuffer textures) {
        GL_FALLBACK.glGenTextures(n, textures);
    }

    @Override
    public void glGetAttachedShaders(int program, int maxcount, Buffer count, IntBuffer shaders) {
        GL_FALLBACK.glGetAttachedShaders(program, maxcount, count, shaders);
    }

    @Override
    public void glGetBooleanv(int pname, Buffer params) {
        GL_FALLBACK.glGetBooleanv(pname, params);
    }

    @Override
    public void glGetBufferParameteriv(int target, int pname, IntBuffer params) {
        GL_FALLBACK.glGetBufferParameteriv(target, pname, params);
    }

    @Override
    public int glGetError() {
        return GL_FALLBACK.glGetError();
    }

    @Override
    public void glGetFramebufferAttachmentParameteriv(int target, int attachment, int pname, IntBuffer params) {
        GL_FALLBACK.glGetFramebufferAttachmentParameteriv(target, attachment, pname, params);
    }

    @Override
    public void glGetRenderbufferParameteriv(int target, int pname, IntBuffer params) {
        GL_FALLBACK.glGetRenderbufferParameteriv(target, pname, params);
    }

    @Override
    public void glGetShaderPrecisionFormat(int shadertype, int precisiontype, IntBuffer range, IntBuffer precision) {
        GL_FALLBACK.glGetShaderPrecisionFormat(shadertype, precisiontype, range, precision);
    }

    @Override
    public String glGetString(int name) {
        return GL_FALLBACK.glGetString(name);
    }

    @Override
    public void glGetTexParameterfv(int target, int pname, FloatBuffer params) {
        GL_FALLBACK.glGetTexParameterfv(target, pname, params);
    }

    @Override
    public void glGetTexParameteriv(int target, int pname, IntBuffer params) {
        GL_FALLBACK.glGetTexParameteriv(target, pname, params);
    }

    @Override
    public void glGetUniformfv(int program, int location, FloatBuffer params) {
        GL_FALLBACK.glGetUniformfv(program, location, params);
    }

    @Override
    public void glGetUniformiv(int program, int location, IntBuffer params) {
        GL_FALLBACK.glGetUniformiv(program, location, params);
    }

    @Override
    public void glGetVertexAttribPointerv(int index, int pname, Buffer pointer) {
        GL_FALLBACK.glGetVertexAttribPointerv(index, pname, pointer);
    }

    @Override
    public void glGetVertexAttribfv(int index, int pname, FloatBuffer params) {
        GL_FALLBACK.glGetVertexAttribfv(index, pname, params);
    }

    @Override
    public void glGetVertexAttribiv(int index, int pname, IntBuffer params) {
        GL_FALLBACK.glGetVertexAttribiv(index, pname, params);
    }

    @Override
    public void glHint(int target, int mode) {
        GL_FALLBACK.glHint(target, mode);
    }

    @Override
    public boolean glIsBuffer(int buffer) {
        return GL_FALLBACK.glIsBuffer(buffer);
    }

    @Override
    public boolean glIsEnabled(int cap) {
        return GL_FALLBACK.glIsEnabled(cap);
    }

    @Override
    public boolean glIsFramebuffer(int framebuffer) {
        return GL_FALLBACK.glIsFramebuffer(framebuffer);
    }

    @Override
    public boolean glIsProgram(int program) {
        return GL_FALLBACK.glIsProgram(program);
    }

    @Override
    public boolean glIsRenderbuffer(int renderbuffer) {
        return GL_FALLBACK.glIsRenderbuffer(renderbuffer);
    }

    @Override
    public boolean glIsShader(int shader) {
        return GL_FALLBACK.glIsShader(shader);
    }

    @Override
    public boolean glIsTexture(int texture) {
        return GL_FALLBACK.glIsTexture(texture);
    }

    @Override
    public void glPolygonOffset(float factor, float units) {
        GL_FALLBACK.glPolygonOffset(factor, units);
    }

    @Override
    public void glReleaseShaderCompiler() {
        GL_FALLBACK.glReleaseShaderCompiler();
    }

    @Override
    public void glSampleCoverage(float value, boolean invert) {
        GL_FALLBACK.glSampleCoverage(value, invert);
    }

    @Override
    public void glShaderBinary(int n, IntBuffer shaders, int binaryformat, Buffer binary, int length) {
        GL_FALLBACK.glShaderBinary(n, shaders, binaryformat, binary, length);
    }

    @Override
    public void glStencilFuncSeparate(int face, int func, int ref, int mask) {
        GL_FALLBACK.glStencilFuncSeparate(face, func, ref, mask);
    }

    @Override
    public void glStencilMask(int mask) {
        GL_FALLBACK.glStencilMask(mask);
    }

    @Override
    public void glStencilMaskSeparate(int face, int mask) {
        GL_FALLBACK.glStencilMaskSeparate(face, mask);
    }

    @Override
    public void glStencilOpSeparate(int face, int fail, int zfail, int zpass) {
        GL_FALLBACK.glStencilOpSeparate(face, fail, zfail, zpass);
    }

    @Override
    public void glTexParameterfv(int target, int pname, FloatBuffer params) {
        GL_FALLBACK.glTexParameterfv(target, pname, params);
    }

    @Override
    public void glTexParameteriv(int target, int pname, IntBuffer params) {
        GL_FALLBACK.glTexParameteriv(target, pname, params);
    }

    @Override
    public void glUniform1fv(int location, int count, FloatBuffer v) {
        GL_FALLBACK.glUniform1fv(location, count, v);
    }

    @Override
    public void glUniform1fv(int location, int count, float[] v, int offset) {
        GL_FALLBACK.glUniform1fv(location, count, v, offset);
    }

    @Override
    public void glUniform1iv(int location, int count, IntBuffer v) {
        GL_FALLBACK.glUniform1iv(location, count, v);
    }

    @Override
    public void glUniform1iv(int location, int count, int[] v, int offset) {
        GL_FALLBACK.glUniform1iv(location, count, v, offset);
    }

    @Override
    public void glUniform2f(int location, float x, float y) {
        GL_FALLBACK.glUniform2f(location, x, y);
    }

    @Override
    public void glUniform2fv(int location, int count, FloatBuffer v) {
        GL_FALLBACK.glUniform2fv(location, count, v);
    }

    @Override
    public void glUniform2i(int location, int x, int y) {
        GL_FALLBACK.glUniform2i(location, x, y);
    }

    @Override
    public void glUniform2iv(int location, int count, IntBuffer v) {
        GL_FALLBACK.glUniform2iv(location, count, v);
    }

    @Override
    public void glUniform2iv(int location, int count, int[] v, int offset) {
        GL_FALLBACK.glUniform2iv(location, count, v, offset);
    }

    @Override
    public void glUniform3f(int location, float x, float y, float z) {
        GL_FALLBACK.glUniform3f(location, x, y, z);
    }

    @Override
    public void glUniform3fv(int location, int count, FloatBuffer v) {
        GL_FALLBACK.glUniform3fv(location, count, v);
    }

    @Override
    public void glUniform3fv(int location, int count, float[] v, int offset) {
        GL_FALLBACK.glUniform3fv(location, count, v, offset);
    }

    @Override
    public void glUniform3i(int location, int x, int y, int z) {
        GL_FALLBACK.glUniform3i(location, x, y, z);
    }

    @Override
    public void glUniform3iv(int location, int count, IntBuffer v) {
        GL_FALLBACK.glUniform3iv(location, count, v);
    }

    @Override
    public void glUniform3iv(int location, int count, int[] v, int offset) {
        GL_FALLBACK.glUniform3iv(location, count, v, offset);
    }

    @Override
    public void glUniform4fv(int location, int count, FloatBuffer v) {
        GL_FALLBACK.glUniform4fv(location, count, v);
    }

    @Override
    public void glUniform4fv(int location, int count, float[] v, int offset) {
        GL_FALLBACK.glUniform4fv(location, count, v, offset);
    }

    @Override
    public void glUniform4i(int location, int x, int y, int z, int w) {
        GL_FALLBACK.glUniform4i(location, x, y, z, w);
    }

    @Override
    public void glUniform4iv(int location, int count, IntBuffer v) {
        GL_FALLBACK.glUniform4iv(location, count, v);
    }

    @Override
    public void glUniform4iv(int location, int count, int[] v, int offset) {
        GL_FALLBACK.glUniform4iv(location, count, v, offset);
    }

    @Override
    public void glUniformMatrix2fv(int location, int count, boolean transpose, FloatBuffer value) {
        GL_FALLBACK.glUniformMatrix2fv(location, count, transpose, value);
    }

    @Override
    public void glUniformMatrix2fv(int location, int count, boolean transpose, float[] value, int offset) {
        GL_FALLBACK.glUniformMatrix2fv(location, count, transpose, value, offset);
    }

    @Override
    public void glUniformMatrix3fv(int location, int count, boolean transpose, FloatBuffer value) {
        GL_FALLBACK.glUniformMatrix3fv(location, count, transpose, value);
    }

    @Override
    public void glUniformMatrix3fv(int location, int count, boolean transpose, float[] value, int offset) {
        GL_FALLBACK.glUniformMatrix3fv(location, count, transpose, value, offset);
    }

    @Override
    public void glUniformMatrix4fv(int location, int count, boolean transpose, FloatBuffer value) {
        GL_FALLBACK.glUniformMatrix4fv(location, count, transpose, value);
    }

    @Override
    public void glValidateProgram(int program) {
        GL_FALLBACK.glValidateProgram(program);
    }

    @Override
    public void glVertexAttrib1f(int indx, float x) {
        GL_FALLBACK.glVertexAttrib1f(indx, x);
    }

    @Override
    public void glVertexAttrib1fv(int indx, FloatBuffer values) {
        GL_FALLBACK.glVertexAttrib1fv(indx, values);
    }

    @Override
    public void glVertexAttrib2f(int indx, float x, float y) {
        GL_FALLBACK.glVertexAttrib2f(indx, x, y);
    }

    @Override
    public void glVertexAttrib2fv(int indx, FloatBuffer values) {
        GL_FALLBACK.glVertexAttrib2fv(indx, values);
    }

    @Override
    public void glVertexAttrib3f(int indx, float x, float y, float z) {
        GL_FALLBACK.glVertexAttrib3f(indx, x, y, z);
    }

    @Override
    public void glVertexAttrib3fv(int indx, FloatBuffer values) {
        GL_FALLBACK.glVertexAttrib3fv(indx, values);
    }

    @Override
    public void glVertexAttrib4f(int indx, float x, float y, float z, float w) {
        GL_FALLBACK.glVertexAttrib4f(indx, x, y, z, w);
    }

    @Override
    public void glVertexAttrib4fv(int indx, FloatBuffer values) {
        GL_FALLBACK.glVertexAttrib4fv(indx, values);
    }
}
