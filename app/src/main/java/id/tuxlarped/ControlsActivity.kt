package id.tuxlarped

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class ControlsActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("tuxlarped_controls", MODE_PRIVATE) }
    private val red = Color.rgb(229, 57, 53)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 155, 155)
    private lateinit var controls: LinearLayout
    private var mode = "foot"

    private data class Item(val id: String, val title: String, val hint: String)
    private val profiles = linkedMapOf(
        "menu" to listOf(
            Item("tap_select", "TOUCH TO SELECT", "Tap menu items directly; no mouse cursor."),
            Item("tap_back", "BACK / CANCEL", "Touch-based back action.")
        ),
        "cutscene" to listOf(
            Item("skip", "SKIP", "Shown only when skipping is allowed."),
            Item("settings", "SETTINGS", "Open game settings.")
        ),
        "foot" to listOf(
            Item("move", "MOVE STICK", "Walk and move."),
            Item("aim", "AIM STICK", "Aim and look."),
            Item("fire", "FIRE", "Shoot."),
            Item("finisher", "FINISHER", "Melee finisher."),
            Item("run", "RUN", "Sprint."),
            Item("crouch", "CROUCH", "Crouch."),
            Item("reload", "RELOAD", "Reload weapon."),
            Item("interact", "INTERACT", "Use / enter / exit."),
            Item("weapon", "WEAPON", "Change weapon."),
            Item("grenade", "GRENADE", "Select / throw grenade."),
            Item("pause", "PAUSE", "Open pause menu.")
        ),
        "vehicle" to listOf(
            Item("steer", "STEERING", "Turn left and right."),
            Item("accelerate", "ACCELERATE", "Drive forward."),
            Item("brake", "BRAKE / REVERSE", "Slow down or reverse."),
            Item("handbrake", "HANDBRAKE", "Handbrake."),
            Item("exit_vehicle", "EXIT VEHICLE", "Leave the vehicle.")
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(8, 8, 8)) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(28))
        }
        scroll.addView(page); setContentView(scroll)

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(button("‹ BACK", false) { finish() }, LinearLayout.LayoutParams(dp(100), dp(46)))
        val title = text("CONTROL EDITOR", 17, white, true).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(header); page.addView(space(18))

        val auto = Switch(this).apply {
            text = "AUTOMATIC CONTEXT LAYOUT"; textSize = 13f; setTextColor(white)
            isChecked = prefs.getBoolean("auto_context", true)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("auto_context", checked).apply() }
        }
        page.addView(auto); page.addView(space(5))
        page.addView(text("The game-state detector will choose the matching profile. Select a profile below to edit it.", 11, muted, false))
        page.addView(space(18)); page.addView(text("LAYOUT PROFILES", 10, muted, true))
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val modeKeys = listOf("menu", "cutscene", "foot", "vehicle")
        val modeNames = listOf("MENU", "SCENE", "ON FOOT", "CAR")
        modeKeys.forEachIndexed { index, key ->
            val tab = button(modeNames[index], mode == key) { mode = key; refreshControls(tabs) }
            val lp = LinearLayout.LayoutParams(0, dp(44), 1f)
            lp.setMargins(dp(2), 0, dp(2), 0)
            tabs.addView(tab, lp)
        }
        page.addView(tabs); page.addView(space(12))
        controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(Color.rgb(21, 21, 21), 12)
        }
        page.addView(controls); page.addView(space(18))
        page.addView(text("GLOBAL TOUCH SETTINGS", 10, muted, true)); page.addView(space(8))
        slider(page, "BUTTON SIZE", "button_size", 60, 140, 100)
        slider(page, "OPACITY", "button_opacity", 35, 100, 85)
        val autofire = Switch(this).apply {
            text = "AIM STICK AUTO-FIRE"; textSize = 13f; setTextColor(white)
            isChecked = prefs.getBoolean("aim_autofire", true)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("aim_autofire", checked).apply() }
        }
        page.addView(autofire); page.addView(space(4))
        page.addView(text("Hold the aim stick at full deflection to shoot, like a twin-stick shooter.", 10, muted, false))
        page.addView(space(14))
        page.addView(button("RESET CONTROL LAYOUT", false) {
            prefs.edit().clear().apply(); mode = "foot"; render()
        })
        page.addView(space(14))
        page.addView(text("Live overlay: use the mode chips at the top of the overlay (MENU / SCENE / FOOT / CAR). Automatic game-state detection comes later.", 10, muted, false))
        refreshControls(tabs)
    }

    private fun refreshControls(tabs: LinearLayout) {
        for (i in 0 until tabs.childCount) {
            val key = listOf("menu", "cutscene", "foot", "vehicle")[i]
            tabs.getChildAt(i).background = rounded(if (key == mode) red else Color.rgb(40, 40, 40), 9)
        }
        controls.removeAllViews()
        val title = when (mode) {
            "menu" -> "MENU — TOUCH ONLY"
            "cutscene" -> "CUTSCENE — SKIP / SETTINGS"
            "vehicle" -> "VEHICLE — DRIVING"
            else -> "ON FOOT — COMBAT"
        }
        controls.addView(text(title, 12, white, true)); controls.addView(space(8))
        profiles[mode].orEmpty().forEach { item ->
            val check = CheckBox(this).apply {
                text = item.title; textSize = 13f; setTextColor(white)
                isChecked = prefs.getBoolean("show_${mode}_${item.id}", true)
                setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("show_${mode}_${item.id}", checked).apply() }
            }
            controls.addView(check)
            controls.addView(text(item.hint, 10, muted, false).apply { setPadding(dp(32), 0, 0, dp(6)) })
            if (ControlsView.DEFAULT_KEYS.containsKey(item.id)) {
                val current = ControlsView.keyFor(prefs, item.id)
                controls.addView(button("KEY: $current  (TAP TO CHANGE)", false) { chooseKey(item.id, item.title) }
                    .apply { layoutParams = LinearLayout.LayoutParams(-1, dp(40)) })
                controls.addView(space(6))
            }
        }
    }

    private val keyChoices = listOf(
        "mouse1", "mouse2", "mouse3", "wheelup", "wheeldown",
        "space", "Shift_L", "Control_L", "Alt_L", "Tab", "Escape", "Return", "BackSpace",
        "q", "w", "e", "r", "t", "f", "g", "h", "c", "v", "x", "z", "b", "m", "n",
        "1", "2", "3", "4", "5", "F1", "F2", "F3", "F4"
    )

    private fun chooseKey(id: String, title: String) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(keyChoices.toTypedArray()) { _, which ->
                prefs.edit().putString("key_$id", keyChoices[which]).apply()
                render()
            }
            .setNeutralButton("DEFAULT") { _, _ ->
                prefs.edit().remove("key_$id").apply()
                render()
            }
            .setNegativeButton("CANCEL", null).show()
    }

    private fun slider(parent: LinearLayout, title: String, key: String, min: Int, max: Int, default: Int) {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        line.addView(text(title, 11, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        val value = text("", 11, red, true); line.addView(value); parent.addView(line)
        val seek = SeekBar(this).apply {
            this.max = max - min
            progress = (prefs.getInt(key, default) - min).coerceIn(0, this.max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = min + p; value.text = "$v%"
                    if (fromUser) prefs.edit().putInt(key, v).apply()
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }
        value.text = "${min + seek.progress}%"; parent.addView(seek); parent.addView(space(10))
    }

    private fun button(s: String, active: Boolean, action: () -> Unit) = Button(this).apply {
        text = s; textSize = 10f; isAllCaps = true; setTextColor(white)
        background = rounded(if (active) red else Color.rgb(40, 40, 40), 9)
        setOnClickListener { action() }
    }
    private fun text(s: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = s; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
