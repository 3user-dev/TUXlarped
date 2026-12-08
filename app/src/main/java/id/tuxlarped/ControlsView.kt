package id.tuxlarped

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * Full-screen touch controller drawn over the VNC viewer that shows the game.
 * Foot mode is twin-stick: left stick = WASD, right stick = cursor around the screen centre
 * (Hatred aims with the mouse cursor), optional auto-fire at full deflection.
 * Menu mode maps taps to absolute cursor clicks inside the 16:9 game area.
 */
class ControlsView(
    context: Context,
    private val bridge: InputBridge,
    private val prefs: SharedPreferences,
    private val onCompact: (Boolean) -> Unit
) : View(context) {

    companion object {
        val MODES = listOf("menu", "cutscene", "foot", "vehicle")
        val MODE_NAMES = listOf("MENU", "SCENE", "FOOT", "CAR")

        /** Default bindings. Token = X11 keysym name, or mouse1/mouse2/mouse3/wheelup/wheeldown. */
        val DEFAULT_KEYS: Map<String, String> = linkedMapOf(
            "fire" to "mouse1", "finisher" to "f", "run" to "Shift_L", "crouch" to "c",
            "reload" to "r", "interact" to "e", "weapon" to "q", "grenade" to "g",
            "pause" to "Escape", "skip" to "space", "settings" to "Escape", "tap_back" to "Escape",
            "accelerate" to "w", "brake" to "s", "handbrake" to "space", "exit_vehicle" to "e",
            "move_up" to "w", "move_down" to "s", "move_left" to "a", "move_right" to "d"
        )

        fun keyFor(prefs: SharedPreferences, id: String): String =
            prefs.getString("key_$id", null) ?: DEFAULT_KEYS[id] ?: "space"
    }

    private class Btn(val id: String, val label: String, val fx: Float, val fy: Float, val big: Boolean = false)

    private sealed class Owner
    private class OBtn(val token: String, val id: String) : Owner()
    private class OMove(val ox: Float, val oy: Float, var cx: Float, var cy: Float) : Owner()
    private class OAim(val ox: Float, val oy: Float, var cx: Float, var cy: Float) : Owner()
    private class OTap : Owner()
    private class OUi : Owner()

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private var mode: String = prefs.getString("live_mode", "foot") ?: "foot"
    private var compact = false
    private val owners = HashMap<Int, Owner>()
    private val counts = HashMap<String, Int>()
    private val moveHeld = HashSet<String>()
    private var aimFire = false
    private var lastMove = 0L

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        color = Color.rgb(229, 57, 53)
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val refresher = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 1000)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(refresher)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(refresher)
        releaseAll()
        super.onDetachedFromWindow()
    }

    // ---------- layout ----------

    private fun layoutFor(m: String): List<Btn> = when (m) {
        "foot" -> listOf(
            Btn("fire", "FIRE", 0.92f, 0.66f, true),
            Btn("finisher", "FINISH", 0.80f, 0.86f),
            Btn("grenade", "NADE", 0.92f, 0.89f),
            Btn("weapon", "GUN", 0.68f, 0.90f),
            Btn("interact", "USE", 0.60f, 0.90f),
            Btn("reload", "RELOAD", 0.52f, 0.90f),
            Btn("run", "RUN", 0.44f, 0.90f),
            Btn("crouch", "DUCK", 0.36f, 0.90f),
            Btn("pause", "ESC", 0.95f, 0.22f)
        )
        "vehicle" -> listOf(
            Btn("accelerate", "GAS", 0.92f, 0.66f, true),
            Btn("brake", "BRAKE", 0.78f, 0.84f),
            Btn("handbrake", "HAND", 0.66f, 0.90f),
            Btn("exit_vehicle", "EXIT", 0.52f, 0.90f),
            Btn("pause", "ESC", 0.95f, 0.22f)
        )
        "cutscene" -> listOf(
            Btn("skip", "SKIP", 0.90f, 0.84f, true),
            Btn("settings", "MENU", 0.95f, 0.22f)
        )
        else -> listOf(Btn("tap_back", "BACK", 0.07f, 0.88f))
    }

    private fun shown(id: String) = prefs.getBoolean("show_${mode}_$id", true)
    private fun scale() = prefs.getInt("button_size", 100) / 100f
    private fun alpha() = prefs.getInt("button_opacity", 85) * 255 / 100
    private fun radius(b: Btn) = dp(if (b.big) 44f else 30f) * scale()

    private fun gameRect(): RectF {
        val w = width.toFloat()
        val h = height.toFloat()
        val target = 16f / 9f
        return if (w / h > target) {
            val gw = h * target
            RectF((w - gw) / 2f, 0f, (w + gw) / 2f, h)
        } else {
            val gh = w / target
            RectF(0f, (h - gh) / 2f, w, (h + gh) / 2f)
        }
    }

    /** Index 0 = HIDE chip, 1..4 = mode chips. */
    private fun chipRects(): List<RectF> {
        val h = dp(34f)
        val w = dp(62f)
        val gap = dp(6f)
        val top = dp(6f)
        val list = ArrayList<RectF>()
        list.add(RectF(dp(10f), top, dp(10f) + w, top + h))
        val total = MODES.size * w + (MODES.size - 1) * gap
        var x = (width - total) / 2f
        for (i in MODES.indices) {
            list.add(RectF(x, top, x + w, top + h))
            x += w + gap
        }
        return list
    }

    private fun hitButton(x: Float, y: Float): Btn? {
        for (b in layoutFor(mode)) {
            if (!shown(b.id)) continue
            val cx = b.fx * width
            val cy = b.fy * height
            if (hypot(x - cx, y - cy) <= radius(b) * 1.15f) return b
        }
        return null
    }

    // ---------- input plumbing ----------

    private fun emit(token: String, down: Boolean) {
        when {
            token.startsWith("mouse") -> bridge.button(token.removePrefix("mouse").toIntOrNull() ?: 1, down)
            token == "wheelup" -> if (down) bridge.wheel(true)
            token == "wheeldown" -> if (down) bridge.wheel(false)
            else -> bridge.key(token, down)
        }
    }

    private fun hold(t: String) {
        val n = (counts[t] ?: 0) + 1
        counts[t] = n
        if (n == 1) emit(t, true)
    }

    private fun drop(t: String) {
        val cur = counts[t] ?: return
        if (cur <= 1) {
            counts.remove(t)
            emit(t, false)
        } else {
            counts[t] = cur - 1
        }
    }

    fun releaseAll() {
        for (t in counts.keys.toList()) emit(t, false)
        counts.clear()
        moveHeld.clear()
        aimFire = false
    }

    private fun syncHeld(held: HashSet<String>, want: Set<String>) {
        for (t in held.toList()) {
            if (t !in want) {
                drop(t)
                held.remove(t)
            }
        }
        for (t in want) {
            if (held.add(t)) hold(t)
        }
    }

    private fun moveCursor(x: Float, y: Float, force: Boolean = false) {
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastMove < 12) return
        lastMove = now
        val g = gameRect()
        val fx = ((x - g.left) / g.width()).coerceIn(0f, 1f)
        val fy = ((y - g.top) / g.height()).coerceIn(0f, 1f)
        bridge.moveAbs(fx, fy)
    }

    private fun setMode(m: String) {
        releaseAll()
        owners.clear()
        mode = m
        prefs.edit().putString("live_mode", m).apply()
    }

    private fun setCompact(c: Boolean) {
        if (c) {
            releaseAll()
            owners.clear()
        }
        compact = c
        onCompact(c)
        invalidate()
    }

    private fun moveStickUpdate(o: OMove) {
        val r = dp(70f)
        val dx = (o.cx - o.ox) / r
        val dy = (o.cy - o.oy) / r
        val want = HashSet<String>()
        if (mode == "vehicle") {
            if (dx > 0.3f) want.add(keyFor(prefs, "move_right"))
            else if (dx < -0.3f) want.add(keyFor(prefs, "move_left"))
        } else {
            if (dx > 0.35f) want.add(keyFor(prefs, "move_right"))
            else if (dx < -0.35f) want.add(keyFor(prefs, "move_left"))
            if (dy < -0.35f) want.add(keyFor(prefs, "move_up"))
            else if (dy > 0.35f) want.add(keyFor(prefs, "move_down"))
        }
        syncHeld(moveHeld, want)
    }

    private fun aimUpdate(o: OAim) {
        val r = dp(80f)
        var vx = (o.cx - o.ox) / r
        var vy = (o.cy - o.oy) / r
        val len = hypot(vx, vy)
        if (len > 1f) {
            vx /= len
            vy /= len
        }
        val g = gameRect()
        val ringR = g.height() * 0.30f
        moveCursor(g.centerX() + vx * ringR, g.centerY() + vy * ringR)
        val fire = prefs.getBoolean("aim_autofire", true) && len > 0.9f
        if (fire != aimFire) {
            aimFire = fire
            if (fire) hold("mouse1") else drop("mouse1")
        }
    }

    // ---------- touch ----------

    private fun touchDown(pid: Int, x: Float, y: Float) {
        val chips = chipRects()
        for (i in chips.indices) {
            if (chips[i].contains(x, y)) {
                if (i == 0) setCompact(true) else setMode(MODES[i - 1])
                owners[pid] = OUi()
                return
            }
        }
        val b = hitButton(x, y)
        if (b != null) {
            val token = keyFor(prefs, b.id)
            owners[pid] = OBtn(token, b.id)
            hold(token)
            return
        }
        when (mode) {
            "foot" -> {
                if (x < width * 0.45f) {
                    if (shown("move") && owners.values.none { it is OMove }) owners[pid] = OMove(x, y, x, y)
                } else if (shown("aim") && owners.values.none { it is OAim }) {
                    val o = OAim(x, y, x, y)
                    owners[pid] = o
                    aimUpdate(o)
                }
            }
            "vehicle" -> {
                if (x < width * 0.5f && shown("steer") && owners.values.none { it is OMove }) {
                    owners[pid] = OMove(x, y, x, y)
                }
            }
            "menu" -> {
                if (shown("tap_select") && gameRect().contains(x, y)) {
                    moveCursor(x, y, true)
                    hold("mouse1")
                    owners[pid] = OTap()
                }
            }
        }
    }

    private fun touchMove(pid: Int, x: Float, y: Float) {
        val o = owners[pid]
        if (o is OMove) {
            o.cx = x
            o.cy = y
            moveStickUpdate(o)
        } else if (o is OAim) {
            o.cx = x
            o.cy = y
            aimUpdate(o)
        } else if (o is OTap) {
            moveCursor(x, y)
        }
    }

    private fun touchUp(pid: Int) {
        val o = owners.remove(pid)
        if (o is OBtn) {
            drop(o.token)
        } else if (o is OMove) {
            syncHeld(moveHeld, emptySet())
        } else if (o is OAim) {
            if (aimFire) {
                aimFire = false
                drop("mouse1")
            }
        } else if (o is OTap) {
            drop("mouse1")
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (compact) {
            if (e.actionMasked == MotionEvent.ACTION_UP) setCompact(false)
            return true
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                touchDown(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) touchMove(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> touchUp(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_CANCEL -> {
                for (id in owners.keys.toList()) touchUp(id)
                releaseAll()
            }
        }
        invalidate()
        return true
    }

    // ---------- drawing ----------

    private fun drawChip(c: Canvas, r: RectF, label: String, active: Boolean) {
        fill.color = if (active) Color.rgb(229, 57, 53) else Color.rgb(25, 25, 25)
        fill.alpha = 200
        c.drawRoundRect(r, dp(9f), dp(9f), fill)
        txt.alpha = 255
        txt.textSize = dp(11f)
        c.drawText(label, r.centerX(), r.centerY() - (txt.descent() + txt.ascent()) / 2f, txt)
    }

    private fun drawCircle(c: Canvas, cx: Float, cy: Float, r: Float, label: String, pressed: Boolean, a: Int) {
        fill.color = if (pressed) Color.rgb(229, 57, 53) else Color.rgb(18, 18, 18)
        fill.alpha = if (pressed) a else a * 6 / 10
        c.drawCircle(cx, cy, r, fill)
        ring.alpha = a
        c.drawCircle(cx, cy, r, ring)
        txt.alpha = a
        txt.textSize = r * 0.40f
        c.drawText(label, cx, cy - (txt.descent() + txt.ascent()) / 2f, txt)
    }

    private fun drawStick(c: Canvas, ox: Float, oy: Float, cx: Float, cy: Float, base: Float, a: Int) {
        ring.alpha = a
        fill.color = Color.rgb(18, 18, 18)
        fill.alpha = a / 3
        c.drawCircle(ox, oy, base, fill)
        c.drawCircle(ox, oy, base, ring)
        var dx = cx - ox
        var dy = cy - oy
        val len = hypot(dx, dy)
        if (len > base) {
            dx = dx / len * base
            dy = dy / len * base
        }
        fill.color = Color.rgb(229, 57, 53)
        fill.alpha = a
        c.drawCircle(ox + dx, oy + dy, dp(26f), fill)
    }

    private fun drawHint(c: Canvas, cx: Float, cy: Float, label: String) {
        ring.alpha = 60
        c.drawCircle(cx, cy, dp(70f), ring)
        txt.alpha = 90
        txt.textSize = dp(12f)
        c.drawText(label, cx, cy - (txt.descent() + txt.ascent()) / 2f, txt)
    }

    override fun onDraw(c: Canvas) {
        if (compact) {
            drawChip(c, RectF(0f, 0f, width.toFloat(), height.toFloat()), "SHOW", false)
            return
        }
        val a = alpha()
        val chips = chipRects()
        for (i in chips.indices) {
            val label = if (i == 0) "HIDE" else MODE_NAMES[i - 1]
            drawChip(c, chips[i], label, i > 0 && MODES[i - 1] == mode)
        }
        txt.alpha = 200
        txt.textSize = dp(10f)
        txt.textAlign = Paint.Align.LEFT
        c.drawText(if (bridge.connected) "INPUT BRIDGE: OK" else "INPUT BRIDGE: OFFLINE", dp(12f), dp(58f), txt)
        txt.textAlign = Paint.Align.CENTER

        if (mode == "menu") {
            val g = gameRect()
            ring.alpha = 70
            c.drawRect(g, ring)
        }
        if ((mode == "foot" || mode == "vehicle") && owners.values.none { it is OMove } && shown(if (mode == "foot") "move" else "steer")) {
            drawHint(c, width * 0.16f, height * 0.62f, if (mode == "foot") "MOVE" else "STEER")
        }
        if (mode == "foot" && owners.values.none { it is OAim } && shown("aim")) {
            drawHint(c, width * 0.68f, height * 0.52f, "AIM")
        }
        val pressedIds = HashSet<String>()
        for (o in owners.values) if (o is OBtn) pressedIds.add(o.id)
        for (b in layoutFor(mode)) {
            if (!shown(b.id)) continue
            drawCircle(c, b.fx * width, b.fy * height, radius(b), b.label, b.id in pressedIds, a)
        }
        for (o in owners.values) {
            if (o is OMove) drawStick(c, o.ox, o.oy, o.cx, o.cy, dp(70f), a)
            else if (o is OAim) drawStick(c, o.ox, o.oy, o.cx, o.cy, dp(80f), a)
        }
    }
}
