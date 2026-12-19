package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Gdx;
import com.ownProject.rigflow.editor.app.LwjglEditorWindow;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import java.util.concurrent.atomic.AtomicReference;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * An exception thrown in a GLFW callback reaches the render loop's handleException, as with LWJGL's JNI calls
 * On LWJGL's FFM path (the jar's Java 25 classes) the exception cannot leave
 * the upcall: UpcallExceptions records it and the render loop throws it after glfwPollEvents. The test raises a real
 * GLFW error through the error callback (an invalid window hint) and watches LwjglEditorWindow.onApplicationException
 * through its test switch, so the editor keeps running; what the switch skips (stop and rethrow) is unchanged code.
 */
public class UpcallExceptionGuiTest {
    /** An invalid window hint: GLFW reports GLFW_INVALID_ENUM through the error callback during the call. */
    private static final int INVALID_HINT = 0x7fffffff;

    /** Raises one GLFW error per exception, inside callbacks that throw them, on the render thread between frames. */
    private static boolean throwInErrorCallbacks(RuntimeException... toThrow) {
        return GuiApp.ui(() -> {
            int[] next = {0};
            GLFWErrorCallback throwing = GLFWErrorCallback.create((code, description) -> {
                throw toThrow[next[0]++];
            });
            GLFWErrorCallback previous = GLFW.glfwSetErrorCallback(throwing);
            try {
                for (int i = 0; i < toThrow.length; i++) {
                    GLFW.glfwWindowHint(INVALID_HINT, 0);
                }
                return next[0] == toThrow.length; // every callback ran and the calls still returned
            } finally {
                GLFW.glfwSetErrorCallback(previous);
                throwing.free();
            }
        });
    }

    private static Throwable receivedAfter(RuntimeException... toThrow) {
        GuiApp.start();
        AtomicReference<Throwable> received = new AtomicReference<>();
        LwjglEditorWindow.applicationExceptionSinkForTest = error -> received.compareAndSet(null, error);
        try {
            assertTrue("콜백마다 예외를 던졌는데도 GLFW 호출이 돌아오고 콜백이 모두 불려야 함(FFM 경로: 예외가 upcall 안에 남음). "
                    + "JNI 클래스로 돌면 여기서 호출이 예외로 끝남", throwInErrorCallbacks(toThrow));
            long frame = GuiApp.ui(() -> Gdx.graphics.getFrameId());
            GuiApp.waitFor("onApplicationException이 콜백 예외를 받음", 10000, () -> {
                Gdx.graphics.requestRendering();
                return received.get() != null;
            });
            GuiApp.waitFor("편집기가 예외 뒤에도 프레임을 그림", 10000, () -> {
                Gdx.graphics.requestRendering();
                return Gdx.graphics.getFrameId() > frame + 2;
            });
            UpcallExceptions.rethrowPending(); // nothing may be left for a later frame
            return received.get();
        } finally {
            LwjglEditorWindow.applicationExceptionSinkForTest = null;
        }
    }

    @Test(timeout = 180000)
    public void callbackExceptionReachesHandleException() {
        RuntimeException thrown = new IllegalStateException("UpcallExceptionGuiTest: thrown in a GLFW callback");
        Throwable received = receivedAfter(thrown);
        assertSame("onApplicationException이 받은 예외는 콜백이 던진 그 객체(감싸지 않음)", thrown, received);
        assertEquals("다른 예외가 붙지 않음", 0, received.getSuppressed().length);
    }

    @Test(timeout = 180000)
    public void laterCallbackExceptionsOfTheSameFrameAreSuppressed() {
        RuntimeException first = new IllegalStateException("UpcallExceptionGuiTest: first");
        RuntimeException second = new IllegalArgumentException("UpcallExceptionGuiTest: second");
        Throwable received = receivedAfter(first, second);
        assertSame("한 프레임에 두 번 던지면 첫 예외가 전달됨", first, received);
        assertEquals("둘째 예외는 첫 예외의 suppressed 1개", 1, received.getSuppressed().length);
        assertSame("suppressed는 둘째 예외", second, received.getSuppressed()[0]);
    }
}
