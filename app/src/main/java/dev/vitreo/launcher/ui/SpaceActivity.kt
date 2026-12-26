package dev.vitreo.launcher.ui

import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Bundle
import android.os.CancellationSignal
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.security.SecureRandom
import java.util.Base64

class SpaceActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("space_v1", MODE_PRIVATE) }
    private var prompt:CancellationSignal?=null
    private var open by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var error by mutableStateOf("")
    private var mode by mutableStateOf("PIN")
    private var enrolled by mutableStateOf(false)
    private var value by mutableStateOf("")
    private var confirmation by mutableStateOf("")
    private var epoch=0

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enrolled=prefs.contains("hash")
        mode=prefs.getString("mode","PIN") ?: "PIN"
        setContent {
            VitreoTheme(style=2) {
                val shape=RoundedCornerShape(32.dp)
                val bg=Brush.linearGradient(listOf(Color(0xff103661),Color(0xff23649a),Color(0xff061329),Color(0xff17304d)))
                Column(Modifier.fillMaxSize().background(bg).safeDrawingPadding().imePadding()
                    .padding(horizontal=16.dp,vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
                        Icon(Icons.Outlined.Lock,null,tint=Color.White)
                        Text("Axiom Space",color=Color.White,modifier=Modifier.weight(1f).padding(start=10.dp),fontSize=23.sp)
                        TextButton(onClick={ finish() }) { Text(if(open)"Lock" else "Close",color=Color.White) }
                    }
                    Column(Modifier.fillMaxWidth().weight(1f).clip(shape).background(Color(0x56061128)).rim(shape).padding(18.dp),
                        horizontalAlignment=Alignment.CenterHorizontally){
                        if(open) Shortcuts() else Gate()
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if(prompt==null) {
            epoch++
            open=false
            value=""
            confirmation=""
            finish()
        }
    }
    override fun onDestroy() {
        epoch++
        prompt?.cancel()
        super.onDestroy()
    }
    private fun clearFailures(){prefs.edit().remove("until").remove("fails").apply()}
    private fun authorize(reset:Boolean) {
        if(busy || prompt!=null)return
        if(getSystemService(KeyguardManager::class.java)?.isDeviceSecure!=true) {
            error="Set an Android screen lock in Security first."
            return
        }
        val cancel=CancellationSignal()
        prompt=cancel
        busy=true
        val token=epoch
        runCatching {
            BiometricPrompt.Builder(this).setTitle(if(reset)"Remove Axiom Space lock" else "Unlock Axiom Space")
                .setAllowedAuthenticators(if(reset) Authenticators.DEVICE_CREDENTIAL else Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
                .build().authenticate(cancel,mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
                    override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){
                        if(token!=epoch || isFinishing || prompt!==cancel)return
                        prompt=null
                        busy=false
                        clearFailures()
                        error=""
                        value=""
                        confirmation=""
                        if(reset) {
                            prefs.edit().remove("hash").remove("salt").remove("mode").apply()
                            mode="PIN"
                            enrolled=false
                            open=false
                        } else open=true
                    }
                    override fun onAuthenticationError(code:Int,msg:CharSequence){
                        if(token==epoch){busy=false;prompt=null;error=msg.toString()}
                    }
                })
        }.onFailure { prompt=null;busy=false;error="Phone authentication unavailable." }
    }

    private fun submit() {
        if(busy)return
        if(!SpaceRules.valid(mode,value)){error="Check the length and try again.";return}
        if(!enrolled){
            if(getSystemService(KeyguardManager::class.java)?.isDeviceSecure!=true){
                error="Set a phone lock in Android Security to enable recovery.";return
            }
            if(confirmation.isEmpty()){confirmation=value;value="";error="";return}
            if(value!=confirmation){value="";confirmation="";error="Didn’t match. Start again.";return}
        }
        val left=prefs.getLong("until",0)-System.currentTimeMillis()
        if(left in 1L..30000L){error="Try again in ${(left+999)/1000} s.";return}
        val entry=value
        value="";confirmation="";busy=true;error=""
        val token=epoch
        val creating= !enrolled
        val salt64=prefs.getString("salt","").orEmpty()
        val hash64=prefs.getString("hash","").orEmpty()
        lifecycleScope.launch {
            try {
                val (salt,hash,ok)=withContext(Dispatchers.Default) {
                    val s=if(creating)ByteArray(16).also{SecureRandom().nextBytes(it)} else Base64.getDecoder().decode(salt64)
                    val h=if(creating)SpaceRules.derive(entry,s) else Base64.getDecoder().decode(hash64)
                    Triple(s,h,creating || SpaceRules.matches(entry,s,h))
                }
                if(epoch!=token || isFinishing)return@launch
                if(ok){
                    if(creating){
                        val saved=withContext(Dispatchers.IO){
                            prefs.edit().putString("mode",mode).putString("salt",Base64.getEncoder().encodeToString(salt))
                                .putString("hash",Base64.getEncoder().encodeToString(hash)).commit()
                        }
                        if(!saved || epoch!=token){error="Could not save. Reopen Space.";return@launch}
                    }
                    clearFailures()
                    enrolled=true
                    open=true
                } else {
                    val fails=prefs.getInt("fails",0)+1
                    val wait=SpaceRules.delayMs(fails)
                    prefs.edit().putInt("fails",fails).putLong("until",System.currentTimeMillis()+wait).apply()
                    error=if(wait>0)"Try again in 30 seconds." else "Incorrect $mode."
                }
            } catch(e:CancellationException){throw e}
            catch(_:Exception){error="Unable to verify. Use your phone lock for recovery."}
            finally {busy=false}
        }
    }

    @Composable private fun PinPad() {
        val letters = remember { listOf("", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ") }
        Text("6–16 digits", fontSize=13.sp, color=Color(0xffc3ddf5))
        Row(Modifier.semantics { contentDescription = "${value.length} digits entered" },
            horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            repeat(maxOf(6,value.length)) { index ->
                Box(Modifier.size(9.dp).border(1.dp,Color.White,CircleShape)
                    .background(if(index<value.length) Color.White else Color.Transparent,CircleShape))
            }
        }
        val scale=androidx.compose.ui.platform.LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
            val diameter=minOf(74.dp,(maxWidth-16.dp)/3)
            Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                repeat(4) { r ->
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                        repeat(3) { c ->
                            val key = (r*3+c+1)%11
                            if(key==10 || key==1 && r==3) {
                                val remove = key!=10
                                Box(Modifier.size(diameter).clip(CircleShape).clickable(enabled=!busy && value.isNotEmpty()){
                                    value=if(remove)value.dropLast(1) else ""
                                    error=""
                                },contentAlignment=Alignment.Center) {
                                    Text(if(remove)"Delete" else "Clear",color=Color.White,fontSize=(13f/scale.coerceAtLeast(1f)).sp)
                                }
                            } else {
                                Column(Modifier.size(diameter).clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(Color(0x52dbf4ff),Color(0x252b5683))))
                                    .border(1.dp,Color(0x55e4f6ff),CircleShape)
                                    .clickable(enabled=!busy && value.length<16){ value+=key.toString();error="" },
                                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                                    Text(key.toString(),fontSize=(minOf(29f,diameter.value*.43f)/scale.coerceAtLeast(1f)).sp,
                                        lineHeight=(diameter.value*.48f/scale.coerceAtLeast(1f)).sp,color=Color.White,fontWeight=FontWeight.Normal)
                                    if(key!=0)Text(letters[key],fontSize=(10f/scale.coerceAtLeast(1f)).sp,
                                        lineHeight=(12f/scale.coerceAtLeast(1f)).sp,letterSpacing=1.sp,color=Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable private fun Gate(){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterVertically)){
            Text(if(enrolled)"Enter $mode" else if(confirmation.isNotEmpty())"Confirm $mode" else "Create a lock",color=Color.White,fontSize=23.sp)
            if(!enrolled) {
                Text("Protect this shortcut list. Apps stay accessible elsewhere. Use your phone lock for recovery.",color=Color(0xffd5ecff))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                    listOf("PIN","Pattern","Password").forEach { item->
                        FilterChip(mode==item,{mode=item;value="";confirmation="";error=""},{Text(item,fontSize=12.sp)},enabled= !busy)
                    }
                }
            }
            if(mode=="Pattern"){
                Text("Connect at least four dots",color=Color.White)
                PatternGrid(value,!busy){value=it}
                TextButton({value=""},enabled= !busy){Text("Clear pattern")}
            }else if(mode=="PIN") {
                PinPad()
            }else {
                OutlinedTextField(value,{if(it.length<=128)value=it},
                    singleLine=true,enabled= !busy,shape=RoundedCornerShape(20.dp),label={Text("Password · 8+ characters")},
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                    visualTransformation=PasswordVisualTransformation(),textStyle=LocalTextStyle.current.copy(color=Color.White))
            }
            if(error.isNotEmpty())Text(error,color=Color(0xffffc7c7))
            Button(::submit,enabled= !busy,modifier=Modifier.fillMaxWidth()){
                Text(if(busy)"Checking…" else if(enrolled)"Unlock" else if(confirmation.isEmpty())"Continue" else "Set lock")
            }
            if(enrolled){
                OutlinedButton({authorize(false)},enabled= !busy){Text("Biometrics or phone lock",color=Color.White)}
                TextButton({authorize(true)},enabled= !busy){Text("Reset with phone lock",color=Color.White)}
            }else TextButton({runCatching{startActivity(Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS))}}){Text("Android Security")}
        }
    }

    @Composable private fun ColumnScope.Shortcuts(){
        var edit by remember{mutableStateOf(false)}
        var selected by remember{mutableStateOf(prefs.getStringSet("apps",emptySet()).orEmpty().toSet())}
        val apps by produceState<List<Pair<String,String>>?>(null){
            value=withContext(Dispatchers.IO){
                val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                packageManager.queryIntentActivities(intent,0).mapNotNull { r->
                    val a=r.activityInfo ?: return@mapNotNull null
                    if(!a.exported || a.packageName==packageName)return@mapNotNull null
                    ComponentName(a.packageName,a.name).flattenToString() to r.loadLabel(packageManager).toString()
                }.distinctBy{it.first}.sortedBy{it.second.lowercase()}
            }
        }
        Button({edit= !edit}){Text(if(edit)"Done" else "Edit shortcuts")}
        if(apps==null)CircularProgressIndicator()
        else if(!edit && apps.orEmpty().none{it.first in selected})Text("Choose apps to add to this space.",color=Color.White)
        LazyColumn(Modifier.fillMaxWidth().weight(1f)){
            items(apps.orEmpty().filter{edit || it.first in selected},key={it.first}){(key,title)->
                Row(Modifier.fillMaxWidth().clickable{
                    if(edit){
                        selected=if(key in selected) selected-key else selected+key
                        prefs.edit().putStringSet("apps",selected).apply()
                    } else runCatching{
                        startActivity(Intent.makeMainActivity(requireNotNull(ComponentName.unflattenFromString(key))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        finish()
                    }.onFailure{Toast.makeText(this@SpaceActivity,"App unavailable",Toast.LENGTH_SHORT).show()}
                }.padding(vertical=15.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(title,color=Color.White,modifier=Modifier.weight(1f))
                    if(edit)Checkbox(key in selected,null)
                }
                HorizontalDivider(color=Color.White.copy(alpha=.17f))
            }
        }
        TextButton({authorize(true)},enabled= !busy){Text("Remove lock with phone verification")}
    }
}

@Composable private fun PatternGrid(path:String,enabled:Boolean,change:(String)->Unit){
    fun point(i:Int,width:Float)=Offset((i%3+.5f)*width/3,(i/3+.5f)*width/3)
    Canvas(Modifier.sizeIn(maxWidth=280.dp).fillMaxWidth().aspectRatio(1f).pointerInput(enabled){
        if(enabled)awaitEachGesture {
            val down=awaitFirstDown()
            var trail=""
            fun hit(at:Offset){
                val i=(0..8).firstOrNull{(point(it,size.width.toFloat())-at).getDistance()<size.width*.117f} ?: return
                trail=SpaceRules.add(trail,i)
                change(trail)
            }
            change("")
            hit(down.position)
            down.consume()
            while(true){
                val next=awaitPointerEvent().changes.firstOrNull{it.id==down.id} ?: break
                hit(next.position);next.consume()
                if(!next.pressed)break
            }
        }
    }){
        val w=size.width
        path.zipWithNext { a,b->drawLine(Color(0xff88dbff),point(a.digitToInt(),w),point(b.digitToInt(),w),5.dp.toPx(),StrokeCap.Round) }
        for(i in 0..8){
            val p=point(i,w)
            drawCircle(Color.White.copy(alpha=.14f),w*.094f,p)
            drawCircle(if(i.digitToChar() in path)Color(0xff65d5ff) else Color.White,w*.034f,p)
        }
    }
}
