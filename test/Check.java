package dev.dykomenko.flashcatch;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import java.util.Random;
public final class Check extends Layout {
    static int checks;
    static void ok(boolean v){checks++;if(!v)throw new AssertionError("Test "+checks);}
    static short[] light(int x){
        short[] bins=new short[256];bins[x]=(short)50000;return bins;
    }
    static void quiet(Run r,long t){
        for(int i=0;i<32;i++)ok(!r.input(light(38),t+40L*i));
        ok(r.meter.ready(t+1240));
    }
    static void testRing(File root)throws Exception{
        History ring=new History();
        Run run=new Run();run.mode=Run.BUFFER;run.arm(true);
        byte[] source=new byte[History.MAX];
        byte[][] expected=new byte[41][];
        short[] hist=new short[256];
        BufferedImage image=new BufferedImage(80,60,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        for(int i=0;i<=40;i++){
            int y=i==40?225:23+i;
            g.setColor(new Color(y,y,y));g.fillRect(0,0,80,60);
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            ImageIO.write(image,"jpg",data);expected[i]=data.toByteArray();
            int len=expected[i].length;
            System.arraycopy(expected[i],0,source,0,len);
            ok(History.jpegSize(source,len+3)==len && History.jpegSize(source,len-1)==0);
            BufferedImage decoded=ImageIO.read(new ByteArrayInputStream(source,0,len));
            Detector.pixels(decoded.getRGB(0,0,80,60,null,0,80),4800,hist);
            ring.push(source,len,i*40,80,60);
            ok(run.input(hist,40L*i)==(i==40));
            java.util.Arrays.fill(source,(byte)0);
        }
        g.dispose();
        ok(ring.count==9 && ring.get(0).ms==1280 && ring.get(8).ms==1600);
        run.beginSave();ok(!run.busy && run.pending() && !run.input(light(255),1700));
        File event=ring.save(root,1300000000000L);
        ok(event.list().length==10);
        java.util.List<String> lines=java.nio.file.Files.readAllLines(new File(event,"times.csv").toPath());
        ok(lines.size()==10);
        for(int j=0;j<=8;j++){
            String name=j==0?"FLASH.JPG":"PRE_0"+j+".JPG";
            byte[] content=java.nio.file.Files.readAllBytes(new File(event,name).toPath());
            ok(java.util.Arrays.equals(content,expected[40-j]));
            ok(lines.get(9-j).equals(name+","+(-40*j)+",80,60"));
        }
        ok(!event.equals(ring.save(root,1300000000000L)));
        run.endSave(ring.count);ok(!run.pending() && run.events==1 && run.count==0 && run.armed);
        ring.push(expected[1],expected[1].length,2800,80,60);ok(ring.count==1);
        boolean error=false;
        try{ring.save(new File(event,"times.csv"),0);}catch(IOException e){error=true;}
        ok(error);run.endSave(0);ok(run.armed && run.cardError && run.events==1);
        ok("папка".equals(ring.stage)&&ring.written==0);
        ok("защита".equals(ring.problem(new IOException("EROFS"))));
        ok("нет места".equals(ring.problem(new IOException("ENOSPC"))));
        ok("нет доступа".equals(ring.problem(new SecurityException())));
        ok(!History.cardVisible(null,"mounted"));
        ok(!History.cardVisible(root,"unknown"));
        ok(new File(root,"DCIM").mkdir());
        ok(History.cardVisible(root,"unknown"));
        ok(!History.cardVisible(root,"removed")&&!History.cardVisible(root,"mounted_ro"));
        ok(History.cardVisible(root,"mounted"));
        run.beginSave();run.endSave(0);ok(run.armed);
        run.beginSave();run.endSave(0);ok(!run.armed);
        run=new Run();run.arm(true);
        for(int i=0;i<5;i++){
            int ts=2000*i;
            quiet(run,ts);ok(run.input(light(200),ts+1280));
            run.beginSave();ok(!run.readyToWrite());
            if(i%2==0){
                ok(!run.onShutter(0)&&!run.readyToWrite());
                ok(run.stored("DCIM/"+i+".ARW"));
            }else{
                ok(!run.stored("DCIM/"+i+".ARW")&&!run.readyToWrite());
                ok(run.onShutter(0));
            }
            ok(run.readyToWrite()&&run.count==i+1);
            run.endSave(i==4?9:0);
            ok(!run.pending()&&run.armed&&run.cardError==(i!=4));
        }
        ok(run.events==1&&run.failedBuffers==0);
        run.beginSave();run.arm(false);run.endSave(0);
        ok(!run.armed);
        for(int order=0;order<2;order++){
            run=new Run();run.arm(true);quiet(run,0);ok(run.input(light(180),1280));
            run.beginSave();run.close();
            if(order==0)run.endSave(9);
            ok(run.pending()&&!run.onShutter(0)&&run.stored("DCIM/DSC1.JPG"));
            if(order==1){ok(run.pending());run.endSave(9);}
            ok(!run.pending() && run.exit && run.count==1 && run.events==1);
        }
    }
    public static void main(String[] args)throws Exception{
        Run r=new Run();
        quiet(r,0);ok(!r.input(light(185),1280)&&r.meter.hits==1&&r.count==0);
        ok(!r.input(light(12),1320));ok(!r.input(light(205),1360)&&r.meter.hits==1);
        r.arm(true);quiet(r,2000);
        short[] narrow=light(38);narrow[38]=(short)49700;narrow[244]=300;
        ok(r.input(narrow,3280)&&r.busy);
        ok(!r.input(light(250),3300));
        ok(!r.stored("DCIM/DSC1.ARW")&&!r.stored("DCIM/DSC1.JPG"));
        ok(r.onShutter(0)&&r.count==1&&!r.busy);
        ok(!r.onShutter(0)&&!r.stored("DCIM/DSC1"));
        quiet(r,4000);ok(r.input(light(65),5280));
        ok(!r.onShutter(0)&&!r.stored("DCIM/DSC1.JPG")&&r.stored("DCIM/DSC2")&&r.count==2);
        quiet(r,6000);ok(r.input(light(230),7280));
        ok(!r.timeout(97279)&&r.timeout(97280)&&!r.busy&&!r.armed&&r.count==2);
        r.arm(true);ok(!r.armed);
        r=new Run();r.arm(true);quiet(r,0);ok(r.input(light(58),1280));r.close();
        ok(!r.onShutter(0)&&r.stored("DSC001")&&r.exit&&!r.busy&&!r.input(light(250),2000));
        r=new Run();r.arm(true);quiet(r,0);ok(r.input(light(58),1280));
        ok(!r.onShutter(2)&&r.fault!=null&&!r.armed);
        Detector d=new Detector();Random rnd=new Random(13);
        for(int i=0;i<12000;i++)ok(!d.sample(light(50+rnd.nextInt(5)),40L*i));
        ok(d.hz==25);ok(!d.sample(light(255),500000)&&!d.ready(500000));
        d.reset();for(int i=0;i<240;i++)ok(!d.sample(light(i),40L*i));
        d.reset();for(int i=0;i<80;i++)ok(!d.sample(light(45+(i%2)*18),40L*i));
        ok(d.sample(light(210),3200));
        ok(!d.sample(null,3240)&&!d.sample(new short[256],3240)&&!d.sample(new short[1],3240));
        for(int level=1;level<=10;level++){
            d=new Detector();d.sensitivity(level);
            for(int i=0;i<40;i++)ok(!d.sample(light(91),i*42));
            ok(d.sample(light(220),1680));ok(!d.sample(light(220),1722));
        }
        testRing(new File(args[0]));new Check().render(args[0]);System.out.println("OK: "+checks+" checks");
    }
    BufferedImage img=new BufferedImage(852,480,BufferedImage.TYPE_INT_RGB);
    Graphics2D g=img.createGraphics();
    void box(int x,int y,int w,int h,int c){g.setColor(new Color(c,true));g.fillRect(x,y,w,h);}
    void text(String str,int x,int y,int size,int limit,int align,boolean bold,int c){
        Font font=new Font("Arial",bold?Font.BOLD:Font.PLAIN,size);
        int width=g.getFontMetrics(font).stringWidth(str);
        if(width>limit)font=font.deriveFont((float)size*limit/width);
        int left=x-g.getFontMetrics(font).stringWidth(str)*align/2;
        ok(left>=0 && left+g.getFontMetrics(font).stringWidth(str)<=852 && y<=480 && y>=font.getSize());
        g.setFont(font);g.setColor(new Color(c,true));g.drawString(str,left,y);
    }
    void render(String dir)throws Exception{
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Run r=new Run();quiet(r,0);r.input(light(42),1280);
        box(0,0,852,480,0xff344658);r.photoBlock=null;r.width=640;r.height=424;r.prior=8;draw(r,1280,"LV","Для скорости выберите MF");
        ImageIO.write(img,"png",new File(dir,"test.png"));
        r.photoBlock=RawGate.OFF;
        box(0,0,852,480,0xff344658);draw(r,1280,"LV","");
        ImageIO.write(img,"png",new File(dir,"photo-locked.png"));
        r.photoBlock=null;
        r.arm(true);quiet(r,2000);r.input(light(42),3280);
        box(0,0,852,480,0xff344658);r.mode=Run.BUFFER;r.saved=9;r.events=1;draw(r,3280,"LV","");
        ImageIO.write(img,"png",new File(dir,"armed.png"));
        r.input(light(245),3310);draw(r,3310,"Y","");r.fail("Нет данных Live View");draw(r,3340,"Y","");
        r=new Run();r.mode=Run.RAW;r.rawBlock=RawGate.OFF;
        box(0,0,852,480,0xff344658);draw(r,4000,"RAW","");
        ImageIO.write(img,"png",new File(dir,"raw-locked.png"));
        r.rawBlock=null;r.arm(true);r.rawFrames=14;r.rawFiles=1;r.heat="Темп. норма";
        r.rawPeriod=2360;r.rawStage="Экспозиция";r.meter.sampleRaw(light(42),4000);
        box(0,0,852,480,0xff344658);draw(r,4200,"RAW","");
        ImageIO.write(img,"png",new File(dir,"raw.png"));
        r.fail(RawGate.UNKNOWN);draw(r,4400,"RAW","");
        img=new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xff0b1019));g.fillRoundRect(0,0,128,128,22,22);
        g.setColor(new Color(ACCENT));g.setStroke(new BasicStroke(7,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        for(int x:new int[]{15,113})for(int y:new int[]{15,113}){
            g.drawLine(x,y,x+(x==15?20:-20),y);g.drawLine(x,y,x,y+(y==15?20:-20));
        }
        g.setColor(new Color(AMBER));
        g.fillPolygon(new int[]{78,35,59,48,94,69},new int[]{12,71,71,116,54,54},6);
        ImageIO.write(img,"png",new File("res/drawable-nodpi/icon.png"));
    }
}
