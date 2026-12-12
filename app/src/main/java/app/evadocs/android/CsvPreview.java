package app.evadocs.android;

import java.util.ArrayList;
import java.util.List;

/** Bounded CSV preview, including quoted fields and locale-style separators. */
final class CsvPreview {
    static final int MAX_ROWS=600, MAX_COLS=40, MAX_DRAW=380000;
    static final class Grid {
        final List<List<String>> rows=new ArrayList<>(); boolean truncated;
    }
    static String render(String source){
        Grid best=null; int bestScore=Integer.MIN_VALUE;
        for(char separator:new char[]{',',';','\t'}){
            Grid grid=parse(source,separator);
            if(grid==null)continue;
            int n=grid.rows.size(); if(n==0)continue;
            int[] frequencies=new int[MAX_COLS+1];
            for(int i=0;i<Math.min(20,n);i++)frequencies[grid.rows.get(i).size()]++;
            int score=0;
            for(int i=2;i<frequencies.length;i++)if(frequencies[i]>0)
                score=Math.max(score,frequencies[i]*1000+i-(Math.min(20,n)-frequencies[i])*100);
            if(score>bestScore){best=grid;bestScore=score;}
        }
        if(best==null||bestScore==0)return source;
        int cols=1;for(List<String> row:best.rows)cols=Math.max(cols,row.size());
        int[] width=new int[cols];java.util.Arrays.fill(width,3);
        for(List<String> row:best.rows)for(int c=0;c<row.size();c++)
            for(String part:row.get(c).split("\n",-1))
                width[c]=Math.min(32,Math.max(width[c],part.length()));
        StringBuilder result=new StringBuilder();
        int r=0;
        for(List<String> row:best.rows){
            List<List<String>> lines=new ArrayList<>();int h=1;
            for(int c=0;c<cols;c++){
                List<String> words=wrap(c<row.size()?row.get(c):"",width[c]);lines.add(words);h=Math.max(h,words.size());
            }
            for(int line=0;line<h;line++){
                if(result.length()>MAX_DRAW){best.truncated=true;break;}
                for(int c=0;c<cols;c++){
                    if(c!=0)result.append(" │ ");
                    String val=line<lines.get(c).size()?lines.get(c).get(line):"";
                    result.append(val);for(int p=val.length();p<width[c];p++)result.append(' ');
                }
                result.append('\n');
            }
            if(result.length()>MAX_DRAW)break;
            if(r++==0&&best.rows.size()>1){
                for(int c=0;c<cols;c++){if(c!=0)result.append("─┼─");for(int j=0;j<width[c];j++)result.append('─');}
                result.append('\n');
            }
        }
        if(best.truncated)result.append("\n… Предпросмотр ограничен; исходный CSV не изменён.");
        return result.toString();
    }
    static Grid parse(String source,char delim){
        Grid out=new Grid();List<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();
        boolean quoted=false,closed=false,started=false;
        for(int i=0;i<=source.length();i++){
            if(i==source.length()&&(!started||quoted)){
                if(quoted)return null;
                break;
            }
            char c=i==source.length()?'\n':source.charAt(i);
            if(quoted){
                if(c=='"'){
                    if(i+1<source.length()&&source.charAt(i+1)=='"'){cell.append('"');i++;}
                    else{quoted=false;closed=true;}
                }else if(c=='\r'){cell.append('\n');if(i+1<source.length()&&source.charAt(i+1)=='\n')i++;}
                else cell.append(c);
                continue;
            }
            if(c==delim||c=='\n'||c=='\r'){
                if(row.size()>=MAX_COLS){out.truncated=true;return out;}
                row.add(cell.toString());cell.setLength(0);closed=false;started=true;
                if(c!=delim){
                    if(c=='\r'&&i+1<source.length()&&source.charAt(i+1)=='\n')i++;
                    out.rows.add(row);row=new ArrayList<>();started=false;
                    if(out.rows.size()>=MAX_ROWS&&i+1<source.length()){out.truncated=true;return out;}
                }
            }else if(c=='"'&&cell.length()==0&&!closed){quoted=true;started=true;}
            else if(closed){if(c!=' '&&c!='\t')return null;}
            else{cell.append(c);started=true;}
        }
        return out;
    }
    private static List<String> wrap(String val,int width){
        ArrayList<String> out=new ArrayList<>();
        for(String v:val.replace('\t',' ').split("\n",-1)){
            int from=0;
            while(v.length()-from>width){
                int to=from+width;
                int space=v.lastIndexOf(' ',to);
                if(space>from)to=space;
                if(to>from&&Character.isHighSurrogate(v.charAt(to-1)))to--;
                out.add(v.substring(from,to));from=to;
                if(from<v.length()&&v.charAt(from)==' ')from++;
            }
            out.add(v.substring(from));
        }
        return out;
    }
}

