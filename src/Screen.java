package dev.dykomenko.flashcatch;
import android.graphics.*;
import android.view.View;
import android.os.SystemClock;
final class Screen extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.Align[] align={Paint.Align.LEFT,Paint.Align.CENTER,Paint.Align.RIGHT};
    private final Main host;
    private Canvas g;
    Screen(Main a){super(a);host=a;setWillNotDraw(false);}
    private final Layout layout=new Layout(){
        void box(int x,int y,int w,int h,int c){p.setColor(c);g.drawRect(x,y,x+w,y+h,p);}
        void text(String str,int x,int y,int size,int max,int a,boolean bold,int color){
            p.setColor(color);p.setTextAlign(align[a]);p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
            p.setTextSize(size);float width=p.measureText(str);
            if(width>max)p.setTextSize(size*max/width);
            g.drawText(str,x,y,p);
        }
    };
    @Override protected void onDraw(Canvas canvas){
        g=canvas;g.save();g.scale(getWidth()/852f,getHeight()/480f);
        layout.draw(host.run,SystemClock.elapsedRealtime(),host.source,host.message);
        g.restore();g=null;
    }
}
