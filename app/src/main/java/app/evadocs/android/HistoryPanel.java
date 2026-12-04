package app.evadocs.android;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import androidx.core.view.NestedScrollingParent3;

/** Bottom-aligned panel consumes upward scroll before handing remaining motion to its list. */
final class HistoryPanel extends FrameLayout implements NestedScrollingParent3 {
    private int collapsed,expanded,height,axes;
    private float touchStart;
    private int touchHeight;
    private boolean dragging;
    private final int slop;
    private Runnable onResize=()->{};

    HistoryPanel(Context context){
        super(context);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
    }
    static int limit(int usable,int reserved,int natural){
        return Math.max(0,Math.min(natural,Math.min(usable*2/3,usable-reserved)));
    }
    void setBounds(int min,int max){
        if(min==collapsed&&max==expanded&&height>0)return;
        float progress=expanded>collapsed?(float)(height-collapsed)/(expanded-collapsed):0f;
        collapsed=min;expanded=max;
        resize(min+Math.round(progress*(max-min)));
    }
    boolean canExpand(){return expanded>collapsed;}
    boolean isExpanded(){return height==expanded;}
    void bindHandle(View handle,Runnable resizeListener){
        onResize=resizeListener;
        handle.setOnClickListener(v->resize(isExpanded()?collapsed:expanded));
        handle.setOnTouchListener((v,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    touchStart=event.getRawY();touchHeight=height;dragging=false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    int delta=Math.round(touchStart-event.getRawY());
                    if(!dragging&&Math.abs(delta)>slop)dragging=true;
                    if(dragging){v.setPressed(false);resize(touchHeight+delta);return true;}
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if(dragging){dragging=false;v.setPressed(false);return true;}
                    break;
            }
            return false;
        });
    }
    private int resize(int next){
        next=Math.max(collapsed,Math.min(next,expanded));
        int change=next-height;
        height=next;
        if(getLayoutParams()!=null&&getLayoutParams().height!=next){
            getLayoutParams().height=next;requestLayout();
        }
        onResize.run();
        return change;
    }
    @Override public boolean onStartNestedScroll(View child,View target,int scrollAxes,int type){
        return (scrollAxes&View.SCROLL_AXIS_VERTICAL)!=0;
    }
    @Override public void onNestedScrollAccepted(View child,View target,int scrollAxes,int type){axes=scrollAxes;}
    @Override public void onStopNestedScroll(View target,int type){axes=0;}
    @Override public void onNestedPreScroll(View target,int dx,int dy,int[] consumed,int type){
        if(dy>0&&height<expanded)consumed[1]+=resize(height+dy);
    }
    @Override public void onNestedScroll(View target,int dx,int dy,int unX,int unY,int type,int[] consumed){
        if(unY<0&&height>collapsed)consumed[1]+=resize(height+unY);
    }
    @Override public void onNestedScroll(View target,int dx,int dy,int unX,int unY,int type){
        if(unY<0&&height>collapsed)resize(height+unY);
    }
    @Override public boolean onStartNestedScroll(View child,View target,int scrollAxes){return onStartNestedScroll(child,target,scrollAxes,0);}
    @Override public void onNestedScrollAccepted(View child,View target,int scrollAxes){onNestedScrollAccepted(child,target,scrollAxes,0);}
    @Override public void onStopNestedScroll(View target){onStopNestedScroll(target,0);}
    @Override public void onNestedPreScroll(View target,int dx,int dy,int[] consumed){onNestedPreScroll(target,dx,dy,consumed,0);}
    @Override public void onNestedScroll(View target,int dx,int dy,int unX,int unY){onNestedScroll(target,dx,dy,unX,unY,0);}
    @Override public boolean onNestedFling(View target,float velocityX,float velocityY,boolean consumed){return false;}
    @Override public boolean onNestedPreFling(View target,float velocityX,float velocityY){return false;}
    @Override public int getNestedScrollAxes(){return axes;}
}
