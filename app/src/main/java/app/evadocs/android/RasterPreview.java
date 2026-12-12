package app.evadocs.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;

/** Shows originals on a neutral background without filtering, crucial for thin barcode bars. */
final class RasterPreview extends View {
    private final Bitmap bitmap;
    private final Paint paint=new Paint();
    private final Rect destination=new Rect();
    private boolean exact;
    RasterPreview(Context c,Bitmap bitmap){super(c);this.bitmap=bitmap;paint.setFilterBitmap(false);}
    void setZoomExact(boolean exact){this.exact=exact;requestLayout();}
    @Override protected void onMeasure(int ws,int hs){
        int available=MeasureSpec.getMode(ws)==MeasureSpec.UNSPECIFIED?bitmap.getWidth():MeasureSpec.getSize(ws);
        int maxHeight=Math.max(100,getResources().getDisplayMetrics().heightPixels*2/3);
        double scale=exact?1d:Math.min(1d,Math.min((double)available/bitmap.getWidth(),(double)maxHeight/bitmap.getHeight()));
        int bw=Math.max(1,(int)Math.round(bitmap.getWidth()*scale));
        int bh=Math.max(1,(int)Math.round(bitmap.getHeight()*scale));
        int measuredW=resolveSize(bw,ws),measuredH=resolveSize(bh,hs);
        int l=Math.max(0,(measuredW-bw)/2),t=Math.max(0,(measuredH-bh)/2);
        destination.set(l,t,l+bw,t+bh);
        setMeasuredDimension(measuredW,measuredH);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(bitmap.isRecycled())return;
        paint.setColor(0xffffffff);
        canvas.drawRect(destination,paint);
        canvas.drawBitmap(bitmap,null,destination,paint);
    }
}
