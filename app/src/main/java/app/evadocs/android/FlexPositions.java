package app.evadocs.android;

final class FlexPositions {
    private FlexPositions(){}
    static int clamp(int value,int max){return Math.max(0,Math.min(value,max));}
    static float normal(int pixel,int max){return max<=0?0f:(float)clamp(pixel,max)/max;}
    static int position(float ratio,int max){
        if(!Float.isFinite(ratio))return 0;
        return clamp(Math.round(ratio*Math.max(0,max)),max);
    }
    static boolean overlap(int ax,int ay,int aw,int ah,int bx,int by,int bw,int bh){
        return ax<bx+bw && ax+aw>bx && ay<by+bh && ay+ah>by;
    }
}
