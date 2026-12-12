package app.evadocs.android;

/** Page fit and raster allocation calculation, independent of Android UI. */
final class PdfGeometry {
    static final int FIT_WIDTH=0,FIT_PAGE=1;
    final int width,height,rasterWidth,rasterHeight;
    private PdfGeometry(int w,int h,int rw,int rh){width=w;height=h;rasterWidth=rw;rasterHeight=rh;}
    static PdfGeometry of(int viewportW,int viewportH,int pageW,int pageH,int fit,float zoom){
        double pw=Math.max(1,pageW),ph=Math.max(1,pageH);
        double scale=Math.max(1,viewportW)/pw;
        if(fit==FIT_PAGE)scale=Math.min(scale,Math.max(1,viewportH)/ph);
        scale*=Math.max(.25,Math.min(4,Float.isFinite(zoom)?zoom:1));
        scale=Math.min(scale,Math.min(8192d/pw,16384d/ph));
        int w=Math.max(1,(int)Math.round(pw*scale)),h=Math.max(1,(int)Math.round(ph*scale));
        double sample=Math.min(1,Math.min(4096d/Math.max(w,h),Math.sqrt(8_000_000d/((double)w*h))));
        return new PdfGeometry(w,h,Math.max(1,(int)Math.floor(w*sample)),Math.max(1,(int)Math.floor(h*sample)));
    }
}
