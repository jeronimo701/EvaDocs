package app.evadocs.android;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import java.util.function.BiConsumer;

/** Reserve deliberate horizontal swipes for pages only when the starting edge cannot pan. */
final class PdfTouchFrame extends FrameLayout {
    private final BiConsumer<Integer,Boolean> turnPage;
    private final int slop;
    private int pointer=-1,decision=PdfSwipe.WAIT;
    private float startX,startY;
    private boolean initialPanLeft,initialPanRight,initialPanUp,initialPanDown,claimed;
    private View horizontal,vertical;
    PdfTouchFrame(Context context,BiConsumer<Integer,Boolean> turnPage){
        super(context);this.turnPage=turnPage;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
    }
    void setPanes(View x,View y){horizontal=x;vertical=y;}
    private View visiblePage,leavingPage;
    int visibleIndex=-1;

    void revealPage(View next,int index,boolean verticalGesture){
        settleTransition();
        View old=visiblePage;
        int direction=Integer.compare(index,visibleIndex);
        visiblePage=next;
        visibleIndex=index;
        if(old==null){removeAllViews();addView(next,new LayoutParams(-1,-1));return;}
        if(direction==0||!android.animation.ValueAnimator.areAnimatorsEnabled()){
            removeView(old);addView(next,new LayoutParams(-1,-1));return;
        }
        leavingPage=old;
        float distance=Math.min((verticalGesture?getHeight():getWidth())*.167f,
            80*getResources().getDisplayMetrics().density)*direction;
        next.setAlpha(0f);
        if(verticalGesture)next.setTranslationY(distance);else next.setTranslationX(distance);
        addView(next,new LayoutParams(-1,-1));
        android.view.animation.DecelerateInterpolator ease=new android.view.animation.DecelerateInterpolator(1.55f);
        next.animate().alpha(1f).translationX(0f).translationY(0f).setDuration(235).setInterpolator(ease)
            .withEndAction(()->{if(leavingPage==old){removeView(old);leavingPage=null;}}).start();
    }

    private void settleTransition(){
        if(visiblePage!=null){
            visiblePage.animate().cancel();
            visiblePage.setAlpha(1f);
            visiblePage.setTranslationX(0f);
            visiblePage.setTranslationY(0f);
        }
        if(leavingPage!=null){removeView(leavingPage);leavingPage=null;}
    }

    @Override protected void onDetachedFromWindow(){
        settleTransition();
        super.onDetachedFromWindow();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            pointer=event.getPointerId(0);decision=PdfSwipe.WAIT;claimed=false;
            startX=event.getX();startY=event.getY();
            initialPanLeft=horizontal!=null&&horizontal.canScrollHorizontally(-1);
            initialPanRight=horizontal!=null&&horizontal.canScrollHorizontally(1);
            initialPanUp=vertical!=null&&vertical.canScrollVertically(-1);
            initialPanDown=vertical!=null&&vertical.canScrollVertically(1);
            boolean dispatched=super.dispatchTouchEvent(event);
            // A fitted, non-scrollable page might have no clickable descendant.
            return horizontal!=null||dispatched;
        }
        if(action==MotionEvent.ACTION_CANCEL){
            pointer=-1;
            if(claimed){claimed=false;return true;}
            return super.dispatchTouchEvent(event);
        }
        if(action==MotionEvent.ACTION_POINTER_DOWN){
            pointer=-1;
            decision=PdfSwipe.PAN;
            if(claimed)return true;  // Never turn a page from a multi-touch stream.
            return super.dispatchTouchEvent(event);
        }
        if(horizontal==null||pointer==-1){
            if(claimed){if(action==MotionEvent.ACTION_UP)claimed=false;return true;}
            return super.dispatchTouchEvent(event);
        }
        int index=event.findPointerIndex(pointer);
        if(index<0)return super.dispatchTouchEvent(event);
        float dx=event.getX(index)-startX,dy=event.getY(index)-startY;
        if((action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)&&decision==PdfSwipe.WAIT){
            decision=PdfSwipe.choose(dx,dy,slop,initialPanLeft,initialPanRight,initialPanUp,initialPanDown);
            if(PdfSwipe.pageDelta(decision)!=0){
                MotionEvent cancel=MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();claimed=true;
            }
        }
        if(claimed){
            if(action==MotionEvent.ACTION_UP){
                pointer=-1;claimed=false;
                boolean vert=PdfSwipe.isVertical(decision);
                float threshold=Math.min(Math.max(slop*4,getResources().getDisplayMetrics().density*(vert?84:66)),(vert?getHeight():getWidth())*.3f);
                if(PdfSwipe.commit(decision,dx,dy,threshold))turnPage.accept(PdfSwipe.pageDelta(decision),vert);
            }
            return true;
        }
        if(action==MotionEvent.ACTION_UP)pointer=-1;
        return super.dispatchTouchEvent(event);
    }
}
