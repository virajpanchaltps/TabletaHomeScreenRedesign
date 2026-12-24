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

class MainActivity : Activity() {
    private val ink = Color.rgb(39, 54, 58)
    private val muted = Color.rgb(83, 101, 104)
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

    private fun immersive() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    private fun bg(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun buildHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(26, 18, 26, 16)
            background = bg(0xFF657D7B.toInt(), 0f)
        }
        val savedWallpaper = prefs.getString("wallpaper", null)
        if (savedWallpaper != null) {
            try {
                val uri = Uri.parse(savedWallpaper)
                contentResolver.openInputStream(uri)?.use { stream ->
                    val drawable = android.graphics.drawable.Drawable.createFromStream(stream, null)
                    root.background = drawable
                }
            } catch (_: Exception) { }
        } else {
            root.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF29474D.toInt(), 0xFF718A84.toInt(), 0xFFB7BBA9.toInt())
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(label("Good day", 23f, Color.WHITE, true),
            LinearLayout.LayoutParams(0, 42, 1f))
        val customize = Button(this).apply {
            text = "Customize"
            textSize = 11f
            setTextColor(ink)
            background = bg(0xDDECEDE6.toInt(), 24f)
            setOnClickListener { showCustomize() }
        }
        header.addView(customize, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, 42
        ))
        root.addView(header)

        val panels = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        panels.addView(panel("WEATHER", "Open weather", "☁") {
            launchByNames(listOf("Weather"))
        }, LinearLayout.LayoutParams(0, 92, 1f).apply { rightMargin = 8 })
        panels.addView(panel("GOOGLE SEARCH", "Search the web", "⌕") {
            try { startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", "")) }
            catch (_: Exception) { launchByNames(listOf("Google", "Chrome")) }
        }, LinearLayout.LayoutParams(0, 92, 1f).apply { leftMargin = 8 })
        root.addView(panels)

        root.addView(label("Your apps", 17f, Color.WHITE, true).apply {
            setPadding(4, 10, 0, 5)
        })

        val apps = findAllowedApps()
        val scroll = ScrollView(this)
        val grid = GridLayout(this).apply {
            columnCount = 7
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
        }
        apps.forEach { app ->
            val tile = appTile(app.first, app.second, app.third)
            val lp = GridLayout.LayoutParams().apply {
                width = 0; height = 82
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(3, 2, 3, 2)
            }
            grid.addView(tile, lp)
        }
        scroll.addView(grid)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = bg(0xDDECEDE6.toInt(), 32f)
            setPadding(8, 5, 8, 5)
        }
        dockNames.forEach { name ->
            val app = apps.firstOrNull { it.first.contains(name, true) }
            if (app != null) {
                dock.addView(ImageView(this).apply {
                    setImageDrawable(app.second)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(8, 3, 8, 3)
                    setOnClickListener { launch(app.third) }
                }, LinearLayout.LayoutParams(54, 46).apply {
                    leftMargin = 5; rightMargin = 5
                })
            }
        }
        root.addView(dock, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, 54
        ).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = 7 })
        setContentView(root)
    }

    private fun panel(title: String, subtitle: String, symbol: String, action: () -> Unit): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 8, 16, 8)
            background = bg(0xDDEDEDE5.toInt(), 22f)
            setOnClickListener { action() }
            addView(label("$symbol   $title", 13f, ink, true))
            addView(label(subtitle, 11f, muted))
        }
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
            setPadding(2, 2, 2, 2)
            setOnClickListener { launch(intent) }
            addView(ImageView(this@MainActivity).apply {
                setImageDrawable(icon); scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(40, 40))
            addView(label(name, 10f, Color.WHITE).apply { gravity = Gravity.CENTER })
        }

    private fun launch(intent: Intent) {
        try { startActivity(intent) } catch (_: Exception) { }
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
        val options = arrayOf("Choose wallpaper", "Open Android Home settings", "Cancel")
        android.app.AlertDialog.Builder(this)
            .setTitle("Customize home screen")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> chooseWallpaper()
                    1 -> try {
                        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                    } catch (_: Exception) {
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    }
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
        catch (_: Exception) { Toast.makeText(this, "Could not open image picker", Toast.LENGTH_SHORT).show() }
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