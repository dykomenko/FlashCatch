package dev.dykomenko.flashcatch;

import android.app.Activity;
import android.content.Intent;
import android.graphics.ImageFormat;
import android.hardware.Camera;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import android.util.Log;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.sysutil.ScalarInput;

public final class Main extends Activity implements SurfaceHolder.Callback {
    final Handler ui=new Handler();
    final Run run=new Run();
    private CameraEx ex;
    private Camera cam;
    private CameraEx.AutoPictureReviewControl review;
    private Screen overlay;
    private Live live;
    private History history,queued;
    private long queuedAt;
    private RawSession rawSession;
    private SurfaceHolder output;
    private boolean foreground,surface,opening,video,keep,rawTried;
    private long waitFrom, keepAt;
    String source="Y", message="";
    private static long now(){return SystemClock.elapsedRealtime();}
    private static void warn(Throwable t){Log.w("FlashCatch","Camera API",t);}

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        run.meter.sensitivity(getPreferences(0).getInt("level",6));
        FrameLayout root=new FrameLayout(this);
        SurfaceView preview=new SurfaceView(this);
        output=preview.getHolder();
        output.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        output.addCallback(this);root.addView(preview);
        overlay=new Screen(this);root.addView(overlay);setContentView(root);
    }
    @Override public void onResume(){
        super.onResume();foreground=true;openIfReady();
    }
    @Override public void onPause(){
        foreground=false;closeCamera();super.onPause();
    }
    @Override public void surfaceCreated(SurfaceHolder h){surface=true;openIfReady();}
    @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int height){}
    @Override public void surfaceDestroyed(SurfaceHolder h){surface=false;closeCamera();}
    private void openIfReady(){
        if(!surface || !foreground || ex!=null || opening || run.exit || run.saving)return;
        opening=true;
        run.fault=null;run.busy=false;run.arm(false);
        rawTried=video=false;source="Y";message="";
        try{
            ex=CameraEx.open(0,null);cam=ex.getNormalCamera();
            Camera.Parameters params=cam.getParameters();
            String drive=ex.createParametersModifier(params).getDriveMode();
            if(!"single".equals(drive)){
                run.fail("Выберите одиночную съёмку в меню Sony");
                overlay.invalidate();return;
            }
            if(!"manual".equals(params.getFocusMode()))message="Для скорости выберите MF";
            bindPhoto();
            cam.setPreviewDisplay(output);
            cam.startPreview();
            startSource();
            ui.post(tick);
        }catch(Throwable e){
            warn(e);run.fail("Камера недоступна • выйдите через MENU");overlay.invalidate();
        }finally{opening=false;}
    }
    private void bindPhoto(){
        ex.setShutterListener(new CameraEx.ShutterListener(){
            public void onShutter(final int code,final CameraEx from){
                ui.post(new Runnable(){public void run(){
                    if(from!=ex)return;
                    if(run.mode==Run.RAW){
                        if(rawSession!=null)rawSession.shutter(code);
                        return;
                    }
                    if(!run.busy || run.shutter)return;
                    boolean done=run.onShutter(code);
                    try{ex.cancelTakePicture();}catch(Throwable e){warn(e);}
                    try{if(review!=null)review.cancelAutoPictureReview();}catch(Throwable e){warn(e);}
                    try{cam.startPreview();}catch(Throwable e){warn(e);}
                    if(done)rearm();
                    if(run.fault!=null)finishedOrFailed();
                }});
            }
        });
        ex.setStoreImageCompleteListener(new CameraEx.StoreImageCompleteListener(){
            public void onDone(int sequence,CameraEx.StoreImageInfo info,final CameraEx from){
                final String path=info==null || info.FileName==null?null:
                    (info.DirectoryName==null?"":info.DirectoryName)+"/"+info.FileName;
                ui.post(new Runnable(){public void run(){
                    if(from!=ex)return;
                    if(run.mode==Run.RAW){
                        if(rawSession!=null)rawSession.stored(path);
                        return;
                    }
                    if(run.stored(path))rearm();
                }});
            }
        });
        try{review=new CameraEx.AutoPictureReviewControl();ex.setAutoPictureReviewControl(review);}
        catch(Throwable e){warn(e);review=null;}
    }
    boolean rawActive(RawSession s){
        return s==rawSession && foreground && surface && ex!=null && run.mode==Run.RAW;
    }
    void repaint(){overlay.invalidate();}
    private void inspectPhoto(boolean enable){
        run.photoBlock=RawGate.UNKNOWN;
        try{
            RawCamera port=new RawCamera(ex,cam);
            run.photoBlock=enable?port.enable(false):RawGate.check(port,false);
        }catch(Throwable e){warn(e);}
        if(run.photoBlock!=null){run.arm(false);power(false);}
        repaint();
    }
    private void firePhoto(){
        String error;
        try{error=RawGate.photo(new RawCamera(ex,cam),run);}
        catch(Throwable e){warn(e);error=RawGate.UNKNOWN;}
        if(error!=null){
            run.photoBlock=error;run.busy=false;run.arm(false);power(false);
            if("Ошибка спуска".equals(error))run.fail(error);
            repaint();
        }
    }
    private void inspectRaw(boolean enable){
        run.rawBlock=RawGate.UNKNOWN;
        try{
            RawCamera port=new RawCamera(ex,cam);
            run.rawBlock=enable?port.enable():RawGate.check(port);
        }catch(Throwable e){warn(e);}
        repaint();
    }
    private void toggleRaw(){
        if(rawSession!=null){rawSession.requestStop();return;}
        if(run.pending() || !foreground || !surface || run.exit || run.fault!=null)return;
        boolean blocked=run.rawBlock!=null;
        inspectRaw(false);
        if(blocked || run.rawBlock!=null)return;
        try{
            rawSession=new RawSession(this,new RawCamera(ex,cam));
            power(true);rawSession.start();
        }catch(Throwable e){
            warn(e);
            if(rawSession!=null)rawSession.close();
            rawSession=null;run.fail("Сбой запуска RAW");finishedOrFailed();
        }
    }
    void rawEnded(RawSession s,String error){
        if(rawSession!=s)return;
        rawSession=null;power(false);
        if(error!=null){
            run.rawBlock=error;run.fail(error);
        }else if(!run.exit){
            try{cam.startPreview();inspectRaw(false);}
            catch(Throwable e){warn(e);run.fail("Нет Live View");}
        }
        repaint();
        if(run.exit)finish();
    }
    private void stopLive(){
        if(live!=null){live.close();live=null;}
        history=null;run.width=run.height=run.prior=0;
    }
    private void startSource(){
        waitFrom=now();run.meter.reset();video=rawTried=false;
        if(run.mode==Run.RAW){
            source="RAW";run.rawStage="";inspectRaw(false);return;
        }
        if(run.photoMode())inspectPhoto(false);
        if(!run.buffered()){source="Y";attachHistogram();return;}
        source="LV";
        try{
            if(history==null)history=new History();
            history.clear();run.prior=0;
            if(live==null)live=new Live(this,ex);
            live.next();
        }catch(Throwable e){warn(e);noBuffer(live);}
    }
    void noBuffer(Live sender){
        if(sender!=live || ex==null || !run.buffered() || run.pending())return;
        stopLive();run.mode=Run.PHOTO;run.arm(false);power(false);
        message="Нет буфера • только фото";
        startSource();overlay.invalidate();
    }
    private void changeMode(){
        if(ex==null || run.armed || run.pending() || run.exit || run.fault!=null)return;
        int next=(run.mode+1)%4;
        message="";run.saved=0;run.cardError=false;run.failedBuffers=0;
        if(run.buffered() && next==Run.BUFFER){
            run.mode=next;
            if(history!=null)history.clear();
            run.prior=0;run.arm(false);waitFrom=now();
        }else{
            stopLive();
            try{ex.setPreviewAnalizeListener(null);}catch(Throwable e){warn(e);}
            if(video)try{cam.setPreviewCallback(null);}catch(Throwable e){warn(e);}
            run.mode=next;startSource();
        }
        overlay.invalidate();
    }
    void preview(Live l){
        if(!run.buffered() || live!=l || ex==null || !foreground || run.exit || run.pending() || run.fault!=null)return;
        if(l.ms<waitFrom || now()-l.ms>400){l.next();return;}
        history.push(l.bytes,l.length,l.ms,l.width,l.height);
        run.width=l.width;run.height=l.height;run.prior=Math.min(8,history.count);
        if(!run.input(l.hist,l.ms)){l.next();return;}
        queued=history;queuedAt=System.currentTimeMillis();
        history=null;run.prior=queued.count-1;run.beginSave();
        if(run.mode==Run.BOTH)firePhoto();
        writeWhenReady();
        repaint();
    }
    // Never open a preview file while Sony is still writing the full-size shot.
    private void writeWhenReady(){
        if(queued==null || !run.readyToWrite())return;
        final History batch=queued;
        final long wall=queuedAt;
        queued=null;
        try{
            new Thread(new Runnable(){
                public void run(){
                    String error="карта";
                    for(int attempt=0;attempt<3;attempt++){
                        if(attempt>0)SystemClock.sleep(250L*attempt);
                        try{
                            java.io.File root=Environment.getExternalStorageDirectory();
                            String state="";
                            try{state=Environment.getExternalStorageState();}catch(Throwable e){warn(e);}
                            if(!History.cardVisible(root,state)){
                                error=Environment.MEDIA_MOUNTED_READ_ONLY.equals(state)?"защита":"нет карты";
                                continue;
                            }
                            batch.save(root,wall);error="";break;
                        }catch(Throwable e){
                            warn(e);error=batch.problem(e);
                            if(!batch.retryable || !(e instanceof java.io.IOException))break;
                        }
                    }
                    final String issue=error;
                    ui.post(new Runnable(){public void run(){saved(batch,issue);}});
                }
            },"FlashCatch SD").start();
        }catch(Throwable e){warn(e);saved(batch,"поток");}
    }
    private void saved(History batch,String error){
        run.endSave(batch.written,error);
        if(!run.armed)power(false);
        if(run.exit && !run.pending()){finish();return;}
        if(ex==null){openIfReady();return;}
        history=batch;
        if(!run.busy && run.fault==null)rearm();
        overlay.invalidate();
    }
    private void attachHistogram(){
        try{
            ex.setPreviewAnalizeListener(new CameraEx.PreviewAnalizeListener(){
                public void onAnalizedData(CameraEx.AnalizedData d,CameraEx from){
                    if(d==null || d.hist==null)return;
                    short[] light=d.hist.Y;
                    if(light==null || light.length==0)light=d.hist.G;
                    if(light!=null)deliver(light,from,false);
                }
            });
        }catch(Throwable e){warn(e);tryVideo();}
    }
    private void tryVideo(){
        if(run.mode!=Run.PHOTO || rawTried || cam==null || run.pending())return;
        rawTried=true;
        try{
            Camera.Parameters p=cam.getParameters();
            Camera.Size sz=p.getPreviewSize();
            if(sz==null || p.getPreviewFormat()!=ImageFormat.NV21 || sz.width<16 || sz.height<16)return;
            final int width=sz.width,height=sz.height;
            final CameraEx origin=ex;
            cam.setPreviewCallback(new Camera.PreviewCallback(){
                private final short[] hist=new short[256];
                public void onPreviewFrame(byte[] frame,Camera camera){
                    if(camera!=cam || !video || run.busy)return;
                    if(sampleY(frame,width,height,hist))deliver(hist,origin,true);
                }
            });
            video=true;source="YUV";waitFrom=now();run.meter.reset();
        }catch(Throwable e){warn(e);}
    }
    static boolean sampleY(byte[] frame,int w,int h,short[] bins){
        if(frame==null || frame.length<(long)w*h)return false;
        java.util.Arrays.fill(bins,(short)0);
        int dx=(w+63)/64,dy=(h+47)/48;
        for(int y=dy/2;y<h;y+=dy)
            for(int x=dx/2;x<w;x+=dx)bins[frame[y*w+x]&255]++;
        return true;
    }
    private void deliver(short[] hist,final CameraEx from,final boolean raw){
        final long t=now();
        if(Looper.myLooper()==Looper.getMainLooper()){
            process(hist,from,raw,t);
        }else{
            final short[] copy=hist.clone();
            ui.post(new Runnable(){public void run(){process(copy,from,raw,t);}});
        }
    }
    private void process(short[] hist,CameraEx from,boolean raw,long t){
        if(run.mode!=Run.PHOTO || ex==null || from!=ex || t<waitFrom || !foreground || now()-t>250)return;
        if(raw!=video){
            if(raw || run.meter.last>=0 || run.busy)return;
            video=false;source="Y";
            try{cam.setPreviewCallback(null);}catch(Throwable e){warn(e);}
        }
        // Take the shot on the rising edge, before repainting or touching the filesystem.
        if(run.input(hist,t)){
            firePhoto();
            overlay.invalidate();
        }
    }
    private void rearm(){
        if(queued!=null){writeWhenReady();return;}
        if(run.pending())return;
        if(run.exit){finish();return;}
        if(video){video=false;try{cam.setPreviewCallback(null);}catch(Throwable e){warn(e);}}
        startSource();
        overlay.invalidate();
    }
    private void power(boolean hold){
        if(!hold && !keep)return;
        try{
            sendBroadcast(new Intent("com.android.server.DAConnectionManagerService.apo")
                .putExtra("apo_info",hold?"APO/NO":"APO/NORMAL"));
            keep=hold;keepAt=now();
        }catch(Throwable e){warn(e);}
        if(hold)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private void finishedOrFailed(){
        writeWhenReady();power(false);overlay.invalidate();if(run.exit && !run.pending())finish();
    }
    final Runnable tick=new Runnable(){
        public void run(){
            if(!foreground || ex==null || run.fault!=null)return;
            long t=now();
            if(run.mode==Run.RAW){
                if(rawSession!=null && run.busy && t-run.fired>=90000){rawSession.timeout();return;}
                if(run.armed && t-keepAt>50000)power(true);
                repaint();ui.postDelayed(this,150);return;
            }
            if(run.timeout(t)){finishedOrFailed();return;}
            if(!run.pending()){
                long gap=t-Math.max(waitFrom,run.meter.last);
                if(gap>3000 && run.buffered())noBuffer(live);
                else if(gap>3000 && !rawTried)tryVideo();
                if(t-Math.max(waitFrom,run.meter.last)>5000){
                    run.fail("Нет данных Live View • "+source);finishedOrFailed();return;
                }
            }
            if(run.armed && t-keepAt>50000)power(true);
            overlay.invalidate();ui.postDelayed(this,125);
        }
    };
    void toggle(){
        if(run.fault!=null || run.exit || ex==null)return;
        if(run.mode==Run.RAW){toggleRaw();return;}
        if(!run.armed && (run.pending() || run.meter.last<0 || now()-run.meter.last>=1000))return;
        if(!run.armed && run.photoMode()){
            boolean blocked=run.photoBlock!=null;
            inspectPhoto(false);
            if(blocked || run.photoBlock!=null)return;
        }
        if(!run.armed)run.failedBuffers=0;
        if(history!=null){history.clear();run.prior=0;}
        waitFrom=now();run.arm(!run.armed);power(run.armed);
        overlay.invalidate();
    }
    private void closeCamera(){
        ui.removeCallbacks(tick);power(false);
        getPreferences(0).edit().putInt("level",run.meter.level).commit();
        if(rawSession!=null){rawSession.close();rawSession=null;}
        run.arm(false);
        stopLive();
        CameraEx old=ex;ex=null;
        if(old==null)return;
        try{old.setPreviewAnalizeListener(null);}catch(Throwable e){warn(e);}
        try{old.setStoreImageCompleteListener(null);}catch(Throwable e){warn(e);}
        try{old.setShutterListener(null);}catch(Throwable e){warn(e);}
        try{if(review!=null)old.setAutoPictureReviewControl(null);}catch(Throwable e){warn(e);}
        try{if(rawTried && cam!=null)cam.setPreviewCallback(null);}catch(Throwable e){warn(e);}
        try{if(cam!=null)cam.stopPreview();}catch(Throwable e){warn(e);}
        try{old.release();}catch(Throwable e){warn(e);}
        cam=null;review=null;run.busy=false;writeWhenReady();
    }
    @Override public void onBackPressed(){
        run.close();
        if(rawSession!=null){rawSession.requestStop();return;}
        if(!run.pending())finish();else overlay.invalidate();
    }
    @Override public boolean onKeyDown(int code,KeyEvent e){
        int k=e.getScanCode(),d=0;
        switch(k){
            case ScalarInput.ISV_KEY_UP:
                if(run.mode==Run.BUFFER)return super.onKeyDown(code,e);
                if(e.getRepeatCount()==0 && rawSession==null && ex!=null && !run.pending()
                    && foreground && surface && !run.exit && !run.armed && run.fault==null){
                    if(run.mode==Run.RAW && RawGate.OFF.equals(run.rawBlock))inspectRaw(true);
                    if(run.photoMode() && RawGate.OFF.equals(run.photoBlock))inspectPhoto(true);
                }
                return true;
            case ScalarInput.ISV_KEY_FN:
                if(e.getRepeatCount()==0)changeMode();return true;
            case ScalarInput.ISV_KEY_MENU:case ScalarInput.ISV_KEY_SK1:
                if(e.getRepeatCount()==0)onBackPressed();return true;
            case ScalarInput.ISV_KEY_S2:
                if(run.mode==Run.RAW)return true;
                if(e.getRepeatCount()==0)toggle();return true;
            case ScalarInput.ISV_KEY_ENTER:
                if(e.getRepeatCount()==0)toggle();return true;
            case ScalarInput.ISV_KEY_S1_1:case ScalarInput.ISV_KEY_S1_2:return true;
            case ScalarInput.ISV_KEY_LEFT:case ScalarInput.ISV_DIAL_KURU_COUNTERCW:
            case ScalarInput.ISV_DIAL_1_COUNTERCW:case ScalarInput.ISV_DIAL_2_COUNTERCW:
            case ScalarInput.ISV_DIAL_3_COUNTERCW:d=-1;break;
            case ScalarInput.ISV_KEY_RIGHT:case ScalarInput.ISV_DIAL_KURU_CLOCKWISE:
            case ScalarInput.ISV_DIAL_1_CLOCKWISE:case ScalarInput.ISV_DIAL_2_CLOCKWISE:
            case ScalarInput.ISV_DIAL_3_CLOCKWISE:d=1;break;
            default:return super.onKeyDown(code,e);
        }
        run.meter.sensitivity(run.meter.level+d);overlay.invalidate();return true;
    }
    @Override public boolean onKeyUp(int code,KeyEvent e){
        int k=e.getScanCode();
        if(k==ScalarInput.ISV_KEY_UP && run.mode!=Run.BUFFER)return true;
        if(k==ScalarInput.ISV_KEY_FN || k==ScalarInput.ISV_KEY_MENU || k==ScalarInput.ISV_KEY_SK1 || k==ScalarInput.ISV_KEY_ENTER ||
            k==ScalarInput.ISV_KEY_S2 || k==ScalarInput.ISV_KEY_S1_1 || k==ScalarInput.ISV_KEY_S1_2)return true;
        return super.onKeyUp(code,e);
    }
}
