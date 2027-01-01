package dev.dykomenko.flashcatch;
import com.sony.scalar.hardware.*;
import com.sony.scalar.hardware.CameraSequence.RawData;
import com.sony.scalar.sysutil.didep.Temperature;

public class RawTest {
    static int checks;
    static void ok(boolean b){if(!b)throw new AssertionError("RAW check "+(checks+1));checks++;}
    final Main app=new Main();
    final CameraEx ex=new CameraEx();
    final RawCamera camera=new RawCamera(ex,ex.cam);
    final RawSession session=new RawSession(app,camera);
    final Run r=app.run;
    RawTest(){r.mode=Run.RAW;CameraSequence.loseSilentOnOpen=false;Temperature.level=1;}
    void block(int cause){
        switch(cause){
            case 0:ex.cam.p.silent=false;break;
            case 1:ex.cam.p.supported=false;break;
            case 2:ex.missingMethod=true;break;
            case 3:ex.cam.failRead=true;break;
            case 4:ex.cam.p.format="rawjpeg";break;
            case 5:ex.cam.p.drive="burst";break;
            case 6:ex.cam.p.scene="unknown";break;
            case 7:ex.cam.p.den=0;break;
            case 8:ex.cam.p.num=0;break;
            case 9:Temperature.level=3;break;
        }
    }
    void stopped(int n){
        ok(!r.armed&&!r.busy&&!app.active);
        ok(app.fault!=null&&app.ui.isEmpty()&&ex.shots==n);
    }
    RawData data(int y){
        CameraSequence s=CameraSequence.current;
        RawData d=new RawData(y);s.listener.onShutterSequence(d,s);
        app.ui.step();return d;
    }
    void background(){
        session.start();
        for(int i=1;i<=3;i++){
            ok(r.busy&&r.armed&&ex.shots==i);
            if(i%2==1)session.shutter(0);
            ok(data(30).releases==1);
            if(i%2==0)session.shutter(0);
            ok(r.rawFrames==i&&r.rawFiles==0&&CameraSequence.current.stored==null);
            app.ui.step();
        }
    }
    public static void main(String[] args){
        for(int mode:new int[]{Run.BOTH,Run.PHOTO}){
            for(int i=0;i<9;i++){
                if(i==4)continue; // RAW+JPEG is valid in a regular photo mode
                RawTest shot=new RawTest();
                shot.r.mode=mode;shot.r.arm(true);shot.r.busy=true;
                ok(RawGate.check(shot.camera,false)==null);
                shot.block(i);
                ok(RawGate.photo(shot.camera,shot.r)!=null&&shot.ex.shots==0);
            }
            RawTest shot=new RawTest();shot.r.mode=mode;shot.r.arm(true);shot.r.busy=true;
            shot.ex.cam.p.format="jpeg";shot.ex.cam.p.silent=false;
            ok(RawGate.OFF.equals(RawGate.check(shot.camera,false)));
            ok(shot.camera.enable(false)==null&&shot.ex.shots==0);
            ok(RawGate.photo(shot.camera,shot.r)==null&&shot.ex.shots==1);
            shot.ex.cam.p.silent=false;
            ok(RawGate.photo(shot.camera,shot.r)!=null&&shot.ex.shots==1);
            shot.ex.cam.loseWrites=true;
            ok(RawGate.OFF.equals(shot.camera.enable(false))&&shot.ex.shots==1);
        }
        for(int mode:new int[]{Run.BUFFER,Run.RAW}){
            RawTest shot=new RawTest();shot.r.mode=mode;shot.r.arm(true);shot.r.busy=true;
            ok(RawGate.photo(shot.camera,shot.r)!=null&&shot.ex.shots==0);
        }
        for(int i=0;i<10;i++){
            RawTest t=new RawTest();t.block(i);t.session.start();t.stopped(0);
            t=new RawTest();t.session.start();t.session.shutter(0);t.data(20);
            ok(t.ex.shots==1);int reads=t.ex.cam.reads;t.block(i);t.app.ui.step();
            t.stopped(1);ok(i==9 || t.ex.cam.reads>reads);
        }
        RawTest t=new RawTest();CameraSequence.loseSilentOnOpen=true;t.session.start();t.stopped(0);
        t=new RawTest();t.ex.cam.p.silent=false;t.ex.cam.loseWrites=true;
        ok(RawGate.OFF.equals(t.camera.enable())&&t.ex.shots==0);
        t.session.start();t.stopped(0);
        t=new RawTest();t.ex.cam.p.silent=false;ok(t.camera.enable()==null&&t.ex.shots==0&&!t.r.armed);
        t.ex.cam.p.silent=false;t.session.start();t.stopped(0);
        t=new RawTest();t.ex.cam.p.supported=false;
        ok(RawGate.UNSUPPORTED.equals(t.camera.enable())&&t.ex.cam.writes==0);
        for(int order=0;order<3;order++){
            t=new RawTest();t.background();
            if(order==0)t.session.shutter(0);
            RawData bright=t.data(222);
            ok(CameraSequence.current.stored==bright&&bright.releases==0);
            ok(t.app.ui.isEmpty()&&t.ex.shots==4&&t.r.rawFiles==0);
            if(order==1)t.session.shutter(0);
            t.session.stored("DCIM/DSC00001.ARW");
            if(order==2)t.session.shutter(0);
            ok(t.r.rawFiles==1&&t.r.rawFrames==4&&t.app.ui.size()==1);
            t.session.requestStop();
            ok(t.app.ui.isEmpty()&&!t.app.active&&t.app.fault==null);
        }
        t=new RawTest();t.background();t.data(240);t.session.shutter(0);
        t.session.stored("DCIM/DSC00001.JPG");t.stopped(4);ok(t.r.rawFiles==0);
        t=new RawTest();t.background();CameraSequence.current.failStore=true;
        ok(t.data(200).releases==1);t.stopped(4);
        t=new RawTest();t.session.start();ok(t.data(-1).releases==1);t.stopped(1);
        t=new RawTest();t.session.start();t.session.timeout();t.stopped(1);
        t=new RawTest();t.ex.failShot=true;t.session.start();t.stopped(1);
        t=new RawTest();t.session.start();t.session.shutter(1);t.stopped(1);
        t=new RawTest();t.session.start();t.session.requestStop();t.data(22);t.session.shutter(0);
        ok(!t.app.active && t.ex.shots==1 && t.app.ui.isEmpty());
        t=new RawTest();t.session.start();t.session.shutter(0);t.data(35);t.session.close();
        ok(t.app.ui.isEmpty()&&!t.r.armed&&t.ex.shots==1);
        t=new RawTest();t.r.arm(true);
        for(int i=0;i<100;i++){short[] b=new short[256];b[i%2==0?1:245]=42;ok(!t.r.input(b,40L*i));}
        ok(!t.r.pending() && t.ex.shots==0);
        System.out.println("RAW session simulation OK: "+checks+" checks");
    }
}
