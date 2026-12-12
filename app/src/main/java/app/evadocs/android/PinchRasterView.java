package app.evadocs.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Original, unfiltered image pixels, with independent touch pan and pinch zoom. */
final class PinchRasterView extends View {
    private final Bitmap bitmap;
    private final RasterZoom position;
    private final ScaleGestureDetector pinch;
    private final Paint paint=new Paint();
    private final RectF dst=new RectF();
    private int active=-1;
    private float lastX,lastY,focusX,focusY;
    PinchRasterView(Context context,Bitmap bitmap){
        super(context);this.bitmap=bitmap;
        position=new RasterZoom(bitmap.getWidth(),bitmap.getHeight());
        paint.setFilterBitmap(false);
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector d){
                focusX=d.getFocusX();focusY=d.getFocusY();return true;
            }
            @Override public boolean onScale(ScaleGestureDetector d){
                float x=d.getFocusX(),y=d.getFocusY();
                position.zoom(d.getScaleFactor(),focusX,focusY,x,y);
                focusX=x;focusY=y;invalidate();return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        setFocusable(true);
    }
    void reset(boolean actual){position.reset(actual);invalidate();}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){position.viewport(w,h);}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(bitmap.isRecycled())return;
        dst.set(position.left,position.top,position.left+bitmap.getWidth()*position.scale,
            position.top+bitmap.getHeight()*position.scale);
        paint.setColor(0xffffffff);
        canvas.drawRect(dst,paint);
        canvas.drawBitmap(bitmap,null,dst,paint);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        pinch.onTouchEvent(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                follow(e,0);break;
            case MotionEvent.ACTION_POINTER_UP:
                // Reset the one-finger origin after a pinch so the image cannot jump.
                follow(e,e.getActionIndex()==0?1:0);break;
            case MotionEvent.ACTION_MOVE:
                if(!pinch.isInProgress()&&e.getPointerCount()==1){
                    int i=e.findPointerIndex(active);
                    if(i>=0){
                        float x=e.getX(i),y=e.getY(i);
                        position.pan(x-lastX,y-lastY);
                        lastX=x;lastY=y;invalidate();
                    }
                }
                break;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                active=-1;
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
                break;
            default:break;
        }
        return true;
    }
    private void follow(MotionEvent e,int i){
        if(i>=0&&i<e.getPointerCount()){active=e.getPointerId(i);lastX=e.getX(i);lastY=e.getY(i);}
        else active=-1;
    }
}
