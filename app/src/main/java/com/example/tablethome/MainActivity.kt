package com.example.tablethome

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.content.ClipData
import android.view.DragEvent
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.*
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
        AppSpec("Samsung Notes", listOf("samsung notes","notes"), listOf("com.samsung.android.app.notes")),
        AppSpec("WhatsApp", listOf("whatsapp"), listOf("com.whatsapp"))
    )
    private val homeSpecs = listOf(
        AppSpec("Gallery",listOf("gallery","photos"),listOf("com.sec.android.gallery3d")),
        AppSpec("My Files",listOf("my files","files"),listOf("com.sec.android.app.myfiles")),
        AppSpec("Samsung Calendar",listOf("calendar"),listOf("com.samsung.android.calendar")),
        AppSpec("Google Maps",listOf("maps","google maps"),listOf("com.google.android.apps.maps")),
        AppSpec("Device Care",listOf("device care"),listOf("com.samsung.android.lool")),
        AppSpec("Camera",listOf("camera"),listOf("com.sec.android.app.camera")),
        AppSpec("Play Store",listOf("play store"),listOf("com.android.vending")),
        AppSpec("Gemini",listOf("gemini"),listOf("com.google.android.apps.bard")),
        AppSpec("ChatGPT",listOf("chatgpt"),listOf("com.openai.chatgpt")),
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
    private var homeApps:MutableList<AppEntry> = mutableListOf()
    private var extraApps:MutableList<AppEntry> = mutableListOf()
    private var page = 0
    private var arrangeMode = false
    private var wallpaperUri:Uri? = null
    private var photoUri:Uri? = null
    private var mediaTitle = "No media playing"
    private var mediaArtist = "Start playback in Spotify"
    private var mediaController:MediaController? = null
    private var rootFrame:SwipeFrame? = null
    private fun dp(v:Float)=(v*resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.setBackgroundDrawableResource(android.R.color.black);if(android.os.Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);if(android.os.Build.VERSION.SDK_INT>=28)window.attributes=window.attributes.apply{layoutInDisplayCutoutMode=android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES};hideBars();wallpaperUri=getPreferences(0).getString("wallpaper",null)?.let{Uri.parse(it)};loadApps();refreshMedia();render()}
    override fun onResume(){super.onResume();hideBars();refreshMedia();if(rootFrame!=null)render()}
    @Deprecated("Deprecated in Android API")
    override fun onBackPressed(){if(arrangeMode){arrangeMode=false;render()}else super.onBackPressed()}
    @Suppress("DEPRECATION")
    private fun hideBars(){window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION}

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
        homeApps=homeSpecs.mapNotNull{find(it)}.distinctBy{it.pkg}.toMutableList()
        extraApps=extraSpecs.mapNotNull{find(it)}.filter{a->(homeApps+dockSpecs.mapNotNull{find(it)}).none{it.pkg==a.pkg}}.distinctBy{it.pkg}.toMutableList()
        val prefs=getPreferences(0)
        fun restore(list:MutableList<AppEntry>,key:String){val order=prefs.getString(key,"")!!.split(",").filter{it.isNotBlank()};if(order.isNotEmpty()){val rank=order.withIndex().associate{it.value to it.index};list.sortBy{rank[it.pkg]?:Int.MAX_VALUE}}}
        restore(homeApps,"home_order");restore(extraApps,"extra_order")
        apps.clear();(homeApps+extraApps+dockSpecs.mapNotNull{find(it)}).forEach{apps[it.pkg]=it}
    }

    private fun refreshMedia(){mediaTitle="Open Spotify";mediaArtist="Tap to start listening"}

    private inner class SwipeFrame:FrameLayout(this){
        private var sx=0f;private var sy=0f;private var swiping=false
        private val slop=ViewConfiguration.get(this@MainActivity).scaledTouchSlop
        override fun dispatchTouchEvent(ev:MotionEvent):Boolean{
            if(ev.action==MotionEvent.ACTION_DOWN){sx=ev.x;sy=ev.y;swiping=false}
            if(ev.action==MotionEvent.ACTION_MOVE){
                val dx=ev.x-sx;val dy=ev.y-sy
                if(!arrangeMode&&abs(dx)>maxOf(slop,dp(24f))&&abs(dx)>abs(dy)*1.15f) swiping=true
                if(swiping) return true
            }
            if(ev.action==MotionEvent.ACTION_UP&&swiping){
                val dx=ev.x-sx
                val next=if(dx<0&&page<1)1 else if(dx>0&&page>0)0 else page
                if(next!=page){page=next;render()}
                return true
            }
            if(ev.action==MotionEvent.ACTION_CANCEL){swiping=false}
            return super.dispatchTouchEvent(ev)
        }
    }

    private fun render(){
        val root=SwipeFrame();rootFrame=root
        if(wallpaperUri!=null){val wallpaper=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;setImageURI(wallpaperUri)};root.addView(wallpaper,FrameLayout.LayoutParams(-1,-1))}else root.addView(ReferenceWallpaper(this),FrameLayout.LayoutParams(-1,-1))
        root.setOnDragListener { _, e -> if(e.action==DragEvent.ACTION_DROP){val pkg=e.clipData.getItemAt(0).text.toString();val item=(homeApps+extraApps).firstOrNull{it.pkg==pkg};if(item!=null){if(page==0){extraApps.remove(item);if(!homeApps.contains(item))homeApps.add(item)}else{homeApps.remove(item);if(!extraApps.contains(item))extraApps.add(item)};saveAppOrder();render()};true}else e.action==DragEvent.ACTION_DRAG_STARTED||e.action==DragEvent.ACTION_DRAG_ENTERED||e.action==DragEvent.ACTION_DRAG_EXITED||e.action==DragEvent.ACTION_DRAG_ENDED }
        val pageLayout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(22f),0,dp(22f),0);clipChildren=false;clipToPadding=false}
        root.addView(pageLayout,FrameLayout.LayoutParams(-1,-1))

        val status=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(15f),0,dp(15f),0)}
        status.addView(txt(SimpleDateFormat("h:mm a  EEE, MMM d",Locale.getDefault()).format(Date()),11f,Color.WHITE,true,Gravity.START),LinearLayout.LayoutParams(0,dp(24f),1f))
        val wallpaperBtn=txt("◉",17f,Color.WHITE,true,Gravity.END).apply{setOnClickListener{pickWallpaper()};contentDescription="Choose wallpaper"}
        status.addView(wallpaperBtn,LinearLayout.LayoutParams(dp(40f),dp(24f)))
        status.addView(txt("Wi-Fi     100%  ▰",11f,Color.WHITE,true,Gravity.END))
        pageLayout.addView(status)

        if(page==0){
            val widgets=LinearLayout(this).apply{
                orientation=LinearLayout.HORIZONTAL
                gravity=Gravity.CENTER
                setPadding(0,dp(12f),0,dp(14f))
            }
            val left=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER}
            left.addView(clockWidget(),LinearLayout.LayoutParams(0,dp(164f),1f).apply{rightMargin=dp(7f)})
            left.addView(mapsWidget(),LinearLayout.LayoutParams(0,dp(164f),1f).apply{leftMargin=dp(7f)})
            widgets.addView(left,LinearLayout.LayoutParams(0,dp(164f),2.15f).apply{rightMargin=dp(10f)})
            widgets.addView(photoWidget(),LinearLayout.LayoutParams(0,dp(164f),2.0f).apply{rightMargin=dp(10f)})
            widgets.addView(nowPlayingWidget(),LinearLayout.LayoutParams(0,dp(164f),2.65f))
            pageLayout.addView(widgets)
        }else{
            val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(18f),dp(10f),0,dp(12f))}
            
        }

        val current=if(page==0)homeApps else extraApps
        val grid=GridLayout(this).apply{columnCount=6;rowCount=2;alignmentMode=GridLayout.ALIGN_BOUNDS;useDefaultMargins=false;setPadding(dp(3f),dp(2f),dp(3f),0)}
        current.take(12).forEach{app->
            grid.addView(appTile(app),GridLayout.LayoutParams().apply{
                width=0;height=dp(108f);columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f)
                setMargins(dp(3f),dp(1f),dp(3f),dp(1f))
            })
        }
        pageLayout.addView(grid,LinearLayout.LayoutParams(-1,-2))

        val bottom=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
        val dots=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;setPadding(0,dp(1f),0,dp(7f))}
        for(i in 0..1){
            val dot=View(this).apply{background=android.graphics.drawable.GradientDrawable().apply{shape=android.graphics.drawable.GradientDrawable.OVAL;setColor(if(i==page)Color.WHITE else 0x99FFFFFF.toInt())};setOnClickListener{page=i;render()}}
            dots.addView(dot,LinearLayout.LayoutParams(dp(if(i==page)9f else 7f),dp(if(i==page)9f else 7f)).apply{leftMargin=dp(4f);rightMargin=dp(4f)})
        }
        bottom.addView(dots)
        val dock=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER
            background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0x99F5FAFF.toInt(),0x66D5E3EF.toInt(),0x66AABCCF.toInt())).apply{
                cornerRadius=dp(38f).toFloat()
                setStroke(dp(1f),0x88FFFFFF.toInt())
            }
            elevation=dp(12f).toFloat()
            setPadding(dp(20f),dp(7f),dp(20f),dp(7f))
        }
        dockSpecs.forEach { spec ->
            val entry=findApp(spec)
            if(entry!=null){
                val slot=LinearLayout(this).apply{
                    orientation=LinearLayout.VERTICAL
                    gravity=Gravity.CENTER
                    setOnClickListener{launch(entry.intent)}
                    setOnLongClickListener{showAppMenu(entry,this);true}
                    addView(ImageView(this@MainActivity).apply{
                        setImageDrawable(entry.icon);scaleType=ImageView.ScaleType.FIT_CENTER
                    },LinearLayout.LayoutParams(dp(51f),dp(51f)))
                }
                dock.addView(slot,LinearLayout.LayoutParams(0,dp(62f),1f))
            }
        }
        bottom.addView(dock,LinearLayout.LayoutParams((resources.displayMetrics.widthPixels*.94f).toInt(),dp(88f)))

        pageLayout.addView(View(this),LinearLayout.LayoutParams(-1,0,1f))
        pageLayout.addView(bottom)
        setContentView(root)
    }

    private fun pickWallpaper(){val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="image/*"};startActivityForResult(i,201)}
    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode==RESULT_OK){val u=data?.data?:return;if(requestCode==201){try{contentResolver.takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION)}catch(_:Exception){};wallpaperUri=u;getPreferences(0).edit().putString("wallpaper",u.toString()).apply();render()}else if(requestCode==202){photoUri=u;render()}}}
    private fun loadGalleryPhoto(view:ImageView){val selected=photoUri;if(selected!=null){try{view.setImageURI(selected)}catch(_:Exception){view.setImageResource(android.R.drawable.ic_menu_gallery)}}else view.setImageResource(android.R.drawable.ic_menu_gallery)}
    private fun openSatelliteMap(){try{val uri=Uri.parse("https://www.google.com/maps/@?api=1&map_action=map&query=My+Location&basemap=satellite");startActivity(Intent(Intent.ACTION_VIEW,uri).apply{setPackage("com.google.android.apps.maps")})}catch(_:Exception){launchSpec(homeSpecs[3])}}

    private fun showAppMenu(a:AppEntry,anchor:View){val popup=PopupMenu(this,anchor);popup.menu.add("Open").setOnMenuItemClickListener{launch(a.intent);true};popup.menu.add("Arrange apps").setOnMenuItemClickListener{arrangeMode=true;Toast.makeText(this,"Long-press an icon and drag it to a new position",Toast.LENGTH_LONG).show();render();true};popup.menu.add("App info").setOnMenuItemClickListener{startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.pkg)));true};popup.menu.add("Move to "+if(page==0)"page 2" else "page 1").setOnMenuItemClickListener{if(page==0){homeApps.remove(a);extraApps.add(a)}else{extraApps.remove(a);homeApps.add(a)};saveAppOrder();render();true};popup.menu.add("Uninstall (if allowed)").setOnMenuItemClickListener{startActivity(Intent(Intent.ACTION_DELETE,Uri.parse("package:"+a.pkg)));true};popup.show()}
    private fun saveAppOrder(){getPreferences(0).edit().putString("home_order",homeApps.joinToString(","){it.pkg}).putString("extra_order",extraApps.joinToString(","){it.pkg}).apply()}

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
        val c=card().apply{setPadding(dp(8f),dp(8f),dp(8f),dp(8f))}
        c.setBackgroundColor(Color.TRANSPARENT)
        c.addView(ClockFace(this),LinearLayout.LayoutParams(-1,0,1f))
        c.addView(txt(SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(Date()),10f,0xFF514C50.toInt(),true))
        return c
    }
    private fun mapsWidget():View{
        val c=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
            setPadding(dp(12f),dp(12f),dp(12f),dp(10f))
            background=android.graphics.drawable.GradientDrawable().apply{setColor(0xE9F0F2F2.toInt());cornerRadius=dp(24f).toFloat();setStroke(dp(1f),0xBFFFFFFF.toInt())}
            elevation=dp(8f).toFloat()
        }
        c.addView(txt("⌖",48f,0xFF245E77.toInt(),true))
        c.addView(txt("MY LOCATION",10f,0xFF35464D.toInt(),true))
        c.addView(txt("Open satellite view ↗",9f,0xFF53666D.toInt(),false))
        c.setOnClickListener{openSatelliteMap()}
        return c
    }
    private fun photoWidget():View{
        val c=FrameLayout(this).apply{
            background=android.graphics.drawable.GradientDrawable().apply{setColor(0xFF303D42.toInt());cornerRadius=dp(24f).toFloat();setStroke(dp(1f),0xBFFFFFFF.toInt())}
            clipToOutline=true;elevation=dp(8f).toFloat()
        }
        val photo=ImageView(this).apply{scaleType=ImageView.ScaleType.CENTER_CROP;setBackgroundColor(0xFF82939A.toInt());loadGalleryPhoto(this)}
        c.addView(photo,FrameLayout.LayoutParams(-1,-1))
        val overlay=TextView(this).apply{text="PHOTOS  ·  CHOOSE IMAGE";textSize=9f;setTextColor(Color.WHITE);setTypeface(typeface,android.graphics.Typeface.BOLD);gravity=Gravity.CENTER_VERTICAL;setPadding(dp(12f),0,dp(8f),0);setShadowLayer(3f,0f,1f,Color.BLACK);background=android.graphics.drawable.GradientDrawable().apply{setColor(0x990F171B.toInt());cornerRadius=dp(14f).toFloat()}}
        c.addView(overlay,FrameLayout.LayoutParams(-1,dp(32f),Gravity.BOTTOM))
        c.setOnClickListener{startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply{type="image/*"},202)}
        return c
    }
    private fun nowPlayingWidget():View{
        val c=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(16f),dp(12f),dp(16f),dp(12f))
            background=android.graphics.drawable.GradientDrawable().apply{setColor(0xD91C2228.toInt());cornerRadius=dp(24f).toFloat();setStroke(dp(1f),0x77FFFFFF.toInt())}
            elevation=dp(8f).toFloat()
        }
        c.addView(txt("NOW PLAYING",10f,0xFFE8E9EA.toInt(),true,Gravity.START))
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        val art=FrameLayout(this).apply{
            background=android.graphics.drawable.GradientDrawable().apply{setColor(0xFF394B4E.toInt());cornerRadius=dp(15f).toFloat()}
            addView(TextView(this@MainActivity).apply{text="♫";textSize=36f;gravity=Gravity.CENTER;setTextColor(0xFFE8C66A.toInt())},FrameLayout.LayoutParams(-1,-1))
        }
        row.addView(art,LinearLayout.LayoutParams(dp(76f),dp(76f)).apply{rightMargin=dp(13f)})
        val meta=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_VERTICAL}
        meta.addView(txt("Your music",15f,Color.WHITE,true,Gravity.START))
        meta.addView(txt("Continue listening on Spotify",10f,0xFFCED5D8.toInt(),false,Gravity.START))
        row.addView(meta,LinearLayout.LayoutParams(0,-2,1f))
        c.addView(row,LinearLayout.LayoutParams(-1,0,1f))
        val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        controls.addView(txt("‹‹",22f,Color.WHITE,true))
        controls.addView(View(this),LinearLayout.LayoutParams(0,dp(1f),1f))
        controls.addView(txt("▶",18f,0xFFE8C66A.toInt(),true))
        controls.addView(View(this),LinearLayout.LayoutParams(0,dp(1f),1f))
        controls.addView(txt("››",22f,Color.WHITE,true))
        c.addView(controls,LinearLayout.LayoutParams(-1,dp(34f)))
        c.setOnClickListener{launchSpec(dockSpecs[2])}
        return c
    }

    private inner class ScenicPreview(context:android.content.Context):View(context){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas:Canvas){
            val w=width.toFloat();val h=height.toFloat()
            paint.shader=LinearGradient(0f,0f,0f,h,0xFFFFD79B.toInt(),0xFF547B9A.toInt(),Shader.TileMode.CLAMP)
            canvas.drawRect(0f,0f,w,h,paint);paint.shader=null
            paint.color=0xFFFFE6A5.toInt();canvas.drawCircle(w*.5f,h*.43f,min(w,h)*.12f,paint)
            paint.shader=LinearGradient(0f,h*.48f,0f,h,0xFF547F9D.toInt(),0xFF183F61.toInt(),Shader.TileMode.CLAMP)
            canvas.drawRect(0f,h*.5f,w,h,paint);paint.shader=null
            paint.color=0x66FFFFFF;paint.strokeWidth=dp(1f).toFloat()
            for(i in 0..4){val y=h*(.58f+i*.075f);canvas.drawLine(w*.08f,y,w*.92f,y+dp(2f),paint)}
            paint.color=0xFF3E302C.toInt()
            val trunk=Path().apply{moveTo(w*.78f,h*.82f);lineTo(w*.8f,h*.45f);lineTo(w*.82f,h*.82f);close()}
            canvas.drawPath(trunk,paint)
            paint.color=0xFF263B32.toInt()
            for(i in 0..4){val y=h*(.46f+i*.045f);canvas.drawOval(w*(.66f-i*.035f),y,w*(.92f+i*.02f),y+h*.12f,paint)}
        }
    }
    private inner class SatellitePreview(context:android.content.Context):View(context){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas:Canvas){val w=width.toFloat();val h=height.toFloat();paint.shader=LinearGradient(0f,0f,w,h,0xFF425A50.toInt(),0xFF182B31.toInt(),Shader.TileMode.CLAMP);canvas.drawRect(0f,0f,w,h,paint);paint.shader=null;paint.color=0xFF6D806B.toInt();for(i in 0..5){val x=w*(i/5f);canvas.drawOval(x-w*.12f,h*.08f,x+w*.10f,h*.42f,paint)};paint.color=0xFF293F47.toInt();canvas.drawRect(w*.43f,0f,w*.57f,h,paint);canvas.drawRect(0f,h*.42f,w,h*.56f,paint);paint.color=Color.WHITE;paint.textAlign=Paint.Align.CENTER;paint.textSize=dp(10f).toFloat();canvas.drawText("SATELLITE · OPEN MAPS",w/2f,h*.84f,paint)}
    }

    private inner class MapPreview(context:android.content.Context):View(context){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas:Canvas){
            val w=width.toFloat();val h=height.toFloat()
            paint.color=0xFFDDE9D9.toInt();canvas.drawRect(0f,0f,w,h,paint)
            paint.color=0xFFBFD8B9.toInt()
            canvas.drawRect(w*.05f,h*.08f,w*.38f,h*.38f,paint)
            canvas.drawRect(w*.62f,h*.55f,w*.96f,h*.9f,paint)
            paint.color=0xFFFFFFFF.toInt();paint.strokeWidth=dp(5f).toFloat()
            for(i in 1..3){canvas.drawLine(w*i/4f,0f,w*i/4f,h,paint);canvas.drawLine(0f,h*i/4f,w,h*i/4f,paint)}
            paint.color=0xFF8AB7D2.toInt();paint.strokeWidth=dp(3f).toFloat()
            val route=Path().apply{moveTo(w*.05f,h*.8f);cubicTo(w*.3f,h*.55f,w*.6f,h*.72f,w*.95f,h*.18f)}
            canvas.drawPath(route,paint)
            paint.color=0xFF3188D8.toInt();canvas.drawCircle(w*.53f,h*.48f,dp(8f).toFloat(),paint)
            paint.color=Color.WHITE;canvas.drawCircle(w*.53f,h*.48f,dp(3f).toFloat(),paint)
        }
    }

    private fun appTile(a:AppEntry)=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;tag=a.pkg
        setOnClickListener{if(!arrangeMode)launch(a.intent)}
        setOnLongClickListener{
            if(arrangeMode){startDragAndDrop(ClipData.newPlainText("app",a.pkg),View.DragShadowBuilder(this),a,0);true}
            else{showAppMenu(a,this);true}
        }
        setOnDragListener{_,e->
            if(e.action==DragEvent.ACTION_DROP){
                val from=e.localState as? AppEntry
                if(from!=null&&from.pkg!=a.pkg){
                    val source=if(homeApps.contains(from))homeApps else extraApps
                    val target=if(homeApps.contains(a))homeApps else extraApps
                    source.remove(from)
                    val index=target.indexOf(a).coerceAtLeast(0)
                    target.add(index,from);saveAppOrder();render()
                };true
            }else e.action==DragEvent.ACTION_DRAG_STARTED||e.action==DragEvent.ACTION_DRAG_ENTERED||e.action==DragEvent.ACTION_DRAG_EXITED||e.action==DragEvent.ACTION_DRAG_ENDED
        }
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
            p.color=0xFF101010.toInt();c.drawCircle(cx,cy,r,p);p.color=0xFFE7B83E.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=dp(1f).toFloat();c.drawCircle(cx,cy,r,p);p.style=Paint.Style.FILL
            p.color=0xFFE7B83E.toInt();p.textAlign=Paint.Align.CENTER;p.textSize=s*.10f;p.typeface=android.graphics.Typeface.DEFAULT_BOLD
            for(i in 1..12){val a=Math.PI*(i/6.0)-Math.PI/2;c.drawText(i.toString(),cx+(r*.78*cos(a)).toFloat(),cy+(r*.78*sin(a)).toFloat()+p.textSize*.34f,p)}
            val cal=java.util.Calendar.getInstance();val m=cal.get(java.util.Calendar.MINUTE);val h=cal.get(java.util.Calendar.HOUR)+m/60f
            p.strokeCap=Paint.Cap.ROUND;p.color=0xFFE7B83E.toInt();p.strokeWidth=dp(2.5f).toFloat()
            c.drawLine(cx,cy,cx+(r*.48*cos(h*Math.PI/6-Math.PI/2)).toFloat(),cy+(r*.48*sin(h*Math.PI/6-Math.PI/2)).toFloat(),p)
            p.strokeWidth=dp(1.7f).toFloat();c.drawLine(cx,cy,cx+(r*.68*cos(m*Math.PI/30-Math.PI/2)).toFloat(),cy+(r*.68*sin(m*Math.PI/30-Math.PI/2)).toFloat(),p)
            p.color=0xFFE7B83E.toInt();c.drawCircle(cx,cy,dp(3f).toFloat(),p)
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
