package sv.zuno.luma;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ColorSpace;
import android.graphics.ImageDecoder;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import java.io.*;
import java.util.concurrent.*;

public class MainActivity extends ComponentActivity {
    private static native boolean process(Bitmap image, boolean night);
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private ProcessCameraProvider provider;
    private androidx.camera.core.Camera camera;
    private ImageCapture capture;
    private PreviewView preview;
    private OrientationEventListener orientation;
    private int rotation=Surface.ROTATION_0;
    private Uri lastPhoto;
    private TextView review;
    private TextView status, shutter, flip, mode, flash, zoom;
    private boolean front,night,busy;
    private int flashMode=ImageCapture.FLASH_MODE_OFF;
    private final int mint=0xff92f4d4;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size,int color){
        TextView t=new TextView(this);
        t.setText(text); t.setTextColor(color); t.setTextSize(size);
        t.setGravity(Gravity.CENTER); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setMinHeight(dp(48)); t.setPadding(dp(4),0,dp(4),0);
        return t;
    }
    private void row(LinearLayout root,TextView... views){
        LinearLayout r=new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        for(TextView v:views) r.addView(v,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(r,-1,-2);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);
        root.setBackgroundColor(0xff0d1518);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(10),i.getSystemWindowInsetTop(),dp(10),i.getSystemWindowInsetBottom()+dp(12));
            return i;
        });
        flash=label("Flash · Off",14,Color.WHITE);
        review=label("Ver foto",14,Color.WHITE);
        review.setEnabled(false); review.setAlpha(.4f);
        review.setOnClickListener(v->{
            if(lastPhoto==null)return;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(lastPhoto,"image/jpeg")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            }catch(ActivityNotFoundException error){status.setText("Abrí la foto desde Galería");}
        });
        row(root,label("L U M A",17,mint),review,flash);
        orientation=new OrientationEventListener(this){
            @Override public void onOrientationChanged(int angle){
                if(angle==ORIENTATION_UNKNOWN)return;
                int quadrant=(angle+45)/90%4;
                if(Math.abs((angle+45)%90-45)<35)rotation=(4-quadrant)%4;
            }
        };
        preview=new PreviewView(this);
        preview.setScaleType(PreviewView.ScaleType.FIT_CENTER);
        root.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        status=label("Iniciando cámara…",14,0xffccd9d9);
        root.addView(status,-1,-2);
        mode=label("Natural",15,mint);
        flip=label("Girar",15,Color.WHITE);
        zoom=label("1×",15,Color.WHITE);
        row(root,mode,zoom,flip);
        shutter=label("",12,Color.BLACK);
        shutter.setContentDescription("Tomar foto");
        GradientDrawable disk=new GradientDrawable();
        disk.setShape(GradientDrawable.OVAL); disk.setColor(mint);
        disk.setStroke(dp(5),Color.WHITE);
        shutter.setBackground(disk);
        LinearLayout.LayoutParams circle=new LinearLayout.LayoutParams(dp(76),dp(76));
        circle.gravity=Gravity.CENTER; circle.setMargins(0,dp(8),0,dp(8));
        root.addView(shutter,circle);
        setContentView(root);
        shutter.setOnClickListener(v->shoot());
        mode.setOnClickListener(v->{
            if(busy)return;
            night=!night; mode.setText(night?"Noche":"Natural");
        });
        flip.setOnClickListener(v->{if(!busy && provider!=null){front=!front;bind();}});
        flash.setOnClickListener(v->{
            if(busy||capture==null||!v.isEnabled())return;
            flashMode=flashMode==ImageCapture.FLASH_MODE_OFF?ImageCapture.FLASH_MODE_AUTO:
                    flashMode==ImageCapture.FLASH_MODE_AUTO?ImageCapture.FLASH_MODE_ON:ImageCapture.FLASH_MODE_OFF;
            capture.setFlashMode(flashMode);
            flash.setText(flashMode==ImageCapture.FLASH_MODE_AUTO?"Flash · Auto":
                    flashMode==ImageCapture.FLASH_MODE_ON?"Flash · Sí":"Flash · Off");
        });
        zoom.setOnClickListener(v->{
            if(camera==null||busy)return;
            ZoomState z=camera.getCameraInfo().getZoomState().getValue();
            if(z==null)return;
            float target=z.getZoomRatio()>1.1f?1f:Math.min(2f,z.getMaxZoomRatio());
            camera.getCameraControl().setZoomRatio(target);
            zoom.setText(target==2?"2×":target==1?"1×":String.format("%.1f×",target));
        });
        preview.setOnTouchListener((v,e)->{
            if(e.getAction()==MotionEvent.ACTION_UP && camera!=null&&!busy){
                MeteringPoint point=preview.getMeteringPointFactory().createPoint(e.getX(),e.getY());
                camera.getCameraControl().startFocusAndMetering(new FocusMeteringAction.Builder(point).build());
                status.setText("Enfocando…");
                v.postDelayed(()->{if(!busy && status.getText().equals("Enfocando…"))ready();},1000);
            }
            return true;
        });
        start();
    }
    @Override protected void onResume(){
        super.onResume();
        if(orientation.canDetectOrientation())orientation.enable();
    }
    @Override protected void onPause(){
        orientation.disable();
        super.onPause();
    }
    private void ready(){status.setText("Tocá para enfocar  ·  Mejora automática");}
    private void start(){
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.CAMERA},10);return;
        }
        var future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{
            try {provider=future.get();bind();}
            catch(Exception ex){status.setText("No se pudo iniciar. Tocá el disparador para reintentar.");}
        },getMainExecutor());
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] granted){
        super.onRequestPermissionsResult(code,perms,granted);
        if(code==10){
            if(granted.length>0 && granted[0]==PackageManager.PERMISSION_GRANTED)start();
            else status.setText("Activá el permiso de cámara en Ajustes y tocá el disparador.");
        }
    }
    private void bind(){
        try {
            CameraSelector selector=front?CameraSelector.DEFAULT_FRONT_CAMERA:CameraSelector.DEFAULT_BACK_CAMERA;
            if(!provider.hasCamera(selector)){
                front=!front; status.setText("Esa cámara no está disponible");return;
            }
            provider.unbindAll();
            Preview live=new Preview.Builder().build();
            live.setSurfaceProvider(preview.getSurfaceProvider());
            capture=new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setJpegQuality(98).build();
            camera=provider.bindToLifecycle(this,selector,live,capture);
            flashMode=ImageCapture.FLASH_MODE_OFF;
            flash.setEnabled(camera.getCameraInfo().hasFlashUnit());
            flash.setText(flash.isEnabled()?"Flash · Off":"Sin flash");
            zoom.setText("1×");ready();
        } catch(Exception ex){capture=null;camera=null;status.setText("Cámara ocupada. Volvé a intentar.");}
    }
    private void finishShot(String message){
        runOnUiThread(()->{busy=false;shutter.setAlpha(1f);status.setText(message);});
    }
    private void shoot(){
        if(busy)return;
        if(capture==null){start();return;}
        busy=true; shutter.setAlpha(.4f);status.setText("Capturando…");
        final boolean dark=night;
        try {
            File file=File.createTempFile("shot",".jpg",getCacheDir());
            capture.setTargetRotation(rotation);
            capture.takePicture(new ImageCapture.OutputFileOptions.Builder(file).build(),
                getMainExecutor(),new ImageCapture.OnImageSavedCallback(){
                    @Override public void onError(ImageCaptureException e){
                        file.delete();finishShot("No se pudo capturar. Intentá otra vez.");
                    }
                    @Override public void onImageSaved(ImageCapture.OutputFileResults results){
                        status.setText("Mejorando foto…");
                        worker.execute(()->save(file,dark));
                    }
                });
        }catch(Exception ex){finishShot("Revisá el espacio disponible");}
    }
    private void save(File file,boolean dark){
        ContentResolver resolver=getContentResolver();
        Bitmap image=null;
        Uri uri=null;
        try {
            boolean enhanced=false;
            try {
                System.loadLibrary("luma");
                image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(d,info,src)->{
                    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    d.setMutableRequired(true);
                    d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
                });
                enhanced=process(image,dark);
            }catch(Exception|OutOfMemoryError|UnsatisfiedLinkError error){enhanced=false;}
            ContentValues values=new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,"Luma_"+System.currentTimeMillis()+".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
            values.put(MediaStore.Images.Media.RELATIVE_PATH,"DCIM/LumaCam");
            values.put(MediaStore.Images.Media.IS_PENDING,1);
            uri=resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new IOException();
            try(OutputStream out=resolver.openOutputStream(uri)){
                if(out==null)throw new IOException();
                if(enhanced){
                    if(!image.compress(Bitmap.CompressFormat.JPEG,97,out))throw new IOException();
                } else try(InputStream in=new FileInputStream(file)){
                    byte[] buf=new byte[65536];int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);
                }
            }
            values.clear();values.put(MediaStore.Images.Media.IS_PENDING,0);
            if(resolver.update(uri,values,null,null)<1)throw new IOException();
            file.delete();
            Uri saved=uri;
            runOnUiThread(()->{lastPhoto=saved;review.setEnabled(true);review.setAlpha(1f);});
            finishShot(enhanced?"Foto mejorada y guardada en LumaCam":"Se guardó el original sin mejora");
        }catch(Exception|OutOfMemoryError e){
            if(uri!=null)try{resolver.delete(uri,null,null);}catch(Exception ignored){}
            finishShot("No se guardó en Galería. Revisá el espacio.");
        }finally{if(image!=null)image.recycle();if(isDestroyed())worker.shutdown();}
    }
    @Override protected void onDestroy(){
        if(!busy)worker.shutdown();
        super.onDestroy();
    }
}
