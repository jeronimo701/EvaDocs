package app.evadocs.android;

/** Fit/zoom state measured in bitmap pixels, centred on axes that fit. */
final class RasterZoom {
    final int imageW,imageH;
    float scale=1,left,top,fit=1;
    private int viewW,viewH;
    RasterZoom(int width,int height){imageW=Math.max(1,width);imageH=Math.max(1,height);}
    void viewport(int width,int height){
        if(width<1||height<1)return;
        final boolean first=viewW==0||viewH==0;
        float x=first?imageW*.5f:(viewW*.5f-left)/scale;
        float y=first?imageH*.5f:(viewH*.5f-top)/scale;
        float relative=first?1f:scale/fit;
        viewW=width;viewH=height;
        fit=Math.min((float)width/imageW,(float)height/imageH);
        scale=clampScale(relative*fit);
        left=width*.5f-x*scale;top=height*.5f-y*scale;
        contain();
    }
    void reset(boolean actualSize){
        scale=clampScale(actualSize?1:fit);
        left=(viewW-imageW*scale)*.5f;top=(viewH-imageH*scale)*.5f;
        contain();
    }
    void pan(float dx,float dy){
        if(!Float.isFinite(dx)||!Float.isFinite(dy))return;
        left+=dx;top+=dy;contain();
    }
    void zoom(float factor,float previousX,float previousY,float focusX,float focusY){
        if(!Float.isFinite(factor)||factor<=0||!Float.isFinite(previousX)||!Float.isFinite(previousY)
           ||!Float.isFinite(focusX)||!Float.isFinite(focusY))return;
        float anchorX=(previousX-left)/scale,anchorY=(previousY-top)/scale;
        scale=clampScale(scale*factor);
        left=focusX-anchorX*scale;top=focusY-anchorY*scale;
        contain();
    }
    private float clampScale(float value){return Math.max(Math.min(1,fit),Math.min(Math.max(1,fit*8),value));}
    private float edge(float position,float content,int viewport){
        return content<=viewport?(viewport-content)*.5f:Math.min(0,Math.max(viewport-content,position));
    }
    private void contain(){
        left=edge(left,imageW*scale,viewW);top=edge(top,imageH*scale,viewH);
    }
}
