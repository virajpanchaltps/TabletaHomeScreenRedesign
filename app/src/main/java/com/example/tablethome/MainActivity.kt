package com.example.tablethome

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.Drawable
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.*
import android.service.notification.NotificationListenerService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class MainActivity : Activity() {
    private data class AppEntry(val title:String,val icon:Drawable,val intent:Intent,val pkg:String)
    private data class AppSpec(val title:String,val aliases:List<String>,val packages:List<String> = emptyList())
    private val dockSpecs = listOf(
        AppSpec("Messages", listOf("messages"), listOf("com.google.android.apps.messaging","com.samsung.android.messaging")),
        AppSpec("Chrome", listOf("chrome"), listOf("com.android.chrome")),
        AppSpec("Spotify", listOf("spotify"), listOf("com.spotify.music")),
        AppSpec("Gmail", listOf("gmail"), listOf("com.google.android.gm")),
        AppSpec("Calendar", listOf("calendar"), listOf("com.samsung.android.calendar")),
        AppSpec("Gallery", listOf("gallery","photos"), listOf("com.sec.android.gallery3d"))
    )
    private val homeSpecs = listOf(
        AppSpec("WhatsApp",listOf("whatsapp"),listOf("com.whatsapp")),
        AppSpec("My Files",listOf("my files","files"),listOf("com.sec.android.app.myfiles")),
        AppSpec("Samsung Calendar",listOf("calendar"),listOf("com.samsung.android.calendar")),
        AppSpec("Google Maps",listOf("maps","google maps"),listOf("com.google.android.apps.maps")),
        AppSpec("Device Care",listOf("device care"),listOf("com.samsung.android.lool")),
        AppSpec("Camera",listOf("camera"),listOf("com.sec.android.app.camera")),
        AppSpec("Play Store",listOf("play store"),listOf("com.android.vending")),
        AppSpec("Gemini",listOf("gemini"),listOf("com.google.android.apps.bard")),
        AppSpec("ChatGPT",listOf("chatgpt"),listOf("com.openai.chatgpt")),
        AppSpec("Gallery",listOf("gallery","photos"),listOf("com.sec.android.gallery3d")),
        AppSpec("Galaxy Store",listOf("galaxy store"),listOf("com.sec.android.app.samsungapps")),
        AppSpec("Settings",listOf("settings"),listOf("com.android.settings"))
    )
    private val extraSpecs = listOf(
        AppSpec("Google",listOf("google"),listOf("com.google.android.googlequicksearchbox")),
        AppSpec("YouTube",listOf("youtube"),listOf("com.google.android.youtube")),
        AppSpec("Contacts",listOf("contacts"),listOf("com.google.android.contacts","com.samsung.android.contacts")),
        AppSpec("Phone",listOf("phone","dialer"),listOf("com.samsung.android.dialer","com.google.android.dialer")),
        AppSpec("Clock",listOf("clock"),listOf("com.sec.android.app.clockpackage","com.google.android.deskclock")),
        AppSpec("Authenticator",listOf("authenticator"),listOf("com.azure.authenticator"))
    )
    private val apps = mutableMapOf<String,AppEntry>()
    private var homeApps:List<AppEntry> = emptyList()
    private var extraApps:List<AppEntry> = emptyList()
    private var page = 0
    private var mediaController:MediaController? = null
    private var mediaTitle = "Nothing Playing"
    private var mediaArtist = "Start music on your device"
    private var mediaPlay = false
    private var rootFrame:SwipeFrame? = null
    private fun dp(v:Float)=(v*resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);hideBars();loadApps();refreshMedia();render()}
    override fun onResume(){super.onResume();hideBars();refreshMedia();if(rootFrame!=null)render()}
    @Suppress("DEPRECATION")
    private fun hideBars(){window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE}

    private fun loadApps(){
        val pm=packageManager
        val q=Intent(Intent.ACTION_MAIN,null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved=try{pm.queryIntentActivities(q,PackageManager.MATCH_ALL)}catch(_:Exception){emptyList()}
        val all=resolved.mapNotNull{r->
            val launch=pm.getLaunchIntentForPackage(r.activityInfo.packageName)?:return@mapNotNull null
            AppEntry(r.loadLabel(pm).toString(),r.loadIcon(pm),launch,r.activityInfo.packageName)
        }.distinctBy{it.pkg}
        fun find(s:AppSpec):AppEntry?{
            val exact=s.packages.firstNotNullOfOrNull{p->all.firstOrNull{it.pkg.equals(p,true)}}
            return exact?:all.firstOrNull{a->s.aliases.any{a.title.equals(it,true)}}?:all.firstOrNull{a->s.aliases.any{a.title.contains(it,true)}}
        }
        homeApps=homeSpecs.mapNotNull{find(it)}.distinctBy{it.pkg}
        extraApps=extraSpecs.mapNotNull{find(it)}.filter{a->(homeApps+dockSpecs.mapNotNull{find(it)}).none{it.pkg==a.pkg}}.distinctBy{it.pkg}
        apps.clear();(homeApps+extraApps+dockSpecs.mapNotNull{find(it)}).forEach{apps[it.pkg]=it}
    }

    private fun refreshMedia(){
        try{
            val mgr=getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions=mgr.getActiveSessions(ComponentName(this,MediaAccessService::class.java))
            mediaController=sessions.firstOrNull{it.playbackState?.state==PlaybackState.STATE_PLAYING}?:sessions.firstOrNull()
            val metadata=mediaController?.metadata
            mediaTitle=metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?:if(sessions.isEmpty())"Nothing Playing" else "Media ready"
            mediaArtist=metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?: "Tap play to resume"
            mediaPlay=mediaController?.playbackState?.state==PlaybackState.STATE_PLAYING
        }catch(_:SecurityException){mediaController=null;mediaTitle="Connect Now Playing";mediaArtist="Enable media access"}
        catch(_:Exception){mediaController=null;mediaTitle="Nothing Playing";mediaArtist="Start music on your device"}
    }

    private inner class SwipeFrame:FrameLayout(this){
        private var sx=0f;private var sy=0f;private var swiping=false
        private val slop=ViewConfiguration.get(this@MainActivity).scaledTouchSlop
        override fun dispatchTouchEvent(ev:MotionEvent):Boolean{
            if(ev.action==MotionEvent.ACTION_DOWN){sx=ev.x;sy=ev.y;swiping=false}
            if(ev.action==MotionEvent.ACTION_MOVE){
                val dx=ev.x-sx;val dy=ev.y-sy
                if(abs(dx)>maxOf(slop,dp(24f))&&abs(dx)>abs(dy)*1.15f) swiping=true
                if(swiping) return true
            }
            if(ev.action==MotionEvent.ACTION_UP&&swiping){
                val dx=ev.x-sx
                if(dx<0&&page<1) page=1 else if(dx>0&&page>0) page=0
                post { render() }
                return true
            }
            if(ev.action==MotionEvent.ACTION_CANCEL){swiping=false}
            return super.dispatchTouchEvent(ev)
        }
    }

    private fun render(){
        val root=SwipeFrame();rootFrame=root
        root.addView(ReferenceWallpaper(this),FrameLayout.LayoutParams(-1,-1))
        val pageLayout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(30f),dp(8f),dp(30f),dp(13f))}
        root.addView(pageLayout,FrameLayout.LayoutParams(-1,-1))

        val status=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(15f),0,dp(15f),0)}
        status.addView(txt(SimpleDateFormat("h:mm a  EEE, MMM d",Locale.getDefault()).format(Date()),11f,Color.WHITE,true,Gravity.START),LinearLayout.LayoutParams(0,dp(24f),1f))
        status.addView(txt("◉  Wi-Fi     100%  ▰",11f,Color.WHITE,true,Gravity.END))
        pageLayout.addView(status)

        if(page==0){
            val widgets=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;setPadding(0,dp(8f),0,dp(11f))}
            val left=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            val upper=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
            upper.addView(clockWidget(),LinearLayout.LayoutParams(0,dp(91f),1f).apply{rightMargin=dp(5f)})
            upper.addView(mapsWidget(),LinearLayout.LayoutParams(0,dp(91f),1f).apply{leftMargin=dp(5f)})
            left.addView(upper)
            left.addView(weatherWidget(),LinearLayout.LayoutParams(-1,dp(68f)).apply{topMargin=dp(7f)})
            widgets.addView(left,LinearLayout.LayoutParams(0,dp(166f),2.05f).apply{rightMargin=dp(8f)})
            widgets.addView(photoWidget(),LinearLayout.LayoutParams(0,dp(166f),2.05f).apply{rightMargin=dp(8f)})
            widgets.addView(nowPlayingWidget(),LinearLayout.LayoutParams(0,dp(166f),2.05f))
            pageLayout.addView(widgets)
        }else{
            val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(18f),dp(10f),0,dp(12f))}
            header.addView(txt("More Apps",24f,Color.WHITE,true,Gravity.START))
            header.addView(txt("Your remaining apps",12f,0xFFF8F3EC.toInt(),false,Gravity.START))
            pageLayout.addView(header)
        }

        val current=if(page==0)homeApps else extraApps
        val grid=GridLayout(this).apply{columnCount=6;rowCount=2;alignmentMode=GridLayout.ALIGN_BOUNDS;useDefaultMargins=false;setPadding(dp(3f),dp(7f),dp(3f),dp(2f))}
        current.take(12).forEach{app->
            grid.addView(appTile(app),GridLayout.LayoutParams().apply{
                width=0;height=dp(128f);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f)
                setMargins(dp(5f),dp(3f),dp(5f),dp(5f))
            })
        }
        pageLayout.addView(grid,LinearLayout.LayoutParams(-1,0,1f))

        val bottom=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
        val dots=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;setPadding(0,dp(1f),0,dp(7f))}
        for(i in 0..1){
            val dot=View(this).apply{background=android.graphics.drawable.GradientDrawable().apply{shape=android.graphics.drawable.GradientDrawable.OVAL;setColor(if(i==page)Color.WHITE else 0x99FFFFFF.toInt())};setOnClickListener{page=i;render()}}
            dots.addView(dot,LinearLayout.LayoutParams(dp(if(i==page)9f else 7f),dp(if(i==page)9f else 7f)).apply{leftMargin=dp(4f);rightMargin=dp(4f)})
        }
        bottom.addView(dots)
        val dock=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER
            background=android.graphics.drawable.GradientDrawable().apply{setColor(0xCDECE8E6.toInt());cornerRadius=dp(30f).toFloat();setStroke(dp(1f),0x88FFFFFF.toInt())}
            elevation=dp(9f).toFloat();setPadding(dp(10f),dp(5f),dp(10f),dp(5f))
        }
        dockSpecs.forEach { spec ->
            val entry = findApp(spec)
            if (entry != null) {
                val params = LinearLayout.LayoutParams(dp(62f), dp(59f)).apply {
                    leftMargin = dp(2f)
                    rightMargin = dp(2f)
                }
                dock.addView(dockIcon(entry), params)
            }
        }
        bottom.addView(dock,LinearLayout.LayoutParams(-2,dp(69f)))
        pageLayout.addView(bottom)
        setContentView(root)
    }

    private fun txt(s:String,size:Float,color:Int,bold:Boolean=false,gravity:Int=Gravity.CENTER)=TextView(this).apply{
        text=s;textSize=size;setTextColor(color);this.gravity=gravity;maxLines=2
        if(bold)setTypeface(typeface,android.graphics.Typeface.BOLD)
        if(color==Color.WHITE)setShadowLayer(2f,0f,1f,0x66000000)
    }
    private fun card():LinearLayout=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
        background=android.graphics.drawable.GradientDrawable().apply{setColor(0xEAF7F5F2.toInt());cornerRadius=dp(18f).toFloat();setStroke(dp(1f),0x66FFFFFF)}
        elevation=dp(4f).toFloat();clipToOutline=true
    }
    private fun clockWidget():View{
        val c=card();c.addView(ClockFace(this),LinearLayout.LayoutParams(dp(68f),dp(68f)))
        c.addView(txt(SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(Date()),9f,0xFF514C50.toInt(),true))
        return c
    }
    private fun mapsWidget():View{
        val c=card();val a=findApp(homeSpecs[3])
        if(a!=null)c.addView(ImageView(this).apply{setImageDrawable(a.icon);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(48f),dp(48f)))
        c.addView(txt("Maps",11f,0xFF353238.toInt(),true))
        c.setOnClickListener{launchSpec(homeSpecs[3])};return c
    }
    private fun weatherWidget():View=LinearLayout(this).apply{
        orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(13f),dp(5f),dp(12f),dp(5f))
        background=android.graphics.drawable.GradientDrawable().apply{setColor(0xEAF7F5F2.toInt());cornerRadius=dp(17f).toFloat();setStroke(dp(1f),0x66FFFFFF)}
        addView(txt("☀",23f,0xFFB58B54.toInt(),true))
        val words=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(8f),0,0,0);addView(txt("WEATHER",9f,0xFF70666A.toInt(),true,Gravity.START));addView(txt("Weather at a glance",11f,0xFF353238.toInt(),true,Gravity.START))}
        addView(words,LinearLayout.LayoutParams(0,-1,1f));setOnClickListener{try{startActivity(Intent("android.intent.action.MAIN").addCategory("android.intent.category.APP_WEATHER"))}catch(_:Exception){Toast.makeText(this@MainActivity,"No weather app found",Toast.LENGTH_SHORT).show()}}
    }
    private fun photoWidget():View{
        val c=card();val a=findApp(homeSpecs[9])
        if(a!=null)c.addView(ImageView(this).apply{setImageDrawable(a.icon);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(70f),dp(70f)))
        c.addView(txt("Gallery",13f,0xFF353238.toInt(),true));c.addView(txt("Your photos",10f,0xFF77717A.toInt()))
        c.setOnClickListener{launchSpec(homeSpecs[9])};return c
    }
    private fun nowPlayingWidget():View{
        val c=card().apply{setPadding(dp(10f),dp(10f),dp(10f),dp(9f))}
        c.addView(txt("NOW PLAYING",10f,0xFF766C69.toInt(),true))
        val spotify=findApp(dockSpecs[2])
        if(spotify!=null)c.addView(ImageView(this).apply{setImageDrawable(spotify.icon);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(42f),dp(42f)).apply{topMargin=dp(5f)})
        c.addView(txt(mediaTitle,12f,0xFF353238.toInt(),true))
        c.addView(txt(mediaArtist,9f,0xFF77717A.toInt()))
        val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER}
        val prev=txt("‹",24f,0xFF37343A.toInt(),true);prev.setOnClickListener{mediaController?.transportControls?.skipToPrevious()}
        val toggle=txt(if(mediaPlay)"Ⅱ" else "▶",20f,0xFF3C765D.toInt(),true);toggle.setOnClickListener{
            if(mediaController==null){try{startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}catch(_:Exception){}}
            else if(mediaPlay)mediaController?.transportControls?.pause() else mediaController?.transportControls?.play()
            toggle.text=if(mediaPlay)"▶" else "Ⅱ";mediaPlay=!mediaPlay
        }
        val next=txt("›",24f,0xFF37343A.toInt(),true);next.setOnClickListener{mediaController?.transportControls?.skipToNext()}
        controls.addView(prev,LinearLayout.LayoutParams(dp(35f),dp(30f)));controls.addView(toggle,LinearLayout.LayoutParams(dp(35f),dp(30f)));controls.addView(next,LinearLayout.LayoutParams(dp(35f),dp(30f)))
        c.addView(controls)
        c.setOnClickListener {
            if(mediaController==null) {
                try { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch(_:Exception) {}
            } else {
                launchSpec(dockSpecs[2])
            }
        }
        return c
    }
    private fun appTile(a:AppEntry)=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setOnClickListener{launch(a.intent)}
        addView(ImageView(this@MainActivity).apply{setImageDrawable(a.icon);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(66f),dp(66f)))
        addView(txt(a.title,11f,Color.WHITE,true).apply{setShadowLayer(3f,0f,1f,0xAA382B2A.toInt())},LinearLayout.LayoutParams(-1,dp(25f)))
    }
    private fun dockIcon(a:AppEntry)=FrameLayout(this).apply{
        setOnClickListener{launch(a.intent)}
        addView(ImageView(this@MainActivity).apply{setImageDrawable(a.icon);scaleType=ImageView.ScaleType.FIT_CENTER},FrameLayout.LayoutParams(dp(51f),dp(51f),Gravity.CENTER))
    }
    private fun findApp(s:AppSpec):AppEntry?{
        val exact=s.packages.firstNotNullOfOrNull{p->apps[p]}
        if(exact!=null)return exact
        val all=apps.values
        return all.firstOrNull{a->s.aliases.any{a.title.equals(it,true)}}?:all.firstOrNull{a->s.aliases.any{a.title.contains(it,true)}}
    }
    private fun launchSpec(s:AppSpec){val a=findApp(s);if(a!=null)launch(a.intent)else Toast.makeText(this,s.title+" is not installed",Toast.LENGTH_SHORT).show()}
    private fun launch(i:Intent){try{startActivity(i)}catch(_:Exception){Toast.makeText(this,"Could not open this app",Toast.LENGTH_SHORT).show()}}

    private inner class ClockFace(context:android.content.Context):View(context){
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas){
            val s=min(width,height).toFloat();val cx=width/2f;val cy=height/2f;val r=s*.47f
            p.color=Color.WHITE;c.drawCircle(cx,cy,r,p);p.color=0xFFB5A99D.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=dp(1f).toFloat();c.drawCircle(cx,cy,r,p);p.style=Paint.Style.FILL
            p.color=0xFF38343A.toInt();p.textAlign=Paint.Align.CENTER;p.textSize=s*.10f;p.typeface=android.graphics.Typeface.DEFAULT_BOLD
            for(i in 1..12){val a=Math.PI*(i/6.0)-Math.PI/2;c.drawText(i.toString(),cx+(r*.78*cos(a)).toFloat(),cy+(r*.78*sin(a)).toFloat()+p.textSize*.34f,p)}
            val cal=java.util.Calendar.getInstance();val m=cal.get(java.util.Calendar.MINUTE);val h=cal.get(java.util.Calendar.HOUR)+m/60f
            p.strokeCap=Paint.Cap.ROUND;p.color=0xFF38343A.toInt();p.strokeWidth=dp(2.5f).toFloat()
            c.drawLine(cx,cy,cx+(r*.48*cos(h*Math.PI/6-Math.PI/2)).toFloat(),cy+(r*.48*sin(h*Math.PI/6-Math.PI/2)).toFloat(),p)
            p.strokeWidth=dp(1.7f).toFloat();c.drawLine(cx,cy,cx+(r*.68*cos(m*Math.PI/30-Math.PI/2)).toFloat(),cy+(r*.68*sin(m*Math.PI/30-Math.PI/2)).toFloat(),p)
            p.color=0xFFB68C5E.toInt();c.drawCircle(cx,cy,dp(3f).toFloat(),p)
        }
    }
    private inner class ReferenceWallpaper(context:android.content.Context):View(context){
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas){
            val w=width.toFloat();val h=height.toFloat()
            p.shader=LinearGradient(0f,0f,w,h,intArrayOf(0xFF9A765F.toInt(),0xFFE7D3BC.toInt(),0xFFC9C2C6.toInt(),0xFF70798D.toInt()),floatArrayOf(0f,.34f,.68f,1f),Shader.TileMode.CLAMP);c.drawRect(0f,0f,w,h,p);p.shader=null
            val curves=listOf(0.03f to 0xFFF4E5D1.toInt(),0.29f to 0xFFD8C7B9.toInt(),0.58f to 0xFFB7B5BF.toInt(),0.87f to 0xFF758196.toInt())
            curves.forEach{(x,color)->
                val path=Path().apply{moveTo(w*x,-h*.1f);cubicTo(w*(x+.18f),h*.24f,w*(x-.18f),h*.48f,w*(x-.22f),h*1.1f);lineTo(w*(x+.12f),h*1.1f);cubicTo(w*(x+.12f),h*.56f,w*(x+.48f),h*.26f,w*(x+.59f),-h*.1f);close()}
                p.setShadowLayer(dp(12f).toFloat(),0f,dp(4f).toFloat(),0x55352C2B);p.color=0x33231D2B;c.drawPath(path,p);p.clearShadowLayer()
                p.shader=LinearGradient(0f,0f,w,h,intArrayOf(color,0x00FFFFFF,color),null,Shader.TileMode.CLAMP);c.drawPath(path,p);p.shader=null
                p.color=0x99FFFFFF.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=dp(1f).toFloat();c.drawPath(path,p);p.style=Paint.Style.FILL
            }
            p.shader=LinearGradient(0f,0f,0f,h,0x11000000,0x22000000,Shader.TileMode.CLAMP);c.drawRect(0f,0f,w,h,p);p.shader=null
        }
    }
}

class MediaAccessService:NotificationListenerService()
