package id.tuxlarped

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("tuxlarped", MODE_PRIVATE) }
    private var gameUri: String? = null
    private lateinit var gameLabel: TextView
    private lateinit var runtimeLabel: TextView
    private val red = Color.rgb(229, 57, 53)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 155, 155)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gameUri = prefs.getString("hatred_uri", null)
        render()
    }

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(8, 8, 8)); isFillViewport = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(28))
        }
        scroll.addView(page)
        setContentView(scroll)

        val brand = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        brand.addView(txt("TUXLARPED", 19, white, true), LinearLayout.LayoutParams(0, -2, 1f))
        brand.addView(txt("ANDROID / M009", 10, red, true))
        page.addView(brand)
        page.addView(space(34))
        page.addView(txt("ONE GAME. NO DISTRACTIONS.", 12, muted, true))
        page.addView(space(8))
        page.addView(txt("HATRED", 44, white, true))
        page.addView(txt("SINGLE-GAME ANDROID LAUNCHER", 10, muted, true))
        page.addView(space(24))

        val runtime = card()
        runtime.addView(txt("RUNTIME STATUS", 10, muted, true))
        runtimeLabel = txt("", 17, red, true)
        runtime.addView(runtimeLabel)
        runtime.addView(space(6))
        runtime.addView(txt("Box64  /  Wine  /  DXVK  /  Vulkan bridge", 11, muted, false))
        page.addView(runtime)
        page.addView(space(14))

        val game = card()
        game.addView(txt("GAME EXECUTABLE", 10, muted, true))
        gameLabel = txt("", 13, white, false)
        game.addView(gameLabel)
        game.addView(space(10))
        game.addView(btn("SELECT HATRED.EXE", false) { chooseGame() })
        page.addView(game)
        page.addView(space(20))
        page.addView(btn("START HATRED", true) { startHatred() })
        page.addView(space(10))
        page.addView(btn("TOUCH CONTROL EDITOR", false) {
            startActivity(Intent(this, ControlsActivity::class.java))
        })
        page.addView(space(10))
        page.addView(btn("START LIVE CONTROLS", true) { startLiveControls() })
        page.addView(space(10))
        page.addView(btn("STOP LIVE CONTROLS", false) {
            stopService(Intent(this, OverlayService::class.java))
        })
        page.addView(space(28))
        page.addView(txt("HATRED ONLY  •  TUXLARPED", 10, muted, true))
        page.addView(space(5))
        page.addView(txt("M009: live touch controls work with the Termux runtime (VNC + input bridge). In-app runtime launch is not wired yet.", 10, muted, false))
        refreshStatus()
    }

    private fun refreshStatus() {
        val root = File(filesDir, "tux-runtime")
        val required = listOf(File(root, "manifest.json"), File(root, "bin/box64"), File(root, "wine/bin/wine"))
        val ready = required.all { it.exists() }
        runtimeLabel.text = if (ready) "FILES DETECTED — BRIDGE PENDING" else "RUNTIME NOT INSTALLED"
        runtimeLabel.setTextColor(if (ready) Color.rgb(255, 190, 70) else red)
        gameLabel.text = if (gameUri.isNullOrBlank()) "No Hatred executable selected"
            else Uri.parse(gameUri).lastPathSegment ?: "Hatred executable selected"
    }

    private fun chooseGame() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, 701)
    }

    @Deprecated("Kept dependency-free for the first launcher milestone")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 701 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: SecurityException) {}
            gameUri = uri.toString()
            prefs.edit().putString("hatred_uri", gameUri).apply()
            refreshStatus()
        }
    }

    private fun startHatred() {
        if (gameUri.isNullOrBlank()) {
            AlertDialog.Builder(this).setTitle("Hatred executable required")
                .setMessage("Select your legally obtained Hatred executable first.")
                .setPositiveButton("SELECT") { _, _ -> chooseGame() }.setNegativeButton("CANCEL", null).show()
            return
        }
        val root = File(filesDir, "tux-runtime")
        val needed = listOf(File(root, "manifest.json"), File(root, "bin/box64"), File(root, "wine/bin/wine"))
        val message = if (needed.any { !it.exists() })
            "The launcher is installed, but the Box64/Wine runtime has not been imported into app-private storage."
        else "Runtime files were detected. The Android-to-Box64/Wine launch bridge is not part of M008 yet."
        AlertDialog.Builder(this).setTitle("Runtime not ready").setMessage(message)
            .setPositiveButton("OK", null).show()
    }

    private fun startLiveControls() {
        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this).setTitle("Permission needed")
                .setMessage("Allow 'Display over other apps' for TUXlarped, then press START LIVE CONTROLS again.")
                .setPositiveButton("OPEN SETTINGS") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("CANCEL", null).show()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 702)
        }
        startService(Intent(this, OverlayService::class.java))
        Toast.makeText(this, "Controls started. Open your VNC viewer.", Toast.LENGTH_LONG).show()
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(16), dp(17), dp(16))
        background = rounded(Color.rgb(21, 21, 21), 14)
    }
    private fun txt(s: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = s; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun btn(s: String, primary: Boolean, action: () -> Unit) = Button(this).apply {
        text = s; textSize = 12f; isAllCaps = true; setTextColor(white)
        background = rounded(if (primary) red else Color.rgb(40, 40, 40), 10)
        minHeight = dp(50); setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(-1, dp(52))
        setOnClickListener { action() }
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
