package dev.dykomenko.flashcatch;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.sony.scalar.graphics.OptimizedImage;
import com.sony.scalar.graphics.JpegExporter;
import com.sony.scalar.graphics.imagefilter.ScaleImageFilter;
import com.sony.scalar.hardware.CameraSequence;
import java.io.InputStream;

/** Produce a small metering image from this exposure. No temporary file or live view. */
final class RawMeter {
    final short[] hist=new short[256];
    private final int[] pixels=new int[192*128];
    short[] measure(CameraSequence.RawData raw)throws Exception{
        CameraSequence.DefaultDevelopFilter dev=new CameraSequence.DefaultDevelopFilter();
        try{
            dev.setRawFileStoreEnabled(false);
            if(dev.isRawFileStoreEnabled())throw new IllegalStateException("automatic RAW storage");
            dev.setSource(raw,false); // borrow the source, retain it for selective storage
            if(!dev.execute())throw new IllegalStateException("development");
            OptimizedImage out=dev.getOutput();
            if(out==null)throw new IllegalStateException("no image");
            try{scale(out);}finally{out.release();}
        }finally{dev.release();}
        return hist;
    }
    private void scale(OptimizedImage full)throws Exception{
        ScaleImageFilter scale=new ScaleImageFilter();
        try{
            scale.setDestSize(768,512);
            scale.setSource(full,false);
            if(!scale.execute())throw new IllegalStateException("resize");
            OptimizedImage small=scale.getOutput();
            if(small==null)throw new IllegalStateException("no thumbnail");
            try{encode(small);}finally{small.release();}
        }finally{scale.release();}
    }
    private void encode(OptimizedImage image)throws Exception{
        JpegExporter encoder=new JpegExporter();
        try{
            JpegExporter.Options options=new JpegExporter.Options();
            options.quality=JpegExporter.Options.STANDARD;
            InputStream in=encoder.encode(image,options);
            if(in==null)throw new IllegalStateException("no JPEG");
            try{
                BitmapFactory.Options opts=new BitmapFactory.Options();
                opts.inSampleSize=4;
                Bitmap b=BitmapFactory.decodeStream(in,null,opts);
                if(b==null)throw new IllegalStateException("decode");
                try{
                    int w=b.getWidth(),h=b.getHeight();
                    if(w<=0 || h<=0 || w*h>pixels.length)throw new IllegalStateException("size");
                    b.getPixels(pixels,0,w,0,0,w,h);
                    Detector.pixels(pixels,w*h,hist);
                }finally{b.recycle();}
            }finally{in.close();}
        }finally{encoder.release();}
    }
}
