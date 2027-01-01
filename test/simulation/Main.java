package dev.dykomenko.flashcatch;
import com.sony.scalar.hardware.CameraSequence;
import java.util.ArrayDeque;
final class RawMeter {
    short[] measure(CameraSequence.RawData data){
        if(data.light<0)throw new IllegalStateException();
        short[] bins=new short[256];bins[data.light]=1000;return bins;
    }
}
final class Main {
    final Run run=new Run();
    final Queue ui=new Queue();
    String fault;
    boolean active=true;
    boolean rawActive(RawSession s){return active;}
    void rawEnded(RawSession s,String error){active=false;fault=error;}
    void repaint(){}
    static class Queue extends ArrayDeque<Runnable> {
        boolean post(Runnable r){return add(r);}
        boolean postDelayed(Runnable r,int ms){return add(r);}
        void removeCallbacks(Runnable r){remove(r);}
        void step(){remove().run();}
    }
}
