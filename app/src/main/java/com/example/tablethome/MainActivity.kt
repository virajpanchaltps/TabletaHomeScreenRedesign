package com.example.tablethome

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val ink = Color.rgb(24, 35, 48)
    private val muted = Color.rgb(65, 78, 91)
    private val prefs by lazy { getSharedPreferences("tablet_home", MODE_PRIVATE) }
    private val allowed = listOf(
        "Gmail", "Google", "YouTube", "WhatsApp", "ChatGPT", "Spotify", "Gemini",
        "Contacts", "Galaxy Store", "My Files", "Phone", "Messages", "Camera",
        "Gallery", "Calendar", "Clock", "Settings", "Samsung Notes",
        "Device Care", "Authenticator"
    )
    private val dockNames = listOf("Gmail", "Google", "YouTube", "WhatsApp", "Spotify")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        immersive()
        buildHome()
    }

    override fun onResume() {
        super.onResume()
        immersive()
    }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    private fun rounded(color: Int, radius: Float, stroke: Int = 0) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
            if (stroke != 0) setStroke(1, stroke)
        }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
        }

    private fun buildHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 18, 24, 16)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF28485D.toInt(), 0xFF638B9B.toInt(), 0xFFD1BFA9.toInt())
            )
        }

        // Keep the selected scenic image as the full-screen background.
        prefs.getString("wallpaper", null)?.let { saved ->
            try {
                contentResolver.openInputStream(Uri.parse(saved))?.use { stream ->
                    android.graphics.drawable.Drawable.createFromStream(stream, null)?.let {
                        root.background = it
                    }
                }
            } catch (_: Exception) { }
        }

        val apps = findAllowedApps()

        // Compact search bar and settings control; no greeting header.
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val search = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 0, 18, 0)
            background = rounded(0xDDF8FAFC.toInt(), 30f, 0x66FFFFFF)
            setOnClickListener { openSearch() }
            addView(text("⌕", 27f, ink, true))
            addView(text("   Search the web", 16f, ink).apply { alpha = 0.88f },
                LinearLayout.LayoutParams(0, 54, 1f))
            addView(text("Google", 13f, ink, true))
        }
        top.addView(search, LinearLayout.LayoutParams(0, 54, 1f))
        val settings = TextView(this).apply {
            text = "  ⚙  "
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = rounded(0x55FFFFFF, 28f, 0x66FFFFFF)
            setOnClickListener { showCustomize() }
        }
        top.addView(settings, LinearLayout.LayoutParams(58, 54).apply { leftMargin = 12 })
        root.addView(top)

        // Small translucent shortcut cards instead of oversized empty panels.
        val cards = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 14, 0, 8)
        }
        cards.addView(infoCard("WEATHER", "Open weather", "☼") {
            launchByNames(listOf("Weather"))
        }, LinearLayout.LayoutParams(0, 82, 1f).apply { rightMargin = 7 })
        val date = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
        val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        cards.addView(infoCard(date.uppercase(Locale.getDefault()), time, "◷") {
            launchByNames(listOf("Clock"))
        }, LinearLayout.LayoutParams(0, 82, 1f).apply { leftMargin = 7 })
        root.addView(cards)

        val gridScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 4, 0, 4)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val grid = GridLayout(this).apply {
            columnCount = 7
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
            setPadding(0, 8, 0, 8)
        }
        apps.forEach { app ->
            grid.addView(appTile(app.first, app.second, app.third),
                GridLayout.LayoutParams().apply {
                    width = 0
                    height = 100
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(3, 5, 3, 5)
                })
        }
        gridScroll.addView(grid)
        root.addView(gridScroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        // Floating, frosted dock.
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(0xDDF7F9FC.toInt(), 34f, 0x88FFFFFF.toInt())
            elevation = 12f
            setPadding(13, 7, 13, 7)
        }
        dockNames.forEach { name ->
            val app = apps.firstOrNull { it.first.contains(name, true) }
            if (app != null) {
                val holder = FrameLayout(this).apply {
                    setOnClickListener { launch(app.third) }
                    addView(ImageView(this@MainActivity).apply {
                        setImageDrawable(app.second)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }, FrameLayout.LayoutParams(46, 46, Gravity.CENTER))
                }
                dock.addView(holder, LinearLayout.LayoutParams(56, 50).apply {
                    leftMargin = 3
                    rightMargin = 3
                })
            }
        }
        root.addView(dock, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, 58
        ).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = 7 })
        setContentView(root)
    }

    private fun infoCard(title: String, subtitle: String, symbol: String, action: () -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 8, 12, 8)
            background = rounded(0xCCF5F8FA.toInt(), 22f, 0x66FFFFFF)
            elevation = 3f
            setOnClickListener { action() }
            addView(text(symbol, 27f, ink, true))
            val copy = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 0, 0, 0)
                addView(text(title, 11f, muted, true))
                addView(text(subtitle, 17f, ink, true))
            }
            addView(copy, LinearLayout.LayoutParams(0, -1, 1f))
            addView(text("›", 24f, muted))
        }

    private fun findAllowedApps(): List<Triple<String, Drawable, Intent>> {
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val results = try { pm.queryIntentActivities(query, PackageManager.MATCH_ALL) }
                     catch (_: Exception) { emptyList() }
        val output = mutableListOf<Triple<String, Drawable, Intent>>()
        for (wanted in allowed) {
            val info = results.firstOrNull {
                it.loadLabel(pm).toString().equals(wanted, true) ||
                it.loadLabel(pm).toString().contains(wanted, true)
            } ?: continue
            val launch = pm.getLaunchIntentForPackage(info.activityInfo.packageName) ?: continue
            output.add(Triple(info.loadLabel(pm).toString(), info.loadIcon(pm), launch))
        }
        return output.distinctBy { it.first.lowercase() }
    }

    private fun appTile(name: String, icon: Drawable, intent: Intent): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(3, 5, 3, 5)
            setOnClickListener { launch(intent) }
            addView(FrameLayout(this@MainActivity).apply {
                background = rounded(0x33FFFFFF, 19f, 0x22FFFFFF)
                addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(50, 50, Gravity.CENTER))
            }, LinearLayout.LayoutParams(62, 62))
            addView(text(name, 11f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                setShadowLayer(3f, 0f, 1f, 0x99000000.toInt())
            }, LinearLayout.LayoutParams(-1, 25))
        }

    private fun launch(intent: Intent) {
        try { startActivity(intent) }
        catch (_: Exception) {
            Toast.makeText(this, "This app could not be opened", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSearch() {
        try { startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", "")) }
        catch (_: Exception) { launchByNames(listOf("Google", "Chrome")) }
    }

    private fun launchByNames(names: List<String>) {
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val info = try {
            pm.queryIntentActivities(query, PackageManager.MATCH_ALL).firstOrNull {
                names.any { wanted -> it.loadLabel(pm).toString().contains(wanted, true) }
            }
        } catch (_: Exception) { null }
        val intent = info?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (intent != null) launch(intent)
        else Toast.makeText(this, "No matching app found", Toast.LENGTH_SHORT).show()
    }

    private fun showCustomize() {
        val options = arrayOf("Choose scenic wallpaper", "Open Android Home settings", "Cancel")
        android.app.AlertDialog.Builder(this)
            .setTitle("Home screen")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> chooseWallpaper()
                    1 -> try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                         catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
            }.show()
    }

    private fun chooseWallpaper() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, 41) }
        catch (_: Exception) {
            Toast.makeText(this, "Could not open image picker", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated by Android, retained for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("wallpaper", uri.toString()).apply()
                buildHome()
            } catch (_: Exception) {
                Toast.makeText(this, "Could not save that wallpaper", Toast.LENGTH_SHORT).show()
            }
        }
    }
}