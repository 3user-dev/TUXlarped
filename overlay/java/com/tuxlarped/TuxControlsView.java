package com.tuxlarped;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.winlator.renderer.GLRenderer;
import com.winlator.xserver.Cursor;
import com.winlator.xserver.Pointer;
import com.winlator.xserver.Window;
import com.winlator.xserver.XKeycode;
import com.winlator.xserver.XLock;
import com.winlator.xserver.XServer;

import java.util.EnumMap;
import java.util.Map;

/**
 * Сенсорное управление TUXlarped поверх X-сервера.
 *
 * Режимы:
 *  MENU     - кнопок нет, экран работает как сенсорная мышь (нажатие = клик в точке касания);
 *  CUTSCENE - только кнопка SKIP (так же автоматически включается после запуска, на время заставок);
 *  GAME     - стик ходьбы, стик прицела + кнопки действий;
 *  VEHICLE  - кнопки езды и выхода из машины.
 * Переключение режимов - маленькая иконка вверху по центру (нажать, потом выбрать режим).
 *
 * Клавиши Hatred (по умолчанию): WASD, ЛКМ - огонь, ПКМ - прицел, 1/2/3 - оружие, 4 - смена гранат,
 * Q - добивание, R - перезарядка, E - действие/сесть в машину, G - граната, Shift - спринт,
 * Space - кувырок (в машине ручник), Ctrl - присесть.
 */
public class TuxControlsView extends View {
    public enum Mode {MENU, GAME, VEHICLE, CUTSCENE}

    private static final int A_LT = 0, A_RT = 1, A_LB = 2, A_RB = 3;
    private static final int K_KEY_HOLD = 0, K_KEY_TOGGLE = 1, K_MOUSE_HOLD = 2, K_WEAPON = 3,
        K_GRENADE = 4, K_SKIP = 5, K_PAUSE = 6, K_MODE_GAME = 7, K_MODE_VEHICLE = 8, K_MODE_CUTSCENE = 9;

    private static final class Btn {
        final int icon;
        final int kind;
        final XKeycode key;
        final Pointer.Button mouse;
        final int anchor;
        final float dx, dy, size;
        final boolean pill;
        float cx, cy, hw, hh;
        boolean pressed, latched;

        Btn(int icon, int kind, XKeycode key, Pointer.Button mouse, int anchor, float dx, float dy, float size, boolean pill) {
            this.icon = icon;
            this.kind = kind;
            this.key = key;
            this.mouse = mouse;
            this.anchor = anchor;
            this.dx = dx;
            this.dy = dy;
            this.size = size;
            this.pill = pill;
        }
    }

    private final XServer xServer;
    private final GLRenderer renderer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final float d;
    private final float stickR;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint back = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private Mode mode = Mode.CUTSCENE;
    private boolean introPending = true;

    private final Btn[] gameButtons;
    private final Btn[] vehicleButtons;
    private final Btn[] cutsceneButtons;
    private final Btn dockMain;
    private final Btn[] dockOptions;
    private final Mode[] dockModes = {Mode.MENU, Mode.GAME, Mode.VEHICLE, Mode.CUTSCENE};
    private boolean dockExpanded = false;

    private final SparseArray<Btn> pointerButtons = new SparseArray<>();
    private final EnumMap<XKeycode, Integer> keyCounts = new EnumMap<>(XKeycode.class);
    private final int[] mouseCounts = new int[2]; // 0 = left, 1 = right
    private int weaponSlot = 0;

    // sticks
    private int movePointer = -1, aimPointer = -1;
    private float moveBaseX, moveBaseY, moveVx, moveVy;
    private float aimBaseX, aimBaseY, aimVx, aimVy;
    private boolean autoFiring = false;

    private int w, h;

    private final Runnable collapseDock = () -> {
        dockExpanded = false;
        invalidate();
    };
    private final Runnable introTimeout = () -> {
        if (introPending) setMode(Mode.MENU, false);
    };

    public TuxControlsView(Context context, XServer xServer, GLRenderer renderer) {
        super(context);
        this.xServer = xServer;
        this.renderer = renderer;
        this.d = context.getResources().getDisplayMetrics().density;
        this.stickR = 62f * d;
        setFocusable(false);
        setFocusableInTouchMode(false);

        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        back.setStyle(Paint.Style.FILL);

        // ---- GAME (пешком) ---------------------------------------------------------------
        gameButtons = new Btn[]{
            new Btn(Icons.FIRE, K_MOUSE_HOLD, null, Pointer.Button.BUTTON_LEFT, A_RB, 215, 64, 66, false),
            new Btn(Icons.AIM, K_MOUSE_HOLD, null, Pointer.Button.BUTTON_RIGHT, A_RB, 215, 146, 52, false),
            new Btn(Icons.RELOAD, K_KEY_HOLD, XKeycode.KEY_R, null, A_RB, 60, 218, 52, false),
            new Btn(Icons.EXECUTE, K_KEY_HOLD, XKeycode.KEY_Q, null, A_RB, 130, 218, 52, false),
            new Btn(Icons.USE, K_KEY_HOLD, XKeycode.KEY_E, null, A_RB, 200, 218, 48, false),
            new Btn(Icons.GUN, K_WEAPON, null, null, A_RT, 230, 34, 44, false),
            new Btn(Icons.GRENADE_SWAP, K_GRENADE, null, null, A_RT, 178, 34, 44, false),
            new Btn(Icons.THROW, K_KEY_HOLD, XKeycode.KEY_G, null, A_RT, 126, 34, 44, false),
            new Btn(Icons.PAUSE, K_PAUSE, null, null, A_RT, 46, 34, 38, false),
            new Btn(Icons.CAR, K_MODE_VEHICLE, null, null, A_RT, 294, 34, 44, false),
            new Btn(Icons.FILM, K_MODE_CUTSCENE, null, null, A_RT, 346, 34, 44, false),
            new Btn(Icons.ROLL, K_KEY_HOLD, XKeycode.KEY_SPACE, null, A_LB, 215, 62, 56, false),
            new Btn(Icons.SPRINT, K_KEY_TOGGLE, XKeycode.KEY_SHIFT_L, null, A_LB, 215, 134, 52, false),
            new Btn(Icons.CROUCH, K_KEY_TOGGLE, XKeycode.KEY_CTRL_L, null, A_LB, 60, 218, 52, false),
        };

        // ---- VEHICLE ----------------------------------------------------------------------
        vehicleButtons = new Btn[]{
            new Btn(Icons.LEFT, K_KEY_HOLD, XKeycode.KEY_A, null, A_LB, 70, 90, 80, false),
            new Btn(Icons.RIGHT, K_KEY_HOLD, XKeycode.KEY_D, null, A_LB, 175, 90, 80, false),
            new Btn(Icons.GAS, K_KEY_HOLD, XKeycode.KEY_W, null, A_RB, 80, 178, 82, false),
            new Btn(Icons.BRAKE, K_KEY_HOLD, XKeycode.KEY_S, null, A_RB, 80, 80, 72, false),
            new Btn(Icons.HANDBRAKE, K_KEY_HOLD, XKeycode.KEY_SPACE, null, A_RB, 185, 80, 64, false),
            new Btn(Icons.EXIT, K_KEY_HOLD, XKeycode.KEY_E, null, A_RB, 185, 160, 58, false),
            new Btn(Icons.PAUSE, K_PAUSE, null, null, A_RT, 46, 34, 38, false),
            new Btn(Icons.GAMEPAD, K_MODE_GAME, null, null, A_RT, 100, 34, 44, false),
        };

        // ---- CUTSCENE ---------------------------------------------------------------------
        cutsceneButtons = new Btn[]{
            new Btn(Icons.SKIP, K_SKIP, null, null, A_RB, 84, 58, 54, true),
            new Btn(Icons.GAMEPAD, K_MODE_GAME, null, null, A_RT, 46, 34, 44, false),
        };

        // ---- DOCK (переключатель режимов) -------------------------------------------------
        dockMain = new Btn(Icons.TOUCH, K_PAUSE, null, null, A_LT, 0, 26, 34, false);
        dockOptions = new Btn[]{
            new Btn(Icons.TOUCH, K_PAUSE, null, null, A_LT, 0, 28, 40, false),
            new Btn(Icons.GAMEPAD, K_PAUSE, null, null, A_LT, 0, 28, 40, false),
            new Btn(Icons.CAR, K_PAUSE, null, null, A_LT, 0, 28, 40, false),
            new Btn(Icons.FILM, K_PAUSE, null, null, A_LT, 0, 28, 40, false),
        };

        applyMode();
        handler.postDelayed(introTimeout, TuxConfig.INTRO_SKIP_MS);
        handler.postDelayed(poll, 500);
    }

    // ---- Modes -------------------------------------------------------------------------------

    public Mode getMode() {
        return mode;
    }

    private void setMode(Mode newMode, boolean byUser) {
        if (byUser) {
            introPending = false;
            handler.removeCallbacks(introTimeout);
        }
        releaseAll();
        mode = newMode;
        applyMode();
        invalidate();
    }

    private void applyMode() {
        // Стрелка мыши не рисуется ни в одном режиме: в меню работает просто касание пальцем.
        if (renderer != null) renderer.setCursorVisible(false);
    }

    private Btn[] currentButtons() {
        switch (mode) {
            case GAME:
                return gameButtons;
            case VEHICLE:
                return vehicleButtons;
            case CUTSCENE:
                return cutsceneButtons;
            default:
                return new Btn[0];
        }
    }

    private boolean consumesFreeTouches() {
        return mode == Mode.GAME || mode == Mode.VEHICLE;
    }

    // ---- Автоматический выбор режима ------------------------------------------------------------
    // Hatred в меню показывает курсор Windows, а в игре/роликах прячет его и рисует свой прицел.
    // X-сервер знает об этом, поэтому по состоянию курсора окна под указателем мы понимаем,
    // меню сейчас на экране (касание = клик) или геймплей (включаем кнопки и стики).

    private static final int CS_NO_GAME = 0, CS_VISIBLE = 1, CS_HIDDEN = 2;
    private int cursorCandidate = CS_NO_GAME;
    private int cursorStable = 0;
    private int cursorApplied = CS_NO_GAME;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            try {
                pollCursor();
            }
            catch (Throwable ignored) {
            }
            handler.postDelayed(this, 300);
        }
    };

    private int readCursorState() {
        try (XLock lock = xServer.lock(XServer.Lockable.DRAWABLE_MANAGER)) {
            Window pointWindow = xServer.inputDeviceManager.getPointWindow();
            if (pointWindow == null || pointWindow == xServer.windowManager.rootWindow) return CS_NO_GAME;
            Cursor cursor = pointWindow.attributes.getCursor();
            return cursor != null && !cursor.isVisible() ? CS_HIDDEN : CS_VISIBLE;
        }
    }

    private void pollCursor() {
        // апстрим-код может снова показать стрелку при появлении окна игры, прячем её
        if (renderer != null && renderer.isCursorVisible()) renderer.setCursorVisible(false);
        if (!TuxConfig.AUTO_MODE) return;

        int state = readCursorState();
        if (state == CS_NO_GAME) {
            cursorCandidate = CS_NO_GAME;
            cursorStable = 0;
            return;
        }
        if (state == cursorCandidate) cursorStable++;
        else {
            cursorCandidate = state;
            cursorStable = 1;
        }

        if (cursorStable == 2 && state != cursorApplied) {
            cursorApplied = state;
            if (state == CS_VISIBLE) {
                if (mode != Mode.MENU) {
                    introPending = false;
                    handler.removeCallbacks(introTimeout);
                    setMode(Mode.MENU, false);
                }
            }
            else if (mode == Mode.MENU) {
                setMode(Mode.GAME, false);
            }
        }
    }

    // ---- Layout ------------------------------------------------------------------------------

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        this.w = w;
        this.h = h;
        for (Btn b : gameButtons) place(b);
        for (Btn b : vehicleButtons) place(b);
        for (Btn b : cutsceneButtons) place(b);

        dockMain.cx = w / 2f;
        dockMain.cy = 26f * d;
        dockMain.hw = dockMain.hh = 17f * d;
        float spacing = 50f * d;
        for (int i = 0; i < dockOptions.length; i++) {
            Btn b = dockOptions[i];
            b.cx = w / 2f + (i - (dockOptions.length - 1) / 2f) * spacing;
            b.cy = 30f * d;
            b.hw = b.hh = 20f * d;
        }
    }

    private void place(Btn b) {
        float x = (b.anchor == A_LT || b.anchor == A_LB) ? b.dx * d : w - b.dx * d;
        float y = (b.anchor == A_LT || b.anchor == A_RT) ? b.dy * d : h - b.dy * d;
        b.cx = x;
        b.cy = y;
        b.hh = b.size * d / 2f;
        b.hw = b.pill ? b.size * d * 1.0f : b.hh;
    }

    // ---- Input injection ---------------------------------------------------------------------

    private void keyDown(XKeycode k) {
        Integer c = keyCounts.get(k);
        int n = c == null ? 0 : c;
        keyCounts.put(k, n + 1);
        if (n == 0) xServer.injectKeyPress(k);
    }

    private void keyUp(XKeycode k) {
        Integer c = keyCounts.get(k);
        if (c == null || c <= 0) return;
        keyCounts.put(k, c - 1);
        if (c - 1 == 0) xServer.injectKeyRelease(k);
    }

    private void tap(final XKeycode k, long holdMs) {
        keyDown(k);
        handler.postDelayed(() -> keyUp(k), holdMs);
    }

    private void mouseDown(Pointer.Button b) {
        int i = b == Pointer.Button.BUTTON_LEFT ? 0 : 1;
        mouseCounts[i]++;
        if (mouseCounts[i] == 1) xServer.injectPointerButtonPress(b);
    }

    private void mouseUp(Pointer.Button b) {
        int i = b == Pointer.Button.BUTTON_LEFT ? 0 : 1;
        if (mouseCounts[i] <= 0) return;
        mouseCounts[i]--;
        if (mouseCounts[i] == 0) xServer.injectPointerButtonRelease(b);
    }

    private void releaseAll() {
        handler.removeCallbacks(collapseDock);
        dockExpanded = false;

        for (Map.Entry<XKeycode, Integer> e : keyCounts.entrySet()) {
            if (e.getValue() > 0) xServer.injectKeyRelease(e.getKey());
        }
        keyCounts.clear();

        if (mouseCounts[0] > 0) xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_LEFT);
        if (mouseCounts[1] > 0) xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_RIGHT);
        mouseCounts[0] = mouseCounts[1] = 0;

        for (Btn b : gameButtons) b.pressed = b.latched = false;
        for (Btn b : vehicleButtons) b.pressed = b.latched = false;
        for (Btn b : cutsceneButtons) b.pressed = b.latched = false;
        pointerButtons.clear();

        movePointer = aimPointer = -1;
        moveVx = moveVy = aimVx = aimVy = 0f;
        autoFiring = false;
        java.util.Arrays.fill(moveHeld, false);
    }

    // ---- Touch -------------------------------------------------------------------------------

    private Btn hit(float x, float y) {
        if (dockExpanded) {
            for (Btn b : dockOptions) if (contains(b, x, y)) return b;
        }
        else if (contains(dockMain, x, y, 1.5f)) return dockMain;

        for (Btn b : currentButtons()) if (contains(b, x, y)) return b;
        return null;
    }

    private boolean contains(Btn b, float x, float y) {
        return contains(b, x, y, 1.0f);
    }

    private boolean contains(Btn b, float x, float y, float slop) {
        float hw = b.hw * slop;
        float hh = b.hh * slop;
        if (b.pill) return Math.abs(x - b.cx) <= hw && Math.abs(y - b.cy) <= hh;
        float dx = x - b.cx;
        float dy = y - b.cy;
        return dx * dx + dy * dy <= hw * hw;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int index = e.getActionIndex();
        int pid = e.getPointerId(index);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                float x = e.getX(index);
                float y = e.getY(index);
                Btn b = hit(x, y);
                if (b != null) {
                    press(b, pid);
                    return true;
                }
                if (!consumesFreeTouches()) return action != MotionEvent.ACTION_DOWN;
                if (mode == Mode.GAME) startStick(pid, x, y);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int id = e.getPointerId(i);
                    if (id == movePointer) updateMoveStick(e.getX(i), e.getY(i));
                    else if (id == aimPointer) updateAimStick(e.getX(i), e.getY(i));
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (action == MotionEvent.ACTION_CANCEL) {
                    releaseAll();
                    invalidate();
                    return true;
                }
                release(pid);
                return true;
            }
            default:
                return true;
        }
    }

    private void startStick(int pid, float x, float y) {
        float margin = stickR + 8f * d;
        float bx = Math.max(margin, Math.min(w - margin, x));
        float by = Math.max(margin, Math.min(h - margin, y));

        if (x < w * 0.5f) {
            if (movePointer != -1) return;
            movePointer = pid;
            moveBaseX = bx;
            moveBaseY = by;
            moveVx = moveVy = 0f;
        }
        else {
            if (aimPointer != -1) return;
            aimPointer = pid;
            aimBaseX = bx;
            aimBaseY = by;
            aimVx = aimVy = 0f;
        }
        invalidate();
    }

    private void updateMoveStick(float x, float y) {
        float vx = (x - moveBaseX) / stickR;
        float vy = (y - moveBaseY) / stickR;
        float mag = (float)Math.sqrt(vx * vx + vy * vy);
        if (mag > 1f) {
            vx /= mag;
            vy /= mag;
        }
        moveVx = vx;
        moveVy = vy;

        final float t = 0.38f;
        setHeld(XKeycode.KEY_W, vy < -t);
        setHeld(XKeycode.KEY_S, vy > t);
        setHeld(XKeycode.KEY_A, vx < -t);
        setHeld(XKeycode.KEY_D, vx > t);
        invalidate();
    }

    private final boolean[] moveHeld = new boolean[4];

    private void setHeld(XKeycode k, boolean down) {
        int i;
        switch (k) {
            case KEY_W:
                i = 0;
                break;
            case KEY_S:
                i = 1;
                break;
            case KEY_A:
                i = 2;
                break;
            default:
                i = 3;
                break;
        }
        if (moveHeld[i] == down) return;
        moveHeld[i] = down;
        if (down) keyDown(k);
        else keyUp(k);
    }

    private void releaseMoveKeys() {
        setHeld(XKeycode.KEY_W, false);
        setHeld(XKeycode.KEY_S, false);
        setHeld(XKeycode.KEY_A, false);
        setHeld(XKeycode.KEY_D, false);
    }

    private void updateAimStick(float x, float y) {
        float vx = (x - aimBaseX) / stickR;
        float vy = (y - aimBaseY) / stickR;
        float mag = (float)Math.sqrt(vx * vx + vy * vy);
        if (mag > 1f) {
            vx /= mag;
            vy /= mag;
            mag = 1f;
        }
        aimVx = vx;
        aimVy = vy;

        if (mag > 0.12f) {
            int sw = xServer.screenInfo.width;
            int sh = xServer.screenInfo.height;
            float dirX = vx / mag;
            float dirY = vy / mag;
            float dist = sh * TuxConfig.AIM_RADIUS * (0.35f + 0.65f * mag);
            int px = Math.max(0, Math.min(sw - 1, Math.round(sw * 0.5f + dirX * dist)));
            int py = Math.max(0, Math.min(sh - 1, Math.round(sh * TuxConfig.AIM_CENTER_Y + dirY * dist)));
            xServer.injectPointerMove(px, py);
        }

        if (TuxConfig.AUTO_FIRE) {
            if (!autoFiring && mag > 0.6f) {
                autoFiring = true;
                mouseDown(Pointer.Button.BUTTON_LEFT);
            }
            else if (autoFiring && mag < 0.4f) {
                autoFiring = false;
                mouseUp(Pointer.Button.BUTTON_LEFT);
            }
        }
        invalidate();
    }

    private void press(Btn b, int pid) {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);

        if (b == dockMain) {
            dockExpanded = true;
            handler.removeCallbacks(collapseDock);
            handler.postDelayed(collapseDock, 4000);
            invalidate();
            return;
        }
        for (int i = 0; i < dockOptions.length; i++) {
            if (b == dockOptions[i]) {
                setMode(dockModes[i], true);
                return;
            }
        }

        if (b.kind == K_MODE_GAME) {
            setMode(Mode.GAME, true);
            return;
        }
        if (b.kind == K_MODE_VEHICLE) {
            setMode(Mode.VEHICLE, true);
            return;
        }
        if (b.kind == K_MODE_CUTSCENE) {
            setMode(Mode.CUTSCENE, true);
            return;
        }

        b.pressed = true;
        pointerButtons.put(pid, b);

        switch (b.kind) {
            case K_KEY_HOLD:
                keyDown(b.key);
                break;
            case K_KEY_TOGGLE:
                b.latched = !b.latched;
                if (b.latched) keyDown(b.key);
                else keyUp(b.key);
                break;
            case K_MOUSE_HOLD:
                mouseDown(b.mouse);
                break;
            case K_WEAPON: {
                weaponSlot = weaponSlot % 3 + 1;
                XKeycode k = weaponSlot == 1 ? XKeycode.KEY_1 : (weaponSlot == 2 ? XKeycode.KEY_2 : XKeycode.KEY_3);
                tap(k, 70);
                break;
            }
            case K_GRENADE:
                tap(XKeycode.KEY_4, 70);
                break;
            case K_PAUSE:
                tap(XKeycode.KEY_ESC, 70);
                break;
            case K_SKIP:
                // Пропуск заставок/роликов: Esc, затем Space.
                tap(XKeycode.KEY_ESC, 80);
                handler.postDelayed(() -> tap(XKeycode.KEY_SPACE, 80), 160);
                break;
            default:
                break;
        }
        invalidate();
    }

    private void release(int pid) {
        Btn b = pointerButtons.get(pid);
        if (b != null) {
            pointerButtons.remove(pid);
            b.pressed = false;
            if (b.kind == K_KEY_HOLD) keyUp(b.key);
            else if (b.kind == K_MOUSE_HOLD) mouseUp(b.mouse);
        }
        if (pid == movePointer) {
            movePointer = -1;
            moveVx = moveVy = 0f;
            releaseMoveKeys();
        }
        if (pid == aimPointer) {
            aimPointer = -1;
            aimVx = aimVy = 0f;
            if (autoFiring) {
                autoFiring = false;
                mouseUp(Pointer.Button.BUTTON_LEFT);
            }
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        releaseAll();
        super.onDetachedFromWindow();
    }

    // ---- Drawing -----------------------------------------------------------------------------

    @Override
    protected void onDraw(Canvas c) {
        float baseAlpha = TuxConfig.OVERLAY_ALPHA;

        if (mode == Mode.GAME) {
            drawStick(c, movePointer != -1, moveBaseX, moveBaseY, moveVx, moveVy, 100f * d, h - 100f * d, baseAlpha);
            drawStick(c, aimPointer != -1, aimBaseX, aimBaseY, aimVx, aimVy, w - 100f * d, h - 100f * d, baseAlpha);
        }

        for (Btn b : currentButtons()) drawButton(c, b, baseAlpha);

        drawDock(c);
    }

    private void drawStick(Canvas c, boolean active, float bx, float by, float vx, float vy, float gx, float gy, float alpha) {
        float cx = active ? bx : gx;
        float cy = active ? by : gy;
        line.setStrokeWidth(2f * d);
        line.setColor(Ui.WHITE);
        line.setAlpha((int)(255 * alpha * (active ? 0.9f : 0.3f)));
        back.setColor(Ui.BLACK);
        back.setAlpha((int)(255 * (active ? 0.35f : 0.18f)));
        c.drawCircle(cx, cy, stickR, back);
        c.drawCircle(cx, cy, stickR, line);

        float kx = cx + (active ? vx * stickR : 0f);
        float ky = cy + (active ? vy * stickR : 0f);
        fill.setColor(Ui.WHITE);
        fill.setAlpha((int)(255 * alpha * (active ? 0.95f : 0.28f)));
        c.drawCircle(kx, ky, stickR * 0.4f, fill);
        line.setColor(Ui.BLACK);
        line.setAlpha((int)(255 * (active ? 0.9f : 0.3f)));
        c.drawCircle(kx, ky, stickR * 0.4f, line);
    }

    private void drawButton(Canvas c, Btn b, float alpha) {
        boolean on = b.pressed || b.latched;
        int fg = on ? Ui.BLACK : Ui.WHITE;

        back.setColor(on ? Ui.WHITE : Ui.BLACK);
        back.setAlpha((int)(255 * (on ? 0.95f : 0.55f)));
        line.setStrokeWidth(2f * d);
        line.setColor(Ui.WHITE);
        line.setAlpha((int)(255 * alpha));

        if (b.pill) {
            rect.set(b.cx - b.hw, b.cy - b.hh, b.cx + b.hw, b.cy + b.hh);
            c.drawRoundRect(rect, b.hh, b.hh, back);
            c.drawRoundRect(rect, b.hh, b.hh, line);
        }
        else {
            c.drawCircle(b.cx, b.cy, b.hw, back);
            c.drawCircle(b.cx, b.cy, b.hw, line);
        }

        line.setColor(fg);
        line.setAlpha((int)(255 * (on ? 1f : alpha)));
        fill.setColor(fg);
        fill.setAlpha((int)(255 * (on ? 1f : alpha)));
        Icons.draw(c, b.icon, b.cx, b.cy, b.hh * 0.5f, line, fill);
    }

    private void drawDock(Canvas c) {
        if (dockExpanded) {
            for (int i = 0; i < dockOptions.length; i++) {
                Btn b = dockOptions[i];
                boolean current = dockModes[i] == mode;
                back.setColor(current ? Ui.WHITE : Ui.BLACK);
                back.setAlpha(current ? 250 : 215);
                line.setStrokeWidth(2f * d);
                line.setColor(Ui.WHITE);
                line.setAlpha(255);
                c.drawCircle(b.cx, b.cy, b.hw, back);
                c.drawCircle(b.cx, b.cy, b.hw, line);

                int fg = current ? Ui.BLACK : Ui.WHITE;
                line.setColor(fg);
                fill.setColor(fg);
                fill.setAlpha(255);
                Icons.draw(c, b.icon, b.cx, b.cy, b.hh * 0.5f, line, fill);
            }
            return;
        }

        int icon = Icons.TOUCH;
        switch (mode) {
            case GAME:
                icon = Icons.GAMEPAD;
                break;
            case VEHICLE:
                icon = Icons.CAR;
                break;
            case CUTSCENE:
                icon = Icons.FILM;
                break;
            default:
                break;
        }
        float a = mode == Mode.MENU ? 0.38f : 0.55f;
        back.setColor(Ui.BLACK);
        back.setAlpha((int)(255 * a * 0.8f));
        line.setStrokeWidth(1.5f * d);
        line.setColor(Ui.WHITE);
        line.setAlpha((int)(255 * a));
        c.drawCircle(dockMain.cx, dockMain.cy, dockMain.hw, back);
        c.drawCircle(dockMain.cx, dockMain.cy, dockMain.hw, line);
        line.setColor(Ui.WHITE);
        line.setAlpha((int)(255 * a));
        fill.setColor(Ui.WHITE);
        fill.setAlpha((int)(255 * a));
        Icons.draw(c, icon, dockMain.cx, dockMain.cy, dockMain.hh * 0.5f, line, fill);
    }
}
