package com.example.tablethome

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {
    private data class AppEntry(val title: String, val icon: Drawable, val intent: Intent, val packageName: String)
    private data class Slot(val title: String, val aliases: List<String>)
    private val dockSlots = listOf(
        Slot("Messages", listOf("messages")), Slot("Chrome", listOf("chrome")),
        Slot("Spotify", listOf("spotify")), Slot("Gmail", listOf("gmail")),
        Slot("Calendar", listOf("calendar")), Slot("Gallery", listOf("gallery", "photos"))
    )
    private val homeSlots = listOf(
        Slot("WhatsApp", listOf("whatsapp")), Slot("My Files", listOf("my files", "files")),
        Slot("Calendar", listOf("calendar")), Slot("Google Maps", listOf("maps", "google maps")),
        Slot("Device Care", listOf("device care")), Slot("Camera", listOf("camera")),
        Slot("Play Store", listOf("play store")), Slot("Gemini", listOf("gemini")),
        Slot("ChatGPT", listOf("chatgpt")), Slot("Gallery", listOf("gallery", "photos")),
        Slot("Galaxy Store", listOf("galaxy store")), Slot("Settings", listOf("settings"))
    )
    private val ink = Color.rgb(35, 34, 36)
    private val pageBackground = Color.TRANSPARENT
    private var pageIndex = 0
    private var pages: List<List<AppEntry>> = emptyList()
    private var downX = 0f
    private var downY = 0f
    private fun dp(v: Float) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); hideSystemBars(); prepareApps(); buildHome() }
    override fun onResume() { super.onResume(); hideSystemBars(); if (pages.isNotEmpty()) buildHome() }

    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    private fun prepareApps() {
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try { pm.queryIntentActivities(query, PackageManager.MATCH_ALL) } catch (_: Exception) { emptyList() }
        val all = resolved.mapNotNull { ri ->
            val launch = pm.getLaunchIntentForPackage(ri.activityInfo.packageName) ?: return@mapNotNull null
            AppEntry(ri.loadLabel(pm).toString(), ri.loadIcon(pm), launch, ri.activityInfo.packageName)
        }.distinctBy { it.packageName }.sortedBy { it.title.lowercase(Locale.ROOT) }

        fun match(slot: Slot): AppEntry? = all.firstOrNull { app ->
            slot.aliases.any { alias ->
                app.title.equals(alias, true) || app.title.contains(alias, true) ||
                    app.packageName.contains(alias.replace(" ", ""), true)
            }
        }
        val home = homeSlots.mapNotNull { match(it) }
        val dock = dockSlots.mapNotNull { match(it) }
        val used = (home + dock).map { it.packageName }.toSet()
        val remaining = all.filter { it.packageName !in used }
        pages = listOf(home) + remaining.chunked(12).filter { it.isNotEmpty() }
        if (pages.isEmpty()) pages = listOf(emptyList())
        pageIndex = pageIndex.coerceIn(0, pages.lastIndex)
    }

    private fun buildHome() {
        val root = FrameLayout(this)
        root.addView(ReferenceWallpaper(this), FrameLayout.LayoutParams(-1, -1))
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(34f), dp(13f), dp(34f), dp(16f))
        }
        root.addView(content, FrameLayout.LayoutParams(-1, -1))

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15f), 0, dp(15f), 0)
        }
        val now = Date()
        val left = SimpleDateFormat("h:mm a  EEE, MMM d", Locale.getDefault()).format(now)
        status.addView(label(left, 11f, 0xFFF9F7F4.toInt(), true, Gravity.START),
            LinearLayout.LayoutParams(0, dp(24f), 1f))
        status.addView(label("◉  Wi-Fi   100%  ▰", 11f, 0xFFF9F7F4.toInt(), true, Gravity.END))
        content.addView(status)

        // Four widget tiles echo the reference proportions: clock, maps, photo, now playing.
        val widgets = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(13f), 0, dp(15f))
        }
        widgets.addView(clockWidget(), LinearLayout.LayoutParams(0, dp(164f), 1.05f).apply { rightMargin = dp(9f) })
        widgets.addView(mapsWidget(), LinearLayout.LayoutParams(0, dp(164f), 1.05f).apply { rightMargin = dp(9f) })
        widgets.addView(photoWidget(), LinearLayout.LayoutParams(0, dp(164f), 2.0f).apply { rightMargin = dp(9f) })
        widgets.addView(nowPlayingWidget(), LinearLayout.LayoutParams(0, dp(164f), 2.0f))
        content.addView(widgets)

        val appGrid = GridLayout(this).apply {
            columnCount = 6
            rowCount = 2
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
            setPadding(dp(4f), dp(7f), dp(4f), dp(2f))
        }
        pages[pageIndex].forEach { app ->
            appGrid.addView(appTile(app), GridLayout.LayoutParams().apply {
                width = 0
                height = dp(142f)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                rowSpec = GridLayout.spec(GridLayout.UNDEFINED)
                setMargins(dp(5f), dp(3f), dp(5f), dp(5f))
            })
        }
        content.addView(appGrid, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val dots = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(2f), 0, dp(8f))
        }
        pages.indices.forEach { i ->
            val dot = View(this).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(if (i == pageIndex) Color.WHITE else 0x99FFFFFF.toInt())
                }
                setOnClickListener { pageIndex = i; buildHome() }
            }
            dots.addView(dot, LinearLayout.LayoutParams(dp(if (i == pageIndex) 9f else 7f), dp(if (i == pageIndex) 9f else 7f)).apply {
                leftMargin = dp(4f); rightMargin = dp(4f)
            })
        }
        bottom.addView(dots)

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xBFEDE9E8.toInt())
                cornerRadius = dp(31f).toFloat()
                setStroke(dp(1f), 0x77FFFFFF)
            }
            elevation = dp(9f).toFloat()
            setPadding(dp(10f), dp(5f), dp(10f), dp(5f))
        }
        dockSlots.forEach { slot ->
            val app = findApp(slot) ?: return@forEach
            dock.addView(dockIcon(app), LinearLayout.LayoutParams(dp(62f), dp(61f)).apply {
                leftMargin = dp(3f); rightMargin = dp(3f)
            })
        }
        bottom.addView(dock, LinearLayout.LayoutParams(-2, dp(70f)))
        content.addView(bottom)

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y; true }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (abs(dx) > dp(65f) && abs(dx) > abs(dy) * 1.25f) {
                        if (dx < 0 && pageIndex < pages.lastIndex) pageIndex++
                        else if (dx > 0 && pageIndex > 0) pageIndex--
                        buildHome()
                    }
                    true
                }
                else -> true
            }
        }
        setContentView(root)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false, gravityValue: Int = Gravity.CENTER) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = gravityValue; maxLines = 1
            if (bold) setTypeface(typeface, Typeface.BOLD)
            if (color == Color.WHITE || color == 0xFFF9F7F4.toInt()) setShadowLayer(2f, 0f, 1f, 0x66000000)
        }

    private fun widgetBase(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xEAF7F5F2.toInt())
            cornerRadius = dp(19f).toFloat()
            setStroke(dp(1f), 0x55FFFFFF)
        }
        elevation = dp(4f).toFloat()
        clipToOutline = true
    }

    private fun clockWidget(): View {
        val card = widgetBase()
        card.addView(AnalogClockView(this), LinearLayout.LayoutParams(dp(112f), dp(112f)))
        card.addView(label(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date()), 10f, 0xFF56515A.toInt(), true))
        return card
    }

    private fun mapsWidget(): View {
        val card = widgetBase()
        val icon = findApp(Slot("Maps", listOf("maps", "google maps")))?.icon
        if (icon != null) card.addView(ImageView(this).apply {
            setImageDrawable(icon); scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(65f), dp(65f)))
        card.addView(label("Google Maps", 12f, ink, true))
        card.addView(label("Nearby places", 9f, 0xFF77717A.toInt()))
        card.setOnClickListener { launchSlot(Slot("Maps", listOf("maps", "google maps"))) }
        return card
    }

    private fun photoWidget(): View {
        val card = widgetBase()
        val gallery = findApp(Slot("Gallery", listOf("gallery", "photos")))
        if (gallery != null) card.addView(ImageView(this).apply {
            setImageDrawable(gallery.icon); scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(70f), dp(70f)))
        card.addView(label("Photos", 13f, ink, true))
        card.addView(label("Open Gallery", 10f, 0xFF77717A.toInt()))
        card.setOnClickListener { launchSlot(Slot("Gallery", listOf("gallery", "photos"))) }
        return card
    }

    private fun nowPlayingWidget(): View {
        val card = widgetBase().apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13f), dp(10f), dp(13f), dp(10f))
        }
        val spotify = findApp(Slot("Spotify", listOf("spotify")))
        if (spotify != null) card.addView(ImageView(this).apply {
            setImageDrawable(spotify.icon); scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(65f), dp(65f)))
        val copy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), 0, 0, 0)
            addView(label("NOW PLAYING", 10f, 0xFF786C67.toInt(), true, Gravity.START))
            addView(label("Open Spotify", 16f, ink, true, Gravity.START))
            addView(label("Your music, one tap away", 10f, 0xFF77717A.toInt(), false, Gravity.START))
        }
        card.addView(copy, LinearLayout.LayoutParams(0, -1, 1f))
        card.addView(label("▶", 22f, 0xFF3B775C.toInt(), true))
        card.setOnClickListener { launchSlot(Slot("Spotify", listOf("spotify"))) }
        return card
    }

    private fun appTile(app: AppEntry): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setOnClickListener { launch(app.intent) }
        addView(ImageView(this@MainActivity).apply {
            setImageDrawable(app.icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0x22FFFFFF); cornerRadius = dp(17f).toFloat()
            }
            clipToOutline = true
        }, LinearLayout.LayoutParams(dp(67f), dp(67f)))
        addView(label(app.title, 11f, Color.WHITE, true).apply {
            setShadowLayer(3f, 0f, 1f, 0x99000000)
        }, LinearLayout.LayoutParams(-1, dp(25f)))
    }

    private fun dockIcon(app: AppEntry): View = FrameLayout(this).apply {
        setOnClickListener { launch(app.intent) }
        addView(ImageView(this@MainActivity).apply {
            setImageDrawable(app.icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, FrameLayout.LayoutParams(dp(51f), dp(51f), Gravity.CENTER))
    }

    private fun findApp(slot: Slot): AppEntry? {
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = try { pm.queryIntentActivities(query, PackageManager.MATCH_ALL) } catch (_: Exception) { emptyList() }
        val info = list.firstOrNull { ri ->
            val title = ri.loadLabel(pm).toString()
            slot.aliases.any { alias -> title.equals(alias, true) || title.contains(alias, true) ||
                ri.activityInfo.packageName.contains(alias.replace(" ", ""), true) }
        } ?: return null
        val launch = pm.getLaunchIntentForPackage(info.activityInfo.packageName) ?: return null
        return AppEntry(info.loadLabel(pm).toString(), info.loadIcon(pm), launch, info.activityInfo.packageName)
    }

    private fun launchSlot(slot: Slot) {
        val app = findApp(slot)
        if (app != null) launch(app.intent) else Toast.makeText(this, slot.title + " isn't installed", Toast.LENGTH_SHORT).show()
    }
    private fun launch(intent: Intent) {
        try { startActivity(intent) } catch (_: Exception) {
            Toast.makeText(this, "Could not open this app", Toast.LENGTH_SHORT).show()
        }
    }

    private inner class AnalogClockView(context: android.content.Context) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            super.onDraw(c)
            val s = minOf(width, height).toFloat()
            val cx = width / 2f; val cy = height / 2f; val r = s * .47f
            p.color = Color.WHITE; c.drawCircle(cx, cy, r, p)
            p.color = 0xFFB7A99A.toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1f).toFloat()
            c.drawCircle(cx, cy, r, p); p.style = Paint.Style.FILL
            p.color = 0xFF333039.toInt(); p.textAlign = Paint.Align.CENTER; p.textSize = s*.105f; p.typeface = Typeface.DEFAULT_BOLD
            for (i in 1..12) {
                val a = Math.PI * (i / 6.0) - Math.PI/2
                c.drawText(i.toString(), cx + (r*.78*cos(a)).toFloat(), cy + (r*.78*sin(a)).toFloat()+p.textSize*.34f, p)
            }
            val cal = java.util.Calendar.getInstance()
            val minute = cal.get(java.util.Calendar.MINUTE)
            val hour = cal.get(java.util.Calendar.HOUR) + minute/60f
            p.color = 0xFF34313A.toInt(); p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = dp(3f).toFloat()
            c.drawLine(cx,cy,cx+(r*.48*cos(hour*Math.PI/6-Math.PI/2)).toFloat(),cy+(r*.48*sin(hour*Math.PI/6-Math.PI/2)).toFloat(),p)
            p.strokeWidth = dp(2f).toFloat()
            c.drawLine(cx,cy,cx+(r*.68*cos(minute*Math.PI/30-Math.PI/2)).toFloat(),cy+(r*.68*sin(minute*Math.PI/30-Math.PI/2)).toFloat(),p)
            p.color = 0xFFB88A57.toInt(); c.drawCircle(cx,cy,dp(4f).toFloat(),p)
        }
    }

    private inner class ReferenceWallpaper(context: android.content.Context) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private fun ribbon(c: Canvas, color: Int, top: Float, bottom: Float, curve: Float, shadow: Boolean = false) {
            val w = width.toFloat(); val h = height.toFloat()
            val path = Path().apply {
                moveTo(w*curve, -h*.08f)
                cubicTo(w*(curve+.16f), h*.22f, w*(curve-.2f), h*.43f, w*(curve-.23f), h*1.08f)
                lineTo(w*(curve+.16f), h*1.08f)
                cubicTo(w*(curve+.10f), h*.56f, w*(curve+.48f), h*.26f, w*(curve+.60f), -h*.08f)
                close()
            }
            if (shadow) {
                p.setShadowLayer(dp(13f).toFloat(), 0f, dp(4f).toFloat(), 0x553C302A)
                p.color = 0x33231D2B
                c.drawPath(path, p); p.clearShadowLayer()
            }
            p.shader = LinearGradient(0f, top, width.toFloat(), bottom,
                intArrayOf(color, 0x00FFFFFF, color), floatArrayOf(0f,.5f,1f), Shader.TileMode.CLAMP)
            c.drawPath(path, p); p.shader = null
            p.color = 0x99FFFFFF; p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.3f).toFloat()
            c.drawPath(path, p); p.style = Paint.Style.FILL
        }
        override fun onDraw(c: Canvas) {
            super.onDraw(c)
            val w = width.toFloat(); val h = height.toFloat()
            p.shader = LinearGradient(0f,0f,w,h,
                intArrayOf(0xFF9A7358.toInt(),0xFFE8D4BD.toInt(),0xFFC7C0C3.toInt(),0xFF667184.toInt()),
                floatArrayOf(0f,.36f,.68f,1f),Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,w,h,p); p.shader = null
            ribbon(c,0xFFF7E8D4.toInt(),0f,h*.8f,.03f,true)
            ribbon(c,0xFFD6C6B9.toInt(),h*.1f,h*.9f,.28f,true)
            ribbon(c,0xFFB7B3BB.toInt(),h*.15f,h,.57f,true)
            ribbon(c,0xFF718093.toInt(),h*.2f,h,.84f,true)
            p.shader = LinearGradient(0f,0f,0f,h,0x11000000,0x33000000,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,w,h,p); p.shader = null
        }
    }
}