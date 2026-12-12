package app.evadocs.android;

import android.app.Activity;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.content.UriPermission;
import android.text.TextUtils;
import android.content.res.Configuration;
import androidx.window.layout.DisplayFeature;
import androidx.window.layout.FoldingFeature;
import androidx.window.layout.WindowInfoTracker;
import androidx.window.layout.WindowLayoutInfo;
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter;
import android.content.ClipData;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.graphics.pdf.PdfRenderer;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import java.util.IdentityHashMap;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final int BG=0xff171421, PAPER=0xff201b2d, INK=0xfff6effc, MUTED=0xffc8bcd5, LILAC=0xff352c48,
        PURPLE=0xffd3baff, ACCENT_INK=0xff231637;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    volatile int generation;
    volatile boolean dead;
    File staged;
    PdfRenderer renderer;
    Uri selected;
    String selectedMime;
    String name="", kind="", plain, current="home";
    Typeface regular,bold,medium;
    int page,count,savedPage;
    float zoom=1f;
    WindowInfoTrackerCallbackAdapter windowTracker;
    final androidx.core.util.Consumer<WindowLayoutInfo> foldListener = this::updateFold;
    boolean foldAttached, manualFlex, showingFlex, showingWide;
    Rect autoHinge;
    FrameLayout flexDock;
    ScrollView readerScroll;
    LocalBrowser embeddedBrowser;
    View embeddedPanel;
    float nextScroll = 0f;
    final List<TextPart> textParts=new ArrayList<>();
    List<DocImage> docImages=java.util.Collections.emptyList();
    Bitmap standalone;
    MarkdownPreview.Result markdown;
    ComicsArchive comics;
    private int comicRequest;
    int pdfFit=PdfGeometry.FIT_WIDTH;
    boolean pdfFullscreen;
    static final class DocImage {
        final int offset; final Bitmap bitmap;
        DocImage(int offset,Bitmap bitmap){this.offset=offset;this.bitmap=bitmap;}
    }
    static final class TextPart {
        final TextView view;final int first,last;final CharSequence display;
        TextPart(TextView v,int start,int end,CharSequence display){view=v;first=start;last=end;this.display=display;}
    }
    String searchTerm = "";
    int searchCursor;
    LinearLayout root,body,bar;
    TextView status,helper;
    EasterEgg easterEgg;
    android.content.SharedPreferences easterPrefs;
    boolean helperShown;
    RecentDocuments recent;
    private final ExitBackGate exitBackGate=new ExitBackGate();
    private Toast exitBackHint;
    private Runnable unregisterBack=()->{};
    static final String[] QUIPS={
     "Ня~ Скрепочка на месте. Бумаги уже нет, зато документы всё равно держу.",
     "На этом тапе я официально признала тебя коллекционером пасхалок.",
     "Да, я читаю PDF. Нет, я не знаю, почему отчёт занял сто страниц.",
     "Выловила потерянную строку. Она пряталась между двумя абзацами.",
     "Котики считают, что вся документация должна допускать лежание сверху.",
     "Мой любимый формат? Тот, который открывается без интернета.",
     "Если документ не влез в одну страницу, это не значит, что нужен скролл на семь километров.",
     "Тут мог быть мой диплом инженера, но я показала тебе котоушки.",
     "Абзац закончился. Приключение продолжается.",
     "Формулу в таблице не пересчитываю. Она и так достаточно загадочная.",
     "Слышишь? Это тишина. Просмотрщик ничего не отправляет в сеть.",
     "Принесла скрепку. Котика пришлось оставить рядом с клавиатурой.",
     "Ева на связи. Даже в самолётном режиме!",
     "Твоя точка с запятой под охраной. Почти.",
     "Когда вижу оглавление, мне уже чуть спокойнее.",
     "Прокрутка прокруткой, а потянуться тоже полезно.",
     "Чиби-инженер не маленькая. Она просто компактная.",
     "На последней странице тоже бывает самое интересное.",
     "Хех, я ждала, дотапаешься ли ты досюда.",
     "Если шрифт Ubuntu узнаётся с первого взгляда, я довольна.",
     "Серьёзные документы любят небольшие несерьёзные паузы.",
     "Время чая измеряется в открытых страницах.",
     "Одна скрепка, много файлов. Мне нравится эта арифметика.",
     "Кажется, мы дочитали сборник реплик. Можем начать ещё раз. Ня~"
    };
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        easterPrefs=getSharedPreferences("eva_easter_egg",MODE_PRIVATE);
        easterEgg=new EasterEgg(QUIPS.length,new java.util.Random(),easterPrefs.getString("bag_v1",""));
        regular=getResources().getFont(R.font.ubuntu_regular);
        medium=getResources().getFont(R.font.ubuntu_medium);
        bold=getResources().getFont(R.font.ubuntu_bold);
        manualFlex=getSharedPreferences("reader_layout",MODE_PRIVATE).getBoolean("manualFlex",false);
        recent=new RecentDocuments(getSharedPreferences("recent_documents",MODE_PRIVATE));
        home(null);
        unregisterBack=BackGesture.install(getWindow(),this::handleSystemBack);
        if(b!=null && b.getParcelable("selected")!=null){
            savedPage=Math.max(0,b.getInt("page"));zoom=b.getFloat("zoom",1f);nextScroll=b.getFloat("scroll",0f);pdfFit=b.getInt("pdfFit",PdfGeometry.FIT_WIDTH);pdfFullscreen=b.getBoolean("pdfFullscreen");
            open((Uri)b.getParcelable("selected"),false,b.getString("selectedMime"));
        } else accept(getIntent());
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);accept(i);}
    private static final int PICK_DOCUMENT=701;
    private void accept(Intent i){
        Uri uri=i==null?null:i.getData();
        if(i!=null&&Intent.ACTION_VIEW.equals(i.getAction())&& uri!=null&&"content".equals(uri.getScheme()))
            open(uri,true,i.getType(),i.getFlags());
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK_DOCUMENT&&result==RESULT_OK&&data!=null&&data.getData()!=null
                &&"content".equals(data.getData().getScheme()))
            open(data.getData(),true,data.getType(),data.getFlags());
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        if(selected!=null){b.putParcelable("selected",selected);b.putString("selectedMime",selectedMime);b.putInt("page",page);b.putFloat("zoom",zoom);b.putFloat("scroll",readScroll());b.putInt("pdfFit",pdfFit);b.putBoolean("pdfFullscreen",pdfFullscreen);}
    }
    @Override protected void onStart(){
        super.onStart();
        try{
            if(windowTracker==null)windowTracker=new WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(this));
            windowTracker.addWindowLayoutInfoListener(this,this::runOnUiThread,foldListener);
            foldAttached=true;
        }catch(RuntimeException|LinkageError ignored){}
    }
    @Override protected void onPause(){
        resetExitBack();
        super.onPause();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused)resetExitBack();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN)resetExitBack();
        return super.dispatchTouchEvent(event);
    }
    @Override protected void onStop(){
        if(foldAttached){windowTracker.removeWindowLayoutInfoListener(foldListener);foldAttached=false;}
        super.onStop();
    }
    @Override protected void onResume(){
        super.onResume();
        if(embeddedBrowser!=null)embeddedBrowser.refreshAccess();
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(current.equals("reader"))reflowReader();
        else if(current.equals("home"))home(null);
        else if(current.equals("about"))about();
    }
    private void updateFold(WindowLayoutInfo info){
        Rect hinge=null;
        for(DisplayFeature feature:info.getDisplayFeatures()){
            if(feature instanceof FoldingFeature){
                FoldingFeature f=(FoldingFeature)feature;
                if(f.getOrientation()==FoldingFeature.Orientation.HORIZONTAL &&
                    f.getState()==FoldingFeature.State.HALF_OPENED){hinge=new Rect(f.getBounds());break;}
            }
        }
        if(java.util.Objects.equals(autoHinge,hinge))return;
        autoHinge=hinge;
        if(current.equals("reader"))reflowReader();
    }
    private boolean useFlex(){
        return manualFlex || autoHinge!=null;
    }
    private boolean useWide(){
        Configuration c=getResources().getConfiguration();
        return c.screenWidthDp>=560 && (c.screenWidthDp>=c.screenHeightDp*.79f || c.screenWidthDp>=720);
    }
    private void toggleFlex(){
        manualFlex=!manualFlex;
        getSharedPreferences("reader_layout",MODE_PRIVATE).edit().putBoolean("manualFlex",manualFlex).apply();
        if(current.equals("reader")) reflowReader(); else home(null);
    }
    private float readScroll(){
        if(readerScroll==null || readerScroll.getChildCount()==0)return nextScroll;
        int max=readerScroll.getChildAt(0).getHeight()-readerScroll.getHeight();
        return max>0 ? Math.max(0f,Math.min(1f,(float)readerScroll.getScrollY()/max)) : nextScroll;
    }
    private void restoreScroll(ScrollView v){
        final float target=nextScroll;
        v.post(()->{
            if(v!=readerScroll||v.getChildCount()==0)return;
            v.scrollTo(0,Math.round(Math.max(0,v.getChildAt(0).getHeight()-v.getHeight())*target));
            nextScroll=0f;
        });
    }
    private void reflowReader(){nextScroll=readScroll();reader();}
    private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private GradientDrawable box(int color,int rounding){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(rounding));return d;}
    private TextView text(String value,int size,int color,Typeface face){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setTypeface(face);
        return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void gap(LinearLayout l,int d){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(d)));}
    private TextView button(String label,boolean accent,Runnable action){
        TextView t=text(label,14,accent?ACCENT_INK:INK,medium);
        t.setGravity(Gravity.CENTER);t.setMinHeight(dp(52));t.setMinWidth(dp(52));t.setPadding(dp(10),dp(6),dp(10),dp(6));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35e7cbff), box(accent?PURPLE:LILAC,15),null));t.setOnClickListener(v->action.run());t.setFocusable(true);
        return t;
    }
    private void inRow(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(dp(4),0,dp(4),0);r.addView(v,p);}
    private void shell(String subtitle){
        resetExitBack();helperShown=false;
        root=column();root.setBackgroundColor(BG);
        boolean immersive=current.equals("reader")&&kind.equals("pdf")&&pdfFullscreen;
        readerScroll=null;textParts.clear();flexDock=null;
        root.setPadding(immersive?0:dp(12),immersive?0:dp(12),immersive?0:dp(12),immersive?0:dp(12));
        setContentView(root);
        systemBars(immersive);
        if(immersive){
            showingFlex=false;showingWide=false;
            body=column();
            boolean upperOnly=useFlex();
            LinearLayout active=root;
            LinearLayout.LayoutParams bodySize=new LinearLayout.LayoutParams(-1,0,upperOnly?0:1);
            root.addView(body,bodySize);
            if(upperOnly)root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                if(root!=active)return;
                int[] where=new int[2];v.getLocationInWindow(where);
                int h=Math.max(dp(60),Math.min(v.getHeight(),autoHinge==null?v.getHeight()/2:autoHinge.top-where[1]));
                if(bodySize.height!=h){bodySize.height=h;body.requestLayout();}
            });
            return;
        }
        LinearLayout head=row();
        LinearLayout header=column();header.addView(text("EvaDocs",26,INK,bold));
        header.addView(text(subtitle,13,MUTED,regular));head.addView(header,new LinearLayout.LayoutParams(0,-2,1));
        if(!current.equals("about")){
            EvaAvatar avatar=new EvaAvatar(this);
            avatar.setContentDescription("Ева: следующая подсказка");avatar.setFocusable(true);
            avatar.setOnClickListener(v->showNextTip());
            avatar.setForeground(new RippleDrawable(ColorStateList.valueOf(0x45ffffff),null,box(INK,18)));
            LinearLayout.LayoutParams avatarSize=new LinearLayout.LayoutParams(dp(54),dp(54));
            avatarSize.setMarginStart(dp(4));head.addView(avatar,avatarSize);
        }
        if(current.equals("home")||current.equals("reader")||current.equals("about")){
            boolean about=current.equals("about");
            TextView menu=button(about?"‹":"⋮",false,()->{});
            menu.setTextSize(about?26:22);
            menu.setMinHeight(dp(48));menu.setMinWidth(dp(48));
            menu.setContentDescription(about?"Назад":"Меню EvaDocs");
            menu.setOnClickListener(v->{if(about)leaveAbout();else mainMenu(menu);});
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(48),dp(48));
            size.setMarginStart(dp(5));head.addView(menu,1,size);
        }
        root.addView(head,new LinearLayout.LayoutParams(-1,-2));
        helper=text("",14,PURPLE,medium);helper.setPadding(dp(12),dp(8),dp(12),dp(8));helper.setBackground(box(LILAC,14));
        root.addView(helper,new LinearLayout.LayoutParams(-1,-2));helper.setVisibility(View.GONE);
        helper.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);helper.setOnClickListener(v->hideTip());
        gap(root,10);
        showingFlex=current.equals("reader") && useFlex();
        showingWide=!showingFlex && current.equals("reader") && useWide();
        body=column();
        if(showingWide){
            LinearLayout split=row();
            split.setGravity(Gravity.TOP);
            root.addView(split,new LinearLayout.LayoutParams(-1,0,1));
            if(embeddedBrowser==null){
                embeddedBrowser=LocalBrowser.embedded(this,file->open(Uri.fromFile(file),true));
                embeddedPanel=embeddedBrowser.embeddedView();
            }
            if(embeddedPanel.getParent() instanceof ViewGroup)
                ((ViewGroup)embeddedPanel.getParent()).removeView(embeddedPanel);
            int sideWidth=Math.max(220,Math.min(320,Math.round(getResources().getConfiguration().screenWidthDp*.34f)));
            LinearLayout.LayoutParams side=new LinearLayout.LayoutParams(dp(sideWidth),-1);
            side.setMarginEnd(dp(12));split.addView(embeddedPanel,side);
            split.addView(body,new LinearLayout.LayoutParams(0,-1,1));
        }else root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        bar=null;
        if(!current.equals("reader")||(!kind.equals("pdf")&&!showingFlex))return;
        gap(root,8);
        bar=row();bar.setGravity(Gravity.CENTER);
        HorizontalScrollView strip=new HorizontalScrollView(this);
        strip.setFillViewport(true);strip.setHorizontalScrollBarEnabled(false);strip.addView(bar);
        root.addView(strip,new LinearLayout.LayoutParams(-1,-2));
        if(showingFlex){
            strip.setVisibility(View.GONE);
            flexDock=new FrameLayout(this);
            flexDock.setBackground(box(PAPER,18));
            int h=Math.max(dp(150),dp(getResources().getConfiguration().screenHeightDp*.48f));
            root.addView(flexDock,new LinearLayout.LayoutParams(-1,h));
            LinearLayout activeRoot=root; FrameLayout activeDock=flexDock;
            activeRoot.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                if(root!=activeRoot)return;
                int[] where=new int[2];v.getLocationInWindow(where);
                int foldBottom=autoHinge!=null?autoHinge.bottom-where[1]:v.getHeight()/2;
                int available=v.getHeight()-foldBottom-v.getPaddingBottom()-dp(2);
                int target=Math.max(dp(96),Math.min(v.getHeight()-dp(112),available));
                if(activeDock.getLayoutParams().height!=target){
                    activeDock.getLayoutParams().height=target;activeDock.requestLayout();
                }
            });
        }
    }
    private void systemBars(boolean hidden){
        WindowInsetsControllerCompat controller=WindowCompat.getInsetsController(getWindow(),root);
        if(hidden){
            controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsetsCompat.Type.systemBars());
        }else controller.show(WindowInsetsCompat.Type.systemBars());
    }
    private int tipIndex;
    private static final String[] HOME_TIPS={
        "Нажми «＋ Открыть файл», чтобы выбрать документ.",
        "К недавнему документу можно вернуться из истории.",
        "Из файлового менеджера выбери «Открыть с помощью → EvaDocs».",
        "В меню ⋮ есть выбор через Android и режим Flex."
    };
    private static final String[] PDF_TIPS={
        "Листай PDF свайпом влево или вправо.",
        "«Вся страница» показывает лист целиком.",
        "В полноэкранном режиме системный жест «Назад» возвращает кнопки."
    };
    private static final String[] READER_TIPS={
        "Удерживай текст, чтобы выделить и скопировать его.",
        "Нажми на картинку в Word, чтобы открыть её. Масштаб меняется щипком.",
        "«Назад» возвращает к истории, не закрывая приложение."
    };
    private void showNextTip(){
        resetExitBack();
        String[] tips=!current.equals("reader")?HOME_TIPS:
            kind.equals("pdf")?PDF_TIPS:kind.equals("raster")?
            new String[]{"Нажми на картинку, чтобы открыть её отдельно.",
                "В отдельном просмотре масштаб меняется щипком."}:READER_TIPS;
        helper.setText(tips[Math.floorMod(tipIndex++,tips.length)]);
        helperShown=true;helper.setVisibility(View.VISIBLE);
        final TextView currentHelper=helper;
        final int tipSerial=tipIndex;
        helper.postDelayed(()->{
            if(currentHelper==helper&&tipSerial==tipIndex&&helperShown)hideTip();
        },9000);
    }
    private void hideTip(){
        helperShown=false;
        if(helper!=null)helper.setVisibility(View.GONE);
    }
    private void mainMenu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor,Gravity.END);
        if(current.equals("reader"))menu.getMenu().add(0,1,0,"Открыть файл");
        menu.getMenu().add(0,2,1,"Выбрать через Android");
        menu.getMenu().add(0,3,2,manualFlex?"Выключить Flex":"Включить Flex");
        if(current.equals("home")&&!recent.entries().isEmpty())
            menu.getMenu().add(0,4,3,"Очистить историю");
        menu.getMenu().add(0,5,4,"О приложении");
        menu.setOnMenuItemClickListener(item->{
            switch(item.getItemId()){
                case 1: pick();return true;
                case 2: pickDocument();return true;
                case 3: toggleFlex();return true;
                case 4:
                    new android.app.AlertDialog.Builder(this).setTitle("Очистить историю?")
                        .setMessage("Сами файлы останутся на месте.")
                        .setNegativeButton("Отмена",null).setPositiveButton("Очистить",(d,w)->{
                            for(RecentDocuments.Entry entry:recent.entries())forgetGrant(entry.uri);
                            recent.clear();home(null);
                        }).show();
                    return true;
                case 5: about();return true;
                default:return false;
            }
        });
        menu.show();
    }
    private void home(String error){
        current="home";shell("Документы офлайн");
        FrameLayout stage=new FrameLayout(this);
        body.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        int width=useWide()?dp(Math.min(560,getResources().getConfiguration().screenWidthDp-24)):-1;
        LinearLayout hero=column();hero.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView open=button("+  Открыть файл",true,this::pick);
        open.setTextSize(19);open.setMinHeight(dp(58));open.setPadding(dp(24),dp(8),dp(24),dp(8));
        hero.addView(open,new LinearLayout.LayoutParams(-2,-2));
        gap(hero,5);
        TextView formats=text("PDF · Word · Excel · Текст · Картинки",13,MUTED,regular);
        formats.setGravity(Gravity.CENTER);hero.addView(formats,new LinearLayout.LayoutParams(-1,-2));
        stage.addView(hero,new FrameLayout.LayoutParams(width,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));

        List<RecentDocuments.Entry> entries=recent.entries();
        HistoryPanel panel=new HistoryPanel(this);panel.setBackground(box(PAPER,22));panel.setClipToOutline(true);
        stage.addView(panel,new FrameLayout.LayoutParams(width,0,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        LinearLayout history=column();history.setPadding(dp(12),0,dp(12),dp(8));
        panel.addView(history,new FrameLayout.LayoutParams(-1,-1));
        TextView heading=button("Недавние документы",false,()->{});
        heading.setBackground(new RippleDrawable(ColorStateList.valueOf(0x36f6effc),null,box(INK,18)));
        heading.setMinHeight(0);heading.setTextSize(16);heading.setPadding(dp(4),0,dp(4),0);
        if(android.os.Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        history.addView(heading,new LinearLayout.LayoutParams(-1,dp(52)));

        androidx.core.widget.NestedScrollView list=new androidx.core.widget.NestedScrollView(this);
        LinearLayout items=column();
        list.addView(items,new FrameLayout.LayoutParams(-1,-2));
        history.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        if(error!=null){
            TextView msg=text(error,15,PURPLE,medium);
            msg.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            msg.setPadding(dp(10),dp(5),dp(10),dp(5));msg.setBackground(box(LILAC,12));
            items.addView(msg,new LinearLayout.LayoutParams(-1,-2));gap(items,6);
        }
        if(entries.isEmpty()){
            TextView empty=text("Здесь появятся открытые файлы.",14,MUTED,regular);
            empty.setGravity(Gravity.CENTER_VERTICAL);
            items.addView(empty,new LinearLayout.LayoutParams(-1,dp(48)));
        }
        for(RecentDocuments.Entry entry:entries){
            TextView item=button(entry.name,false,()->open(entry.uri,true,entry.mime));
            item.setMaxLines(2);item.setEllipsize(TextUtils.TruncateAt.END);
            item.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);item.setPadding(dp(12),dp(5),dp(12),dp(5));
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=dp(6);
            items.addView(item,params);
        }
        panel.bindHandle(heading,()->{
            boolean toggle=panel.canExpand();
            String label=toggle?(panel.isExpanded()?"Недавние документы  ⌄":"Недавние документы  ⌃")
                :"Недавние документы";
            if(!label.contentEquals(heading.getText()))heading.setText(label);
            heading.setContentDescription(!toggle?"Недавние документы":panel.isExpanded()
                ?"Свернуть список недавних документов":"Развернуть список недавних документов");
            heading.setClickable(toggle);heading.setFocusable(toggle);
        });
        Runnable size=()->{
            int h=stage.getHeight(),w=stage.getWidth()-history.getPaddingStart()-history.getPaddingEnd();
            if(width>0)w=Math.min(w,width-history.getPaddingStart()-history.getPaddingEnd());
            if(h<=0||w<=0)return;
            items.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
            int full=dp(60)+items.getMeasuredHeight();
            int max=HistoryPanel.limit(h,hero.getMeasuredHeight()+dp(8),full);
            int peek=Math.min(max,Math.max(dp(error!=null?200:170),Math.round(h*.51f)));
            FrameLayout.LayoutParams layout=(FrameLayout.LayoutParams)panel.getLayoutParams();
            boolean docked=peek<max;
            int gravity=(docked?Gravity.BOTTOM:Gravity.TOP)|Gravity.CENTER_HORIZONTAL;
            int margin=docked?0:hero.getMeasuredHeight()+dp(8);
            if(layout.gravity!=gravity||layout.topMargin!=margin){
                layout.gravity=gravity;layout.topMargin=margin;panel.requestLayout();
            }
            panel.setBounds(peek,max);
        };
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->size.run());
        stage.post(size);
    }
    private void pickDocument(){
        resetExitBack();
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(intent,PICK_DOCUMENT);}
        catch(ActivityNotFoundException unavailable){pick();}
    }
    private void leaveAbout(){
        if(selected!=null&&!kind.isEmpty())reader();else home(null);
    }
    private void rememberDocument(Uri uri,String label,String mime,int flags){
        if("content".equals(uri.getScheme())
                && (flags&Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)!=0
                && (flags&Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0){
            try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(RuntimeException ignored){}
        }
        for(RecentDocuments.Entry evicted:recent.record(uri,label,mime))forgetGrant(evicted.uri);
    }
    private void forgetGrant(Uri uri){
        if(!"content".equals(uri.getScheme()))return;
        try{
            for(UriPermission grant:getContentResolver().getPersistedUriPermissions())
                if(grant.isReadPermission()&&uri.equals(grant.getUri())){
                    getContentResolver().releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);return;
                }
        }catch(RuntimeException ignored){}
    }
    private void pick(){
        resetExitBack();
        LocalBrowser.show(this, file -> open(Uri.fromFile(file),true));
    }
    private String label(Uri uri){
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getString(0);
        }catch(RuntimeException ignored){}
        return null;
    }
    private String providerMime(Uri uri){
        try{return getContentResolver().getType(uri);}catch(RuntimeException ignored){return null;}
    }
    private void open(Uri uri,boolean reset){open(uri,reset,null);}
    private void open(Uri uri,boolean reset,String intentMime){open(uri,reset,intentMime,0);}
    private void open(Uri uri,boolean reset,String intentMime,int grantFlags){
        selectedMime=intentMime;
        selected=uri;plain=null;markdown=null;docImages=java.util.Collections.emptyList();standalone=null;name="Документ";kind="";
        if(reset){zoom=1f;savedPage=0;nextScroll=0f;searchTerm="";searchCursor=0;pdfFit=PdfGeometry.FIT_WIDTH;pdfFullscreen=false;}
        int token=++generation;
        current="loading";shell("Открываю…");
        body.addView(text("Читаю файл…",17,MUTED,medium));
        worker.execute(()->{
            closeFile();
            if(dead||generation!=token)return;
            try{
                boolean local="file".equals(uri.getScheme());
                File file=local && uri.getPath()!=null ? new File(uri.getPath()) : null;
                if(local && (file==null || !LocalBrowser.isAllowedFile(this,file)))
                    throw new IOException("Не удалось открыть файл. Проверь доступ к папке и выбери его снова.");
                String display=local ? file.getName() : label(uri);
                String segment=local ? null : uri.getLastPathSegment();
                String l=display!=null&&!display.trim().isEmpty() ? display : (segment!=null&&!segment.trim().isEmpty()?segment:name);
                String k=DocumentFormat.detect(display,segment,intentMime,local ? null : providerMime(uri));
                if(k.equals("legacy"))throw new IOException("Старый .doc или .xls не поддерживается. Нужен .docx или .xlsx.");
                if(k.isEmpty())throw new IOException("Поддерживаются PDF, DOCX, XLSX, TXT и Markdown.");
                String data=null; MarkdownPreview.Result rendered=null; int pages=0; Bitmap image=null; List<DocImage> pictures=java.util.Collections.emptyList();
                long pixelLimit=Math.min(9_000_000L,Math.max(1_000_000L,Runtime.getRuntime().maxMemory()/32));
                try(InputStream in=local ? new FileInputStream(file) : getContentResolver().openInputStream(uri)){
                    if(in==null)throw new IOException("Хранилище не выдало файл.");
                    if(k.equals("text"))data=Office.decode(Office.bounded(in,Office.TEXT_MAX));
                    else if(k.equals("markdown")){
                        try{rendered=MarkdownPreview.parse(Office.decode(Office.bounded(in,Office.TEXT_MAX)));}
                        catch(IllegalArgumentException e){throw new IOException(e.getMessage(),e);}
                        data=rendered.text;
                    }else if(k.equals("csv"))data=CsvPreview.render(Office.decode(Office.bounded(in,Office.TEXT_MAX)));
                    else if(k.equals("fb2"))data=BookPreview.fb2(in);
                    else if(k.equals("raster")){
                        byte[] bytes=Office.bounded(in,WordDocument.MAX_IMAGE);
                        image=decodeRaster(bytes,pixelLimit);
                        if(image==null)throw new IOException("Не удалось открыть изображение: формат, размер или повреждение файла.");
                    }else {
                        staged=File.createTempFile("evadocs-",".cache",getCacheDir());
                        try(OutputStream out=new FileOutputStream(staged)){
                            byte[] b=new byte[65536];long len=0;int n;
                            while((n=in.read(b))>=0){
                                if(dead||generation!=token)throw new InterruptedIOException();
                                len+=n;if(len>150L*1024*1024)throw new IOException("Максимальный размер этого файла: 150 МиБ.");
                                out.write(b,0,n);
                            }
                        }
                        if(k.equals("pdf")){
                            ParcelFileDescriptor fd=ParcelFileDescriptor.open(staged,ParcelFileDescriptor.MODE_READ_ONLY);
                            try{renderer=new PdfRenderer(fd);}catch(Exception e){try{fd.close();}catch(Exception ignored){}throw new IOException("PDF повреждён или защищён паролем.",e);}
                            pages=renderer.getPageCount();if(pages<1)throw new IOException("В PDF нет страниц.");
                        }else if(k.equals("cbz")||k.equals("cbr")){
                            comics=ComicsArchive.open(staged,k);
                            pages=comics.count();
                        }else if(k.equals("epub")){
                            data=BookPreview.epub(staged);
                            staged.delete();staged=null;
                        }else{
                            if(k.equals("docx")){
                                WordDocument document=WordDocument.read(staged,true);
                                data=document.text;
                                pictures=new ArrayList<>();
                                IdentityHashMap<byte[],Bitmap> cache=new IdentityHashMap<>();
                                long pixels=0;
                                for(WordDocument.Picture part:document.pictures){
                                    if(dead||generation!=token)throw new InterruptedIOException();
                                    Bitmap pic=null;
                                    if(part.data!=null){
                                        if(cache.containsKey(part.data))pic=cache.get(part.data);
                                        else {
                                            pic=decodeRaster(part.data,pixelLimit-pixels);
                                            if(pic!=null)pixels+=(long)pic.getWidth()*pic.getHeight();
                                            cache.put(part.data,pic);
                                        }
                                    }
                                    pictures.add(new DocImage(part.offset,pic));
                                }
                            }else data=Office.xlsx(staged);
                            staged.delete();staged=null;
                        }
                    }
                }
                final String d=data;final MarkdownPreview.Result preview=rendered;final int pc=pages;final Bitmap openedImage=image;final List<DocImage> openedPictures=pictures;
                deliver(token,()->{
                    name=l;kind=k;plain=d;markdown=preview;standalone=openedImage;docImages=openedPictures;count=pc;page=Math.max(0,Math.min(savedPage,count-1));
                    if(reset)rememberDocument(uri,l,intentMime,grantFlags);
                    reader();
                });
            }catch(Exception e){
                closeFile();
                if(e instanceof InterruptedIOException)return;
                String message=e instanceof SecurityException?"Нет доступа к этому файлу. Открой его заново из приложения-источника.":e instanceof IOException?e.getMessage():"Документ повреждён, слишком сложен или не поддерживается.";
                deliver(token,()->{selected=null;home(message);});
            }
        });
    }
    private void deliver(int token,Runnable r){runOnUiThread(()->{if(!dead&&generation==token)r.run();});}
    private void closeFile(){
        if(comics!=null){try{comics.close();}catch(Exception ignored){}comics=null;}
        if(renderer!=null){try{renderer.close();}catch(Exception ignored){}renderer=null;}
        if(staged!=null){staged.delete();staged=null;}
    }
    private static Bitmap decodeRaster(byte[] data,long pixels){
        if(pixels<1 || !WordDocument.raster(data))return null;
        try{
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(data,0,data.length,options);
            if(options.outWidth<1||options.outHeight<1||options.outWidth>12000||options.outHeight>12000||
                (long)options.outWidth*options.outHeight>pixels)return null;
            options.inJustDecodeBounds=false;
            options.inPreferredConfig=Bitmap.Config.ARGB_8888;
            options.inScaled=false;
            return BitmapFactory.decodeByteArray(data,0,data.length,options);
        }catch(RuntimeException|OutOfMemoryError ignored){return null;}
    }
    private void addTextPart(LinearLayout parent,int start,int end){
        if(plain==null||start>=end)return;
        boolean grid=kind.equals("csv");
        String value=plain.substring(start,end);
        if(!grid)value=value.replace('\u00a0',' ').replace('\u202f',' ').replace('\u2007',' ');
        android.text.SpannableString style=new android.text.SpannableString(value);
        if(markdown!=null)for(MarkdownPreview.Mark m:markdown.marks){
            int a=Math.max(start,m.start)-start, b=Math.min(end,m.end)-start;
            if(a<0||b<=a)continue;
            switch(m.kind){
                case BOLD: case HEADING:
                    style.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),a,b,33);break;
                case ITALIC:style.setSpan(new android.text.style.StyleSpan(Typeface.ITALIC),a,b,33);break;
                case STRIKE:style.setSpan(new android.text.style.StrikethroughSpan(),a,b,33);break;
                case CODE:
                    style.setSpan(new android.text.style.TypefaceSpan("monospace"),a,b,33);
                    style.setSpan(new android.text.style.BackgroundColorSpan(LILAC),a,b,33);break;
                case QUOTE:case LINK:
                    style.setSpan(new android.text.style.ForegroundColorSpan(PURPLE),a,b,33);break;
            }
            if(m.kind==MarkdownPreview.Kind.HEADING)style.setSpan(new android.text.style.RelativeSizeSpan(1.28f),a,b,33);
            if(m.kind==MarkdownPreview.Kind.LINK)style.setSpan(new android.text.style.UnderlineSpan(),a,b,33);
        }
        TextView t=text("",grid?14:16,INK,grid?Typeface.MONOSPACE:regular);
        t.setText(style,TextView.BufferType.SPANNABLE);
        t.setTextIsSelectable(true);t.setLineSpacing(dp(3),1);
        t.setSingleLine(false);
        t.setHorizontallyScrolling(grid);
        t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        if(android.os.Build.VERSION.SDK_INT>=33){
            t.setLineBreakStyle(android.graphics.text.LineBreakConfig.LINE_BREAK_STYLE_NORMAL);
            t.setLineBreakWordStyle(android.graphics.text.LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE);
        }
        if(grid){
            HorizontalScrollView h=new HorizontalScrollView(this);h.setFillViewport(true);
            h.addView(t,new FrameLayout.LayoutParams(-2,-2));
            parent.addView(h,new LinearLayout.LayoutParams(-1,-2));
        }else parent.addView(t,new LinearLayout.LayoutParams(-1,-2));
        textParts.add(new TextPart(t,start,end,style));
    }
    private void addPicture(LinearLayout content,Bitmap bitmap,String label){
        if(bitmap==null){
            TextView note=text("Вложенное изображение недоступно: формат, размер или внешняя ссылка.",14,MUTED,medium);
            note.setPadding(dp(10),dp(10),dp(10),dp(10));note.setBackground(box(LILAC,12));
            content.addView(note,new LinearLayout.LayoutParams(-1,-2));
        }else{
            RasterPreview picture=new RasterPreview(this,bitmap);
            picture.setContentDescription(label+". Нажми, чтобы открыть и увеличить.");
            picture.setFocusable(true);
            picture.setOnClickListener(v->pictureDialog(bitmap,label));
            content.addView(picture,new LinearLayout.LayoutParams(-1,-2));
        }
    }
    private void pictureDialog(Bitmap bitmap,String label){
        android.app.Dialog dialog=new android.app.Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout stage=column();stage.setBackgroundColor(BG);
        LinearLayout top=row();top.setPadding(dp(8),dp(6),dp(8),dp(6));top.setBackgroundColor(PAPER);
        TextView title=text(label+" · "+bitmap.getWidth()+" × "+bitmap.getHeight(),14,INK,medium);
        title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(dp(4),0,dp(6),0);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        PinchRasterView image=new PinchRasterView(this,bitmap);image.setContentDescription(label+". Масштаб щипком, перемещение пальцем.");
        TextView fit=button("Вписать",false,()->image.reset(false));fit.setPadding(dp(6),0,dp(6),0);
        fit.setContentDescription("Показать изображение целиком");
        inRow(top,fit);
        TextView actual=button("1:1",false,()->image.reset(true));actual.setPadding(dp(6),0,dp(6),0);
        actual.setContentDescription("Исходный размер изображения");
        inRow(top,actual);
        TextView close=button("×",false,dialog::dismiss);close.setTextSize(28);
        close.setContentDescription("Закрыть изображение");
        LinearLayout.LayoutParams closeSize=new LinearLayout.LayoutParams(dp(56),dp(56));closeSize.setMarginStart(dp(3));
        top.addView(close,closeSize);
        stage.addView(top,new LinearLayout.LayoutParams(-1,-2));
        stage.addView(image,new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(stage);dialog.show();
        Window window=dialog.getWindow();
        if(window!=null){
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
            window.setLayout(-1,-1);
        }
    }
    private void reader(){
        current="reader";pdfFrame=null;status=null;shell(name);
        if(kind.equals("cbz")||kind.equals("cbr")){comicReader();return;}
        if(kind.equals("pdf")&&pdfFullscreen){
            PdfTouchFrame display=new PdfTouchFrame(this,this::changePage);
            body.addView(display,new LinearLayout.LayoutParams(-1,0,1));
            watchPdf(display);
            return;
        }
        if(!kind.equals("pdf")){
            ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
            LinearLayout content=column();content.setPadding(dp(16),dp(12),dp(16),dp(18));content.setBackground(box(PAPER,20));
            String annotation=kind.equals("raster")?"Изображение • нажми, чтобы увеличить":kind.equals("docx")?"Текст и встроенные изображения Word; без точной вёрстки":kind.equals("xlsx")?"Значения ячеек без пересчёта формул":"Текст • UTF‑8";
            if(kind.equals("markdown"))annotation="Markdown · просмотр";
            else if(kind.equals("csv"))annotation="CSV · прокрутка по столбцам";
            else if(kind.equals("epub")||kind.equals("fb2"))annotation=kind.toUpperCase(Locale.ROOT)+" · текстовый просмотр";
            content.addView(text(annotation,13,MUTED,medium));gap(content,12);
            if(kind.equals("raster"))addPicture(content,standalone,name);
            else if(plain==null||plain.isEmpty())content.addView(text("Пустой документ",16,INK,regular));
            else if(docImages.isEmpty())addTextPart(content,0,plain.length());
            else {
                int at=0,number=1;
                for(DocImage pic:docImages){
                    if(pic.offset<at||pic.offset>=plain.length())continue;
                    addTextPart(content,at,pic.offset);
                    addPicture(content,pic.bitmap,"Изображение "+(number++));
                    at=pic.offset+1;
                    if(at<plain.length()&&plain.charAt(at)=='\n')at++;
                }
                addTextPart(content,at,plain.length());
            }
            scroll.addView(content);
            readerScroll=scroll;body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));restoreScroll(scroll);
            if(showingFlex)buildFlexControls();
            return;
        }
        status=text("",14,PURPLE,medium);
        status.setGravity(Gravity.CENTER);body.addView(status,new LinearLayout.LayoutParams(-1,-2));
        if(showingFlex)buildFlexControls();
        else pageControls();
        PdfTouchFrame display=new PdfTouchFrame(this,this::changePage);body.addView(display,new LinearLayout.LayoutParams(-1,0,1));
        watchPdf(display);
    }
    private void comicReader(){
        LinearLayout controls=row();
        addPdfButton(controls,"‹","Предыдущая страница",false,()->changeComic(-1));
        TextView index=text((page+1)+" / "+count,14,INK,medium);
        index.setGravity(Gravity.CENTER);controls.addView(index,new LinearLayout.LayoutParams(0,-2,1));
        addPdfButton(controls,"›","Следующая страница",false,()->changeComic(1));
        body.addView(controls,new LinearLayout.LayoutParams(-1,-2));
        FrameLayout viewport=new FrameLayout(this);
        body.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        TextView busy=text("Открываю страницу…",16,MUTED,regular);
        busy.setGravity(Gravity.CENTER);viewport.addView(busy,new FrameLayout.LayoutParams(-1,-1));
        int token=generation,request=++comicRequest,num=page;
        worker.execute(()->{
            if(dead||token!=generation||request!=comicRequest||comics==null)return;
            try{
                Bitmap image=decodeRaster(comics.page(num),Math.min(8_000_000L,Math.max(1_000_000L,Runtime.getRuntime().maxMemory()/32)));
                if(image==null)throw new IOException("Не удалось открыть страницу комикса.");
                runOnUiThread(()->{
                    if(dead||generation!=token||comicRequest!=request||!viewport.isAttachedToWindow()){image.recycle();return;}
                    PinchRasterView panel=new PinchRasterView(this,image);
                    panel.setContentDescription("Страница комикса "+(num+1));
                    viewport.removeAllViews();viewport.addView(panel,new FrameLayout.LayoutParams(-1,-1));
                });
            }catch(Exception e){deliver(token,()->{if(comicRequest==request)busy.setText("Не удалось открыть эту страницу. Можно перелистнуть.");});}
        });
    }
    private void changeComic(int delta){
        int target=page+delta;
        if(target<0||target>=count)return;
        page=target;reader();
    }
    private void addPdfButton(LinearLayout row,String label,String description,boolean active,Runnable action){
        TextView control=button(label,active,action);
        control.setPadding(dp(4),dp(4),dp(4),dp(4));
        control.setTextSize(label.length()<=2?22:14);
        control.setMaxLines(2);
        control.setContentDescription(description);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(56),1);
        size.setMargins(dp(3),dp(2),dp(3),dp(2));
        row.addView(control,size);
    }
    private LinearLayout pdfViewControls(){
        LinearLayout modes=row();
        addPdfButton(modes,"Страница","Вся страница",pdfFit==PdfGeometry.FIT_PAGE,()->fitPdf(PdfGeometry.FIT_PAGE));
        addPdfButton(modes,"Ширина","По ширине",pdfFit==PdfGeometry.FIT_WIDTH,()->fitPdf(PdfGeometry.FIT_WIDTH));
        addPdfButton(modes,"Полный экран","На весь экран",false,this::togglePdfFullscreen);
        addPdfButton(modes,"Ещё","Другие настройки PDF",false,this::pdfActions);
        return modes;
    }
    private void fitPdf(int mode){
        if(pdfFit==mode&&zoom==1f)return;
        pdfFit=mode;zoom=1f;nextScroll=0f;reader();
    }
    private void togglePdfFullscreen(){
        if(!current.equals("reader")||!kind.equals("pdf"))return;
        pdfFullscreen=!pdfFullscreen;
        reflowReader();
    }
    private void pdfActions(){
        String[] labels=showingFlex
            ?new String[]{"Вся страница","По ширине","На весь экран","Перейти к странице"}
            :new String[]{"Вся страница","По ширине","На весь экран","Перейти к странице",manualFlex?"Авто Flex":"Flex","О приложении"};
        new android.app.AlertDialog.Builder(this).setTitle("Вид PDF").setItems(labels,(dialog,choice)->{
            if(choice==0)fitPdf(PdfGeometry.FIT_PAGE);
            if(choice==1)fitPdf(PdfGeometry.FIT_WIDTH);
            if(choice==2)togglePdfFullscreen();
            if(choice==3)jumpPage();
            if(choice==4)toggleFlex();
            if(choice==5)about();
        }).setNegativeButton("Отмена",null).show();
    }
    private void pageControls(){
        bar.removeAllViews();
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setMinimumWidth(dp(240));
        bar.addView(pdfViewControls(),new LinearLayout.LayoutParams(-1,-2));
        LinearLayout primary=row();
        boolean narrow=getResources().getConfiguration().screenWidthDp<316;
        addPdfButton(primary,"‹","Предыдущая страница",false,()->changePage(-1));
        if(!narrow)addPdfButton(primary,"−","Уменьшить масштаб",false,()->changeZoom(-.25f));
        addPdfButton(primary,"Файлы","Открыть другой файл",true,this::pick);
        if(!narrow)addPdfButton(primary,"+","Увеличить масштаб",false,()->changeZoom(.25f));
        addPdfButton(primary,"›","Следующая страница",false,()->changePage(1));
        bar.addView(primary,new LinearLayout.LayoutParams(-1,-2));
        if(narrow){
            LinearLayout zoomControls=row();
            addPdfButton(zoomControls,"− Масштаб","Уменьшить масштаб",false,()->changeZoom(-.25f));
            addPdfButton(zoomControls,"+ Масштаб","Увеличить масштаб",false,()->changeZoom(.25f));
            bar.addView(zoomControls,new LinearLayout.LayoutParams(-1,-2));
        }
    }
    private void changePage(int d){changePage(d,false);}
    private void changePage(int d,boolean verticalGesture){
        if(!current.equals("reader")||!kind.equals("pdf"))return;
        int target=Math.max(0,Math.min(count-1,page+d));
        if(target==page)return;
        page=target;nextScroll=0f;pdfVerticalTurn=verticalGesture;
        if(pdfFrame!=null&&pdfFrame.getWidth()>0&&pdfFrame.getHeight()>0)showPdf(pdfFrame);
    }
    private void changeZoom(float d){float next=Math.max(.75f,Math.min(2.5f,zoom+d));if(next!=zoom){nextScroll=readScroll();zoom=next;reader();}}
    private volatile int pdfRequest;
    private PdfTouchFrame pdfFrame;
    private boolean pdfVerticalTurn;
    private void watchPdf(PdfTouchFrame display){
        pdfFrame=display;pdfVerticalTurn=false;
        final int[] dimensions={0,0};
        Runnable render=()->{
            if(!display.isAttachedToWindow()||!display.isShown())return;
            int w=display.getWidth(),h=display.getHeight();
            if(w<1||h<1||w==dimensions[0]&&h==dimensions[1])return;
            dimensions[0]=w;dimensions[1]=h;
            if(readerScroll!=null&&display.visibleIndex==page)nextScroll=readScroll();
            showPdf(display);
        };
        display.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->render.run());
        display.post(render);
    }
    private void showPdf(PdfTouchFrame frame){
        if(!current.equals("reader")||pdfFrame!=frame||!frame.isAttachedToWindow())return;
        final int token=generation, request=++pdfRequest, index=page;
        final int frameWidth=Math.max(1,frame.getWidth()),frameHeight=Math.max(1,frame.getHeight()),fit=pdfFit;
        final float factor=zoom;
        final boolean fullscreen=pdfFullscreen;
        final boolean verticalTurn=pdfVerticalTurn;
        final TextView busy;
        if(frame.visibleIndex<0){
            busy=text("Загружаю страницу…",15,MUTED,regular);busy.setGravity(Gravity.CENTER);
            if(fullscreen)busy.setOnClickListener(v->togglePdfFullscreen());
            frame.removeAllViews();frame.addView(busy,new FrameLayout.LayoutParams(-1,-1));
        } else busy=null;
        worker.execute(()->{
            if(dead||generation!=token||request!=pdfRequest||renderer==null)return;
            try(PdfRenderer.Page p=renderer.openPage(index)){
                PdfGeometry geo=PdfGeometry.of(frameWidth,frameHeight,p.getWidth(),p.getHeight(),fit,factor);
                final int showWidth=geo.width,showHeight=geo.height;
                final Bitmap img=Bitmap.createBitmap(geo.rasterWidth,geo.rasterHeight,Bitmap.Config.ARGB_8888);img.eraseColor(Color.WHITE);
                p.render(img,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                runOnUiThread(()->{
                    if(dead||generation!=token||request!=pdfRequest||!frame.isAttachedToWindow()){img.recycle();return;}
                    ScrollView vertical=new ScrollView(this);
                    HorizontalScrollView horizontal=new HorizontalScrollView(this);
                    ImageView pageView=new ImageView(this);pageView.setImageBitmap(img);pageView.setScaleType(ImageView.ScaleType.FIT_XY);
                    pageView.setContentDescription("Страница PDF "+(index+1)+(fullscreen?". Нажми для возврата к управлению.":""));
                    if(fullscreen){pageView.setFocusable(true);pageView.setOnClickListener(v->togglePdfFullscreen());frame.setOnClickListener(v->togglePdfFullscreen());}
                    else frame.setOnClickListener(null);
                    // Explicit scrollable canvas dimensions keep a landscape page centred in fit-page mode.
                    FrameLayout canvas=new FrameLayout(this);
                    int canvasW=Math.max(showWidth,frameWidth),canvasH=Math.max(showHeight,frameHeight);
                    canvas.addView(pageView,new FrameLayout.LayoutParams(showWidth,showHeight,Gravity.CENTER));
                    if(fullscreen)canvas.setOnClickListener(v->togglePdfFullscreen());
                    horizontal.addView(canvas,new FrameLayout.LayoutParams(canvasW,canvasH));
                    vertical.addView(horizontal,new FrameLayout.LayoutParams(-1,canvasH));
                    vertical.setBackgroundColor(BG);
                    frame.revealPage(vertical,index,verticalTurn);
                    if(!fullscreen&&status!=null)status.setText((index+1)+" / "+count+"  ·  "+Math.round(factor*100)+"%");
                    frame.setPanes(horizontal,vertical);
                    readerScroll=vertical;restoreScroll(vertical);
                });
            }catch(Exception|OutOfMemoryError e){deliver(token,()->{
                if(request!=pdfRequest||pdfFrame!=frame||!frame.isAttachedToWindow())return;
                if(busy!=null)busy.setText("Не удалось отрисовать страницу.");
                else {
                    page=frame.visibleIndex;
                    Toast.makeText(this,"Не удалось отрисовать страницу.",Toast.LENGTH_SHORT).show();
                }
            });}
        });
    }
    private void scrollReader(int direction){
        if(readerScroll==null)return;
        int pixels=Math.max(dp(44),readerScroll.getHeight()/3);
        readerScroll.smoothScrollBy(0,direction*pixels);
    }
    private void buildFlexControls(){
        boolean pdf=kind.equals("pdf");
        FlexDeck deck=new FlexDeck(this,manualFlex?"Авто Flex":"О Flex",()->{
            if(manualFlex)toggleFlex();
            else new android.app.AlertDialog.Builder(this).setTitle("Автоматический Flex")
                .setMessage("Полураскрытый экран определён Android. Разверни телефон, чтобы вернуться к обычному виду.")
                .setPositiveButton("Понятно",null).show();
        });
        deck.addPad("pad",
            ()->{if(pdf)changePage(-1);},
            ()->{if(pdf)changePage(1);},
            ()->scrollReader(-1),()->scrollReader(1),
            ()->{if(pdf && zoom!=1f){nextScroll=readScroll();zoom=1f;reader();}
                else if(readerScroll!=null)readerScroll.smoothScrollTo(0,0);},pdf);
        deck.addControl("files","Файлы",this::pick);
        if(pdf){
            deck.addControl("less","Масштаб −",()->changeZoom(-.25f));
            deck.addControl("more","Масштаб +",()->changeZoom(.25f));
            deck.addControl("jump","Вид PDF",this::pdfActions);
        }else if(kind.equals("raster")){
            if(standalone!=null)deck.addControl("actual","Размер 1:1",()->pictureDialog(standalone,name));
        }else deck.addControl("search","Поиск",this::searchText);
        flexDock.addView(deck,new FrameLayout.LayoutParams(-1,-1));
    }
    private void jumpPage(){
        if(count<1)return;
        EditText input=new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setSingleLine();
        input.setText(String.valueOf(page+1));input.selectAll();
        new android.app.AlertDialog.Builder(this).setTitle("Страница 1–"+count).setView(input)
            .setNegativeButton("Отмена",null).setPositiveButton("Перейти",(d,w)->{
                try{int target=Math.max(1,Math.min(count,Integer.parseInt(input.getText().toString())));
                    changePage(target-1-page);}catch(NumberFormatException ignored){}
            }).show();
    }
    private void searchText(){
        EditText input=new EditText(this);input.setSingleLine(true);
        input.setText(searchTerm);input.selectAll();
        new android.app.AlertDialog.Builder(this).setTitle("Поиск по документу").setView(input)
            .setNegativeButton("Отмена",null).setPositiveButton("Найти / далее",(d,w)->{
                if(textParts.isEmpty()||readerScroll==null||plain==null)return;
                String q=input.getText().toString().trim();
                if(q.isEmpty())return;
                if(!q.equals(searchTerm)){searchTerm=q;searchCursor=0;}
                int at=findIgnoreCase(plain,q,searchCursor);
                if(at<0)at=findIgnoreCase(plain,q,0);
                if(at<0){Toast.makeText(this,"Не найдено",Toast.LENGTH_SHORT).show();return;}
                searchCursor=at+q.length();
                final int offset=at;
                for(TextPart part:textParts){
                    if(at>=part.last||searchCursor<=part.first){part.view.setText(part.display,TextView.BufferType.SPANNABLE);continue;}
                    android.text.SpannableString highlighted=new android.text.SpannableString(part.display);
                    highlighted.setSpan(new android.text.style.BackgroundColorSpan(0xff66468f),
                        Math.max(at,part.first)-part.first,Math.min(searchCursor,part.last)-part.first,33);
                    part.view.setText(highlighted,TextView.BufferType.SPANNABLE);
                    if(at<part.first)continue;
                    TextView target=part.view;ScrollView view=readerScroll;
                    target.post(()->{
                        android.text.Layout layout=target.getLayout();
                        if(layout!=null&&view==readerScroll){
                            int n=layout.getLineForOffset(offset-part.first);
                            Rect bounds=new Rect(0,layout.getLineTop(n),1,layout.getLineBottom(n));
                            view.offsetDescendantRectToMyCoords(target,bounds);
                            view.smoothScrollTo(0,bounds.top-dp(12));
                        }
                    });
                }
            }).show();
    }
    private static int findIgnoreCase(String text,String q,int from){
        for(int i=from;i<=text.length()-q.length();i++)
            if(text.regionMatches(true,i,q,0,q.length()))return i;
        return -1;
    }
    private void about(){
        easterEgg.cancelProgress();
        current="about";shell("О приложении");
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout c=column();scroll.addView(c);body.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        LinearLayout card=row();card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14),dp(18),dp(10),dp(18));card.setBackground(box(PAPER,22));
        LinearLayout words=column();
        words.addView(text("EvaDocs",25,INK,bold));gap(words,3);
        words.addView(text(getString(R.string.release_version),12,PURPLE,medium));gap(words,12);
        words.addView(text("Небольшой офлайн-просмотрщик документов.",16,INK,medium));
        gap(words,8);
        words.addView(text("Для чтения документов, книг и комиксов. Исходные файлы не изменяются.",14,MUTED,regular));
        card.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        ImageView eva=new ImageView(this);
        eva.setImageResource(R.drawable.eva_full);eva.setAdjustViewBounds(true);
        eva.setScaleType(ImageView.ScaleType.FIT_CENTER);eva.setContentDescription("Ева в полный рост");
        eva.setFocusable(true);
        LinearLayout.LayoutParams artSize=new LinearLayout.LayoutParams(dp(140),dp(220));
        artSize.setMarginStart(dp(5));card.addView(eva,artSize);
        c.addView(card,new LinearLayout.LayoutParams(-1,-2));
        View tail=new View(this){
            private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas){
                paint.setColor(LILAC);Path shape=new Path();
                float x=getWidth()-dp(58);
                shape.moveTo(x,0);shape.lineTo(x-dp(12),getHeight());shape.lineTo(x+dp(8),getHeight());shape.close();
                canvas.drawPath(shape,paint);
            }
        };
        c.addView(tail,new LinearLayout.LayoutParams(-1,dp(10)));tail.setVisibility(View.GONE);
        TextView bubble=text("",16,INK,medium);bubble.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        bubble.setBackground(box(LILAC,17));bubble.setPadding(dp(15),dp(12),dp(15),dp(12));
        c.addView(bubble,new LinearLayout.LayoutParams(-1,-2));bubble.setVisibility(View.GONE);
        eva.setOnClickListener(v->{
            int next=easterEgg.tap();
            if(next<0)return;
            bubble.setText(QUIPS[next]);
            easterPrefs.edit().putString("bag_v1",easterEgg.snapshot()).apply();
            tail.setVisibility(View.VISIBLE);bubble.setVisibility(View.VISIBLE);
            scroll.post(()->scroll.smoothScrollTo(0,bubble.getBottom()));
        });
        gap(c,14);
        LinearLayout formats=column();
        formats.setPadding(dp(14),dp(16),dp(14),dp(16));formats.setBackground(box(PAPER,22));
        formats.addView(text("Поддерживаемые форматы",20,INK,bold));gap(formats,14);
        String[][] groups={
            {"Документы", "PDF · Word (DOCX)"},
            {"Таблицы", "Excel (XLSX) · CSV"},
            {"Текст и Markdown", "MD / MARKDOWN · TXT · LOG · INI · JSON"},
            {"Книги", "EPUB без DRM · FB2 — текст без иллюстраций"},
            {"Изображения", "PNG · JPG / JPEG · WebP"},
            {"Комиксы и архивы", "CBZ / CBR · ZIP / RAR с изображениями"}
        };
        for(String[] group:groups){
            formats.addView(text(group[0],16,INK,medium));gap(formats,3);
            formats.addView(text(group[1],14,MUTED,regular));gap(formats,12);
        }
        formats.addView(text("Только просмотр. DOC, XLS, DjVu и EPUB с DRM не поддерживаются. "
            +"Вёрстка DOCX может отличаться от Word; формулы XLSX не пересчитываются.",13,MUTED,regular));
        c.addView(formats,new LinearLayout.LayoutParams(-1,-2));gap(c,14);
        c.addView(text("Шрифт Ubuntu · Ubuntu Font Licence 1.0",12,MUTED,regular));
    }
    private void resetExitBack(){
        exitBackGate.reset();
        if(exitBackHint!=null){exitBackHint.cancel();exitBackHint=null;}
    }
    // Hardware Back on Android 12 and earlier, and a fallback if gestures are unavailable.
    @Override public void onBackPressed(){handleSystemBack();}
    private void handleSystemBack(){
        if(isFinishing()||isDestroyed())return;
        if(current.equals("reader")&&pdfFullscreen){resetExitBack();togglePdfFullscreen();return;}
        if(flexDock!=null&&flexDock.getChildCount()!=0
                &&flexDock.getChildAt(0) instanceof FlexDeck
                &&((FlexDeck)flexDock.getChildAt(0)).closeEditor()){
            resetExitBack();return;
        }
        if(helperShown){hideTip();return;}
        if(current.equals("about")){
            resetExitBack();
            if(selected!=null&&!kind.isEmpty())reader();else home(null);
        } else if(!current.equals("home")){
            resetExitBack();
            generation++;selected=null;plain=null;markdown=null;docImages=java.util.Collections.emptyList();standalone=null;
            worker.execute(this::closeFile);home(null);
        } else if(showingWide&&embeddedBrowser!=null&&embeddedBrowser.navigateBack()){
            resetExitBack();
        } else if(exitBackGate.press(android.os.SystemClock.elapsedRealtime())){
            resetExitBack();
            finish();
        } else {
            if(exitBackHint!=null)exitBackHint.cancel();
            exitBackHint=Toast.makeText(this,"Ещё раз «Назад» для выхода",Toast.LENGTH_SHORT);
            exitBackHint.show();
        }
    }
    @Override protected void onDestroy(){
        unregisterBack.run();
        resetExitBack();
        if(embeddedBrowser!=null)embeddedBrowser.dispose();
        dead=true;generation++;worker.execute(this::closeFile);worker.shutdown();
        super.onDestroy();
    }
}
