package app.evadocs.android;

final class PdfSwipe {
    static final int WAIT=0, PAN=1, PREVIOUS=-1, NEXT=2, UP=3, DOWN=4;
    private PdfSwipe(){}
    static int choose(float dx,float dy,float slop,boolean canPanLeft,boolean canPanRight,
                      boolean canPanUp,boolean canPanDown){
        float x=Math.abs(dx),y=Math.abs(dy);
        if(Math.max(x,y)<slop)return WAIT;
        if(x>=y*1.45f)return dx<0?(canPanRight?PAN:NEXT):(canPanLeft?PAN:PREVIOUS);
        if(y>=x*1.65f)return dy<0?(canPanDown?PAN:UP):(canPanUp?PAN:DOWN);
        return PAN;
    }
    static boolean commit(int decision,float dx,float dy,float threshold){
        if(decision==UP||decision==DOWN)
            return (decision==UP?dy<0:dy>0)&&Math.abs(dy)>=threshold&&Math.abs(dy)>=Math.abs(dx)*1.65f;
        if(decision!=PREVIOUS&&decision!=NEXT)return false;
        return (decision==NEXT?dx<0:dx>0)&&Math.abs(dx)>=threshold&&Math.abs(dx)>=Math.abs(dy)*1.45f;
    }
    static boolean isVertical(int decision){return decision==UP||decision==DOWN;}
    static int pageDelta(int decision){return decision==NEXT||decision==UP?1:decision==PREVIOUS||decision==DOWN?-1:0;}
}
