package dev.dykomenko.flashcatch;

/** Separates arming, shutter confirmation and file confirmation. */
final class Run {
    final Detector meter=new Detector();
    boolean armed,busy,shutter,exit;
    static final int BOTH=0, BUFFER=1, PHOTO=2, RAW=3;
    int rawFrames,rawFiles;
    long rawPeriod;
    String rawBlock=RawGate.UNKNOWN,rawStage="",heat="Темп. —";
    int mode=BOTH, count, events, width, height, prior, saved;
    boolean saving,cardError;
    String cardNote="",photoBlock=RawGate.UNKNOWN;
    int failedBuffers;
    boolean photoMode(){return mode==BOTH || mode==PHOTO;}
    boolean readyToWrite(){return saving && !busy;}
    boolean buffered(){return mode==BOTH || mode==BUFFER;}
    boolean pending(){return busy || saving;}
    void beginSave(){
        saving=true;cardError=false;saved=0;
        if(mode==BUFFER)busy=false;
    }
    void endSave(int n){endSave(n,n>0?"":"запись");}
    void endSave(int n,String error){
        saving=false;saved=n;cardNote=error;cardError=error.length()>0;
        if(n>0){events++;failedBuffers=0;}
        else if(++failedBuffers>=3 && mode==BUFFER)arm(false);
    }
    String last, file, fault;
    long fired;
    void arm(boolean enable){
        armed=enable && fault==null && !exit;
        meter.reset();
    }
    boolean input(short[] hist,long now){
        if(mode==RAW || pending() || exit || fault!=null)return false;
        if(!meter.sample(hist,now) || !armed)return false;
        fired=now;busy=true;file=null;shutter=false;
        return true;
    }
    void fail(String error){fault=error;armed=false;busy=false;}
    void close(){exit=true;armed=false;}
    boolean onShutter(int code){
        if(!busy || shutter)return false;
        if(code!=0){fail("Ошибка затвора "+code);return false;}
        shutter=true;return check();
    }
    boolean stored(String name){
        if(!busy || name==null || name.length()==0)return false;
        String id=name.replaceFirst("(?i)\\.(arw|jpg|jpeg)$","");
        if(id.equals(last) || file!=null)return false;
        file=id;return check();
    }
    private boolean check(){
        if(!shutter || file==null)return false;
        last=file;count++;busy=false;meter.reset();return true;
    }
    boolean timeout(long t){
        if(busy && t-fired>=90000){
            fail(shutter?"Нет ответа от карты":"Нет ответа затвора");return true;
        }
        return false;
    }
}
