package dev.dykomenko.flashcatch;
import java.io.*;
import java.util.Locale;
import java.text.SimpleDateFormat;
import java.util.Date;

/** At most eight preceding exposures of the preview and the triggering JPEG. */
final class History {
    static final int CAP=9, MAX=128*1024;
    static final class Frame {
        final byte[] jpg=new byte[MAX];
        int length,width,height;
        long ms;
    }
    private final Frame[] frames=new Frame[CAP];
    private int next;
    int count;
    History(){ for(int i=0;i<CAP;i++)frames[i]=new Frame(); }
    void clear(){count=next=written=0;retryable=false;stage="запись";}
    void push(byte[] data,int len,long ms,int w,int h){
        if(len<=0 || len>MAX || len>data.length)throw new IllegalArgumentException();
        if(count>0 && (ms-get(count-1).ms>=1000 || ms<get(count-1).ms))clear();
        Frame f=frames[next];
        System.arraycopy(data,0,f.jpg,0,len);
        f.length=len;f.ms=ms;f.width=w;f.height=h;
        next=(next+1)%CAP;count=Math.min(count+1,CAP);
    }
    Frame get(int index){
        if(index<0||index>=count)throw new IndexOutOfBoundsException();
        return frames[(CAP+next-count+index)%CAP];
    }
    static int jpegSize(byte[] b,int n){
        if(n<4 || n>b.length || b[0]!=-1 || b[1]!=-40)return 0;
        for(int i=n-1;i>=3;i--)if(b[i]==-39 && b[i-1]==-1)return i+1;
        return 0;
    }
    String stage="запись";
    int written;
    boolean retryable;
    String problem(Throwable error){
        String msg=String.valueOf(error.getMessage()).toLowerCase(Locale.US);
        if(error instanceof SecurityException || msg.contains("permission") || msg.contains("eacces"))return "нет доступа";
        if(msg.contains("enospc") || msg.contains("no space"))return "нет места";
        if(msg.contains("erofs") || msg.contains("read-only"))return "защита";
        return stage;
    }
    // Some PMCA devices expose the card's DCIM folder without Android's mounted flag.
    static boolean cardVisible(File root,String state){
        if(root==null || !root.isDirectory())return false;
        if("mounted".equals(state))return true;
        if("mounted_ro".equals(state) || "removed".equals(state) || "bad_removal".equals(state)
             || "shared".equals(state) || "unmountable".equals(state))return false;
        return new File(root,"DCIM").isDirectory();
    }
    private void write(File dir,String name,byte[] buf,int size)throws IOException{
        boolean csv=name.endsWith(".csv");
        stage=csv?"таблица":"создание JPEG";
        File part=new File(dir,csv?"TIMES.TMP":name.substring(0,name.length()-4)+".TMP"), dest=new File(dir,name);
        if(dest.exists() || !part.createNewFile())throw new IOException("name collision");
        stage=csv?"таблица":"запись JPEG";
        FileOutputStream out=new FileOutputStream(part);
        try{out.write(buf,0,size);}finally{out.close();}
        stage=csv?"таблица":"имя JPEG";
        if(!part.renameTo(dest))throw new IOException("rename failed");
        if(!csv)written++;
    }
    // The producer hands off this entire ring while the writer owns it. Save the flash first.
    File save(File root,long wallTime)throws IOException{
        written=0;retryable=true;stage="папка";
        if(count==0)throw new IOException("empty ring");
        File base=new File(root,"FLASHCATCH");
        if(!base.isDirectory()&&!base.mkdirs()&&!base.isDirectory())throw new IOException("directory");
        stage="папка серии";
        String prefix=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date(wallTime));
        File dir=null;
        for(int k=0;k<100;k++){
            File candidate=new File(base,k==0?prefix:prefix+"_"+k);
            if(candidate.mkdir()){dir=candidate;break;}
            if(!candidate.exists())break;
        }
        if(dir==null)throw new IOException("event directory");
        retryable=false;
        Frame trigger=get(count-1);
        write(dir,"FLASH.JPG",trigger.jpg,trigger.length);
        for(int i=count-2;i>=0;i--){
            Frame f=get(i);write(dir,"PRE_0"+(count-1-i)+".JPG",f.jpg,f.length);
        }
        StringBuilder csv=new StringBuilder("file,relative_ms,width,height\r\n");
        for(int i=0;i<count;i++){
            Frame f=get(i);
            csv.append(i==count-1?"FLASH.JPG":"PRE_0"+(count-1-i)+".JPG").append(',')
               .append(f.ms-trigger.ms).append(',').append(f.width).append(',').append(f.height).append("\r\n");
        }
        byte[] report=csv.toString().getBytes("US-ASCII");
        write(dir,"times.csv",report,report.length);
        return dir;
    }
}
