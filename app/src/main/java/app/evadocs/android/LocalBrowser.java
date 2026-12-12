package app.evadocs.android;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

final class LocalBrowser {
    static final int STORAGE_PERMISSION_REQUEST=5032;
    private static final String[] TYPES={"Все","Текст","Таблицы","Книги","Изображения","Архивы"};
    private static final String[][] FORMATS={
        {}, {"Все", "Word (DOCX)", "PDF", "Markdown", "TXT", "LOG", "INI", "JSON"},
        {"Все", "Excel (XLSX)", "CSV"}, {"Все", "EPUB", "FB2"},
        {"Все", "PNG", "JPEG", "WebP"}, {"Все", "CBZ", "CBR", "ZIP", "RAR"}
    };
    private static final int BG=0xff21172f, CARD=0xff302342, INK=0xfff8efff, SUB=0xffcbb9d9, ACCENT=0xff694396;
    private final Activity a;
    private final Consumer<File> selected;
    private final Dialog dialog;
    private LinearLayout panel;
    private boolean wasGranted;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final List<Root> roots=new ArrayList<>();
    private final Typeface regular,medium;
    private Root root;
    private File directory;
    private int filter=0, format=0, generation=0;
    private HorizontalScrollView formatsStrip;
    private TextView crumb,note,up;
    private ListView list;
    private LinearLayout permission;
    private boolean closed;
    private Runnable unregisterBack=()->{};
    
    static void show(Activity a, Consumer<File> selected) {
        if(a.isFinishing()||a.isDestroyed())return;
        new LocalBrowser(a,selected,false).open();
    }

    static LocalBrowser embedded(Activity a, Consumer<File> selected){
        LocalBrowser browser=new LocalBrowser(a,selected,true);
        browser.mountRoots();
        browser.buildPanel();
        browser.load();
        return browser;
    }
    View embeddedView(){return panel;}
    void dispose(){unregisterBack.run();closed=true;generation++;io.shutdownNow();}
    void refreshAccess(){
        if(closed||wasGranted==hasSharedAccess())return;
        wasGranted=hasSharedAccess();
        permission.setVisibility(wasGranted?View.GONE:View.VISIBLE);
        root=null;directory=null;mountRoots();load();
    }
    private LocalBrowser(Activity a,Consumer<File> selected,boolean embedded){
        this.a=a;this.selected=selected;this.dialog=embedded?null:new Dialog(a);
        regular=a.getResources().getFont(R.font.ubuntu_regular); medium=a.getResources().getFont(R.font.ubuntu_medium);
    }
    private boolean hasSharedAccess(){return hasSharedAccess(a);}
    private static boolean hasSharedAccess(Activity a){
        if(Build.VERSION.SDK_INT>=30)return Environment.isExternalStorageManager();
        return Build.VERSION.SDK_INT<=28&&a.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED;
    }
    static boolean isAllowedFile(Activity a,File file){
        if(file==null||!BrowserRules.matches(file.getName(),0))return false;
        File own=new File(a.getFilesDir(),"documents");
        if(within(file,own,false))return true;
        if(!hasSharedAccess(a))return false;
        if(within(file,Environment.getExternalStorageDirectory(),true))return true;
        if(Build.VERSION.SDK_INT>=30){
            StorageManager manager=(StorageManager)a.getSystemService(Activity.STORAGE_SERVICE);
            if(manager!=null)for(StorageVolume vol:manager.getStorageVolumes()){
                String state=vol.getState();
                if(!vol.isPrimary()&&vol.isRemovable()&&(Environment.MEDIA_MOUNTED.equals(state)||Environment.MEDIA_MOUNTED_READ_ONLY.equals(state))
                    &&within(file,vol.getDirectory(),true))return true;
            }
        }
        return false;
    }
    private static boolean within(File f,File r,boolean external){
        if(r==null)return false;
        try{
            File canonical=BrowserRules.checked(r,r,f,external);
            return canonical.isFile()&&canonical.canRead()&&BrowserRules.matches(canonical.getName(),0);
        }catch(IOException|RuntimeException e){return false;}
    }
    private void askAccess(){
        if(Build.VERSION.SDK_INT>=30){
            try{
                a.startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:"+a.getPackageName())));
                if(dialog!=null)dialog.dismiss();
            }catch(RuntimeException e){note.setText("Не удалось открыть разрешения. Проверь «Доступ ко всем файлам» в настройках EvaDocs.");}
        }else if(Build.VERSION.SDK_INT<=28){
            a.requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},STORAGE_PERMISSION_REQUEST);
            if(dialog!=null)dialog.dismiss();
        }
    }
    private void mountRoots(){
        roots.clear();
        if(hasSharedAccess()){
            File primary=Environment.getExternalStorageDirectory();
            File downloads=new File(primary,Environment.DIRECTORY_DOWNLOADS);
            File documents=new File(primary,Environment.DIRECTORY_DOCUMENTS);
            if(downloads.isDirectory())roots.add(new Root("Загрузки",downloads,primary,true));
            if(documents.isDirectory())roots.add(new Root("Документы",documents,primary,true));
            if(primary.isDirectory())roots.add(new Root("Внутренняя память",primary,primary,true));
            if(Build.VERSION.SDK_INT>=30){
                StorageManager manager=(StorageManager)a.getSystemService(Activity.STORAGE_SERVICE);
                if(manager!=null)for(StorageVolume vol:manager.getStorageVolumes()){
                    File volume=vol.getDirectory(); String state=vol.getState();
                    if(!vol.isPrimary()&&vol.isRemovable()&&volume!=null&&volume.isDirectory()
                        && (Environment.MEDIA_MOUNTED.equals(state)||Environment.MEDIA_MOUNTED_READ_ONLY.equals(state))){
                        roots.add(new Root(vol.getDescription(a),volume,volume,true));
                    }
                }
            }
        }
        File appDocs=new File(a.getFilesDir(),"documents");
        if(appDocs.isDirectory()||appDocs.mkdir())roots.add(new Root("Папка EvaDocs",appDocs,appDocs,false));
    }
    private int dp(float n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int tone,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(tone);d.setCornerRadius(dp(radius));return d;
    }
    private TextView label(String text,int size,int color,boolean b){
        TextView t=new TextView(a);t.setText(text);t.setTextColor(color);t.setTextSize(size);t.setTypeface(b?medium:regular);return t;
    }
    private LinearLayout col(){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView button(String text,Runnable onClick){
        TextView b=label(text,14,INK,true);b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(44));b.setPadding(dp(12),dp(6),dp(12),dp(6));b.setBackground(bg(ACCENT,13));
        b.setOnClickListener(v->onClick.run());b.setFocusable(true);return b;
    }
    private void buildPanel(){
        wasGranted=hasSharedAccess();
        panel=col();panel.setPadding(dp(dialog==null?8:15),dp(14),dp(dialog==null?8:15),dp(12));panel.setBackground(bg(BG,23));
        LinearLayout head=row();
        head.addView(label("Файлы",22,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        if(dialog!=null)head.addView(button("Закрыть",dialog::dismiss));
        panel.addView(head);
        LinearLayout where=row();
        up=button("↑",this::back);up.setContentDescription("На уровень выше");up.setMinWidth(dp(48));where.addView(up);
        crumb=label("",15,INK,true);crumb.setPadding(dp(12),dp(6),dp(2),dp(6));crumb.setMaxLines(2);
        crumb.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        where.addView(crumb,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams whereSize=new LinearLayout.LayoutParams(-1,-2);
        whereSize.topMargin=dp(7);
        panel.addView(where,whereSize);
        HorizontalScrollView strip=new HorizontalScrollView(a);strip.setHorizontalScrollBarEnabled(false);
        LinearLayout buttons=row();TextView[] filters=new TextView[TYPES.length];
        for(int n=0;n<TYPES.length;n++){
            final int k=n;TextView tab=button(TYPES[n],()->{
                if(filter==k)return;filter=k;format=0;
                for(int i=0;i<filters.length;i++){filters[i].setBackground(bg(i==filter?ACCENT:CARD,12));filters[i].setSelected(i==filter);}
                updateFormats();load();
            });
            tab.setBackground(bg(n==filter?ACCENT:CARD,12));tab.setSelected(n==filter);filters[n]=tab;
            LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-2,-2);mp.setMarginEnd(dp(5));buttons.addView(tab,mp);
        }
        strip.addView(buttons);
        LinearLayout.LayoutParams filterSize=new LinearLayout.LayoutParams(-1,-2);
        filterSize.topMargin=dp(10);
        filterSize.bottomMargin=dp(4);
        panel.addView(strip,filterSize);
        formatsStrip=new HorizontalScrollView(a);formatsStrip.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams subSize=new LinearLayout.LayoutParams(-1,-2);
        subSize.topMargin=dp(3);subSize.bottomMargin=dp(4);
        panel.addView(formatsStrip,subSize);updateFormats();
        permission=col();permission.setPadding(0,dp(5),0,dp(5));
        {
            String info=Build.VERSION.SDK_INT==29?"В Android 10 доступны папка EvaDocs и «Открыть в EvaDocs» из другого приложения.":
                "Чтобы показать «Загрузки» и другие общие папки в EvaDocs, разреши чтение в Android. Для просмотра со стороны это не нужно.";
            permission.addView(label(info,14,SUB,false));
            if(Build.VERSION.SDK_INT!=29)permission.addView(button("Разрешить доступ",this::askAccess));
            panel.addView(permission);
            permission.setVisibility(wasGranted?View.GONE:View.VISIBLE);
        }
        note=label("",13,SUB,false);note.setPadding(0,dp(6),0,dp(5));panel.addView(note);
        list=new ListView(a);list.setDivider(new ColorDrawable(BG));list.setDividerHeight(dp(2));
        list.setClipToPadding(false);
        panel.addView(list,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void updateFormats(){
        formatsStrip.removeAllViews();
        formatsStrip.setVisibility(filter==BrowserRules.ALL?View.GONE:View.VISIBLE);
        if(filter==BrowserRules.ALL)return;
        LinearLayout buttons=row();
        String[] names=FORMATS[filter];TextView[] tabs=new TextView[names.length];
        for(int n=0;n<names.length;n++){
            final int k=n;TextView tab=button(names[n],()->{
                if(format==k)return;format=k;
                for(int i=0;i<tabs.length;i++){tabs[i].setBackground(bg(i==format?ACCENT:CARD,12));tabs[i].setSelected(i==format);}
                load();
            });
            tab.setBackground(bg(n==format?ACCENT:CARD,12));tab.setSelected(n==format);
            tab.setContentDescription("Формат: "+names[n]);tabs[n]=tab;
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,-2);size.setMarginEnd(dp(5));buttons.addView(tab,size);
        }
        formatsStrip.addView(buttons);formatsStrip.scrollTo(0,0);
    }
    private String filterHint(){
        if(filter==BrowserRules.ARCHIVES)return "CBZ/CBR и ZIP/RAR — архивы с изображениями.";
        if(filter==BrowserRules.BOOKS)return "EPUB без DRM и FB2 — текст без иллюстраций.";
        return "";
    }
    private void open(){
        mountRoots();
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        buildPanel();
        dialog.setContentView(panel);
        dialog.setOnDismissListener(d->dispose());
        dialog.setOnKeyListener((d,key,event)->{
            if(key==KeyEvent.KEYCODE_BACK&&event.getAction()==KeyEvent.ACTION_UP&&root!=null){back();return true;}
            return false;
        });
        dialog.show();
        Window w=dialog.getWindow();
        if(w!=null){
            unregisterBack=BackGesture.install(w,()->{if(!navigateBack())dialog.dismiss();});
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            android.util.DisplayMetrics m=a.getResources().getDisplayMetrics();
            w.setLayout(Math.min(m.widthPixels-dp(24),dp(560)),Math.min(Math.max(dp(260),m.heightPixels-dp(120)),dp(580)));
        }
        load();
    }
    boolean navigateBack(){if(root==null)return false;back();return true;}
    private void back(){
        if(root==null)return;
        File parent=directory==null?null:directory.getParentFile();
        if(directory==null||directory.equals(root.at)||parent==null){root=null;directory=null;}
        else directory=parent;
        load();
    }
    private void load(){
        if(closed)return;
        final int token=++generation;
        final Root theRoot=root;
        final File at=directory;
        final int f=filter, sub=format;
        permission.setVisibility(!wasGranted&&(theRoot==null||theRoot.external)?View.VISIBLE:View.GONE);
        up.setVisibility(root!=null?View.VISIBLE:View.GONE);
        if(theRoot==null){
            crumb.setText("Папки");
            note.setText("Выбери папку, затем документ."+(filterHint().isEmpty()?"":"\n"+filterHint()));
            List<BrowserRules.Entry> items=new ArrayList<>();
            for(Root c:roots)items.add(new BrowserRules.Entry(c.at,c.title,true));
            setRows(items,index->{root=roots.get(index);directory=root.at;load();});
            return;
        }
        String title=theRoot.title;
        if(at!=null&&!at.equals(theRoot.at))title+=" / "+at.getName();
        crumb.setText(title);
        note.setText("Читаю папку…");
        setRows(new ArrayList<>(),i->{});
        io.execute(()->{
            try{
                final BrowserRules.Result r=BrowserRules.entries(theRoot.at,theRoot.storage,at,theRoot.external,f,sub);
                a.runOnUiThread(()->{
                    if(closed||generation!=token)return;
                    String hint=filterHint();
                    note.setText(r.capped?"Показана часть большой папки.":r.items.isEmpty()?"Нет файлов выбранного типа.":hint);
                    setRows(r.items,index->{
                        BrowserRules.Entry item=r.items.get(index);
                        if(item.dir){directory=item.file;load();}
                        else {
                            if(theRoot.external&&!hasSharedAccess()){note.setText("Доступ отозван. Закрой и снова открой «Файлы».");return;}
                            try{
                                File safe=BrowserRules.checked(theRoot.at,theRoot.storage,item.file,theRoot.external);
                                if(!safe.isFile()||!safe.canRead()||!BrowserRules.matches(safe.getName(),f,sub))throw new IOException();
                                if(dialog!=null)dialog.dismiss();
                                selected.accept(safe);
                            }catch(IOException e){note.setText("Файл больше недоступен.");}
                        }
                    });
                });
            }catch(IOException|RuntimeException e){
                a.runOnUiThread(()->{if(!closed&&generation==token)note.setText("Папка недоступна. Вернись назад или проверь разрешения.");});
            }
        });
    }
    private void setRows(List<BrowserRules.Entry> items,Consumer<Integer> callback){
        list.setAdapter(new BaseAdapter(){
            @Override public int getCount(){return items.size();}
            @Override public Object getItem(int i){return items.get(i);}
            @Override public long getItemId(int i){return i;}
            @Override public View getView(int i,View reused,ViewGroup parent){
                BrowserRules.Entry e=items.get(i);
                TextView t=label((e.dir?"▸  ":"·  ")+e.title,16,INK,e.dir);
                t.setPadding(dp(12),dp(10),dp(12),dp(10));t.setMinHeight(dp(46));t.setSingleLine();
                t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);t.setGravity(Gravity.CENTER_VERTICAL);
                t.setBackground(bg(CARD,10));
                return t;
            }
        });
        list.setOnItemClickListener((adapter,v,i,id)->{if(i>=0&&i<items.size())callback.accept(i);});
    }
    private static final class Root{
        final String title;final File at,storage;final boolean external;
        Root(String t,File f,File s,boolean e){title=t;at=canonical(f);storage=canonical(s);external=e;}
        private static File canonical(File f){try{return f.getCanonicalFile();}catch(IOException e){return f.getAbsoluteFile();}}
    }
}
