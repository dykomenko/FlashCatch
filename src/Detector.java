package dev.dykomenko.flashcatch;

/** Input is a luma histogram, with unsigned short counts. All time is monotonic. */
final class Detector {
    int level=6, samples, hz, hits;
    long last=-1, begin, lockUntil, flashAt=-10000, periodStart;
    private double prev, prevSky, noise, skyNoise;
    private int frames;
    double mean, score, peak;
    static final int HOLD_MS=1600, LEARN_MS=950;
    static final double[] STEP={0,42,30,22,16,11,7.5,5,3.3,2.1,1.3};

    static void pixels(int[] pixels,int count,short[] hist){
            java.util.Arrays.fill(hist,(short)0);
            for(int i=0;i<count;i++){
                int c=pixels[i];
                int y=(77*((c>>16)&255)+150*((c>>8)&255)+29*(c&255))>>8;
                hist[y]++;
            }
    }
    void reset(){
        last=-1; samples=frames=hz=0; score=peak=noise=skyNoise=0;
        flashAt=-10000;lockUntil=0;
    }
    void sensitivity(int v){level=Math.max(1,Math.min(10,v));}
    boolean ready(long t){return last>=0 && t-last<1000 && samples>=5 && t-begin>=LEARN_MS && t>=lockUntil;}
    boolean sample(short[] bins,long t){return sample(bins,t,false);}
    boolean sampleRaw(short[] bins,long t){return sample(bins,t,true);}
    private boolean sample(short[] bins,long t,boolean raw){
        if(bins==null || bins.length<8 || bins.length>4096 || (last>=0 && t<last))return false;
        long total=0,sum=0;
        for(int i=0;i<bins.length;i++){
            int n=bins[i]&65535;
            total+=n;sum+=(long)n*i;
        }
        if(total==0)return false;
        double scale=255.0/(bins.length-1);
        // A thin bolt can shift the top 2% long before the whole sky brightens.
        long top=(total+49)/50, remaining=top, high=0;
        for(int i=bins.length-1;i>=0 && remaining>0;i--){
            long n=Math.min(remaining,bins[i]&65535);
            high+=n*i;remaining-=n;
        }
        double y=sum*scale/total,sky=high*scale/top;
        if(last<0 || t-last>=(raw?90000:1000)){
            reset();begin=periodStart=t;prev=y;prevSky=sky;
        }else{
            frames++;
            if(t-periodStart>=1000){
                hz=(int)((frames*1000L+(t-periodStart)/2)/(t-periodStart));
                periodStart=t;frames=0;
            }
        }
        last=t;samples++;mean=y;
        double delta=y-prev, bright=sky-prevSky;
        double limit=Math.max(STEP[level]+prev*0.022,noise*5);
        double brightLimit=Math.max(12+3*STEP[level],skyNoise*6);
        score=Math.max(0,Math.max(delta/limit,bright/brightLimit));
        peak=Math.max(peak*0.94,score);
        boolean event=(raw?samples>=4:ready(t)) && score>=1;
        if(event){
            lockUntil=raw?t:t+HOLD_MS;flashAt=t;hits++;
        }else if(t>=lockUntil){
            noise=0.92*noise+0.08*Math.min(Math.abs(delta),Math.max(14,noise*4));
            skyNoise=0.92*skyNoise+0.08*Math.min(Math.abs(bright),Math.max(36,skyNoise*4));
        }
        prev=y;prevSky=sky;
        return event;
    }
}
