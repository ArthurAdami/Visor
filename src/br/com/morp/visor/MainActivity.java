package br.com.morp.visor;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.hardware.Camera;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

@SuppressWarnings("deprecation")
public class MainActivity extends Activity {
    private final int BG=Color.rgb(13,18,18), FG=Color.rgb(234,239,231), MUTED=Color.rgb(144,159,156), GREEN=Color.rgb(210,247,115);
    private static final int CAMERA_REQUEST=55;
    private final float[] ratios={.75f,.8f,1f,9f/16f};
    private final String[] ratioNames={"3:4","4:5","1:1","9:16"};
    private final String[] looks={"Original","35mm 400","Tungstênio 800","Slide 100","P&B 400","Instantânea","CCD 2004","Compacta 2007"};
    private int ratio=0, look=0, orientation=90, grain=20, strength=85;
    private boolean cameraScreen=true, flash=false, busy=false, havePreview=false, auto=false, paper=false, vignette=false, leak=false, dateStamp=false;
    private Camera camera; private SurfaceView surface; private FrameLayout stage; private Guide guide;
    private TextView status, flashButton, ratioButton, scanButton, granLabel, paperButton, shutter;
    private float sourceRatio=.75f; private int pw=0,ph=0;
    private float[] recent; private int rw=0,rh=0;
    private Framing.Crop crop; private float[] trackingPrevious; private int lostFrames=0; private Bitmap original, previewBitmap;
    private ImageView photo; private final ExecutorService io=Executors.newSingleThreadExecutor();
    private float density;
    @Override public void onCreate(Bundle b){super.onCreate(b);density=getResources().getDisplayMetrics().density;getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);showCamera();if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA_REQUEST);}
    int dp(float n){return (int)(n*density+.5f);}
    LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);v.setBackgroundColor(BG);return v;}
    LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setFontFeatureSettings("tnum");return t;}
    TextView button(String label,View.OnClickListener click){TextView t=text(label,13,FG);t.setTypeface(Typeface.DEFAULT_BOLD);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(12),dp(12),dp(12));t.setBackground(pill(Color.rgb(30,40,39),18));t.setOnClickListener(click);return t;}
    android.graphics.drawable.GradientDrawable pill(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setCornerRadius(dp(radius));d.setColor(color);return d;}
    void space(LinearLayout p,int n){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    void addWeighted(LinearLayout r,View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);lp.setMargins(dp(4),0,dp(4),0);r.addView(v,lp);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    LinearLayout scaffold(String subtitle){LinearLayout root=column();root.setPadding(dp(16),dp(8),dp(16),dp(12));LinearLayout head=row();TextView title=text("V I S O R",21,FG);title.setTypeface(Typeface.DEFAULT_BOLD);title.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);head.addView(title,new LinearLayout.LayoutParams(0,dp(44),1));TextView tag=text(subtitle,10,MUTED);tag.setTypeface(Typeface.MONOSPACE);head.addView(tag);root.addView(head);return root;}
    private void showCamera(){
        releaseCamera();cameraScreen=true;busy=false;auto=false;recent=null;trackingPrevious=null;crop=null;flash=false;
        LinearLayout root=scaffold("01 / CAPTURA");LinearLayout tools=row();
        ratioButton=button(ratioNames[ratio],v->{ratio=(ratio+1)%ratios.length;ratioButton.setText(ratioNames[ratio]);crop=null;auto=false;guide.invalidate();status.setText("Formato "+ratioNames[ratio]);});addWeighted(tools,ratioButton);
        flashButton=button("FLASH OFF",v->toggleFlash());addWeighted(tools,flashButton);
        addWeighted(tools,button("LIMPAR",v->{auto=false;crop=null;guide.invalidate();status.setText("Enquadre livremente");}));
        root.addView(tools);space(root,10);
        stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        surface=new SurfaceView(this);guide=new Guide();stage.addView(surface,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));stage.addView(guide,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->fitPreview());
        surface.getHolder().addCallback(new SurfaceHolder.Callback(){
            public void surfaceCreated(SurfaceHolder h){openCamera();}
            public void surfaceChanged(SurfaceHolder h,int f,int w,int h2){}
            public void surfaceDestroyed(SurfaceHolder h){releaseCamera();}
        });
        space(root,8);status=text("Aponte. Encontre seu enquadramento.",12,MUTED);root.addView(status,new LinearLayout.LayoutParams(-1,dp(30)));
        LinearLayout controls=row();
        scanButton=button("✦  SCAN",v->scan());scanButton.setTextColor(GREEN);addWeighted(controls,scanButton);
        shutter=text("●",38,BG);shutter.setBackground(pill(FG,32));shutter.setContentDescription("Fotografar");shutter.setOnClickListener(v->capture());LinearLayout.LayoutParams cap=new LinearLayout.LayoutParams(dp(64),dp(64));cap.setMargins(dp(12),0,dp(12),0);controls.addView(shutter,cap);
        addWeighted(controls,button("IMPORTAR",v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,8);}));
        root.addView(controls);space(root,4);root.addView(text("VISÃO LOCAL  /  V0.1",9,MUTED));setContentView(root);
    }
    private void fitPreview(){if(stage==null||surface==null||guide==null||stage.getWidth()==0||stage.getHeight()==0)return;
        int w=stage.getWidth(),h=stage.getHeight();
        if((float)w/h>sourceRatio)w=Math.round(h*sourceRatio);else h=Math.round(w/sourceRatio);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(w,h,Gravity.CENTER);
        if(surface.getLayoutParams().width!=w||surface.getLayoutParams().height!=h){surface.setLayoutParams(p);guide.setLayoutParams(new FrameLayout.LayoutParams(w,h,Gravity.CENTER));}
    }
    private void openCamera(){
        if(!cameraScreen||camera!=null||surface==null||!surface.getHolder().getSurface().isValid()||checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
        try {
            int id=-1;Camera.CameraInfo info=new Camera.CameraInfo();
            for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}
            if(id<0){status.setText("Câmera traseira indisponível");return;}
            Camera.getCameraInfo(id,info);orientation=info.orientation;camera=Camera.open(id);camera.setDisplayOrientation(orientation);
            Camera.Parameters p=camera.getParameters(); Camera.Size best=choose(p.getSupportedPreviewSizes(),4f/3f,1280L*960);
            p.setPreviewSize(best.width,best.height);pw=best.width;ph=best.height;
            Camera.Size jpg=choose(p.getSupportedPictureSizes(),(float)pw/ph,12_000_000L);p.setPictureSize(jpg.width,jpg.height);p.setJpegQuality(95);p.setRotation(orientation);
            if(p.getSupportedFocusModes()!=null&&p.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            p.setPreviewFormat(ImageFormat.NV21);camera.setParameters(p);sourceRatio=(orientation==90||orientation==270)?(float)ph/pw:(float)pw/ph;fitPreview();
            camera.setPreviewDisplay(surface.getHolder());camera.setPreviewCallback(this::preview);camera.startPreview();havePreview=false;status.setText("Toque em SCAN ou arraste um quadro.");
        } catch(Exception e){releaseCamera();status.setText("Não consegui abrir a câmera. Tente reabrir o app.");}
    }
    private Camera.Size choose(java.util.List<Camera.Size> sizes,float target,long maxPixels){
        Camera.Size best=sizes.get(0);double bs=-1e9;
        for(Camera.Size s:sizes){long p=(long)s.width*s.height;double fit=Math.abs((double)s.width/s.height-target);double score=-fit*30+Math.log(Math.max(1,Math.min(p,maxPixels)))-Math.max(0,Math.log((double)p/maxPixels))*2;if(score>bs){bs=score;best=s;}}
        return best;
    }
    private long lastSample=0;
    private void preview(byte[] data,Camera c){long now=SystemClock.elapsedRealtime();if(data==null||pw<1||ph<1||now-lastSample<250)return;lastSample=now;
        boolean rot=orientation==90||orientation==270;int w=rot?Math.max(24,Math.round(64f*ph/pw)):64,h=rot?64:Math.max(24,Math.round(64f*ph/pw));float[] a=new float[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            float u=(x+.5f)/w,v=(y+.5f)/h;float sx=u,sy=v;
            if(orientation==90){sx=v;sy=1-u;}else if(orientation==270){sx=1-v;sy=u;}else if(orientation==180){sx=1-u;sy=1-v;}
            int ix=Math.min(pw-1,(int)(sx*pw)),iy=Math.min(ph-1,(int)(sy*ph));int k=iy*pw+ix;if(k<data.length)a[y*w+x]=data[k]&255;
        }
        if(auto&&crop!=null&&trackingPrevious!=null){
            float[] motion=Framing.displacement(trackingPrevious,a,w,h,crop.x+crop.w/2,crop.y+crop.h/2);
            if(motion!=null){
                lostFrames=0;float scale=crop.w/Math.min(1,ratios[ratio]/sourceRatio);
                crop=Framing.fit(sourceRatio,ratios[ratio],Math.max(.45f,Math.min(1,scale)),crop.x+crop.w/2+motion[0],crop.y+crop.h/2+motion[1]);
                float cx=crop.x+crop.w/2,cy=crop.y+crop.h/2;
                boolean aligned=Math.abs(cx-.5f)<.10f&&Math.abs(cy-.5f)<.10f;
                shutter.setBackground(pill(aligned?GREEN:FG,32));
                status.setText(aligned?"Quadro alinhado • pronto para fotografar":"Ajuste o movimento • quadro acompanhando");
                guide.invalidate();
            }else if(++lostFrames>=3){auto=false;status.setText("Rastreio perdido • toque em SCAN de novo");shutter.setBackground(pill(FG,32));guide.invalidate();}
        }
        trackingPrevious=a;recent=a;rw=w;rh=h;havePreview=true;
    }
    private void scan(){if(!havePreview||recent==null){toast("Aguarde a câmera.");return;}crop=Framing.suggest(recent,rw,rh,ratios[ratio]);auto=true;trackingPrevious=recent;lostFrames=0;guide.invalidate();String direction=(crop.x+crop.w/2>.57?"direita":crop.x+crop.w/2<.43?"esquerda":crop.y+crop.h/2>.57?"baixo":crop.y+crop.h/2<.43?"cima":"centro");status.setText("Sugestão: "+direction+" • ajuste arrastando o quadro");}
    private void toggleFlash(){if(camera==null)return;try{Camera.Parameters p=camera.getParameters();java.util.List<String> modes=p.getSupportedFlashModes();if(modes==null||!modes.contains(Camera.Parameters.FLASH_MODE_ON)){toast("Flash indisponível");return;}flash=!flash;p.setFlashMode(flash?Camera.Parameters.FLASH_MODE_ON:Camera.Parameters.FLASH_MODE_OFF);camera.setParameters(p);flashButton.setText(flash?"FLASH ON":"FLASH OFF");}catch(Exception e){toast("Flash indisponível");}}
    private void focus(float x,float y){if(camera==null)return;try{Camera.Parameters p=camera.getParameters();
        if(p.getMaxNumFocusAreas()>0){
            float u=x,v=y;if(orientation==90){u=y;v=1-x;}else if(orientation==270){u=1-y;v=x;}else if(orientation==180){u=1-x;v=1-y;}
            int tx=(int)(u*2000-1000),ty=(int)(v*2000-1000);
            Rect a=new Rect(Math.max(-1000,tx-125),Math.max(-1000,ty-125),Math.min(1000,tx+125),Math.min(1000,ty+125));
            p.setFocusAreas(Collections.singletonList(new Camera.Area(a,800)));
            if(p.getMaxNumMeteringAreas()>0)p.setMeteringAreas(Collections.singletonList(new Camera.Area(a,800)));
            if(p.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_AUTO))p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            camera.cancelAutoFocus();camera.setParameters(p);
        }
        camera.autoFocus((s,c)->{});}catch(Exception ignored){}}
    private void releaseCamera(){havePreview=false;if(camera!=null){try{camera.setPreviewCallback(null);camera.stopPreview();}catch(Exception ignored){}try{camera.release();}catch(Exception ignored){}camera=null;}}
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] g){super.onRequestPermissionsResult(req,p,g);if(req==CAMERA_REQUEST){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)openCamera();else status.setText("Permita câmera nos ajustes ou importe uma foto.");}}
    @Override protected void onPause(){super.onPause();releaseCamera();}
    @Override protected void onResume(){super.onResume();if(cameraScreen)openCamera();}
    @Override protected void onDestroy(){releaseCamera();io.shutdown();super.onDestroy();}
    private class Guide extends View{
        Paint p=new Paint(3);float sx,sy,ox,oy,initialScale=.8f;boolean dragging=false,pinching=false;
        ScaleGestureDetector detector=new ScaleGestureDetector(MainActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector d){pinching=true;auto=false;Framing.Crop f=current();initialScale=f.w/Math.min(1,ratios[ratio]/sourceRatio);return true;}
            @Override public boolean onScale(ScaleGestureDetector d){Framing.Crop f=current();initialScale=Math.max(.42f,Math.min(1,initialScale*d.getScaleFactor()));crop=Framing.fit(sourceRatio,ratios[ratio],initialScale,f.x+f.w/2,f.y+f.h/2);invalidate();status.setText("Tamanho do quadro ajustado");return true;}
        });
        Guide(){super(MainActivity.this);setContentDescription("Enquadramento manual arrastável");}
        private Framing.Crop current(){return crop==null?Framing.fit(sourceRatio,ratios[ratio],1,.5f,.5f):crop;}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();Framing.Crop f=current();RectF box=new RectF(f.x*w,f.y*h,(f.x+f.w)*w,(f.y+f.h)*h);
            p.setStyle(Paint.Style.FILL);p.setColor(0x99050a0a);c.drawRect(0,0,w,box.top,p);c.drawRect(0,box.bottom,w,h,p);c.drawRect(0,box.top,box.left,box.bottom,p);c.drawRect(box.right,box.top,w,box.bottom,p);
            p.setColor(0x44FFFFFF);p.setStrokeWidth(dp(1));for(int n=1;n<3;n++){c.drawLine(box.left+box.width()*n/3,box.top,box.left+box.width()*n/3,box.bottom,p);c.drawLine(box.left,box.top+box.height()*n/3,box.right,box.top+box.height()*n/3,p);}
            p.setColor(auto?GREEN:FG);p.setStrokeWidth(dp(2));float k=dp(19);for(int i=0;i<4;i++){float x=i%2==0?box.left:box.right,y=i<2?box.top:box.bottom;c.drawLine(x,y,x+(i%2==0?k:-k),y,p);c.drawLine(x,y,x,y+(i<2?k:-k),p);}
            if(auto){p.setColor(GREEN);p.setTypeface(Typeface.MONOSPACE);p.setTextSize(dp(10));c.drawText(" 01 / FRAME ",box.left+dp(4),box.top+dp(16),p);}
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){detector.onTouchEvent(e);if(detector.isInProgress())return true;float x=e.getX()/Math.max(1,getWidth()),y=e.getY()/Math.max(1,getHeight());switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: sx=x;sy=y;Framing.Crop f=current();ox=f.x+f.w/2;oy=f.y+f.h/2;dragging=false;pinching=false;return true;
            case MotionEvent.ACTION_MOVE:if(pinching)return true;if(Math.hypot(x-sx,y-sy)>.025)dragging=true;if(dragging){crop=Framing.fit(sourceRatio,ratios[ratio],.77f,ox+x-sx,oy+y-sy);auto=false;invalidate();status.setText("Quadro manual");}return true;
            case MotionEvent.ACTION_UP:if(!dragging&&!pinching)focus(x,y);return true;
            case MotionEvent.ACTION_CANCEL:return true;
        }return true;}
    }
    private void capture(){if(camera==null||busy){toast("A câmera ainda não está pronta.");return;}busy=true;status.setText("Capturando…");final Framing.Crop selected=crop==null?Framing.fit(sourceRatio,ratios[ratio],1,.5f,.5f):crop;
        try{camera.takePicture(null,null,(data,c)->{releaseCamera();io.execute(()->{try{Bitmap b=decodeJpeg(data);Bitmap cropped=cropBitmap(b,selected);if(cropped!=b)b.recycle();runOnUiThread(()->showEditor(cropped));}catch(Exception e){runOnUiThread(()->{toast("Não consegui abrir a foto.");showCamera();});}});});}
        catch(Exception e){busy=false;toast("Falha na captura");releaseCamera();openCamera();}
    }
    Bitmap rotate(Bitmap b,int degrees,boolean flip){if(degrees==0&&!flip)return b;Matrix m=new Matrix();if(flip)m.postScale(-1,1);m.postRotate(degrees);Bitmap a=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);if(a!=b)b.recycle();return a;}
    Bitmap decodeJpeg(byte[] data)throws Exception{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);o.inSampleSize=1;while((long)o.outWidth*o.outHeight/o.inSampleSize/o.inSampleSize>16_000_000L)o.inSampleSize*=2;o.inJustDecodeBounds=false;Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,o);if(b==null)throw new IOException("decode");
        ExifInterface ex=new ExifInterface(new ByteArrayInputStream(data));int exif=ex.getAttributeInt(ExifInterface.TAG_ORIENTATION,1);
        if(exif==6||exif==8||exif==3||exif==2||exif==4||exif==5||exif==7)return rotate(b,exif==6||exif==5?90:exif==8||exif==7?270:exif==3||exif==4?180:0,exif==2||exif==4||exif==5||exif==7);
        if(b.getWidth()>b.getHeight()&&(orientation==90||orientation==270))return rotate(b,orientation,false);return b;
    }
    Bitmap cropBitmap(Bitmap b,Framing.Crop f){int w=b.getWidth(),h=b.getHeight();int x=Math.max(0,Math.min(w-1,Math.round(f.x*w))),y=Math.max(0,Math.min(h-1,Math.round(f.y*h)));int cw=Math.max(1,Math.min(w-x,Math.round(f.w*w))),ch=Math.max(1,Math.min(h-y,Math.round(f.h*h)));
        // Match the aspect ratio exactly despite sensor JPEG/preview size differences.
        float r=ratios[ratio];if((float)cw/ch>r){int n=Math.max(1,Math.round(ch*r));x+=(cw-n)/2;cw=n;}else{int n=Math.max(1,Math.round(cw/r));y+=(ch-n)/2;ch=n;}
        return Bitmap.createBitmap(b,x,y,cw,ch);}
    @Override protected void onActivityResult(int req,int result,Intent d){super.onActivityResult(req,result,d);if(req!=8||result!=RESULT_OK||d==null||d.getData()==null)return;Uri u=d.getData();releaseCamera();io.execute(()->{try{android.graphics.ImageDecoder.Source src=android.graphics.ImageDecoder.createSource(getContentResolver(),u);Bitmap b=android.graphics.ImageDecoder.decodeBitmap(src,(decoder,info,s)->{decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);int w=info.getSize().getWidth(),h=info.getSize().getHeight();if((long)w*h>16_000_000L){float scale=(float)Math.sqrt(16_000_000.0/(w*(double)h));decoder.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));}});runOnUiThread(()->showEditor(b));}catch(Exception e){runOnUiThread(()->{toast("Não consegui abrir esta imagem.");showCamera();});}});}
    private void showEditor(Bitmap b){releaseCamera();cameraScreen=false;busy=false;original=b;look=0;grain=0;strength=85;paper=false;vignette=false;leak=false;dateStamp=false;LinearLayout root=scaffold("02 / REVELAÇÃO");ImageView iv=new ImageView(this);photo=iv;iv.setScaleType(ImageView.ScaleType.FIT_CENTER);iv.setBackgroundColor(Color.BLACK);root.addView(iv,new LinearLayout.LayoutParams(-1,0,1));space(root,12);
        root.addView(text("L A B   /   3 5 M M  +  C C D",10,MUTED));space(root,6);HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);LinearLayout presets=row();ArrayList<TextView> buttons=new ArrayList<>();
        for(int i=0;i<looks.length;i++){final int q=i;TextView t=button(looks[i],v->{look=q;for(int j=0;j<buttons.size();j++)buttons.get(j).setTextColor(j==q?GREEN:FG);updatePreview();});t.setTextColor(i==0?GREEN:FG);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(118),dp(44));lp.setMargins(dp(3),0,dp(3),0);presets.addView(t,lp);buttons.add(t);}scroll.addView(presets);root.addView(scroll);space(root,10);
        LinearLayout g=row();granLabel=text("GRÃO "+grain,11,MUTED);g.addView(granLabel,new LinearLayout.LayoutParams(dp(75),dp(42)));SeekBar slider=new SeekBar(this);slider.setMax(80);slider.setProgress(grain);g.addView(slider,new LinearLayout.LayoutParams(0,dp(42),1));slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int x,boolean from){grain=x;granLabel.setText("GRÃO "+grain);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){updatePreview();}});root.addView(g);
        LinearLayout intensity=row();TextView str=text("INT "+strength,11,MUTED);intensity.addView(str,new LinearLayout.LayoutParams(dp(75),dp(36)));SeekBar mix=new SeekBar(this);mix.setMax(100);mix.setProgress(strength);intensity.addView(mix,new LinearLayout.LayoutParams(0,dp(36),1));mix.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){strength=v;str.setText("INT "+v);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){updatePreview();}});root.addView(intensity);
        HorizontalScrollView options=new HorizontalScrollView(this);options.setHorizontalScrollBarEnabled(false);LinearLayout effects=row();
        TextView vin=button("VINHETA",v->{vignette=!vignette;((TextView)v).setTextColor(vignette?GREEN:FG);updatePreview();});TextView light=button("LUZ",v->{leak=!leak;((TextView)v).setTextColor(leak?GREEN:FG);updatePreview();});TextView stamp=button("DATA",v->{dateStamp=!dateStamp;((TextView)v).setTextColor(dateStamp?GREEN:FG);updatePreview();});
        for(TextView t:new TextView[]{vin,light,stamp}){LinearLayout.LayoutParams el=new LinearLayout.LayoutParams(dp(101),dp(40));el.setMargins(dp(3),0,dp(3),0);effects.addView(t,el);}options.addView(effects);root.addView(options);space(root,8);
        LinearLayout actions=row();addWeighted(actions,button("VOLTAR",v->{if(!busy){if(previewBitmap!=null){previewBitmap.recycle();previewBitmap=null;}if(original!=null){original.recycle();original=null;}showCamera();}}));paperButton=button("BORDA OFF",v->{paper=!paper;paperButton.setText(paper?"BORDA ON":"BORDA OFF");updatePreview();});addWeighted(actions,paperButton);TextView save=button("SALVAR",v->save());save.setTextColor(BG);save.setBackground(pill(GREEN,18));addWeighted(actions,save);root.addView(actions);setContentView(root);updatePreview();
    }
    private void updatePreview(){if(original==null)return;int w=original.getWidth(),h=original.getHeight();float s=Math.min(1,900f/Math.max(w,h));Bitmap small=Bitmap.createScaledBitmap(original,Math.max(1,(int)(w*s)),Math.max(1,(int)(h*s)),true);Bitmap b=develop(small,look,grain,paper,strength,vignette,leak,dateStamp);if(small!=original)small.recycle();photo.setImageBitmap(b);if(previewBitmap!=null)previewBitmap.recycle();previewBitmap=b;}
    private Bitmap develop(Bitmap src,int style,int noise,boolean border,int intensity,boolean vign,boolean lightLeak,boolean stamp){
        int w=src.getWidth(),h=src.getHeight();int pad=border?Math.max(8,(int)(Math.min(w,h)*.045f)):0, bottom=border?pad*2:0;
        Bitmap dst=Bitmap.createBitmap(w+2*pad,h+pad+bottom,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(dst);c.drawColor(0xfff2f0e8);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float amount=intensity/100f;
        // Distinct aesthetic profiles, not calibrated emulations of proprietary stocks.
        float[] sats={1,.85f,.79f,1.28f,0,.74f,1.18f,1.27f};
        float[][] tones={
            {1,1,1,0,0,0},
            {1.07f,1.02f,.89f,6,3,6}, // Warm highlights, faded blue shadows
            {.94f,1.00f,1.17f,4,7,13}, // Cool tungsten look
            {1.16f,1.10f,1.09f,-14,-12,-13}, // Slide contrast
            {1.24f,1.24f,1.24f,-20,-20,-20}, // Classic black and white
            {.94f,.88f,.83f,20,19,23}, // Soft warm print
            {1.10f,1.03f,1.07f,-4,1,5}, // Cool CCD pop
            {1.21f,1.12f,.93f,-13,-8,-2} // Warm direct-flash look
        };
        ColorMatrix mat=new ColorMatrix();mat.setSaturation(1+(sats[style]-1)*amount);float[] t=tones[style];
        mat.postConcat(new ColorMatrix(new float[]{1+(t[0]-1)*amount,0,0,0,t[3]*amount,0,1+(t[1]-1)*amount,0,0,t[4]*amount,0,0,1+(t[2]-1)*amount,0,t[5]*amount,0,0,0,1,0}));
        p.setColorFilter(new ColorMatrixColorFilter(mat));c.drawBitmap(src,pad,pad,p);p.setColorFilter(null);
        c.save();c.translate(pad,pad);c.clipRect(0,0,w,h);
        if(vign){p.setShader(new RadialGradient(w*.5f,h*.48f,(float)Math.hypot(w,h)*.57f,new int[]{0,0,0x99060b12},new float[]{0,.52f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);}
        if(lightLeak){float radius=Math.max(w,h)*.69f;p.setShader(new RadialGradient(-w*.03f,h*.18f,radius,new int[]{0xA8FFDB85,0x70E93B25,0x00CF2113},new float[]{0,.34f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);}
        int defaultGrain=(int)(new int[]{0,22,35,12,30,14,9,8}[style]*amount);int combined=Math.min(100,noise+defaultGrain);
        if(combined>0){int[] tile=new int[128*128];Random rng=new Random(71);for(int i=0;i<tile.length;i++){int a=(int)(rng.nextFloat()*combined*.55f);tile[i]=(a<<24)|(rng.nextBoolean()?0x00ffffff:0);}Bitmap grainBmp=Bitmap.createBitmap(tile,128,128,Bitmap.Config.ARGB_8888);BitmapShader sh=new BitmapShader(grainBmp,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);p.setShader(sh);c.drawRect(0,0,w,h,p);p.setShader(null);grainBmp.recycle();}
        if(stamp){String date=new java.text.SimpleDateFormat("yy.MM.dd",Locale.US).format(new java.util.Date());p.setTypeface(Typeface.create(Typeface.MONOSPACE,Typeface.BOLD));p.setTextAlign(Paint.Align.RIGHT);p.setTextSize(Math.max(13,w*.045f));p.setColor(0xffff9a38);p.setShadowLayer(Math.max(1,w*.0015f),0,0,0xff4a2411);c.drawText(date,w-w*.043f,h-h*.047f,p);p.clearShadowLayer();p.setTextAlign(Paint.Align.LEFT);}
        c.restore();return dst;
    }
    private void save(){if(busy||original==null)return;busy=true;final Bitmap source=original;int l=look,g=grain,mix=strength;boolean b=paper,vig=vignette,leakOn=leak,stamp=dateStamp;toast("Salvando na galeria…");io.execute(()->{Uri item=null;try{Bitmap result=develop(source,l,g,b,mix,vig,leakOn,stamp);ContentValues val=new ContentValues();val.put(MediaStore.Images.Media.DISPLAY_NAME,"VISOR_"+System.currentTimeMillis()+".jpg");val.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");val.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/Visor");val.put(MediaStore.Images.Media.IS_PENDING,1);item=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,val);if(item==null)throw new IOException("MediaStore");try(OutputStream stream=getContentResolver().openOutputStream(item)){if(stream==null||!result.compress(Bitmap.CompressFormat.JPEG,95,stream))throw new IOException("save");}finally{result.recycle();}val.clear();val.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(item,val,null,null);runOnUiThread(()->{busy=false;toast("Salvo em Fotos / Visor");});}catch(Exception e){if(item!=null)getContentResolver().delete(item,null,null);runOnUiThread(()->{busy=false;toast("Não consegui salvar. Tente de novo.");});}});}
}
