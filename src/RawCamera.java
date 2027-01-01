package dev.dykomenko.flashcatch;

import android.hardware.Camera;
import android.util.Pair;
import com.sony.scalar.hardware.CameraEx;

/** No cached parameters, no EFCS substitution, no automatic retries. */
final class RawCamera implements RawGate.CameraPort {
    final CameraEx ex;
    final Camera cam;
    RawCamera(CameraEx ex,Camera cam){this.ex=ex;this.cam=cam;}
    public RawGate.State read(){
        Camera.Parameters p=cam.getParameters();
        CameraEx.ParametersModifier m=ex.createParametersModifier(p);
        RawGate.State s=new RawGate.State();
        s.supported=m.isSupportedSilentShutterMode();
        if(!s.supported)return s;
        s.format=m.getPictureStorageFormat();
        s.drive=m.getDriveMode();
        s.scene=p.getSceneMode();
        Pair<?,?> speed=m.getShutterSpeed();
        if(speed!=null){
            s.numerator=((Number)speed.first).intValue();
            s.denominator=((Number)speed.second).intValue();
        }
        s.silent=m.isSilentShutterMode();
        return s;
    }
    // Only the explicit UP action can change the camera setting. It never arms the app.
    String enable(){return enable(true);}
    String enable(boolean raw){
        try{
            Camera.Parameters p=cam.getParameters();
            CameraEx.ParametersModifier m=ex.createParametersModifier(p);
            if(!m.isSupportedSilentShutterMode())return RawGate.UNSUPPORTED;
            if(!m.isSilentShutterMode()){
                m.setSilentShutterMode(true);
                cam.setParameters(p);
            }
            return RawGate.check(this,raw);
        }catch(Throwable e){return RawGate.UNKNOWN;}
    }
    public void expose(){ex.burstableTakePicture();}
}
