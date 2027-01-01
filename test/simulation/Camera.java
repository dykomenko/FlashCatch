package android.hardware;
public class Camera {
    public boolean loseWrites, failRead;
    public int reads,writes;
    public Parameters p=new Parameters();
    public static class Parameters {
        public boolean supported=true,silent=true;
        public String drive="single",format="raw",scene="manual-exposure";
        public int num=2,den=1;
        public String getSceneMode(){return scene;}
        Parameters copy(){
            Parameters q=new Parameters();q.supported=supported;q.silent=silent;
            q.drive=drive;q.format=format;q.scene=scene;q.num=num;q.den=den;return q;
        }
    }
    public Parameters getParameters(){
        reads++;
        if(failRead)throw new IllegalStateException();
        return p.copy();
    }
    public void setParameters(Parameters v){writes++;if(!loseWrites)p=v.copy();}
    public void startPreview(){}
}
