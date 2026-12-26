package com.axiomos.cam;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import static android.Manifest.permission.*;

public class CameraActivity extends Activity implements TextureView.SurfaceTextureListener {
    static { System.loadLibrary("axiom_cam"); }
    static native boolean develop(Bitmap dest,ByteBuffer y,ByteBuffer u,ByteBuffer v,
        int w,int h,int yr,int ys,int ur,int us,int vr,int vs,int rotation,int cfa,float[] values);
    static final int GOLD=0xffffd262;
    CameraManager manager;
    CameraCharacteristics chars;
    CameraDevice device;
    CameraCaptureSession session;
    CaptureRequest.Builder repeating;
    Surface surface,movieSurface;
    ImageReader reader;
    Image frame;
    TotalCaptureResult metadata;
    Handler ui=new Handler(Looper.getMainLooper()), worker;
    HandlerThread thread;
    boolean active, opening, front, raw, canRaw, torch, hasFlash, grid, busy, photoPending, timerRunning;
    boolean video, recording, mic;
    int generation, sensor, rotation, shotRotation, timer, ev, cfa, focusTick;
    float zoom=1, maxZoom=1, minZoom=1;
    Range<Integer> evRange=new Range<>(0,0);
    Size preview,still,rawSize,movie;
    MediaRecorder recorder;
    Uri last;
    String lastType;
    long started;
    SharedPreferences prefs;
    TextureView view;
    FrameLayout root,stage;
    Overlay lines;
    LinearLayout top, bottom, modes, lens, panel;
    TextView flash, format, delay, tune, modePhoto, modeVideo, swap, thumb, status, sound, settings, badge;
    Shutter shutter;
    SeekBar adjust;
    TextView valueLabel;
    final String[] names={"Light","Shadows","Highlights","Warmth","Color"};
    final int[] values={0,15,-18,0,0};
    int selected;
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    int px(int d){return d<0?d:dp(d);}
    FrameLayout.LayoutParams at(int w,int h,int g){return new FrameLayout.LayoutParams(px(w),px(h),g);}
    LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);return r;}
    GradientDrawable glass(boolean on){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,on?
            new int[]{0xffffe498,GOLD}:new int[]{0xcc52565e,0xc5212328,0xd015171d});
        g.setCornerRadius(dp(32));g.setStroke(Math.max(1,dp(.7f)),on?0x90fff4d5:0x49ffffff);return g;
    }
    void tint(TextView t,boolean on){t.setBackground(glass(on)); t.setTextColor(on?Color.BLACK:Color.WHITE);}
    TextView key(String s,String desc,int size,Runnable run){
        TextView t=new TextView(this);t.setText(s);t.setGravity(Gravity.CENTER);t.setTextColor(Color.WHITE);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setTextSize(size);
        t.setSingleLine(true); t.setContentDescription(desc);
        t.setAutoSizeTextTypeUniformWithConfiguration(9,size,1,TypedValue.COMPLEX_UNIT_DIP);
        t.setPadding(dp(4),0,dp(4),0);
        if(run!=null){t.setOnClickListener(v->{v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);run.run();});tint(t,false);}
        return t;
    }
    void cell(LinearLayout l,View v,int w,int h){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(px(w),px(h),w==0?1:0);
        p.setMargins(dp(3),0,dp(3),0);l.addView(v,p);
    }
    void say(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    boolean allowed(String name){return checkSelfPermission(name)==PackageManager.PERMISSION_GRANTED;}
    void toggleMic(){
        if(recording||busy)return;
        if(!allowed(RECORD_AUDIO))requestPermissions(new String[]{RECORD_AUDIO},2);
        else {mic=!mic;configure();}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);manager=getSystemService(CameraManager.class);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setDecorFitsSystemWindows(false);
        prefs=getSharedPreferences("camera",0);
        for(int i=1;i<5;i++)values[i]=prefs.getInt(names[i],values[i]);
        grid=prefs.getBoolean("grid",false);
        thread=new HandlerThread("AxiomPhoto");thread.start();worker=new Handler(thread.getLooper());
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        stage=new FrameLayout(this);view=new TextureView(this);view.setSurfaceTextureListener(this);
        stage.addView(view,new FrameLayout.LayoutParams(-1,-1));lines=new Overlay();
        stage.addView(lines,new FrameLayout.LayoutParams(-1,-1));root.addView(stage);
        status=key("Opening camera…","Camera status",15,()->{if(device==null&&!opening)askOrOpen();});
        stage.addView(status,at(220,46,Gravity.CENTER));
        badge=key("","Capture timer",17,null);badge.setBackground(glass(false));
        FrameLayout.LayoutParams bp=at(124,36,Gravity.TOP|Gravity.CENTER_HORIZONTAL);bp.topMargin=dp(12);stage.addView(badge,bp);
        top=row();top.setPadding(dp(10),0,dp(10),0);
        flash=key("Light","Continuous light",13,()->{if(!hasFlash){say("No torch on this lens");return;}torch=!torch;repeat();refresh();});
        format=key("YUV","Photo source",14,()->{
            if(busy||recording)return;
            if(video){say(movie==null?"Video unavailable":movie.getWidth()+" × "+movie.getHeight()+" · AVC");return;}
            if(!canRaw){say("RAW unavailable on this lens. Using YUV with Axiom color.");return;}
            raw=!raw;prefs.edit().putBoolean("raw",raw).apply();zoom=1;configure();});
        delay=key("Timer","Self timer",13,()->{if(!busy){timer=timer==0?3:timer==3?10:0;refresh();}});
        sound=key("Mic off","Microphone",13,this::toggleMic);
        settings=key("Grid","Toggle grid",13,()->{grid=!grid;prefs.edit().putBoolean("grid",grid).apply();lines.invalidate();refresh();});
        tune=key("Tone","Photo adjustments",13,()->{
            if(video||busy)return;panel.setVisibility(panel.isShown()?View.GONE:View.VISIBLE);setSlider(selected);});
        for(TextView t:new TextView[]{flash,delay,sound,format,settings,tune})cell(top,t,0,44);
        root.addView(top);
        lens=row();FrameLayout.LayoutParams lp=at(-2,46,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);lp.bottomMargin=dp(12);
        stage.addView(lens,lp);
        panel=row();panel.setOrientation(LinearLayout.VERTICAL);panel.setBackground(glass(false));panel.setPadding(dp(7),dp(5),dp(7),dp(7));
        LinearLayout controls=row();
        for(int i=0;i<names.length;i++){int k=i;cell(controls,key(names[i],names[i],12,()->setSlider(k)),0,40);}
        panel.addView(controls,new LinearLayout.LayoutParams(-1,dp(44)));
        LinearLayout track=row();
        valueLabel=key("0","Reset adjustment",14,()->{values[selected]=0;setSlider(selected);applyTone();});
        adjust=new SeekBar(this);adjust.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
        adjust.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        cell(track,adjust,0,46);cell(track,valueLabel,66,40);panel.addView(track);
        adjust.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int n,boolean user){
                if(!user)return;
                values[selected]=n+(selected==0?evRange.getLower():-100);
                updateLabel();applyTone();
            }
        });
        FrameLayout.LayoutParams pp=at(-1,104,Gravity.BOTTOM);pp.setMargins(dp(6),0,dp(6),dp(66));stage.addView(panel,pp);panel.setVisibility(View.GONE);
        bottom=row();bottom.setOrientation(LinearLayout.VERTICAL);modes=row();
        modePhoto=key("PHOTO","Photo mode",13,()->setMode(false));
        modeVideo=key("VIDEO","Video mode",13,()->setMode(true));
        cell(modes,modeVideo,80,40);cell(modes,modePhoto,80,40);bottom.addView(modes);
        LinearLayout capture=row();
        thumb=key("Gallery","Last capture",14,this::gallery);swap=key("⟳","Switch camera",30,()->{
            if(!busy&&!recording&&device!=null){front=!front;shutdown();askOrOpen();}});
        shutter=new Shutter();shutter.setOnClickListener(v->shoot());
        cell(capture,thumb,0,54);cell(capture,shutter,98,90);cell(capture,swap,0,54);
        bottom.addView(capture,new LinearLayout.LayoutParams(-1,dp(94)));bottom.setPadding(dp(14),0,dp(14),0);
        root.addView(bottom);
        root.setOnApplyWindowInsetsListener((v,in)->{
            Insets i=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            if(root.getPaddingLeft()!=i.left||root.getPaddingRight()!=i.right||root.getPaddingTop()!=i.top||root.getPaddingBottom()!=i.bottom){
                root.setPadding(i.left,i.top,i.right,i.bottom);root.post(this::layout);
            }return in;
        });
        root.addOnLayoutChangeListener((v,l,t,r,bottom,ol,ot,or,ob)->{
            if(r-l!=or-ol || bottom-t!=ob-ot)layout();
        });
        view.setOnTouchListener(new View.OnTouchListener(){
            final ScaleGestureDetector scale=new ScaleGestureDetector(CameraActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                public boolean onScale(ScaleGestureDetector d){setZoom(zoom*d.getScaleFactor());return true;}});
            boolean multi;
            public boolean onTouch(View v,MotionEvent e){scale.onTouchEvent(e);
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN)multi=false;
                if(e.getPointerCount()>1)multi=true;
                if(!multi&&e.getActionMasked()==MotionEvent.ACTION_UP)focus(e.getX(),e.getY());return true;}
        });
        setContentView(root);refresh();
        if(!allowed(CAMERA))requestPermissions(new String[]{CAMERA},1);
    }
    void layout(){
        int w=root.getWidth()-root.getPaddingLeft()-root.getPaddingRight(),h=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom();
        if(w<=0||h<=0)return;
        boolean side=w>h;
        top.setLayoutParams(at(-1,50,Gravity.TOP));
        int bar=side?152:0;
        bottom.setGravity(Gravity.CENTER);
        bottom.setTranslationY(side?dp(23):0f);
        bottom.setPadding(dp(side?3:16),0,dp(side?3:16),0);
        bottom.setLayoutParams(at(side?bar:-1,side?-1:140,side?Gravity.END|Gravity.CENTER_VERTICAL:Gravity.BOTTOM));
        LinearLayout capture=(LinearLayout)bottom.getChildAt(1);
        capture.setOrientation(side?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        capture.setLayoutParams(new LinearLayout.LayoutParams(-1,side?Math.max(dp(135),Math.min(dp(220),h-dp(106))):dp(94)));
        for(int i=0;i<3;i++){
            View v=capture.getChildAt(i);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(side?dp(82):i==1?dp(98):0,side?i==1?dp(78):0:i==1?dp(90):dp(54),i==1?0:1);
            p.setMargins(dp(5),dp(2),dp(5),dp(2));v.setLayoutParams(p);
        }
        int aw=Math.max(1,w-dp(bar)),ah=Math.max(1,h-dp(side?52:190));
        float aspect=preview==null?(side?4/3f:3/4f):rotation%180==0?(float)preview.getWidth()/preview.getHeight():(float)preview.getHeight()/preview.getWidth();
        int sw=Math.min(aw,Math.round(ah*aspect)),sh=Math.min(ah,Math.round(aw/aspect));
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(sw,sh,Gravity.TOP|Gravity.LEFT);
        p.leftMargin=(aw-sw)/2;p.topMargin=dp(50)+(ah-sh)/2;
        stage.setLayoutParams(p);view.post(this::transform);
    }
    void setSlider(int k){
        selected=k;LinearLayout controls=(LinearLayout)panel.getChildAt(0);
        for(int i=0;i<5;i++)tint((TextView)controls.getChildAt(i),i==k);
        int start=k==0?evRange.getLower():-100;
        adjust.setMax((k==0?evRange.getUpper():100)-start);adjust.setProgress(values[k]-start);
        adjust.setContentDescription(names[k]);adjust.setEnabled(adjust.getMax()>0);updateLabel();
    }
    void updateLabel(){
        Rational step=chars==null?null:chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP);
        valueLabel.setText(selected==0?(adjust.getMax()==0?"N/A":String.format(Locale.US,"%+.1f EV",values[0]*(step==null?1:step.floatValue()))):String.format(Locale.US,"%+d",values[selected]));
    }
    void applyTone(){
        if(selected==0){ev=values[0];repeat();}
        else prefs.edit().putInt(names[selected],values[selected]).apply();
        ColorMatrix m=new ColorMatrix();m.setSaturation(1+values[4]/100f);
        float warm=values[3]*.0018f,contrast=1+(values[2]-values[1])*.0018f,offset=values[1]*.38f;
        m.postConcat(new ColorMatrix(new float[]{contrast*(1+warm),0,0,0,offset,0,contrast,0,0,offset,0,0,contrast*(1-warm),0,offset,0,0,0,1,0}));
        Paint paint=new Paint();if(!video)paint.setColorFilter(new ColorMatrixColorFilter(m));view.setLayerPaint(paint);
    }
    void refresh(){
        tint(flash,torch);tint(settings,grid);tint(delay,timer>0);tint(format,raw&&!video);tint(sound,mic);
        flash.setAlpha(hasFlash?1f:.5f);format.setText(video?(movie==null?"Video":movie.getHeight()+"p"):raw?"RAW":"YUV");
        delay.setText(timer==0?"Timer":timer+" s");delay.setVisibility(video?View.GONE:View.VISIBLE);
        sound.setText(mic?"Mic on":"Mic off");sound.setVisibility(video?View.VISIBLE:View.GONE);
        tune.setVisibility(video?View.GONE:View.VISIBLE);tint(modePhoto,!video);tint(modeVideo,video);
        shutter.invalidate();shutter.setContentDescription(recording?"Stop recording":video?"Record video":timerRunning?"Cancel timer":"Take photo");
        badge.setVisibility(timerRunning||recording?View.VISIBLE:View.GONE);
        swap.setAlpha(busy||recording?.45f:1);sound.setAlpha(recording?.45f:1);
    }
    void setMode(boolean v){
        if(busy||recording||v==video||device==null)return;
        if(v&&movie==null){say("This camera cannot record video");return;}
        panel.setVisibility(View.GONE);video=v;zoom=1;applyTone();configure();
    }
    void gallery(){
        if(busy||recording)return;
        try {if(last==null)startActivity(new Intent(Intent.ACTION_VIEW,MediaStore.Images.Media.EXTERNAL_CONTENT_URI));
            else startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(last,lastType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
        catch(Exception e){say("Open your gallery and look in DCIM/AxiomCam");}
    }
    void message(String text){status.setText(text);status.setVisibility(text.isEmpty()?View.GONE:View.VISIBLE);}
    void setZoom(float z){
        if(busy||(!video&&raw))return;
        zoom=Math.min(maxZoom,Math.max(minZoom,z));repeat();updateLens();
    }
    void updateLens(){
        for(int i=0;i<lens.getChildCount();i++){TextView t=(TextView)lens.getChildAt(i);
            float n=(Float)t.getTag(); boolean chosen=Math.abs(n-zoom)<.035f;
            tint(t,chosen);t.setText(n==1f?String.format(Locale.US,"%.1f×",zoom):n<1?".5":""+(int)n);}
    }
    class Shutter extends View {
        final Paint pen=new Paint(3);
        Shutter(){super(CameraActivity.this);setClickable(true);}
        protected void onDraw(Canvas c){
            float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y)-dp(4);
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(3));pen.setColor(Color.WHITE);c.drawCircle(x,y,r,pen);
            pen.setStyle(Paint.Style.FILL);pen.setColor(video?0xffff394d:Color.WHITE);
            if(recording)c.drawRoundRect(x-r*.43f,y-r*.43f,x+r*.43f,y+r*.43f,dp(6),dp(6),pen);
            else c.drawCircle(x,y,r-dp(isPressed()?10:5),pen);
        }
        protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
    }
    class Overlay extends View{
        float x,y;boolean focus;
        Paint p=new Paint(3);
        Overlay(){super(CameraActivity.this);}
        protected void onDraw(Canvas c){
            if(grid){p.setColor(0x88ffffff);p.setStrokeWidth(1.5f);
                for(int i=1;i<=2;i++){float u=getWidth()*i/3f,v=getHeight()*i/3f;c.drawLine(u,0,u,getHeight(),p);c.drawLine(0,v,getWidth(),v,p);}}
            if(focus){p.setColor(GOLD);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));float r=dp(33);
                c.drawRoundRect(x-r,y-r,x+r,y+r,dp(5),dp(5),p);}
        }
    }
    @Override public void onResume(){super.onResume();active=true;askOrOpen();}
    @Override public void onPause(){active=false;shutdown();super.onPause();}
    @Override public void onDestroy(){thread.quitSafely();super.onDestroy();}
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] results){
        super.onRequestPermissionsResult(req,perms,results);
        if(req==2){mic=allowed(RECORD_AUDIO);if(device!=null&&video)configure();refresh();}
        if(active)askOrOpen();
    }
    public void onSurfaceTextureAvailable(SurfaceTexture st,int w,int h){askOrOpen();}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st){shutdown();return true;}
    public void onSurfaceTextureSizeChanged(SurfaceTexture st,int w,int h){transform();}
    public void onSurfaceTextureUpdated(SurfaceTexture st){}
    @Override public void onConfigurationChanged(Configuration conf){
        super.onConfigurationChanged(conf);rotation=orientation();layout();
    }
    int orientation(){
        int d=getDisplay().getRotation()*90;
        return (sensor+(front?d:-d)+360)%360;
    }
    void transform(){
        if(view.getWidth()==0||view.getHeight()==0||preview==null)return;
        float x=view.getWidth()/2f,y=view.getHeight()/2f;int d=getDisplay().getRotation()*90;
        Matrix m=new Matrix();if(d%180!=0)m.setScale(y/x,x/y,x,y);
        m.postRotate(-d,x,y);view.setTransform(m);
    }
    Size size(Size[] options,long limit,float aspect){
        if(options==null||options.length==0)return null;
        Size result=null;double best=Double.MAX_VALUE;
        for(Size s:options){
            long area=(long)s.getWidth()*s.getHeight();
            double score=area>limit?10+area/(double)limit:1-area/(double)limit;
            score+=Math.abs(s.getWidth()/(double)s.getHeight()-aspect)*3;
            if(score<best){best=score;result=s;}
        }return result;
    }
    boolean supported(int[] list,int value){if(list!=null)for(int i:list)if(value==i)return true;return false;}
    String findCamera(boolean face)throws Exception{
        for(String id:manager.getCameraIdList()){
            Integer facing=manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
            if(facing!=null&&facing==(face?0:1))return id;
        }return null;
    }
    void askOrOpen(){
        if(!active||opening||device!=null||!view.isAvailable())return;
        if(!allowed(CAMERA)){message("Tap to allow camera access");status.setOnClickListener(v->requestPermissions(new String[]{CAMERA},1));return;}
        status.setOnClickListener(v->{if(device==null&&!opening)askOrOpen();});
        int token=++generation;opening=true;message("Opening camera…");
        try{
            String id=findCamera(front);
            if(id==null){front=!front;id=findCamera(front);say("Only one lens available");}
            if(id==null)throw new IllegalStateException();
            chars=manager.getCameraCharacteristics(id);
            StreamConfigurationMap map=chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            still=size(map.getOutputSizes(ImageFormat.YUV_420_888),9000000,4/3f);
            rawSize=size(map.getOutputSizes(ImageFormat.RAW_SENSOR),25000000,4/3f);
            movie=size(map.getOutputSizes(MediaRecorder.class),1920*1080,16/9f);
            Integer pattern=chars.get(CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT);
            canRaw=rawSize!=null&&pattern!=null&&pattern<=3&&pattern>=0&&
                (long)rawSize.getWidth()*rawSize.getHeight()<=26000000&&chars.get(CameraCharacteristics.SENSOR_BLACK_LEVEL_PATTERN)!=null&&
                chars.get(CameraCharacteristics.SENSOR_INFO_WHITE_LEVEL)!=null&&
                supported(chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES),CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW);
            cfa=canRaw?pattern:-1;raw=canRaw&&prefs.getBoolean("raw",true);
            if(still==null)throw new IllegalStateException();
            if(movie==null)video=false;
            hasFlash=Boolean.TRUE.equals(chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE));
            sensor=chars.get(CameraCharacteristics.SENSOR_ORIENTATION);
            Range<Float> range=chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
            minZoom=range==null?1:range.getLower();maxZoom=range==null?1:Math.min(10f,range.getUpper());
            zoom=1;torch=false;values[0]=ev=0;
            evRange=chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
            if(evRange==null)evRange=new Range<>(0,0);
            manager.openCamera(id,new CameraDevice.StateCallback(){
                public void onOpened(CameraDevice d){
                    if(!active||token!=generation){d.close();return;}
                    opening=false;device=d;setSlider(selected);applyTone();configure();
                }
                public void onDisconnected(CameraDevice d){failure(d);}
                public void onError(CameraDevice d,int code){failure(d);}
                void failure(CameraDevice d){d.close();if(device==d||token==generation){shutdown();message("Camera busy · Retry");}}
            },ui);
        }catch(Exception e){shutdown();message("Camera unavailable · Retry");}
    }
    void clearFrame(){
        if(frame!=null)frame.close();frame=null;metadata=null;photoPending=false;
    }
    void clearSession(){
        generation++;focusTick++;lines.focus=false;lines.invalidate();clearFrame();timerRunning=false;
        if(session!=null)session.close();session=null;repeating=null;
        if(reader!=null)reader.close();reader=null;
        if(surface!=null)surface.release();surface=null;
        if(movieSurface!=null)movieSurface.release();movieSurface=null;if(recorder!=null)recorder.release();recorder=null;
        if(cache!=null)cache.delete();cache=null;recording=false;badge.setTextColor(Color.WHITE);
    }
    void shutdown(){
        if(recording)stopFilm(false);
        clearSession();if(device!=null)device.close();device=null;opening=false;busy=false;refresh();
    }
    void configure(){
        if(device==null||!active)return;
        clearSession();int token=generation;busy=true;refresh();message("Focusing…");
        try{
            Size target=video?movie:raw?rawSize:still;
            Size[] sizes=chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(SurfaceTexture.class);
            preview=size(sizes,1920*1080,(float)target.getWidth()/target.getHeight());
            rotation=orientation();layout();
            SurfaceTexture st=view.getSurfaceTexture();st.setDefaultBufferSize(preview.getWidth(),preview.getHeight());
            surface=new Surface(st);
            ArrayList<Surface> outputs=new ArrayList<>();outputs.add(surface);
            if(video){prepareFilm();movieSurface=recorder.getSurface();outputs.add(movieSurface);}
            else{
                reader=ImageReader.newInstance(target.getWidth(),target.getHeight(),raw?ImageFormat.RAW_SENSOR:ImageFormat.YUV_420_888,2);
                reader.setOnImageAvailableListener(r->{
                    if(token!=generation||r!=reader)return;
                    Image image=r.acquireLatestImage();if(image==null)return;
                    if(!photoPending){image.close();return;}if(frame!=null)frame.close();frame=image;pair();
                },ui);
            }
            lens.removeAllViews();lens.setVisibility(raw&&!video?View.GONE:View.VISIBLE);
            for(float n:new float[]{.5f,1,2,3}) if(n>=minZoom&&n<=maxZoom){
                TextView t=key("","Zoom "+n,14,()->setZoom(n));t.setTag(n);cell(lens,t,46,42);}
            updateLens();
            device.createCaptureSession(outputs,new CameraCaptureSession.StateCallback(){
                public void onConfigured(CameraCaptureSession s){
                    if(generation!=token){s.close();return;}
                    try{
                        session=s;repeating=device.createCaptureRequest(video?CameraDevice.TEMPLATE_RECORD:CameraDevice.TEMPLATE_PREVIEW);
                        repeating.addTarget(surface);
                        sync(repeating);
                        s.setRepeatingRequest(repeating.build(),null,ui);busy=false;message("");refresh();
                    }catch(Exception e){failedSession(token);}
                }
                public void onConfigureFailed(CameraCaptureSession s){s.close();failedSession(token);}
            },ui);
        }catch(Exception e){failedSession(token);}
    }
    void failedSession(int token){
        if(token!=generation)return;
        if(video){video=false;applyTone();say("Video unavailable · Back to photo");configure();}
        else if(raw){raw=false;say("RAW unavailable · Using YUV");configure();}
        else{shutdown();message("Tap to retry camera");}
    }
    void sync(CaptureRequest.Builder b){
        if(chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)!=null)b.set(CaptureRequest.CONTROL_ZOOM_RATIO,raw&&!video?1f:zoom);
        b.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,ev);
        if(hasFlash)b.set(CaptureRequest.FLASH_MODE,torch?CaptureRequest.FLASH_MODE_TORCH:CaptureRequest.FLASH_MODE_OFF);
        int mode=video?CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO:CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE;
        if(supported(chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES),mode))b.set(CaptureRequest.CONTROL_AF_MODE,mode);
    }
    void repeat(){
        if(session==null||repeating==null)return;
        try{sync(repeating);session.setRepeatingRequest(repeating.build(),null,ui);}
        catch(Exception e){say("Control unavailable");}
    }
    void focus(float tx,float ty){
        if(busy||session==null||repeating==null)return;
        try{
            float x=tx/view.getWidth(),y=ty/view.getHeight();if(front)x=1-x;
            float u=rotation==90?y:rotation==180?1-x:rotation==270?1-y:x;
            float v=rotation==90?1-x:rotation==180?1-y:rotation==270?x:y;
            Rect a=chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
            float factor=preview.getWidth()/(float)preview.getHeight();
            int rw=Math.min(a.width(),(int)(a.height()*factor)),rh=Math.min(a.height(),(int)(a.width()/factor));
            int q=Math.max(1,Math.min(rw,rh)/14);
            int left=Math.max(a.left,Math.min(a.right-q*2,a.centerX()+(int)((u-.5f)*rw)-q));
            int y0=Math.max(a.top,Math.min(a.bottom-q*2,a.centerY()+(int)((v-.5f)*rh)-q));
            MeteringRectangle[] rect={new MeteringRectangle(left,y0,q*2,q*2,950)};
            boolean af=chars.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF)>0;
            boolean ae=chars.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE)>0;
            if(!af&&!ae){say("Fixed focus on this lens");return;}
            if(af)repeating.set(CaptureRequest.CONTROL_AF_REGIONS,rect);
            if(ae)repeating.set(CaptureRequest.CONTROL_AE_REGIONS,rect);
            repeat();
            if(af){repeating.set(CaptureRequest.CONTROL_AF_TRIGGER,1);
                try{session.capture(repeating.build(),null,ui);}finally{repeating.set(CaptureRequest.CONTROL_AF_TRIGGER,0);}}
            int mark=++focusTick;lines.focus=true;lines.x=tx;lines.y=ty;lines.invalidate();
            ui.postDelayed(()->{if(mark==focusTick){lines.focus=false;lines.invalidate();
                if(af){repeating.set(CaptureRequest.CONTROL_AF_TRIGGER,2);try{session.capture(repeating.build(),null,ui);}catch(Exception ignored){}repeating.set(CaptureRequest.CONTROL_AF_TRIGGER,0);}}},1800);
        }catch(Exception e){say("Tap focus unavailable");}
    }
    int countdown;
    void shoot(){
        if(timerRunning){timerRunning=busy=false;countdown++;refresh();return;}
        if(busy||session==null)return;
        if(video){if(recording)stopFilm(true);else startFilm();return;}
        busy=true;timerRunning=timer>0;
        tick(timer,++countdown,generation);
    }
    void tick(int left,int id,int token){
        if(id!=countdown||token!=generation)return;
        if(left>0){badge.setText(String.valueOf(left));refresh();ui.postDelayed(()->tick(left-1,id,token),1000);return;}
        timerRunning=false;photoPending=true;refresh();message("Capturing…");
        try{
            shotRotation=orientation();
            CaptureRequest.Builder b=device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            sync(b);b.addTarget(reader.getSurface());
            session.capture(b.build(),new CameraCaptureSession.CaptureCallback(){
                public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest r,TotalCaptureResult info){
                    if(photoPending&&token==generation&&id==countdown){metadata=info;pair();}
                }
                public void onCaptureFailed(CameraCaptureSession s,CaptureRequest r,CaptureFailure f){
                    if(photoPending&&token==generation&&id==countdown)failedSession(token);
                }
            },ui);
            ui.postDelayed(()->{if(photoPending&&id==countdown&&token==generation)failedSession(token);},6500);
        }catch(Exception e){failedSession(token);}
    }
    void pair(){
        if(frame==null||metadata==null)return;
        Long stamp=metadata.get(CaptureResult.SENSOR_TIMESTAMP);
        if(stamp!=null&&stamp!=frame.getTimestamp()){frame.close();frame=null;return;}
        float[] p=new float[22];
        p[0]=values[1]/100f;p[1]=values[2]/100f;p[2]=values[3]/100f;p[3]=1+values[4]/100f;
        if(raw){
            RggbChannelVector gains=metadata.get(CaptureResult.COLOR_CORRECTION_GAINS);
            ColorSpaceTransform transform=metadata.get(CaptureResult.COLOR_CORRECTION_TRANSFORM);
            if(gains==null||transform==null){failedSession(generation);return;}
            BlackLevelPattern black=chars.get(CameraCharacteristics.SENSOR_BLACK_LEVEL_PATTERN);
            for(int i=0;i<4;i++){p[4+i]=black.getOffsetForIndex(i%2,i/2);p[9+i]=gains.getComponent(i);}
            p[8]=chars.get(CameraCharacteristics.SENSOR_INFO_WHITE_LEVEL);
            for(int i=0;i<9;i++)p[13+i]=transform.getElement(i%3,i/3).floatValue();
        }
        final Image image=frame;frame=null;photoPending=false;metadata=null;
        // Detach the finished reader. The worker owns it until the image closes, even on rotation.
        ImageReader owned=reader;reader=null;
        int angle=shotRotation,pattern=raw?cfa:-1,token=generation;
        message("Developing…");
        worker.post(()->{
            Uri out=null;boolean saved=false;Bitmap bitmap=null;
            try(ImageReader held=owned;Image im=image){
                int w=im.getWidth(),h=im.getHeight(),scale=pattern<0?1:2;
                Image.Plane[] planes=im.getPlanes();
                Image.Plane l=planes[0],a=pattern<0?planes[1]:l,b=pattern<0?planes[2]:l;
                bitmap=Bitmap.createBitmap((angle%180==0?w:h)/scale,(angle%180==0?h:w)/scale,Bitmap.Config.ARGB_8888);
                if(!develop(bitmap,l.getBuffer().slice(),a.getBuffer().slice(),b.getBuffer().slice(),w,h,
                    l.getRowStride(),l.getPixelStride(),a.getRowStride(),a.getPixelStride(),b.getRowStride(),b.getPixelStride(),angle,pattern,p))throw new IOException();
                out=reserve(false);
                try(OutputStream stream=getContentResolver().openOutputStream(out)){
                    if(!bitmap.compress(Bitmap.CompressFormat.JPEG,96,stream))throw new IOException();
                }
                publish(out);saved=true;
            }catch(Exception|OutOfMemoryError err){if(out!=null)erase(out);}
            finally{if(bitmap!=null)bitmap.recycle();}
            Uri result=saved?out:null;
            ui.post(()->{
                if(isDestroyed())return;
                if(result!=null){remember(result,"image/jpeg");say("Saved to DCIM/AxiomCam");}
                else say("Photo failed · Check free space and source");
                if(token==generation&&active)configure();
            });
        });
    }
    Uri reserve(boolean film)throws IOException{
        ContentValues v=new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME,"AX_"+System.currentTimeMillis()+(film?".mp4":".jpg"));
        v.put(MediaStore.MediaColumns.MIME_TYPE,film?"video/mp4":"image/jpeg");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,"DCIM/AxiomCam");
        v.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri uri=getContentResolver().insert(film?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);
        if(uri==null)throw new IOException();return uri;
    }
    void publish(Uri uri)throws IOException{
        ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.IS_PENDING,0);
        if(getContentResolver().update(uri,v,null,null)!=1)throw new IOException();
    }
    void erase(Uri uri){try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}}
    void remember(Uri uri,String type){
        last=uri;lastType=type;thumb.setText(type.startsWith("image")?"Photo":"Clip");
        worker.post(()->{try{
            Bitmap bmp=getContentResolver().loadThumbnail(uri,new Size(160,160),null);
            ui.post(()->{if(!isDestroyed()&&uri.equals(last)){
                thumb.setText("");thumb.setBackground(new BitmapDrawable(getResources(),bmp));thumb.setClipToOutline(true);
                thumb.setOutlineProvider(new ViewOutlineProvider(){public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(16));}});
            }});
        }catch(Exception ignored){}});
    }
    File cache;
    void prepareFilm()throws Exception{
        recorder=new MediaRecorder(this);cache=File.createTempFile("clip",".mp4",getCacheDir());
        mic=mic&&allowed(RECORD_AUDIO);
        if(mic)recorder.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setVideoSize(movie.getWidth(),movie.getHeight());recorder.setVideoFrameRate(30);
        recorder.setVideoEncodingBitRate(movie.getWidth()>=1920?14000000:7000000);
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        if(mic){recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioEncodingBitRate(128000);recorder.setAudioSamplingRate(44100);}
        recorder.setOrientationHint(orientation());recorder.setOutputFile(cache);
        recorder.setOnErrorListener((r,w,extra)->{if(r==recorder){recording=false;failedSession(generation);}});
        recorder.prepare();
    }
    void startFilm(){
        if(recorder==null)return;
        try{
            repeating.addTarget(movieSurface);
            session.setRepeatingRequest(repeating.build(),null,ui);recorder.start();
            started=SystemClock.elapsedRealtime();recording=true;refresh();clock(generation);
        }catch(Exception e){say("Recording could not start");configure();}
    }
    void clock(int token){
        if(!recording||generation!=token)return;
        long sec=(SystemClock.elapsedRealtime()-started)/1000;
        badge.setTextColor(0xffff6874);badge.setText(String.format(Locale.US,"● %02d:%02d",sec/60,sec%60));
        ui.postDelayed(()->clock(token),400);
    }
    void stopFilm(boolean again){
        recording=false;busy=true;
        try{
            session.stopRepeating();recorder.stop();recorder.release();recorder=null;
            File f=cache;cache=null;
            worker.post(()->{
                Uri uri=null;
                try{
                    uri=reserve(true);
                    try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(uri)){byte[] buffer=new byte[65536];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);}
                    publish(uri);Uri result=uri;
                    ui.post(()->{if(!isDestroyed()){remember(result,"video/mp4");say("Video saved");}});
                }catch(Exception e){if(uri!=null)erase(uri);ui.post(()->say("Video save failed"));}
                finally{f.delete();}
            });
        }catch(Exception e){say("Clip too short or interrupted");}
        if(again)configure();
    }
}
