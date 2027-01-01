package com.sony.scalar.hardware;
public class CameraSequence {
    public static CameraSequence current;
    public static boolean loseSilentOnOpen;
    public static CameraSequence open(CameraEx ex){
        if(loseSilentOnOpen)ex.cam.p.silent=false;
        return current=new CameraSequence();
    }
    public interface ShutterSequenceCallback{void onShutterSequence(RawData d,CameraSequence from);}
    public static class Options {public void setOption(String k,boolean v){}}
    public static class RawData {
        public int light,releases;
        public RawData(int l){light=l;}
        public boolean isValid(){return releases==0;}
        public void release(){releases++;}
    }
    public RawData stored;
    public ShutterSequenceCallback listener;
    public boolean failStore;
    public void setShutterSequenceCallback(ShutterSequenceCallback c,Options o){listener=c;}
    public void setShutterSequenceCallback(ShutterSequenceCallback c){listener=c;}
    public void setReleaseLock(boolean v){}
    public void release(){}
    public void storeImage(RawData d,boolean take){
        if(failStore)throw new IllegalStateException();
        stored=d;
    }
}
