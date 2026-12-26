package dev.vitreo.launcher.ui

import android.content.Intent
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.provider.Settings
import android.view.KeyEvent
import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vitreo.launcher.core.*
import dev.vitreo.launcher.data.*
import dev.vitreo.launcher.graphics.WallpaperStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

private val edge = Brush.linearGradient(listOf(Color(0xe5ffffff),Color(0x518bb9ec),Color(0x31b3ddff),Color(0x9bc0e6ff),Color(0xbeffffff)))
internal fun Modifier.rim(shape:Shape)=border(1.dp,edge,shape)
private val sheen=Brush.verticalGradient(listOf(Color(0x78ceeaff),Color(0x57255086),Color(0x86051c37),Color(0x924470a7)))
internal fun Modifier.crystalIcon(shape:Shape,size:Dp,solid:Boolean):Modifier =
    clip(if(dev.vitreo.launcher.graphics.DevicePerformanceTier.economy) RoundedCornerShape(24) else shape).background(if(solid) Color(0xff0e2d50) else Color(0x5916355e))
        .background(sheen).rim(if(dev.vitreo.launcher.graphics.DevicePerformanceTier.economy) RoundedCornerShape(24) else shape)
        .padding(size*.123f).clip(if(dev.vitreo.launcher.graphics.DevicePerformanceTier.economy) RoundedCornerShape(24) else IconShape)

@Composable internal fun Modifier.settingsBackdrop():Modifier {
    val env=LocalGlass.current
    val bg=MaterialTheme.colorScheme.background
    val image=env.frame?.frosted
    if(LocalCyber.current || env.appearance.iosClassic || env.appearance.opaquePanels || image==null) return background(bg)
    val bmp=remember(image){image.asImageBitmap()}
    return background(bg).drawWithCache {
        val target=IntSize(size.width.toInt().coerceAtLeast(1),size.height.toInt().coerceAtLeast(1))
        val grad=Brush.verticalGradient(listOf(bg.copy(alpha=.46f),bg.copy(alpha=.68f),bg.copy(alpha=.90f)))
        onDrawBehind { drawImage(bmp,dstSize=target,filterQuality=FilterQuality.Low);drawRect(grad) }
    }
}

@Composable internal fun RowGlyph(title:String) {
    val (icon,color)=when(title){
        "Phone Settings" -> Icons.Outlined.Settings to 0xff487ecc
        "Axiom Space" -> Icons.Outlined.Lock to 0xff4261cb
        "Themes & Icons" -> Icons.Outlined.Palette to 0xff9762ee
        "Home Screen" -> Icons.Outlined.Home to 0xff408cf6
        "App Library" -> Icons.Outlined.Apps to 0xff7343c1
        "Wallpaper" -> Icons.Outlined.Landscape to 0xff19a689
        "Motion & Glass" -> Icons.Outlined.Layers to 0xff1978ec
        "Widgets" -> Icons.Outlined.Widgets to 0xffcc7826
        "Lock Screen" -> Icons.Outlined.Lock to 0xff485bc1
        "Status Bar & Notifications","Notifications" -> Icons.Outlined.Notifications to 0xffde5e47
        "Dynamic Island" -> Icons.Outlined.Circle to 0xff374359
        "Control Center" -> Icons.Outlined.Tune to 0xff3386d8
        "Wi-Fi" -> Icons.Outlined.Wifi to 0xff3277ef
        "Bluetooth" -> Icons.Outlined.Bluetooth to 0xff357af5
        "Connections" -> Icons.Outlined.Language to 0xff426bff
        "Sounds and vibration" -> Icons.Outlined.VolumeUp to 0xff785cd8
        "Battery" -> Icons.Outlined.BatteryFull to 0xff17a780
        "Display" -> Icons.Outlined.LightMode to 0xff99b824
        "Apps" -> Icons.Outlined.Apps to 0xff2577e5
        else -> return
    }
    Box(Modifier.padding(end=11.dp).size(30.dp).background(Color(color),RoundedCornerShape(9.dp)),contentAlignment=Alignment.Center){
        Icon(icon,null,Modifier.size(20.dp),tint=Color.White)
    }
}

@Composable internal fun PhonePanel(){
    val ctx=LocalContext.current
    var query by remember {mutableStateOf("")}
    OutlinedTextField(query,{query=it},singleLine=true,placeholder={ Text("Search settings") },
        shape=RoundedCornerShape(26.dp),modifier=Modifier.fillMaxWidth().padding(bottom=14.dp))
    val groups=remember{listOf(
        listOf("Connections" to Settings.ACTION_WIRELESS_SETTINGS,"Wi-Fi" to Settings.ACTION_WIFI_SETTINGS,
            "Bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,"SIM & mobile networks" to Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
        listOf("Sounds and vibration" to Settings.ACTION_SOUND_SETTINGS,"Notifications" to "android.settings.ALL_APPS_NOTIFICATION_SETTINGS",
            "Do Not Disturb" to "android.settings.ZEN_MODE_SETTINGS"),
        listOf("Display" to Settings.ACTION_DISPLAY_SETTINGS,"Battery" to "android.intent.action.POWER_USAGE_SUMMARY",
            "Battery saver" to Settings.ACTION_BATTERY_SAVER_SETTINGS,"Storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        listOf("Apps" to Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,"Default Home App" to Settings.ACTION_HOME_SETTINGS,
            "Security" to Settings.ACTION_SECURITY_SETTINGS,"Privacy" to Settings.ACTION_PRIVACY_SETTINGS,
            "Accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,"About phone" to Settings.ACTION_DEVICE_INFO_SETTINGS,
            "All Android settings" to Settings.ACTION_SETTINGS)
    )}
    val matches=groups.map{group->group.filter{it.first.contains(query.trim(),true)}}.filter{it.isNotEmpty()}
    if(matches.isEmpty())Text("No matching settings")
    matches.forEach{group->
        IosGroup {
            group.forEachIndexed{i,(label,action)->
                if(i>0)IosDivider()
                IosRow(label){
                    runCatching{ctx.startActivity(Intent(action))}.onFailure{
                        Toast.makeText(ctx,"Opening Android Settings",Toast.LENGTH_SHORT).show()
                        runCatching{ctx.startActivity(Intent(Settings.ACTION_SETTINGS))}
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
    SettingsFootnote("Each shortcut opens your device’s own settings. Available controls depend on your phone.")
}

@Composable internal fun SceneAnimation(id:Int, dim:Float, running:Boolean) {
    val ctx=LocalContext.current
    val animated by produceState<AnimatedImageDrawable?>(null,id) {
        value=null
        value=withContext(Dispatchers.IO){
            runCatching{ ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.resources,
                requireNotNull(WallpaperStore.builtinResource(id)))) as? AnimatedImageDrawable }.getOrNull()
        }
    }
    val scene=animated ?: return
    DisposableEffect(scene,running){
        if(running){scene.repeatCount=AnimatedImageDrawable.REPEAT_INFINITE;scene.start()}else scene.stop()
        onDispose{scene.stop()}
    }
    AndroidView(factory={ImageView(it).apply{scaleType=ImageView.ScaleType.CENTER_CROP}},
        modifier=Modifier.fillMaxSize(),update={if(it.drawable!==scene)it.setImageDrawable(scene)})
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=dim)))
}

@Composable internal fun ScenePicker(a:Appearance,update:(Appearance)->Unit) {
    val ctx=LocalContext.current
    for(id in 14..16){
        val image by produceState<android.graphics.Bitmap?>(null,id) {
            value=withContext(Dispatchers.IO){runCatching{WallpaperStore(ctx).thumbnail(id)}.getOrNull()}
        }
        val selected = !a.usePhoto && a.palette==id
        val shape=RoundedCornerShape(23.dp)
        Box(Modifier.fillMaxWidth().height(122.dp).clip(shape).rim(shape)
            .clickable { update(a.copy(usePhoto=false,palette=id)) }){
            image?.let{Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color(0x96021a38)))))
            Text(WALLPAPER_NAMES[id],color=Color.White,fontSize=18.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.align(Alignment.BottomStart).padding(15.dp))
            Icon(if(selected)Icons.Outlined.CheckCircle else Icons.Outlined.PlayCircle,if(selected)"Selected" else "Set wallpaper",
                modifier=Modifier.align(Alignment.CenterEnd).padding(15.dp).size(32.dp),tint=Color.White)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable internal fun CrystalDrawer(records:List<AppRecord>, apps:Map<String,AppRecord>, search:()->Unit,
    launch:(String,Rect?)->Unit,actions:(String,Rect?)->Unit,groups:()->Unit){
    val a=LocalGlass.current.appearance
    val recent=remember(records){records.filter{it.installedAt>0}.sortedByDescending{it.installedAt}.take(4)}
    val rest=remember(records,recent){ records.filterNot{it in recent} }
    val ink=LocalGlassContentColor.current
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp).testTag("app_library")){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("All apps",fontSize=29.sp,fontWeight=FontWeight.Bold,color=ink,modifier=Modifier.weight(1f))
            IconButton(onClick=groups){Icon(Icons.Outlined.Folder,"Show categories",tint=ink)}
        }
        GlassPanel(Modifier.fillMaxWidth().height(48.dp).clickable(onClick=search),radius=24f,tint=.34f){
            Row(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Outlined.Search,null,tint=ink)
                Text("Search apps",color=ink,modifier=Modifier.padding(start=8.dp))
            }
        }
        BoxWithConstraints(Modifier.weight(1f)){
            val columns=(maxWidth.value/79).toInt().coerceIn(3,8)
            val icon=(if(a.libraryIconSize>0f)a.libraryIconSize else a.iconSize).dp.coerceAtMost(maxWidth/columns-10.dp)
            LazyVerticalGrid(GridCells.Fixed(columns),Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=12.dp),
                verticalArrangement=Arrangement.spacedBy(10.dp)){
                if(recent.isNotEmpty()){
                    item(span={GridItemSpan(maxLineSpan)}){Text("Recently added",color=ink,fontWeight=FontWeight.SemiBold)}
                    items(recent,key={it.id}){ app->LauncherTile(HomeEntry.App(app.id),apps,icon,true,
                        Modifier.fillMaxWidth(),onClick={launch(app.id,it)},onActions={actions(app.id,it)})}
                    item(span={GridItemSpan(maxLineSpan)}){HorizontalDivider(color=ink.copy(alpha=.24f))}
                }
                items(rest,key={it.id}){ app->LauncherTile(HomeEntry.App(app.id),apps,icon,true,
                    Modifier.fillMaxWidth(),onClick={launch(app.id,it)},onActions={actions(app.id,it)})}
            }
        }
    }
}

@Composable internal fun CrystalHero(time:Long, modifier:Modifier, clock:()->Unit, date:()->Unit){
    val ctx=LocalContext.current
    val media=SystemBridge.state.collectAsStateWithLifecycle().value.media
    val ink=LocalGlassContentColor.current
    val locale=Locale.getDefault()
    val day=remember(time/60000,locale){SimpleDateFormat("EEEE, d MMMM",locale).format(Date(time))}
    val hour=remember(time/60000,locale){android.text.format.DateFormat.getTimeFormat(ctx).format(Date(time))}
    val txt=hour.replace(Regex("(?i)\\s*(am|pm)$"),"")
    val ampm=hour.removePrefix(txt).trim()
    val active=media.available
    fun open(){
        if(!SystemBridge.openPlayer())runCatching{ctx.startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_MUSIC))}
            .onFailure{Toast.makeText(ctx,"Open your music app to start playback",Toast.LENGTH_SHORT).show()}
    }
    Box(modifier) {
    IconButton(onClick={ctx.startActivity(Intent(ctx,SpaceActivity::class.java))},
        modifier=Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color(0x5724527f),RoundedCornerShape(24.dp)).rim(RoundedCornerShape(24.dp))) {
        Icon(Icons.Outlined.Lock,"Axiom Space",tint=Color.White)
    }
    Column(Modifier.fillMaxSize().padding(horizontal=11.dp,vertical=4.dp)){
        Text(day,color=ink,modifier=Modifier.clickable(onClick=date),fontWeight=FontWeight.Medium,fontSize=16.sp,maxLines=1)
        Row(Modifier.weight(1f).clickable(onClick=clock),verticalAlignment=Alignment.CenterVertically){
            Text(txt,fontSize=62.sp,lineHeight=66.sp,letterSpacing=(-2).sp,fontWeight=FontWeight.Light,
                maxLines=1,color=ink,style=androidx.compose.ui.text.TextStyle(shadow=Shadow(Color(0x6000183a),blurRadius=9f)))
            if(ampm.isNotBlank())Text(ampm,modifier=Modifier.padding(start=8.dp),fontSize=15.sp,color=ink)
        }
        GlassPanel(Modifier.fillMaxWidth().height(64.dp),radius=24f,tint=.42f){
            Row(Modifier.fillMaxSize().clickable{open()}.padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
                val cover=media.artwork
                if(cover!=null) Image(cover.asImageBitmap(),null,Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)),contentScale=ContentScale.Crop)
                else Icon(Icons.Outlined.MusicNote,null,Modifier.size(32.dp),tint=Color.White)
                Column(Modifier.weight(1f).padding(horizontal=7.dp)){
                    Text(if(active)media.title else "Music",color=Color.White,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(if(active)media.artist else "Open player",color=Color(0xffccdef4),fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(active) {
                    @Composable fun button(key:Int,description:String,icon:androidx.compose.ui.graphics.vector.ImageVector){
                        IconButton(onClick={if(!SystemBridge.command(key))open()}){Icon(icon,description,tint=Color.White)}
                    }
                    button(KeyEvent.KEYCODE_MEDIA_PREVIOUS,"Previous",Icons.Outlined.SkipPrevious)
                    button(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,"Play or pause",if(media.playing)Icons.Outlined.Pause else Icons.Outlined.PlayArrow)
                    button(KeyEvent.KEYCODE_MEDIA_NEXT,"Next",Icons.Outlined.SkipNext)
                }else Icon(Icons.Outlined.PlayArrow,"Open player",Modifier.size(30.dp),tint=Color.White)
            }
        }
    }
}
}
