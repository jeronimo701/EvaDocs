package app.evadocs.android;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

final class BrowserRules {
    static final int MAX_SCAN=3000, MAX_RESULTS=400;
    static final class Entry {
        final File file;final String title;final boolean dir;
        Entry(File f,String n,boolean d){file=f;title=n;dir=d;}
    }
    static final class Result {
        final List<Entry> items;final boolean capped;
        Result(List<Entry> i,boolean c){items=i;capped=c;}
    }
    static int category(String name){
        switch(name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT)){
            case "pdf":return 1;
            case "docx":return 2;
            case "xlsx":return 3;
            case "txt":case "md":case "markdown":case "log":case "csv":case "ini":case "json":return 4;
            case "jpg":case "jpeg":case "png":case "webp":return 5;
            default:return -1;
        }
    }
    static boolean matches(String name,int filter){
        if(name.indexOf('.')<0||name.startsWith("."))return false;
        int k=category(name);
        return k>0&&(filter==0||k==filter);
    }
    private static void rejectAndroid(Path volume,Path path)throws IOException{
        if(!path.startsWith(volume))throw new IOException("Outside storage");
        Path tail=volume.relativize(path);
        if(tail.getNameCount()>0&&"Android".equalsIgnoreCase(tail.getName(0).toString()))throw new IOException("Android private trees excluded");
    }
    static File checked(File browsingRoot,File storageRoot,File input,boolean external)throws IOException{
        if(input==null)throw new IOException("Missing input");
        Path logical=input.toPath().toAbsolutePath();
        for(Path n:logical)if(n.toString().equals("..")||n.toString().equals("."))throw new IOException("Relative traversal");
        File file=input.getCanonicalFile();
        Path browsing=browsingRoot.getCanonicalFile().toPath(), storage=storageRoot.getCanonicalFile().toPath(), dest=file.toPath();
        if(!browsing.startsWith(storage)||!dest.startsWith(browsing))throw new IOException("Outside root");
        if(external) {
            rejectAndroid(storage,dest);
            Path logicalStorage=storageRoot.getAbsoluteFile().toPath().normalize();
            if(logical.startsWith(logicalStorage))rejectAndroid(logicalStorage,logical);
        }
        return file;
    }
    static Result entries(File root,File storage,File at,boolean external,int filter)throws IOException{
        File allowed=checked(root,storage,at,external);
        if(!allowed.isDirectory()||!allowed.canRead())throw new IOException("Unreadable directory");
        List<Entry> list=new ArrayList<>();
        boolean capped=false;int seen=0;
        try(DirectoryStream<Path> stream=Files.newDirectoryStream(allowed.toPath())){
            for(Path path:stream){
                if(Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException();
                if(++seen>MAX_SCAN){capped=true;break;}
                String name=path.getFileName().toString();
                if(name.startsWith(".")||Files.isSymbolicLink(path))continue;
                File f;
                try{f=checked(root,storage,path.toFile(),external);}catch(IOException e){continue;}
                boolean dir=Files.isDirectory(f.toPath(),LinkOption.NOFOLLOW_LINKS);
                if(!dir&&(!matches(name,filter)||!Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS)))continue;
                if(list.size()==MAX_RESULTS){capped=true;break;}
                list.add(new Entry(f,name,dir));
            }
        }
        list.sort(Comparator.comparing((Entry e)->!e.dir).thenComparing(e->e.title,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.title));
        return new Result(list,capped);
    }
}
