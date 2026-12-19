package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.input.NativeInputConfiguration;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.Pool;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.lwjgl.glfw.GLFW;

/**
 * Keyboard and mouse input from GLFW callbacks, producing the same events the editor received from
 * LWJGL 2: key codes follow the active keyboard layout (see {@link LwjglKeyMapper}), every key press is
 * followed by a keyTyped event (with '\0' for keys that type nothing), OS key repeat is ignored in favour
 * of the editor's own character repeat, and mouse events are reported in window pixels from the top-left.
 */
public final class LwjglInput implements Input {
    public static float keyRepeatInitialTime;
    public static float keyRepeatTime;
    List<LwjglKeyEvent> keyEvents = new ArrayList<>();
    List<LwjglTouchEvent> touchEvents = new ArrayList<>();
    int mouseX;
    int mouseY;
    int deltaX;
    int deltaY;
    int pressedKeyCount = 0;
    IntSet pressedButtons = new IntSet();
    private InputProcessor inputProcessor;
    char lastKeyCharPressed;
    float keyRepeatTimer;
    private long currentEventTimeStamp;
    float deltaTime;
    long lastTime;
    Pool<LwjglKeyEvent> keyEventPool = new Pool(16, 1000) {
        @Override
        public Object newObject() {
            return new LwjglKeyEvent();
        }
    };
    Pool<LwjglTouchEvent> touchEventPool = new Pool(16, 1000) {
        @Override
        public Object newObject() {
            return new LwjglTouchEvent();
        }
    };

    /** Key state by LWJGL 2 key code, as Keyboard.isKeyDown reported it. */
    private final boolean[] lwjgl2KeyDown = new boolean[256];
    private final boolean[] mouseButtonDown = new boolean[8];
    private long window;
    private double cursorX;
    private double cursorY;
    private boolean cursorInside;
    private int mouseEventCount;
    private float scrollRemainder;
    // A key press waits for the character GLFW reports right after it, then becomes keyDown + keyTyped.
    private boolean hasPendingKey;
    private int pendingKeyCode;
    private char pendingControlChar;
    private long pendingTime;
    private boolean swallowNextChar;

    /** Registers the GLFW callbacks for the window. */
     void attach(long window) {
        this.window = window;
        GLFW.glfwSetInputMode(window, GLFW.GLFW_LOCK_KEY_MODS, GLFW.GLFW_TRUE);
        GLFW.glfwSetKeyCallback(window, (handle, key, scancode, action, mods) -> this.onKey(key, scancode, action, mods));
        GLFW.glfwSetCharModsCallback(window, (handle, codepoint, mods) -> this.onChar(codepoint));
        GLFW.glfwSetCursorPosCallback(window, (handle, x, y) -> this.onCursorMoved(x, y));
        GLFW.glfwSetMouseButtonCallback(window, (handle, button, action, mods) -> this.onMouseButton(button, action == GLFW.GLFW_PRESS));
        GLFW.glfwSetScrollCallback(window, (handle, xOffset, yOffset) -> this.onScroll(yOffset));
        GLFW.glfwSetCursorEnterCallback(window, (handle, entered) -> this.cursorInside = entered);
        double[] x = new double[1], y = new double[1];
        GLFW.glfwGetCursorPos(window, x, y);
        this.cursorX = x[0];
        this.cursorY = y[0];
        this.cursorInside = GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_HOVERED) == GLFW.GLFW_TRUE;
    }

    /** Called before glfwPollEvents each frame. */
    private static final ConcurrentLinkedQueue<Runnable> injectedInput = new ConcurrentLinkedQueue<>();

    /**
     * Test hook (./build.sh gui-test): runs the task during the next event poll, where GLFW's callbacks run, so
     * injected input sees the same per-frame bookkeeping (mouse deltas, pending key characters) as real input.
     */
    public static void injectDuringPoll(Runnable task) {
        injectedInput.add(task);
        if (Gdx.graphics != null) Gdx.graphics.requestRendering();
    }

     void beginPoll() {
        this.mouseEventCount = 0;
    }

    /** Called after glfwPollEvents each frame. */
     void endPoll() {
        // Input injected by the GUI tests runs here, right after glfwPollEvents, exactly where GLFW's callbacks run.
        for (Runnable injected; (injected = injectedInput.poll()) != null; ) {
            injected.run();
        }
        this.flushPendingKey('\0');
        if (this.mouseEventCount == 0) {
            this.deltaX = 0;
            this.deltaY = 0;
        } else {
            Gdx.graphics.requestRendering();
        }
    }

    public boolean isCursorInside() {
        return this.cursorInside;
    }

    private float pixelScale() {
        return Gdx.graphics instanceof LwjglGraphics ? ((LwjglGraphics)Gdx.graphics).getPixelScale() : 1.0f;
    }

    private void onKey(int key, int scancode, int action, int mods) {
        if (action == GLFW.GLFW_REPEAT) {
            // LWJGL 2 ran with repeat events disabled; the editor repeats typed characters itself.
            this.flushPendingKey('\0');
            this.swallowNextChar = true;
            return;
        }
        this.flushPendingKey('\0');
        this.swallowNextChar = false;
        int lwjgl2Key = LwjglKeyMapper.toLwjgl2(key, scancode, mods);
        int keyCode = LwjglInput.getGdxKeyCode(lwjgl2Key);
        long now = System.nanoTime();
        if (lwjgl2Key > 0 && lwjgl2Key < this.lwjgl2KeyDown.length) {
            this.lwjgl2KeyDown[lwjgl2Key] = action == GLFW.GLFW_PRESS;
        }
        if (action == GLFW.GLFW_PRESS) {
            if (keyCode != Input.Keys.UNKNOWN) {
                LwjglKeyEvent keyDownEvent = this.keyEventPool.obtain();
                keyDownEvent.keyCode = keyCode;
                keyDownEvent.keyChar = '\u0000';
                keyDownEvent.type = LwjglKeyEvent.KEY_DOWN;
                keyDownEvent.timeStamp = now;
                this.keyEvents.add(keyDownEvent);
                ++this.pressedKeyCount;
                this.keyRepeatTimer = LwjglInput.keyRepeatInitialTime;
            }
            this.hasPendingKey = true;
            this.pendingKeyCode = keyCode;
            this.pendingControlChar = LwjglKeyMapper.controlCharacter(lwjgl2Key, mods);
            this.pendingTime = now;
        } else {
            LwjglKeyEvent keyUpEvent = this.keyEventPool.obtain();
            keyUpEvent.keyCode = keyCode;
            keyUpEvent.keyChar = '\u0000';
            keyUpEvent.type = LwjglKeyEvent.KEY_UP;
            keyUpEvent.timeStamp = now;
            this.keyEvents.add(keyUpEvent);
            --this.pressedKeyCount;
            this.lastKeyCharPressed = '\u0000';
        }
        Gdx.graphics.requestRendering();
    }

    private void onChar(int codepoint) {
        if (this.swallowNextChar) {
            this.swallowNextChar = false;
            return;
        }
        char[] units = Character.toChars(codepoint);
        int first = 0;
        if (this.hasPendingKey) {
            this.flushPendingKey(units[0]);
            first = 1;
        }
        for (int i = first; i < units.length; ++i) {
            char unit = units[i];
            if (!Character.isDefined(unit) && !Character.isSurrogate(unit)) {
                continue;
            }
            LwjglKeyEvent keyTypedEvent = this.keyEventPool.obtain();
            keyTypedEvent.keyCode = 0;
            keyTypedEvent.keyChar = unit;
            keyTypedEvent.type = LwjglKeyEvent.KEY_TYPED;
            keyTypedEvent.timeStamp = System.nanoTime();
            this.keyEvents.add(keyTypedEvent);
        }
        Gdx.graphics.requestRendering();
    }

    /** Emits the keyTyped event for the pending key press, using the character GLFW reported (or none). */
    private void flushPendingKey(char typed) {
        if (!this.hasPendingKey) {
            return;
        }
        this.hasPendingKey = false;
        char keyChar = typed != '\0' ? typed : this.pendingControlChar;
        switch (this.pendingKeyCode) {
            case Input.Keys.DEL:
                keyChar = '\b';
                break;
            case Input.Keys.FORWARD_DEL:
                keyChar = '\u007f';
        }
        if (this.pendingKeyCode != Input.Keys.UNKNOWN) {
            this.lastKeyCharPressed = keyChar;
        }
        LwjglKeyEvent keyTypedEvent = this.keyEventPool.obtain();
        keyTypedEvent.keyCode = 0;
        keyTypedEvent.keyChar = keyChar;
        keyTypedEvent.type = LwjglKeyEvent.KEY_TYPED;
        keyTypedEvent.timeStamp = this.pendingTime;
        this.keyEvents.add(keyTypedEvent);
    }

    private LwjglTouchEvent newTouchEvent(int button) {
        LwjglTouchEvent touchEvent = this.touchEventPool.obtain();
        float scale = this.pixelScale();
        touchEvent.x = (int)((float)this.cursorX * scale);
        touchEvent.y = (int)((float)this.cursorY * scale);
        touchEvent.button = button;
        touchEvent.pointer = 0;
        touchEvent.timeStamp = System.nanoTime();
        return touchEvent;
    }

    private void addTouchEvent(LwjglTouchEvent touchEvent, int deltaX, int deltaY) {
        this.touchEvents.add(touchEvent);
        this.mouseX = touchEvent.x;
        this.mouseY = touchEvent.y;
        this.deltaX = deltaX;
        this.deltaY = deltaY;
        ++this.mouseEventCount;
    }

    private void onCursorMoved(double x, double y) {
        float scale = this.pixelScale();
        int dx = (int)((float)(x - this.cursorX) * scale);
        int dy = (int)((float)(this.cursorY - y) * scale);  // LWJGL 2 reported upward motion as positive
        this.cursorX = x;
        this.cursorY = y;
        LwjglTouchEvent touchEvent = this.newTouchEvent(-1);
        touchEvent.type = this.pressedButtons.size > 0 ? LwjglTouchEvent.TOUCH_DRAGGED : LwjglTouchEvent.TOUCH_MOVED;
        this.addTouchEvent(touchEvent, dx, dy);
    }

    private void onMouseButton(int button, boolean pressed) {
        if (button < GLFW.GLFW_MOUSE_BUTTON_1 || button > GLFW.GLFW_MOUSE_BUTTON_5) {
            return;
        }
        this.mouseButtonDown[button] = pressed;
        LwjglTouchEvent touchEvent = this.newTouchEvent(button);
        if (pressed) {
            touchEvent.type = LwjglTouchEvent.TOUCH_DOWN;
            this.pressedButtons.add(button);
        } else {
            touchEvent.type = LwjglTouchEvent.TOUCH_UP;
            this.pressedButtons.remove(button);
        }
        this.addTouchEvent(touchEvent, 0, 0);
    }

    private void onScroll(double yOffset) {
        // A wheel notch is 1.0. High-resolution wheels and touchpads send fractions, which are added up
        // so that scrolling speed matches a normal wheel instead of counting each fraction as a notch.
        this.scrollRemainder += (float)yOffset;
        while (Math.abs(this.scrollRemainder) >= 0.999f) {
            float step = Math.signum(this.scrollRemainder);
            this.scrollRemainder -= step;
            LwjglTouchEvent touchEvent = this.newTouchEvent(-1);
            touchEvent.type = LwjglTouchEvent.TOUCH_SCROLLED;
            touchEvent.scrollAmount = (int)(-step);
            this.addTouchEvent(touchEvent, 0, 0);
        }
    }

    @Override
    public int getX() {
        return (int)((float)this.cursorX * this.pixelScale());
    }

    @Override
    public int getY() {
        return (int)((float)this.cursorY * this.pixelScale());
    }

    @Override
    public boolean isKeyPressed(int keycode) {
        if (this.window == 0) {
            return false;
        }
        if (keycode == Input.Keys.ANY_KEY) {
            return this.pressedKeyCount > 0;
        }
        int lwjglKeyCode;
        switch (keycode) {
            case Keys.APOSTROPHE:
                lwjglKeyCode = 40;
                break;
            case Keys.LEFT_BRACKET:
                lwjglKeyCode = 26;
                break;
            case Keys.RIGHT_BRACKET:
                lwjglKeyCode = 27;
                break;
            case Keys.GRAVE:
                lwjglKeyCode = 41;
                break;
            case Keys.STAR:
                lwjglKeyCode = 55;
                break;
            case Keys.NUM:
                lwjglKeyCode = 69;
                break;
            case Keys.AT:
                lwjglKeyCode = 145;
                break;
            case Keys.EQUALS:
                lwjglKeyCode = 13;
                break;
            case Keys.SYM:
                lwjglKeyCode = 219;
                break;
            case Keys.NUM_0:
                lwjglKeyCode = 11;
                break;
            case Keys.NUM_1:
                lwjglKeyCode = 2;
                break;
            case Keys.NUM_2:
                lwjglKeyCode = 3;
                break;
            case Keys.NUM_3:
                lwjglKeyCode = 4;
                break;
            case Keys.NUM_4:
                lwjglKeyCode = 5;
                break;
            case Keys.NUM_5:
                lwjglKeyCode = 6;
                break;
            case Keys.NUM_6:
                lwjglKeyCode = 7;
                break;
            case Keys.NUM_7:
                lwjglKeyCode = 8;
                break;
            case Keys.NUM_8:
                lwjglKeyCode = 9;
                break;
            case Keys.NUM_9:
                lwjglKeyCode = 10;
                break;
            case Keys.A:
                lwjglKeyCode = 30;
                break;
            case Keys.B:
                lwjglKeyCode = 48;
                break;
            case Keys.C:
                lwjglKeyCode = 46;
                break;
            case Keys.D:
                lwjglKeyCode = 32;
                break;
            case Keys.E:
                lwjglKeyCode = 18;
                break;
            case Keys.F:
                lwjglKeyCode = 33;
                break;
            case Keys.G:
                lwjglKeyCode = 34;
                break;
            case Keys.H:
                lwjglKeyCode = 35;
                break;
            case Keys.I:
                lwjglKeyCode = 23;
                break;
            case Keys.J:
                lwjglKeyCode = 36;
                break;
            case Keys.K:
                lwjglKeyCode = 37;
                break;
            case Keys.L:
                lwjglKeyCode = 38;
                break;
            case Keys.M:
                lwjglKeyCode = 50;
                break;
            case Keys.N:
                lwjglKeyCode = 49;
                break;
            case Keys.O:
                lwjglKeyCode = 24;
                break;
            case Keys.P:
                lwjglKeyCode = 25;
                break;
            case Keys.Q:
                lwjglKeyCode = 16;
                break;
            case Keys.R:
                lwjglKeyCode = 19;
                break;
            case Keys.S:
                lwjglKeyCode = 31;
                break;
            case Keys.T:
                lwjglKeyCode = 20;
                break;
            case Keys.U:
                lwjglKeyCode = 22;
                break;
            case Keys.V:
                lwjglKeyCode = 47;
                break;
            case Keys.W:
                lwjglKeyCode = 17;
                break;
            case Keys.X:
                lwjglKeyCode = 45;
                break;
            case Keys.Y:
                lwjglKeyCode = 21;
                break;
            case Keys.Z:
                lwjglKeyCode = 44;
                break;
            case Keys.ALT_LEFT:
                lwjglKeyCode = 56;
                break;
            case Keys.ALT_RIGHT:
                lwjglKeyCode = 184;
                break;
            case Keys.BACKSLASH:
                lwjglKeyCode = 43;
                break;
            case Keys.COMMA:
                lwjglKeyCode = 51;
                break;
            case Keys.FORWARD_DEL:
                lwjglKeyCode = 211;
                break;
            case Keys.LEFT:
                lwjglKeyCode = 203;
                break;
            case Keys.RIGHT:
                lwjglKeyCode = 205;
                break;
            case Keys.UP:
                lwjglKeyCode = 200;
                break;
            case Keys.DOWN:
                lwjglKeyCode = 208;
                break;
            case Keys.ENTER:
                lwjglKeyCode = 28;
                break;
            case Keys.HOME:
                lwjglKeyCode = 199;
                break;
            case Keys.END:
                lwjglKeyCode = 207;
                break;
            case Keys.PAGE_DOWN:
                lwjglKeyCode = 209;
                break;
            case Keys.PAGE_UP:
                lwjglKeyCode = 201;
                break;
            case Keys.INSERT:
                lwjglKeyCode = 210;
                break;
            case Keys.MINUS:
                lwjglKeyCode = 12;
                break;
            case Keys.PERIOD:
                lwjglKeyCode = 52;
                break;
            case Keys.PLUS:
                lwjglKeyCode = 78;
                break;
            case Keys.SEMICOLON:
                lwjglKeyCode = 39;
                break;
            case Keys.SHIFT_LEFT:
                lwjglKeyCode = 42;
                break;
            case Keys.SHIFT_RIGHT:
                lwjglKeyCode = 54;
                break;
            case Keys.SLASH:
                lwjglKeyCode = 53;
                break;
            case Keys.SPACE:
                lwjglKeyCode = 57;
                break;
            case Keys.TAB:
                lwjglKeyCode = 15;
                break;
            case Keys.BACKSPACE:
                lwjglKeyCode = 14;
                break;
            case Keys.CONTROL_LEFT:
                lwjglKeyCode = 29;
                break;
            case Keys.CONTROL_RIGHT:
                lwjglKeyCode = 157;
                break;
            case Keys.ESCAPE:
                lwjglKeyCode = 1;
                break;
            case Keys.F1:
                lwjglKeyCode = 59;
                break;
            case Keys.F2:
                lwjglKeyCode = 60;
                break;
            case Keys.F3:
                lwjglKeyCode = 61;
                break;
            case Keys.F4:
                lwjglKeyCode = 62;
                break;
            case Keys.F5:
                lwjglKeyCode = 63;
                break;
            case Keys.F6:
                lwjglKeyCode = 64;
                break;
            case Keys.F7:
                lwjglKeyCode = 65;
                break;
            case Keys.F8:
                lwjglKeyCode = 66;
                break;
            case Keys.F9:
                lwjglKeyCode = 67;
                break;
            case Keys.F10:
                lwjglKeyCode = 68;
                break;
            case Keys.F11:
                lwjglKeyCode = 87;
                break;
            case Keys.F12:
                lwjglKeyCode = 88;
                break;
            case Keys.COLON:
                lwjglKeyCode = 146;
                break;
            case Keys.NUMPAD_0:
                lwjglKeyCode = 82;
                break;
            case Keys.NUMPAD_1:
                lwjglKeyCode = 79;
                break;
            case Keys.NUMPAD_2:
                lwjglKeyCode = 80;
                break;
            case Keys.NUMPAD_3:
                lwjglKeyCode = 81;
                break;
            case Keys.NUMPAD_4:
                lwjglKeyCode = 75;
                break;
            case Keys.NUMPAD_5:
                lwjglKeyCode = 76;
                break;
            case Keys.NUMPAD_6:
                lwjglKeyCode = 77;
                break;
            case Keys.NUMPAD_7:
                lwjglKeyCode = 71;
                break;
            case Keys.NUMPAD_8:
                lwjglKeyCode = 72;
                break;
            case Keys.NUMPAD_9:
                lwjglKeyCode = 73;
                break;
            default:
                lwjglKeyCode = 0;
        }
        return lwjglKeyCode > 0 && lwjglKeyCode < this.lwjgl2KeyDown.length && this.lwjgl2KeyDown[lwjglKeyCode];
    }

    @Override
    public boolean isTouched() {
        boolean anyButtonDown = this.mouseButtonDown[0] || this.mouseButtonDown[1] || this.mouseButtonDown[2];
        return anyButtonDown;
    }

    @Override
    public boolean isTouched(int button) {
        if (button > 0) {
            return false;
        }
        return this.isTouched();
    }

    @Override
    public void setCursorCatched(boolean catched) {
    }

     void processEvents() {
        synchronized (this) {
            if (this.inputProcessor != null) {
                InputProcessor processor = this.inputProcessor;
                int eventCount = this.keyEvents.size();
                int eventIndex;
                for (eventIndex = 0; eventIndex < eventCount; ++eventIndex) {
                    LwjglKeyEvent event = this.keyEvents.get(eventIndex);
                    this.currentEventTimeStamp = event.timeStamp;
                    switch (event.type) {
                        case LwjglKeyEvent.KEY_DOWN:
                            processor.keyDown(event.keyCode);
                            break;
                        case LwjglKeyEvent.KEY_UP:
                            processor.keyUp(event.keyCode);
                            break;
                        case LwjglKeyEvent.KEY_TYPED:
                            processor.keyTyped(event.keyChar);
                    }
                    this.keyEventPool.free(event);
                }
                eventCount = this.touchEvents.size();
                for (eventIndex = 0; eventIndex < eventCount; ++eventIndex) {
                    LwjglTouchEvent lwjglTouchEvent = this.touchEvents.get(eventIndex);
                    this.currentEventTimeStamp = lwjglTouchEvent.timeStamp;
                    switch (lwjglTouchEvent.type) {
                        case LwjglTouchEvent.TOUCH_DOWN:
                            processor.touchDown(lwjglTouchEvent.x, lwjglTouchEvent.y, lwjglTouchEvent.pointer, lwjglTouchEvent.button);
                            break;
                        case LwjglTouchEvent.TOUCH_UP:
                            processor.touchUp(lwjglTouchEvent.x, lwjglTouchEvent.y, lwjglTouchEvent.pointer, lwjglTouchEvent.button);
                            break;
                        case LwjglTouchEvent.TOUCH_DRAGGED:
                            processor.touchDragged(lwjglTouchEvent.x, lwjglTouchEvent.y, lwjglTouchEvent.pointer);
                            break;
                        case LwjglTouchEvent.TOUCH_MOVED:
                            processor.mouseMoved(lwjglTouchEvent.x, lwjglTouchEvent.y);
                            break;
                        case LwjglTouchEvent.TOUCH_SCROLLED:
                            processor.scrolled(0.0f, lwjglTouchEvent.scrollAmount);
                    }
                    this.touchEventPool.free(lwjglTouchEvent);
                }
            } else {
                int pooledCount = this.touchEvents.size();
                int pooledIndex;
                for (pooledIndex = 0; pooledIndex < pooledCount; ++pooledIndex) {
                    this.touchEventPool.free(this.touchEvents.get(pooledIndex));
                }
                pooledCount = this.keyEvents.size();
                for (pooledIndex = 0; pooledIndex < pooledCount; ++pooledIndex) {
                    this.keyEventPool.free(this.keyEvents.get(pooledIndex));
                }
            }
            this.keyEvents.clear();
            this.touchEvents.clear();
        }
    }

    public static int getGdxKeyCode(int lwjglKeyCode) {
        switch (lwjglKeyCode) {
            case 26:
                return 71;
            case 27:
                return 72;
            case 41:
                return 68;
            case 55:
                return 17;
            case 69:
                return 78;
            case 83:
                return 56;
            case 181:
                return 76;
            case 219:
                return 63;
            case 220:
                return 63;
            case 141:
                return 70;
            case 145:
                return 77;
            case 13:
                return 70;
            case 179:
                return 55;
            case 156:
                return 66;
            case 11:
                return 7;
            case 2:
                return 8;
            case 3:
                return 9;
            case 4:
                return 10;
            case 5:
                return 11;
            case 6:
                return 12;
            case 7:
                return 13;
            case 8:
                return 14;
            case 9:
                return 15;
            case 10:
                return 16;
            case 30:
                return 29;
            case 48:
                return 30;
            case 46:
                return 31;
            case 32:
                return 32;
            case 18:
                return 33;
            case 33:
                return 34;
            case 34:
                return 35;
            case 35:
                return 36;
            case 23:
                return 37;
            case 36:
                return 38;
            case 37:
                return 39;
            case 38:
                return 40;
            case 50:
                return 41;
            case 49:
                return 42;
            case 24:
                return 43;
            case 25:
                return 44;
            case 16:
                return 45;
            case 19:
                return 46;
            case 31:
                return 47;
            case 20:
                return 48;
            case 22:
                return 49;
            case 47:
                return 50;
            case 17:
                return 51;
            case 45:
                return 52;
            case 21:
                return 53;
            case 44:
                return 54;
            case 56:
                return 57;
            case 184:
                return 58;
            case 43:
                return 73;
            case 51:
                return 55;
            case 211:
                return 112;
            case 203:
                return 21;
            case 205:
                return 22;
            case 200:
                return 19;
            case 208:
                return 20;
            case 28:
                return 66;
            case 199:
                return 3;
            case 12:
                return 69;
            case 52:
                return 56;
            case 78:
                return 81;
            case 39:
                return 74;
            case 42:
                return 59;
            case 54:
                return 60;
            case 53:
                return 76;
            case 57:
                return 62;
            case 15:
                return 61;
            case 29:
                return 129;
            case 157:
                return 130;
            case 209:
                return 93;
            case 201:
                return 92;
            case 1:
                return 111;
            case 207:
                return 123;
            case 210:
                return 124;
            case 14:
                return 67;
            case 74:
                return 69;
            case 40:
                return 75;
            case 59:
                return 131;
            case 60:
                return 132;
            case 61:
                return 133;
            case 62:
                return 134;
            case 63:
                return 135;
            case 64:
                return 136;
            case 65:
                return 137;
            case 66:
                return 138;
            case 67:
                return 139;
            case 68:
                return 140;
            case 87:
                return 141;
            case 88:
                return 142;
            case 146:
                return 243;
            case 82:
                return 144;
            case 79:
                return 145;
            case 80:
                return 146;
            case 81:
                return 147;
            case 75:
                return 148;
            case 76:
                return 149;
            case 77:
                return 150;
            case 71:
                return 151;
            case 72:
                return 152;
            case 73:
                return 153;
        }
        return 0;
    }

    @Override
    public void setInputProcessor(InputProcessor processor) {
        this.inputProcessor = processor;
    }

    @Override
    public boolean isButtonPressed(int keycode) {
        int mouseButton;
        switch (keycode) {
            case Input.Buttons.LEFT:
                mouseButton = GLFW.GLFW_MOUSE_BUTTON_LEFT;
                break;
            case Input.Buttons.RIGHT:
                mouseButton = GLFW.GLFW_MOUSE_BUTTON_RIGHT;
                break;
            case Input.Buttons.MIDDLE:
                mouseButton = GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
                break;
            case Input.Buttons.BACK:
                mouseButton = GLFW.GLFW_MOUSE_BUTTON_4;
                break;
            case Input.Buttons.FORWARD:
                mouseButton = GLFW.GLFW_MOUSE_BUTTON_5;
                break;
            default:
                mouseButton = GLFW.GLFW_MOUSE_BUTTON_LEFT;
        }
        return this.mouseButtonDown[mouseButton];
    }

    @Override
    public long getCurrentEventTime() {
        return this.currentEventTimeStamp;
    }

    static {
        keyRepeatInitialTime = 0.4f;
        keyRepeatTime = 0.1f;
    }

    @Override
    public float getAccelerometerX() {
        return 0f;
    }

    @Override
    public float getAccelerometerY() {
        return 0f;
    }

    @Override
    public float getAccelerometerZ() {
        return 0f;
    }

    @Override
    public float getAzimuth() {
        return 0f;
    }

    @Override
    public int getDeltaX() {
        return this.deltaX;
    }

    @Override
    public int getDeltaX(int pointer) {
        return pointer == 0 ? this.deltaX : 0;
    }

    @Override
    public int getDeltaY() {
        return this.deltaY;
    }

    @Override
    public int getDeltaY(int pointer) {
        return pointer == 0 ? this.deltaY : 0;
    }

    @Override
    public float getGyroscopeX() {
        return 0f;
    }

    @Override
    public float getGyroscopeY() {
        return 0f;
    }

    @Override
    public float getGyroscopeZ() {
        return 0f;
    }

    @Override
    public InputProcessor getInputProcessor() {
        throw new UnsupportedOperationException("Input.getInputProcessor is not supported by the RigFlow backend");
    }

    @Override
    public int getMaxPointers() {
        throw new UnsupportedOperationException("Input.getMaxPointers is not supported by the RigFlow backend");
    }

    @Override
    public Input.Orientation getNativeOrientation() {
        throw new UnsupportedOperationException("Input.getNativeOrientation is not supported by the RigFlow backend");
    }

    @Override
    public float getPitch() {
        return 0f;
    }

    @Override
    public float getPressure() {
        throw new UnsupportedOperationException("Input.getPressure is not supported by the RigFlow backend");
    }

    @Override
    public float getPressure(int pointer) {
        throw new UnsupportedOperationException("Input.getPressure is not supported by the RigFlow backend");
    }

    @Override
    public float getRoll() {
        return 0f;
    }

    @Override
    public int getRotation() {
        throw new UnsupportedOperationException("Input.getRotation is not supported by the RigFlow backend");
    }

    @Override
    public void getRotationMatrix(float[] matrix) {
        throw new UnsupportedOperationException("Input.getRotationMatrix is not supported by the RigFlow backend");
    }

    @Override
    public void getTextInput(Input.TextInputListener listener, String title, String text, String hint) {
        throw new UnsupportedOperationException("Input.getTextInput is not supported by the RigFlow backend");
    }

    @Override
    public void getTextInput(Input.TextInputListener listener, String title, String text, String hint, Input.OnscreenKeyboardType type) {
        throw new UnsupportedOperationException("Input.getTextInput is not supported by the RigFlow backend");
    }

    @Override
    public int getX(int pointer) {
        throw new UnsupportedOperationException("Input.getX is not supported by the RigFlow backend");
    }

    @Override
    public int getY(int pointer) {
        throw new UnsupportedOperationException("Input.getY is not supported by the RigFlow backend");
    }

    @Override
    public boolean isButtonJustPressed(int button) {
        throw new UnsupportedOperationException("Input.isButtonJustPressed is not supported by the RigFlow backend");
    }

    @Override
    public boolean isCatchKey(int keycode) {
        throw new UnsupportedOperationException("Input.isCatchKey is not supported by the RigFlow backend");
    }

    @Override
    public boolean isCursorCatched() {
        throw new UnsupportedOperationException("Input.isCursorCatched is not supported by the RigFlow backend");
    }

    @Override
    public boolean isPeripheralAvailable(Input.Peripheral peripheral) {
        return false;
    }

    @Override
    public boolean justTouched() {
        throw new UnsupportedOperationException("Input.justTouched is not supported by the RigFlow backend");
    }

    @Override
    public void openTextInputField(NativeInputConfiguration configuration) {
        // no native text input field on desktop
    }

    @Override
    public void setCatchKey(int keycode, boolean catchKey) {
        throw new UnsupportedOperationException("Input.setCatchKey is not supported by the RigFlow backend");
    }

    @Override
    public void setCursorPosition(int x, int y) {
        throw new UnsupportedOperationException("Input.setCursorPosition is not supported by the RigFlow backend");
    }

    @Override
    public void setKeyboardHeightObserver(Input.KeyboardHeightObserver observer) {
        throw new UnsupportedOperationException("Input.setKeyboardHeightObserver is not supported by the RigFlow backend");
    }

    @Override
    public void setOnscreenKeyboardVisible(boolean visible) {
        // no on-screen keyboard on desktop
    }

    @Override
    public void setOnscreenKeyboardVisible(boolean visible, Input.OnscreenKeyboardType type) {
        // no on-screen keyboard on desktop
    }

    @Override
    public void vibrate(Input.VibrationType vibrationType) {
        throw new UnsupportedOperationException("Input.vibrate is not supported by the RigFlow backend");
    }

    @Override
    public void vibrate(int milliseconds, boolean fallback) {
        throw new UnsupportedOperationException("Input.vibrate is not supported by the RigFlow backend");
    }

    @Override
    public void vibrate(int milliseconds, int amplitude, boolean fallback) {
        throw new UnsupportedOperationException("Input.vibrate is not supported by the RigFlow backend");
    }

    @Override
    public void vibrate(int milliseconds) {
        throw new UnsupportedOperationException("Input.vibrate is not supported by the RigFlow backend");
    }

    @Override
    public boolean isKeyJustPressed(int key) {
        throw new UnsupportedOperationException("Input.isKeyJustPressed is not supported by the RigFlow backend");
    }

    static final class LwjglTouchEvent {
        static final int TOUCH_DOWN = 0;
        static final int TOUCH_UP = 1;
        static final int TOUCH_DRAGGED = 2;
        static final int TOUCH_SCROLLED = 3;
        static final int TOUCH_MOVED = 4;
        long timeStamp;
        int type;
        int x;
        int y;
        int scrollAmount;
        int button;
        int pointer;
    }
}
