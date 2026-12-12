package app.evadocs.android;

import android.content.SharedPreferences;
import android.net.Uri;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Local, bounded list of successfully opened documents. Stores references, not file contents. */
final class RecentDocuments {
    static final int LIMIT=24;
    private final SharedPreferences prefs;
    static final class Entry {
        final Uri uri;
        final String name,mime;
        Entry(Uri uri,String name,String mime){this.uri=uri;this.name=name;this.mime=mime;}
    }
    RecentDocuments(SharedPreferences prefs){this.prefs=prefs;}
    List<Entry> entries(){
        List<Entry> entries=new ArrayList<>();
        try{
            JSONArray items=new JSONArray(prefs.getString("entries","[]"));
            for(int i=0;i<items.length()&&entries.size()<LIMIT;i++){
                JSONObject item=items.optJSONObject(i);
                if(item==null)continue;
                Uri uri=Uri.parse(item.optString("uri"));
                if(!"content".equals(uri.getScheme())&&!"file".equals(uri.getScheme()))continue;
                String name=item.optString("name");
                if(name.isEmpty())continue;
                entries.add(new Entry(uri,name,item.isNull("mime")?null:item.optString("mime",null)));
            }
        }catch(JSONException ignored){}
        return entries;
    }
    List<Entry> record(Uri uri,String name,String mime){
        List<Entry> entries=entries();
        entries.removeIf(entry->entry.uri.equals(uri));
        entries.add(0,new Entry(uri,name,mime));
        List<Entry> evicted=new ArrayList<>();
        while(entries.size()>LIMIT)evicted.add(entries.remove(entries.size()-1));
        JSONArray values=new JSONArray();
        try{
            for(Entry entry:entries){
                JSONObject value=new JSONObject().put("name",entry.name).put("uri",entry.uri.toString())
                    .put("mime",entry.mime==null?JSONObject.NULL:entry.mime);
                values.put(value);
            }
            prefs.edit().putString("entries",values.toString()).apply();
        }catch(JSONException ignored){}
        return evicted;
    }
    void clear(){prefs.edit().remove("entries").apply();}
}
