package com.sony.scalar.hardware;
import android.hardware.Camera;
import android.util.Pair;
public class CameraEx {
    public final Camera cam=new Camera();
    public int shots;
    public boolean missingMethod,failShot;
    public class ParametersModifier {
        Camera.Parameters p;
        public boolean isSupportedSilentShutterMode(){return p.supported;}
        public boolean isSilentShutterMode(){
            if(missingMethod)throw new NoSuchMethodError();
            return p.silent;
        }
        public void setSilentShutterMode(boolean on){p.silent=on;}
        public String getDriveMode(){return p.drive;}
        public String getPictureStorageFormat(){return p.format;}
        public Pair<Integer,Integer> getShutterSpeed(){return new Pair<Integer,Integer>(p.num,p.den);}
    }
    public ParametersModifier createParametersModifier(Camera.Parameters p){
        ParametersModifier m=new ParametersModifier();m.p=p;return m;
    }
    public void burstableTakePicture(){
        shots++;
        if(failShot)throw new IllegalStateException();
    }
    public void cancelTakePicture(){}
}
