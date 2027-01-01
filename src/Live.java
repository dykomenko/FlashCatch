package dev.dykomenko.flashcatch;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.*;
import com.sony.scalar.hardware.*;
import java.nio.ByteBuffer;


/** Only one read is pending at a time. UI returns the next credit after testing this JPEG. */
final class Live {
    final byte[] bytes=new byte[History.MAX];
    final short[] hist=new short[256];
    private final ByteBuffer direct=ByteBuffer.allocateDirect(History.MAX);
    private final BitmapFactory.Options opts=new BitmapFactory.Options();
    private final int[] pixels=new int[160*120];
    private final HandlerThread thread=new HandlerThread("FlashCatch Live");
    private final Handler worker;
    private final Main app;
    private CameraSequence sequence;
    volatile boolean stopped;
    private boolean closed;
    long ms;
    int length,width,height;
    Live(Main main,CameraEx camera){
        app=main;
        opts.inSampleSize=8;opts.inPreferredConfig=Bitmap.Config.RGB_565;
        thread.start();worker=new Handler(thread.getLooper());
        try{
            sequence=CameraSequence.open(camera);
            CameraSequence.Options cfg=new CameraSequence.Options();
            cfg.setOption("PREVIEW_FRAME_RATE",30000);
            cfg.setOption("PREVIEW_FRAME_WIDTH",640);
            cfg.setOption("PREVIEW_FRAME_HEIGHT",0);
            cfg.setOption("PREVIEW_FRAME_FORMAT",256);
            cfg.setOption("PREVIEW_FRAME_MAX_NUM",1);
            cfg.setOption("JPEG_COMPRESS_RATE_DENOM",15);
            cfg.setOption("JPEG_COMPRESS_MAX_SIZE",History.MAX/1024);
            sequence.startPreviewSequence(cfg);
        }catch(Throwable e){close();throw new IllegalStateException("Live View",e);}
    }
    // Hold the device only during the copy. Never hold the camera across a UI post.
    private synchronized boolean read(){
        if(stopped)return false;
        DeviceMemory[] data=sequence.getPreviewSequenceFrames(1);
        if(data==null)return false;
        try{
            if(data.length==0 || !(data[0] instanceof DeviceBuffer))return false;
            DeviceBuffer b=(DeviceBuffer)data[0];int n=b.getSize();
            if(n<4 || n>bytes.length)return false;
            direct.clear();b.read(direct,n,0);direct.rewind();direct.get(bytes,0,n);
            ms=SystemClock.elapsedRealtime();
            length=History.jpegSize(bytes,n);
            return length>0;
        }finally{
            for(DeviceMemory mem:data)if(mem!=null)try{mem.release();}catch(Throwable ignored){}
        }
    }
    private boolean analyze(){
        if(width==0){
            opts.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(bytes,0,length,opts);
            opts.inJustDecodeBounds=false;
            width=opts.outWidth;height=opts.outHeight;
            if(width<=0 || height<=0 || width>1280 || height>960)throw new IllegalStateException("dimensions");
        }
        Bitmap b=BitmapFactory.decodeByteArray(bytes,0,length,opts);
        if(b==null)return false;
        try{
            int w=b.getWidth(),h=b.getHeight();
            if(w*h>pixels.length)return false;
            b.getPixels(pixels,0,w,0,0,w,h);
            Detector.pixels(pixels,w*h,hist);
            return true;
        }finally{b.recycle();}
    }
    private final Runnable notifyFrame=new Runnable(){
        public void run(){if(!stopped)app.preview(Live.this);}
    };
    private final Runnable readFrame=new Runnable(){
        public void run(){
            if(stopped)return;
            try{
                if(read() && analyze()){
                    if(!stopped)app.ui.post(notifyFrame);
                }else if(!stopped)worker.postDelayed(this,22);
            }catch(Throwable e){
                if(!stopped)app.ui.post(new Runnable(){public void run(){app.noBuffer(Live.this);}});
            }
        }
    };
    void next(){
        if(!stopped)worker.postDelayed(readFrame,Math.max(0,33-(SystemClock.elapsedRealtime()-ms)));
    }
    void close(){
        stopped=true;worker.removeCallbacks(readFrame);
        synchronized(this){
            if(closed)return;
            closed=true;
            if(sequence!=null){
                try{sequence.stopPreviewSequence();}catch(Throwable ignored){}
                try{sequence.release();}catch(Throwable ignored){}
                sequence=null;
            }
        }
        thread.quit();
    }
}
