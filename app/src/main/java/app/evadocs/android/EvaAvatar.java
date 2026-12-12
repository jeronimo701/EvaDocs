package app.evadocs.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.os.SystemClock;
import android.view.View;
import java.io.InputStream;
import java.util.Arrays;

/** Render the original animation, making only the edge-connected backdrop transparent. */
final class EvaAvatar extends View {
    private final Movie movie;
    private final Bitmap still, buffer;
    private final Canvas bitmapCanvas;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final int width,height;
    private final int[] pixels, queue;
    private final boolean[] reached;
    private long start;
    private boolean initialized, animating;
    private final Runnable occasionalWink=()->wink();
    private final long firstWinkDelay=24000;
    private final long winkInterval=48000;

    EvaAvatar(Context context) {
        super(context);
        Bitmap original=BitmapFactory.decodeResource(context.getResources(),R.drawable.eva_portrait);
        Movie m=null;
        if(ValueAnimator.areAnimatorsEnabled()){
            try(InputStream input=context.getResources().openRawResource(R.raw.eva_wink)){
                m=Movie.decodeStream(input);
            }catch(Exception ignored){}
        }
        movie=m!=null&&m.width()>0&&m.height()>0?m:null;
        width=movie!=null ? movie.width() : original.getWidth();
        height=movie!=null ? movie.height() : original.getHeight();
        pixels=new int[width*height];queue=new int[pixels.length];reached=new boolean[pixels.length];
        buffer=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);bitmapCanvas=new Canvas(buffer);
        still=Bitmap.createScaledBitmap(original,width,height,true).copy(Bitmap.Config.ARGB_8888,true);
        removeBackdrop(still);
        setWillNotDraw(false);
    }
    private void removeBackdrop(Bitmap bitmap){
        bitmap.getPixels(pixels,0,width,0,0,width,height);
        int reference=pixels[0];
        // Do not chroma-key an asset that already has alpha, or whose corner is no longer a light mask.
        if((reference>>>24)<250 || ((reference>>16)&255)<218 || ((reference>>8)&255)<218 || (reference&255)<218)return;
        Arrays.fill(reached,false);
        int write=0;
        for(int x=0;x<width;x++){write=enqueue(x,write,reference);write=enqueue((height-1)*width+x,write,reference);}
        for(int y=1;y<height-1;y++){write=enqueue(y*width,write,reference);write=enqueue(y*width+width-1,write,reference);}
        for(int n=0;n<write;n++){
            int i=queue[n];
            if(i%width!=0)write=enqueue(i-1,write,reference);
            if(i%width!=width-1)write=enqueue(i+1,write,reference);
            if(i>=width)write=enqueue(i-width,write,reference);
            if(i+width<pixels.length)write=enqueue(i+width,write,reference);
            pixels[i]=0;
        }
        bitmap.setPixels(pixels,0,width,0,0,width,height);
    }
    private int enqueue(int i,int at,int ref){
        if(reached[i])return at;
        reached[i]=true;
        int p=pixels[i], r=Math.abs(((p>>16)&255)-((ref>>16)&255)),
            g=Math.abs(((p>>8)&255)-((ref>>8)&255)), b=Math.abs((p&255)-(ref&255));
        if((p>>>24)>240 && r<=23 && g<=23 && b<=23)queue[at++]=i;
        return at;
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        Bitmap frame=still;
        if(movie!=null && animating && ValueAnimator.areAnimatorsEnabled()){
            int period=Math.min(1550,Math.max(1,movie.duration()));
            long elapsed=SystemClock.uptimeMillis()-start;
            if(elapsed>=period)animating=false;
            else {
            boolean frameChanged=movie.setTime((int)elapsed);
            if(!initialized||frameChanged){
                bitmapCanvas.drawColor(0,PorterDuff.Mode.CLEAR);
                movie.draw(bitmapCanvas,0,0);
                removeBackdrop(buffer);
                initialized=true;
            }
            frame=buffer;
            postInvalidateDelayed(42);
            }
        }
        float top=height*.024f,crop=Math.min(width,height*.78f);
        int artWidth=getWidth()-getPaddingLeft()-getPaddingRight();
        int artHeight=getHeight()-getPaddingTop()-getPaddingBottom();
        if(artWidth<=0||artHeight<=0)return;
        float scale=Math.min(artWidth,artHeight)/crop;
        canvas.save();
        canvas.translate((getWidth()-width*scale)*.5f,getPaddingTop()-top*scale);
        canvas.scale(scale,scale);
        canvas.drawBitmap(frame,0,0,paint);
        canvas.restore();
    }
    private boolean canAnimate(){
        return movie!=null&&isAttachedToWindow()&&hasWindowFocus()&&isShown()
            &&ValueAnimator.areAnimatorsEnabled();
    }
    private void wink(){
        if(!canAnimate())return;
        start=SystemClock.uptimeMillis();initialized=false;animating=true;invalidate();
        postDelayed(occasionalWink,winkInterval);
    }
    private void scheduleWink(){
        removeCallbacks(occasionalWink);
        if(canAnimate())postDelayed(occasionalWink,firstWinkDelay);
        else if(animating){animating=false;invalidate();}
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();scheduleWink();}
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(occasionalWink);animating=false;super.onDetachedFromWindow();
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);scheduleWink();
    }
    @Override public void onVisibilityAggregated(boolean visible){
        super.onVisibilityAggregated(visible);scheduleWink();
    }
}
