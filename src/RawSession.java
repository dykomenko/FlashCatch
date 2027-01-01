package dev.dykomenko.flashcatch;

import android.os.SystemClock;
import android.util.Log;
import com.sony.scalar.hardware.CameraSequence;
import com.sony.scalar.sysutil.didep.Temperature;
import java.util.Locale;

/** One single exposure at a time. Both Sony callbacks must finish before the next request. */
final class RawSession implements CameraSequence.ShutterSequenceCallback {
    private final Main app;
    private final Run r;
    private final RawCamera camera;
    private final RawMeter meter=new RawMeter();
    private CameraSequence seq;
    private Temperature temp;
    private boolean closed,shutter,received,writing;
    private String lastFile;
    private long previous=-1;
    RawSession(Main app,RawCamera camera){this.app=app;this.camera=camera;r=app.run;}
    private final Runnable next=new Runnable(){
        public void run(){
            if(closed || r.pending())return;
            if(!app.rawActive(RawSession.this) || !r.armed || r.exit){stop(null);return;}
            try{
                if(hot()){stop("Остановка • нагрев камеры");return;}
                seq.setReleaseLock(false);
                received=shutter=writing=false;
                String error=RawGate.fire(camera,r,SystemClock.elapsedRealtime());
                if(error!=null){stop(error);return;}
                r.rawStage=r.meter.samples<3?"Фон  "+(r.meter.samples+1)+" / 3":"Экспозиция";
                app.repaint();
            }catch(Throwable e){fail("Сбой запуска RAW",e);}
        }
    };
    void start(){
        try{
            String reason=RawGate.check(camera);
            if(reason!=null){stop(reason);return;}
            seq=CameraSequence.open(camera.ex);
            CameraSequence.Options o=new CameraSequence.Options();
            o.setOption("AUTO_RELEASE_LOCK_ENABLED",true);
            seq.setShutterSequenceCallback(this,o);
            try{temp=new Temperature();}catch(Throwable ignored){}
            r.rawFrames=0;r.rawFiles=0;r.rawPeriod=0;
            reason=RawGate.check(camera);
            if(reason!=null){stop(reason);return;}
            r.arm(true);
            next.run();
        }catch(Throwable e){fail("RAW недоступен на этой камере",e);}
    }
    private boolean hot(){
        r.heat="Темп. —";
        if(temp==null)return false;
        try{
            Temperature.Status status=temp.getStatus();
            int s=Math.max(status.get(Temperature.Status.ID_BOX),status.get(Temperature.Status.ID_BATTERY));
            if(s==Temperature.Status.STAT_NORMAL)r.heat="Темп. норма";
            if(s>=Temperature.Status.STAT_PREHIGH){r.heat="Нагрев";return true;}
        }catch(Throwable ignored){}
        return false;
    }
    void requestStop(){
        r.armed=false;
        if(!r.pending())stop(null);
        else{r.rawStage="Завершаю кадр";app.repaint();}
    }
    void shutter(int code){
        if(closed || !r.busy || shutter)return;
        if(code!=0){stop("Ошибка затвора "+code);return;}
        shutter=true;
        try{camera.ex.cancelTakePicture();done();}
        catch(Throwable e){fail("Ошибка завершения спуска",e);}
    }
    public void onShutterSequence(final CameraSequence.RawData data,final CameraSequence from){
        if(!app.ui.post(new Runnable(){public void run(){process(data,from);}}))release(data);
    }
    private static void release(CameraSequence.RawData data){
        if(data!=null)try{data.release();}catch(Throwable e){Log.w("FlashCatch","RAW release",e);}
    }
    private void process(CameraSequence.RawData data,CameraSequence from){
        if(closed || from!=seq || !app.rawActive(this)){release(data);return;}
        if(!r.busy || received || data==null){
            release(data);stop("Неверный ответ RAW");return;
        }
        received=true;
        boolean handedOff=false;
        String fault=null;
        try{
            if(!data.isValid())throw new IllegalStateException("invalid RAW");
            short[] bins=meter.measure(data);
            if(!data.isValid())throw new IllegalStateException("RAW lost after metering");
            long t=SystemClock.elapsedRealtime();
            if(previous>=0)r.rawPeriod=t-previous;
            previous=t;r.rawFrames++;
            if(r.meter.sampleRaw(bins,t)){
                writing=true;r.rawStage="Запись ARW";
                seq.storeImage(data,true);
                handedOff=true;
            }
        }catch(Throwable e){
            Log.w("FlashCatch","RAW pipeline",e);
            fault=writing?"Ошибка записи RAW":"Ошибка анализа RAW";
        }finally{if(!handedOff)release(data);}
        if(fault!=null){stop(fault);return;}
        app.repaint();done();
    }
    void stored(String file){
        if(closed)return;
        if(!writing || file==null || !file.toLowerCase(Locale.US).endsWith(".arw") || file.equals(lastFile)){
            stop("Нет подтверждения записи ARW");return;
        }
        lastFile=file;r.rawFiles++;writing=false;done();
    }
    private void done(){
        if(!shutter || !received || writing || closed)return;
        r.busy=false;
        if(!r.armed || r.exit){stop(null);return;}
        try{
            camera.cam.startPreview();
            app.ui.postDelayed(next,100);
        }catch(Throwable e){fail("Не удалось вернуть Live View",e);}
    }
    void timeout(){stop(writing?"Нет ответа от карты":"Нет ответа RAW или затвора");}
    private void fail(String text,Throwable e){Log.w("FlashCatch","RAW session",e);stop(text);}
    private void stop(String error){
        if(closed)return;
        close();
        app.rawEnded(this,error);
    }
    void close(){
        if(closed)return;
        closed=true;app.ui.removeCallbacks(next);
        if(r.busy && !shutter)try{camera.ex.cancelTakePicture();}catch(Throwable ignored){}
        if(seq!=null){
            try{seq.setShutterSequenceCallback(null);}catch(Throwable ignored){}
            try{seq.release();}catch(Throwable ignored){}
            seq=null;
        }
        if(temp!=null)try{temp.release();}catch(Throwable ignored){}
        r.busy=r.armed=false;
    }
}
