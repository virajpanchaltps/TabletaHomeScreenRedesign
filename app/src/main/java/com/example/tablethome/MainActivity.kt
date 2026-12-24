package com.example.tablethome

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("tablet_home", MODE_PRIVATE) }
    private val allowed = listOf(
        "Gmail", "Google", "YouTube", "WhatsApp", "ChatGPT", "Spotify", "Gemini",
        "Contacts", "Galaxy Store", "My Files", "Phone", "Messages", "Camera",
        "Gallery", "Calendar", "Clock", "Settings", "Samsung Notes",
        "Device Care", "Authenticator"
    )
    private val dockNames = listOf("Gmail", "Google", "YouTube", "WhatsApp", "Spotify")
    private fun dp(v: Float) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); immersive(); buildHome() }
    override fun onResume() { super.onResume(); immersive() }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    private fun glass(color: Int = 0xBFEAF2F8.toInt(), radius: Float = 28f) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            setStroke(dp(1f), 0x66FFFFFF)
        }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER; maxLines = 1
        }

    private fun buildHome() {
        val root = FrameLayout(this)
        root.addView(ScenicWallpaperView(this), FrameLayout.LayoutParams(-1, -1))

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28f), dp(18f), dp(28f), dp(18f))
        }
        root.addView(page, FrameLayout.LayoutParams(-1, -1))

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val search = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22f), 0, dp(22f), 0)
            background = glass(0xDDF5F8FC.toInt(), 30f)
            elevation = dp(5f).toFloat()
            addView(label("⌕", 28f, 0xFF263746.toInt(), true))
            addView(label("Search the web", 16f, 0xFF263746.toInt()).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14f), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, -1, 1f))
            addView(label("Google", 13f, 0xFF405568.toInt(), true))
            setOnClickListener { openSearch() }
        }
        top.addView(search, LinearLayout.LayoutParams(dp(520f), dp(54f)))
        val gear = TextView(this).apply {
            text = "⚙"; textSize = 23f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = glass(0x55FFFFFF, 28f); setOnClickListener { showCustomize() }
        }
        top.addView(gear, LinearLayout.LayoutParams(dp(54f), dp(54f)).apply { leftMargin = dp(14f) })
        page.addView(top)

        val infoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(17f), 0, dp(8f))
        }
        infoRow.addView(widgetCard("WEATHER", "Open weather", "☀") {
            launchByNames(listOf("Weather"))
        }, LinearLayout.LayoutParams(dp(270f), dp(88f)).apply { rightMargin = dp(9f) })
        val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
        val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        infoRow.addView(widgetCard(date.uppercase(Locale.getDefault()), time, "◷") {
            launchByNames(listOf("Clock"))
        }, LinearLayout.LayoutParams(dp(270f), dp(88f)).apply { leftMargin = dp(9f) })
        page.addView(infoRow)

        val apps = findAllowedApps()
        val grid = GridLayout(this).apply {
            columnCount = 7; alignmentMode = GridLayout.ALIGN_BOUNDS; useDefaultMargins = false
            setPadding(0, dp(6f), 0, dp(4f))
        }
        apps.forEach { app ->
            grid.addView(appTile(app.first, app.second, app.third),
                GridLayout.LayoutParams().apply {
                    width = 0; height = dp(116f)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4f), dp(3f), dp(4f), dp(3f))
                })
        }
        val gridWidth = min(dp(1160f), resources.displayMetrics.widthPixels - dp(48f))
        page.addView(grid, LinearLayout.LayoutParams(gridWidth, 0, 1f))

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = glass(0xDDF7F9FC.toInt(), 34f)
            elevation = dp(14f).toFloat(); setPadding(dp(14f), dp(7f), dp(14f), dp(7f))
        }
        dockNames.forEach { name ->
            val app = apps.firstOrNull { it.first.contains(name, true) } ?: return@forEach
            val item = FrameLayout(this).apply {
                setOnClickListener { launch(app.third) }
                addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(app.second); scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(dp(52f), dp(52f), Gravity.CENTER))
            }
            dock.addView(item, LinearLayout.LayoutParams(dp(62f), dp(56f)).apply {
                leftMargin = dp(3f); rightMargin = dp(3f)
            })
        }
        page.addView(dock, LinearLayout.LayoutParams(-2, dp(68f)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(6f)
        })
        setContentView(root)
    }

    private fun widgetCard(title: String, value: String, glyph: String, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(17f), dp(9f), dp(15f), dp(9f))
            background = glass(0xCFEAF2F8.toInt(), 23f); elevation = dp(4f).toFloat()
            addView(label(glyph, 27f, 0xFF253A4A.toInt(), true))
            val words = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12f), 0, 0, 0)
                addView(label(title, 10f, 0xFF425665.toInt(), true).apply { gravity = Gravity.START })
                addView(label(value, 16f, 0xFF1C2D3B.toInt(), true).apply { gravity = Gravity.START })
            }
            addView(words, LinearLayout.LayoutParams(0, -1, 1f))
            addView(label("›", 22f, 0xFF526879.toInt()))
            setOnClickListener { action() }
        }

    private fun findAllowedApps(): List<Triple<String, Drawable, Intent>> {
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val results = try { pm.queryIntentActivities(query, PackageManager.MATCH_ALL) } catch (_: Exception) { emptyList() }
        val out = mutableListOf<Triple<String, Drawable, Intent>>()
        allowed.forEach { wanted ->
            val info = results.firstOrNull {
                val title = it.loadLabel(pm).toString()
                title.equals(wanted, true) || title.contains(wanted, true)
            } ?: return@forEach
            val intent = pm.getLaunchIntentForPackage(info.activityInfo.packageName) ?: return@forEach
            out.add(Triple(info.loadLabel(pm).toString(), info.loadIcon(pm), intent))
        }
        return out.distinctBy { it.first.lowercase() }
    }

    private fun appTile(name: String, icon: Drawable, intent: Intent) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2f), dp(3f), dp(2f), dp(3f)); setOnClickListener { launch(intent) }
            addView(ImageView(this@MainActivity).apply {
                setImageDrawable(icon); scaleType = ImageView.ScaleType.FIT_CENTER
                elevation = dp(5f).toFloat()
            }, LinearLayout.LayoutParams(dp(70f), dp(70f)))
            addView(label(name, 12f, Color.WHITE, true).apply {
                setShadowLayer(4f, 0f, dp(1f).toFloat(), 0xAA102536.toInt())
            }, LinearLayout.LayoutParams(-1, dp(28f)))
        }

    private fun launch(intent: Intent) {
        try { startActivity(intent) } catch (_: Exception) {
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
        val info = try { pm.queryIntentActivities(query, PackageManager.MATCH_ALL).firstOrNull {
            names.any { wanted -> it.loadLabel(pm).toString().contains(wanted, true) }
        } } catch (_: Exception) { null }
        val intent = info?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (intent != null) launch(intent) else Toast.makeText(this, "No matching app found", Toast.LENGTH_SHORT).show()
    }
    private fun showCustomize() {
        android.app.AlertDialog.Builder(this).setTitle("Home screen")
            .setItems(arrayOf("Choose scenic wallpaper", "Open Android Home settings", "Cancel")) { _, which ->
                when (which) {
                    0 -> chooseWallpaper()
                    1 -> try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                         catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
            }.show()
    }
    private fun chooseWallpaper() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, 41) } catch (_: Exception) {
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
                prefs.edit().putString("wallpaper", uri.toString()).apply(); buildHome()
            } catch (_: Exception) { Toast.makeText(this, "Could not save that wallpaper", Toast.LENGTH_SHORT).show() }
        }
    }

    private inner class ScenicWallpaperView(context: android.content.Context) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private fun path(c: Canvas, color: Int, points: List<Pair<Float, Float>>) {
            val shape = Path()
            points.forEachIndexed { i, pt -> if (i == 0) shape.moveTo(pt.first, pt.second) else shape.lineTo(pt.first, pt.second) }
            shape.close(); p.color = color; p.shader = null; c.drawPath(shape, p)
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            p.shader = LinearGradient(0f, 0f, w, h * .68f,
                intArrayOf(0xFF315C78.toInt(), 0xFF9AB8C5.toInt(), 0xFFF3B77F.toInt()),
                null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, p); p.shader = null
            // warm sun and distant atmospheric glow
            p.color = 0xFFFFD89A.toInt(); canvas.drawCircle(w * .77f, h * .43f, h * .105f, p)
            p.shader = RadialGradient(w*.77f,h*.43f,h*.24f,0x66FFE7B6,0x00FFE7B6,Shader.TileMode.CLAMP)
            canvas.drawRect(w*.5f,h*.2f,w,h*.7f,p); p.shader=null
            path(canvas,0xFF526F80.toInt(), listOf(0f to h*.55f,w*.12f to h*.38f,w*.23f to h*.49f,w*.38f to h*.31f,w*.52f to h*.48f,w*.68f to h*.35f,w*.84f to h*.5f,w to h*.37f, w to h*.72f,0f to h*.72f))
            path(canvas,0xFF344F5E.toInt(), listOf(0f to h*.63f,w*.16f to h*.48f,w*.29f to h*.59f,w*.45f to h*.43f,w*.59f to h*.6f,w*.77f to h*.47f,w to h*.61f,w to h*.76f,0f to h*.76f))
            // lake
            p.shader = LinearGradient(0f,h*.62f,0f,h, intArrayOf(0xFF477D91.toInt(),0xFF1D536D.toInt(),0xFF173F58.toInt()),null,Shader.TileMode.CLAMP)
            canvas.drawRect(0f,h*.62f,w,h,p); p.shader=null
            p.color = 0x66FFE0A8
            for (i in 0..13) {
                val yy = h*(.67f+i*.022f)
                val half = w*(.018f+i*.008f)
                canvas.drawRoundRect(w*.77f-half,yy,w*.77f+half,yy+h*.006f,8f,8f,p)
            }
            // dark pine silhouettes at edges
            for (i in 0..8) {
                val x = if (i < 5) w*(i*.035f) else w*(.84f+(i-5)*.04f)
                val base = h*(.77f + (i%3)*.035f)
                val ht = h*(.17f+(i%3)*.035f)
                p.color = if (i%2==0) 0xFF173E3E.toInt() else 0xFF214C4A.toInt()
                val tree=Path().apply {
                    moveTo(x,base-ht); lineTo(x-ht*.28f,base-ht*.28f); lineTo(x-ht*.12f,base-ht*.3f)
                    lineTo(x-ht*.34f,base); lineTo(x+ht*.34f,base); lineTo(x+ht*.12f,base-ht*.3f)
                    lineTo(x+ht*.28f,base-ht*.28f); close()
                }
                canvas.drawPath(tree,p)
            }
            // subtle dark overlay to keep app labels readable
            p.shader = LinearGradient(0f,0f,0f,h,0x160A2030,0x550A2030,Shader.TileMode.CLAMP)
            canvas.drawRect(0f,0f,w,h,p); p.shader=null
            // Use a selected photo wallpaper when the user has chosen one.
            prefs.getString("wallpaper", null)?.let { saved ->
                try {
                    contentResolver.openInputStream(Uri.parse(saved))?.use { stream ->
                        val bitmap = BitmapFactory.decodeStream(stream)
                        if (bitmap != null) {
                            p.color = Color.WHITE
                            canvas.drawBitmap(bitmap, null, Rect(0,0,width,height), p)
                            bitmap.recycle()
                        }
                    }
                } catch (_: Exception) { }
            }
        }
    }
}