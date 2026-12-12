package app.evadocs.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

final class FlexDeck extends LinearLayout {
    private static final int INK=0xfff7ecff, LILAC=0xffd7b8f5;
    private final SharedPreferences saved;
    private final Typeface medium;
    private final Dock tiles;
    private final LinearLayout editingTools;
    private final TextView editToggle, scaleDescription;
    private boolean editing;
    private Tile active;
    private int controlCount;

    FlexDeck(Context context,String modeLabel,Runnable modeAction) {
        super(context);
        medium=context.getResources().getFont(R.font.ubuntu_medium);
        saved=context.getSharedPreferences("flex_controls_v1",Context.MODE_PRIVATE);
        setOrientation(VERTICAL);
        setPadding(dp(5),dp(4),dp(5),dp(4));
        LinearLayout header=new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        editToggle=button("Настроить Flex",this::toggleEditor);
        header.addView(editToggle,new LinearLayout.LayoutParams(0,dp(52),1));
        LinearLayout.LayoutParams mode=new LinearLayout.LayoutParams(-2,dp(52));
        mode.setMarginStart(dp(6));
        header.addView(button(modeLabel,()->{if(!editing)modeAction.run();}),mode);
        addView(header,new LinearLayout.LayoutParams(-1,-2));
        editingTools=new LinearLayout(context);
        editingTools.setGravity(Gravity.CENTER_VERTICAL);
        scaleDescription=label("Выбери кнопку",13);
        scaleDescription.setMaxLines(1);
        scaleDescription.setEllipsize(TextUtils.TruncateAt.END);
        TextView shrink=button("−",()->scaleBy(-1));
        shrink.setContentDescription("Уменьшить выбранную кнопку");
        TextView grow=button("+",()->scaleBy(1));
        grow.setContentDescription("Увеличить выбранную кнопку");
        editingTools.addView(scaleDescription,new LinearLayout.LayoutParams(0,dp(52),1));
        editingTools.addView(shrink,new LinearLayout.LayoutParams(dp(52),dp(52)));
        editingTools.addView(grow,new LinearLayout.LayoutParams(dp(52),dp(52)));
        TextView reset=button("Сбросить",this::reset);
        reset.setContentDescription("Сбросить раскладку");
        LinearLayout.LayoutParams resetParams=new LinearLayout.LayoutParams(-2,dp(52));
        resetParams.setMarginStart(dp(4));editingTools.addView(reset,resetParams);
        addView(editingTools,new LinearLayout.LayoutParams(-1,-2));
        editingTools.setVisibility(GONE);
        ScrollView scroll=new ScrollView(context);
        scroll.setFillViewport(true);scroll.setClipToPadding(false);
        tiles=new Dock(context);scroll.addView(tiles,new FrameLayout.LayoutParams(-1,-2));
        addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }
    void addControl(String id,String title,Runnable run) {
        int slot=controlCount++;
        TextView face=button(title,run);
        face.setSingleLine(true);
        face.setEllipsize(TextUtils.TruncateAt.END);
        face.setTextSize(13);
        addTile(id,title,slot,face,96,56,88,52);
    }
    void addPad(String id,Runnable left,Runnable right,Runnable up,Runnable down,Runnable center,boolean pages) {
        FrameLayout pad=new FrameLayout(getContext()){
            @Override protected void onSizeChanged(int w,int h,int ow,int oh){
                super.onSizeChanged(w,h,ow,oh);
                int cell=Math.min(w,h)/3;
                for(int i=0;i<getChildCount();i++){
                    View v=getChildAt(i);
                    int slot=(int)v.getTag();
                    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)v.getLayoutParams();
                    lp.width=cell;lp.height=cell;
                    lp.leftMargin=(w-cell*3)/2+cell*(slot%3);
                    lp.topMargin=(h-cell*3)/2+cell*(slot/3);
                    v.setLayoutParams(lp);
                }
            }
        };
        pad.setBackground(glass(false));
        padButton(pad,1,"↑","Прокрутить вверх",up);
        if(pages)padButton(pad,3,"←","Предыдущая страница",left);
        padButton(pad,4,"✓",pages?"Сбросить масштаб или перейти в начало страницы":"В начало документа",center);
        if(pages)padButton(pad,5,"→","Следующая страница",right);
        padButton(pad,7,"↓","Прокрутить вниз",down);
        addTile(id,"Крестовина",4,pad,168,168,156,156);
    }
    private void padButton(FrameLayout pad,int n,String icon,String desc,Runnable action){
        TextView v=button(icon,action);v.setTextSize(20);v.setTag(n);v.setContentDescription(desc);
        pad.addView(v,new FrameLayout.LayoutParams(dp(52),dp(52)));
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private float asDp(int n){return n/getResources().getDisplayMetrics().density;}
    private GradientDrawable glass(boolean selected){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{selected?0xe98359b1:0xcc5b467c, selected?0xe14b3069:0xd12d223d});
        g.setCornerRadius(dp(13));g.setStroke(dp(selected?2:1), selected?0xffebcfff:0xff8166a4);
        return g;
    }
    private TextView label(String title,int size){
        TextView t=new TextView(getContext());t.setTypeface(medium);t.setText(title);
        t.setTextColor(INK);t.setGravity(Gravity.CENTER);t.setTextSize(size);
        return t;
    }
    private TextView button(String title,Runnable action){
        TextView t=label(title,14);t.setPadding(dp(4),0,dp(4),0);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ead1ff),glass(false),null));
        t.setFocusable(true);t.setOnClickListener(v->{if(!editing||t.getParent()==editingTools||t==editToggle)action.run();});
        return t;
    }
    private void addTile(String id,String title,int slot,View face,int width,int height,int minW,int minH){
        Tile t=new Tile(getContext(),id,title,slot,width,height,minW,minH);
        t.addView(face,new FrameLayout.LayoutParams(-1,-1));
        tiles.addView(t);t.setEditorAccessibility();
    }
    private void setActive(Tile tile){
        active=tile;scaleDescription.setText(tile==null?"Выбери кнопку":tile.title);
        for(int i=0;i<tiles.getChildCount();i++)((Tile)tiles.getChildAt(i)).highlight();
    }
    boolean closeEditor(){if(!editing)return false;toggleEditor();return true;}
    private void toggleEditor(){
        editing=!editing;
        editingTools.setVisibility(editing?VISIBLE:GONE);
        editToggle.setText(editing?"Готово":"Настроить Flex");
        setActive(null);
        for(int i=0;i<tiles.getChildCount();i++)((Tile)tiles.getChildAt(i)).setEditorAccessibility();
    }
    private void scaleBy(int d){
        if(active==null){Toast.makeText(getContext(),"Сначала выбери кнопку",Toast.LENGTH_SHORT).show();return;}
        int step=dp(12),w=active.drawW,h=active.drawH;
        int newW=Math.max(dp(active.minW),w+step*d),newH=Math.max(dp(active.minH),h+step*d);
        if(newW>dp(228)||newH>dp(228))return;
        if(newW==w&&newH==h)return;
        int x=Math.min(active.drawX,Math.max(0,tiles.getWidth()-newW));
        int y=Math.min(active.drawY,Math.max(0,tiles.getHeight()-newH));
        if(!tiles.place(active,x,y,newW,newH)) {
            Toast.makeText(getContext(),"Сдвинь соседнюю кнопку или уменьши размер",Toast.LENGTH_SHORT).show();
            return;
        }
        active.persist();
    }
    private void reset(){
        saved.edit().clear().apply();
        for(int i=0;i<tiles.getChildCount();i++)((Tile)tiles.getChildAt(i)).load();
        setActive(null);tiles.requestLayout();
    }
    private final class Tile extends FrameLayout {
        final String id,title; final int slot,defaultW,defaultH,minW,minH;
        float xNorm,yNorm,wDp,hDp;
        int drawX,drawY,drawW,drawH,downX,downY;
        float touchX,touchY;
        Tile(Context c,String id,String title,int slot,int w,int h,int minW,int minH){
            super(c);this.id=id;this.title=title;this.slot=slot;defaultW=w;defaultH=h;this.minW=minW;this.minH=minH;
            load();setContentDescription(title);
        }
        void load(){
            xNorm=saved.getFloat(id+".x",-1);yNorm=saved.getFloat(id+".y",-1);
            wDp=saved.getFloat(id+".w",defaultW);hDp=saved.getFloat(id+".h",defaultH);
        }
        void persist(){
            xNorm=FlexPositions.normal(drawX,tiles.getWidth()-drawW);
            yNorm=FlexPositions.normal(drawY,tiles.getHeight()-drawH);
            wDp=asDp(drawW);hDp=asDp(drawH);
            saved.edit().putFloat(id+".x",xNorm).putFloat(id+".y",yNorm)
                .putFloat(id+".w",wDp).putFloat(id+".h",hDp).apply();
        }
        void highlight(){
            if(editing){
                GradientDrawable stroke=new GradientDrawable();
                stroke.setColor(0x00000000);stroke.setCornerRadius(dp(13));stroke.setStroke(dp(this==active?3:1),this==active?LILAC:0xff9a72be);
                setForeground(stroke);
            }else setForeground(null);
        }
        void setEditorAccessibility(){
            setFocusable(editing);
            setImportantForAccessibility(editing?IMPORTANT_FOR_ACCESSIBILITY_YES:IMPORTANT_FOR_ACCESSIBILITY_NO);
            getChildAt(0).setImportantForAccessibility(editing?IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            setOnClickListener(editing?v->setActive(this):null);
            setClickable(editing);highlight();
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e){return editing || super.onInterceptTouchEvent(e);}
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!editing)return super.onTouchEvent(e);
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    setActive(this);touchX=e.getRawX();touchY=e.getRawY();downX=drawX;downY=drawY;
                    getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:
                    int x=FlexPositions.clamp(downX+Math.round(e.getRawX()-touchX),tiles.getWidth()-drawW);
                    int y=FlexPositions.clamp(downY+Math.round(e.getRawY()-touchY),tiles.getHeight()-drawH);
                    tiles.place(this,x,y,drawW,drawH);
                    return true;
                case MotionEvent.ACTION_UP:
                    performClick();persist();getParent().requestDisallowInterceptTouchEvent(false);return true;
                case MotionEvent.ACTION_CANCEL:
                    persist();getParent().requestDisallowInterceptTouchEvent(false);return true;
                default:return true;
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
    private final class Dock extends ViewGroup {
        Dock(Context c){super(c);setClipChildren(true);}
        boolean place(Tile t,int x,int y,int w,int h){
            if(x<0||y<0||x+w>getWidth()||y+h>getHeight())return false;
            for(int i=0;i<getChildCount();i++){
                Tile other=(Tile)getChildAt(i);if(other==t)continue;
                if(FlexPositions.overlap(x,y,w,h,other.drawX,other.drawY,other.drawW,other.drawH))return false;
            }
            if(w!=t.drawW||h!=t.drawH)t.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
            t.drawX=x;t.drawY=y;t.drawW=w;t.drawH=h;t.layout(x,y,x+w,y+h);
            return true;
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=MeasureSpec.getSize(widthSpec);
            int usable=Math.max(1,width);
            boolean narrow=usable<dp(376),single=usable<dp(210);
            int minH=dp(single?434:narrow?312:186);
            int height=MeasureSpec.getMode(heightSpec)==MeasureSpec.UNSPECIFIED ? minH : Math.max(minH,MeasureSpec.getSize(heightSpec));
            setMeasuredDimension(width,height);
            boolean good=true;
            for(int i=0;i<getChildCount();i++){
                Tile t=(Tile)getChildAt(i);
                defaults(t,usable,narrow,single);
                int w=Math.max(dp(t.minW),dp(t.wDp)), h=Math.max(dp(t.minH),dp(t.hDp));
                if(t.xNorm>=0 && t.yNorm>=0 && w<=width && h<=height){
                    t.drawW=w;t.drawH=h;
                    t.drawX=FlexPositions.position(t.xNorm,width-w);t.drawY=FlexPositions.position(t.yNorm,height-h);
                }
                for(int j=0;j<i;j++){
                    Tile o=(Tile)getChildAt(j);
                    if(FlexPositions.overlap(t.drawX,t.drawY,t.drawW,t.drawH,o.drawX,o.drawY,o.drawW,o.drawH))good=false;
                }
            }
            for(int i=0;i<getChildCount();i++){
                Tile t=(Tile)getChildAt(i);
                if(!good)defaults(t,usable,narrow,single);
                t.measure(MeasureSpec.makeMeasureSpec(t.drawW,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(t.drawH,MeasureSpec.EXACTLY));
            }
        }
        private void defaults(Tile t,int w,boolean narrow,boolean single){
            t.drawW=Math.min(dp(t.defaultW),w);t.drawH=dp(t.defaultH);
            int gap=dp(6),padSize=Math.min(dp(168),w);
            if(t.slot==4){
                t.drawW=t.drawH=padSize;
                t.drawX=narrow?Math.max(0,(w-padSize)/2):w-padSize-gap;t.drawY=gap;
            }else{
                int columns=single?1:2;
                int start=narrow?Math.max(0,(w-dp(single?96:198))/2):gap;
                t.drawX=start+(t.slot%columns)*dp(102);
                t.drawY=(narrow?padSize+gap*2:gap)+(t.slot/columns)*dp(62);
                t.drawW=Math.max(1,Math.min(t.drawW,w-t.drawX));
            }
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            for(int i=0;i<getChildCount();i++){
                Tile v=(Tile)getChildAt(i);
                v.layout(v.drawX,v.drawY,v.drawX+v.drawW,v.drawY+v.drawH);
            }
        }
    }
}
