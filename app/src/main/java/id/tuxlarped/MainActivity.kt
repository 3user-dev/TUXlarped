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
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {
    companion object {
        private var askedThisProcess = false
        private const val REQ_STORAGE = 703
        private const val SDCARD = "/storage/emulated/0"
    }

    private val prefs by lazy { getSharedPreferences("tuxlarped", MODE_PRIVATE) }
    private var gamePath: String? = null
    private lateinit var gameLabel: TextView
    private lateinit var runtimeLabel: TextView
    private lateinit var runtimeDetail: TextView
    private lateinit var progress: ProgressBar
    private lateinit var installButton: Button
    private val red = Color.rgb(229, 57, 53)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 155, 155)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gamePath = prefs.getString("hatred_path", null)
        render()
    }

    override fun onResume() {
        super.onResume()
        RuntimeManager.listener = { refreshStatus() }
        refreshStatus()
        if (!RuntimeManager.isInstalled(this) && !RuntimeManager.running && !askedThisProcess) {
            askedThisProcess = true
            AlertDialog.Builder(this).setTitle("First launch")
                .setMessage("TUXlarped needs to download its runtime (Box64, Wine, DXVK, Vulkan driver, about 1-2 GB). Use Wi-Fi if you can. Download now?")
                .setPositiveButton("DOWNLOAD") { _, _ -> RuntimeManager.install(this) }
                .setNegativeButton("LATER", null).show()
        }
    }

    override fun onPause() {
        RuntimeManager.listener = null
        super.onPause()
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
        brand.addView(txt("ANDROID / M010", 10, red, true))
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
        runtimeDetail = txt("", 11, muted, false)
        runtime.addView(runtimeDetail)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        runtime.addView(progress, LinearLayout.LayoutParams(-1, dp(14)))
        runtime.addView(space(8))
        installButton = btn("DOWNLOAD RUNTIME", true) { RuntimeManager.install(this) }
        runtime.addView(installButton)
        runtime.addView(space(8))
        runtime.addView(btn("RUNTIME SELF-TEST", false) { selfTest() })
        runtime.addView(space(8))
        runtime.addView(btn("EXEC DIAGNOSTICS", false) { execDiag() })
        page.addView(runtime)
        page.addView(space(14))

        val game = card()
        game.addView(txt("GAME EXECUTABLE", 10, muted, true))
        gameLabel = txt("", 13, white, false)
        game.addView(gameLabel)
        game.addView(space(10))
        game.addView(btn("SELECT HATRED.EXE", false) { pickGame() })
        page.addView(game)
        page.addView(space(20))
        page.addView(btn("START HATRED", true) { startHatred() })
        page.addView(space(10))
        page.addView(btn("TOUCH CONTROL EDITOR", false) {
            startActivity(Intent(this, ControlsActivity::class.java))
        })
        page.addView(space(18))
        page.addView(txt("TERMUX MODE (TEMPORARY)", 10, muted, true))
        page.addView(space(6))
        page.addView(btn("START LIVE CONTROLS", false) { startLiveControls() })
        page.addView(space(10))
        page.addView(btn("STOP LIVE CONTROLS", false) {
            stopService(Intent(this, OverlayService::class.java))
        })
        page.addView(space(28))
        page.addView(txt("HATRED ONLY  •  TUXLARPED", 10, muted, true))
        page.addView(space(5))
        page.addView(txt("M010: runtime installs itself on first launch and runs inside the app. The in-app game screen is the next milestone.", 10, muted, false))
        refreshStatus()
    }

    private fun refreshStatus() {
        if (!::runtimeLabel.isInitialized) return
        val installed = RuntimeManager.isInstalled(this)
        val running = RuntimeManager.running
        when {
            running -> {
                runtimeLabel.text = "INSTALLING..."
                runtimeLabel.setTextColor(Color.rgb(255, 190, 70))
                runtimeDetail.text = RuntimeManager.statusText
                progress.visibility = View.VISIBLE
                progress.progress = RuntimeManager.percent
            }
            installed -> {
                runtimeLabel.text = "RUNTIME READY"
                runtimeLabel.setTextColor(Color.rgb(102, 204, 102))
                runtimeDetail.text = "Box64  /  Wine  /  DXVK  /  Turnip Vulkan"
                progress.visibility = View.GONE
            }
            else -> {
                runtimeLabel.text = "RUNTIME NOT INSTALLED"
                runtimeLabel.setTextColor(red)
                runtimeDetail.text = RuntimeManager.statusText.ifBlank { "Press DOWNLOAD RUNTIME (about 1-2 GB)." }
                progress.visibility = View.GONE
            }
        }
        installButton.visibility = if (installed || running) View.GONE else View.VISIBLE
        gameLabel.text = if (gamePath.isNullOrBlank()) "No Hatred executable selected" else gamePath
    }

    // ---------- game picker (plain file browser, no other apps needed) ----------

    private fun pickGame() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), REQ_STORAGE)
            return
        }
        val saved = File(prefs.getString("browse_dir", SDCARD) ?: SDCARD)
        browse(if (saved.isDirectory) saved else File(SDCARD))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_STORAGE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) pickGame()
            else Toast.makeText(this, "Storage permission is needed to find the game files.", Toast.LENGTH_LONG).show()
        }
    }

    private fun browse(dir: File) {
        prefs.edit().putString("browse_dir", dir.path).apply()
        val list = (dir.listFiles() ?: emptyArray<File>())
            .filter { it.isDirectory || it.name.endsWith(".exe", ignoreCase = true) }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
        val names = ArrayList<String>()
        val targets = ArrayList<File>()
        val parent = dir.parentFile
        if (parent != null && dir.path != SDCARD) {
            names.add(".. (up)")
            targets.add(parent)
        }
        for (f in list) {
            names.add(if (f.isDirectory) f.name + "/" else f.name)
            targets.add(f)
        }
        AlertDialog.Builder(this).setTitle(dir.path)
            .setItems(names.toTypedArray()) { _, i ->
                val f = targets[i]
                if (f.isDirectory) {
                    browse(f)
                } else {
                    gamePath = f.path
                    prefs.edit().putString("hatred_path", f.path).apply()
                    refreshStatus()
                }
            }
            .setNegativeButton("CANCEL", null).show()
    }

    // ---------- runtime actions ----------

    private fun selfTest() {
        if (!RuntimeManager.isInstalled(this)) {
            Toast.makeText(this, "Download the runtime first.", Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, "Running self-test, this can take a minute...", Toast.LENGTH_LONG).show()
        val app = applicationContext
        Thread {
            val prefixInfo = try { RuntimeManager.preparePrefix(app) } catch (e: Exception) { "Prefix error: ${e.message}" }
            var (code, out) = RuntimeManager.runWine(app, listOf("--version"), 90)
            if (code != 0) {
                val (c2, o2) = RuntimeManager.runWine(app, listOf("--version"), 90, mapOf("BOX64_LOG" to "1"))
                val keep = Regex("error|cannot|not found|failed|sig|dlopen|wine|unwind|missing", RegexOption.IGNORE_CASE)
                val filtered = o2.lines().filter { keep.containsMatchIn(it) && !it.contains("Using native") && !it.contains("Using emulated") }
                code = c2
                out = out + "\n\n--- Box64 log (filtered) ---\n" + filtered.takeLast(25).joinToString("\n")
            }
            val text = "Exit code: $code\n\n$out\n\n$prefixInfo"
            runOnUiThread {
                AlertDialog.Builder(this).setTitle(if (code == 0 && out.contains("wine")) "SELF-TEST PASSED" else "SELF-TEST RESULT")
                    .setMessage(text.takeLast(3000)).setPositiveButton("OK", null).show()
            }
        }.start()
    }

    private fun execDiag() {
        if (!RuntimeManager.isInstalled(this)) {
            Toast.makeText(this, "Download the runtime first.", Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, "Running diagnostics...", Toast.LENGTH_SHORT).show()
        val app = applicationContext
        Thread {
            val text = try { RuntimeManager.execDiagnostics(app) } catch (e: Exception) { "Diagnostics error: ${e.message}" }
            runOnUiThread {
                AlertDialog.Builder(this).setTitle("EXEC DIAGNOSTICS")
                    .setMessage(text.takeLast(3500)).setPositiveButton("OK", null).show()
            }
        }.start()
    }

    private fun startHatred() {
        if (!RuntimeManager.isInstalled(this)) {
            AlertDialog.Builder(this).setTitle("Runtime not installed")
                .setMessage("The runtime downloads on first launch. Press DOWNLOAD RUNTIME and wait until it says RUNTIME READY.")
                .setPositiveButton("OK", null).show()
            return
        }
        if (gamePath.isNullOrBlank()) {
            AlertDialog.Builder(this).setTitle("Hatred executable required")
                .setMessage("Select your legally obtained Hatred executable first (Hatred-Win64-Shipping.exe).")
                .setPositiveButton("SELECT") { _, _ -> pickGame() }.setNegativeButton("CANCEL", null).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Almost there")
            .setMessage("Runtime and game are ready. The in-app game screen (own display server) is the next milestone, so the game cannot be shown inside the launcher yet.")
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
