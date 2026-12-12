package app.evadocs.android;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.*;

/** In-place, read-only comic archive. Entry names are never passed to filesystem APIs. */
final class ComicsArchive implements Closeable {
    static final int MAX_PAGE_BYTES = 10 * 1024 * 1024;
    private static final int MAX_ENTRIES = 12000, MAX_PAGES = 2000;
    private static final long MAX_ARCHIVE_BYTES = 150L * 1024 * 1024;
    private final List<Page> pages = new ArrayList<>();
    private final ZipFile zip;
    private final RarReader rar;
    private boolean closed;

    private static final class Page {
        final String path;
        final Object entry;
        Page(String path, Object entry) { this.path = path; this.entry = entry; }
    }

    private ComicsArchive(ZipFile zip, RarReader rar) { this.zip = zip; this.rar = rar; }

    static ComicsArchive open(File file, String kind) throws IOException {
        if (file == null || !file.isFile() || file.length() > MAX_ARCHIVE_BYTES)
            throw new IOException("Архив отсутствует или превышает 150 МБ.");
        boolean rarKind = "cbr".equalsIgnoreCase(kind) || "rar".equalsIgnoreCase(kind);
        // Prefer verified magic so comic archives with a mislabeled extension still open safely.
        byte[] magic = new byte[7];
        int n;
        try (InputStream in = new FileInputStream(file)) { n = in.read(magic); }
        if (n >= 4 && magic[0] == 'P' && magic[1] == 'K') rarKind = false;
        if (n == 7 && magic[0]=='R' && magic[1]=='a' && magic[2]=='r' && magic[3]=='!' &&
                magic[4]==0x1a && magic[5]==7) rarKind = true;
        ComicsArchive a = rarKind ? new ComicsArchive(null, RarReader.open(file))
                : new ComicsArchive(new ZipFile(file), null);
        try {
            if (a.zip != null) {
                if (a.zip.size() > MAX_ENTRIES) throw new IOException("Слишком много файлов в архиве.");
                Enumeration<? extends ZipEntry> it = a.zip.entries();
                while (it.hasMoreElements()) {
                    ZipEntry e = it.nextElement();
                    if (!e.isDirectory()) a.add(e.getName(), e.getSize(), e);
                }
            } else {
                List<?> entries = a.rar.entries();
                if (entries.size() > MAX_ENTRIES) throw new IOException("Слишком много файлов в архиве.");
                for (Object e : entries) {
                    if (bool(e, "isSplitBefore") || bool(e, "isSplitAfter") || bool(e, "isEncrypted"))
                        throw new IOException("Многотомные и защищённые паролем RAR не поддерживаются.");
                    if (bool(e, "isDirectory") || call(e, "getRedirection") != null) continue;
                    a.add((String) call(e, "getFileName"), (Long) call(e, "getFullUnpackSize"), e);
                }
            }
            if (a.pages.isEmpty()) throw new IOException("В архиве нет страниц PNG, JPEG или WebP.");
            a.pages.sort((x,y) -> naturalCompare(x.path, y.path));
            return a;
        } catch (IOException | RuntimeException e) {
            try { a.close(); } catch (IOException ignored) {}
            throw e;
        }
    }

    private void add(String path, long size, Object entry) throws IOException {
        if (path == null || path.isEmpty() || path.length() > 512 || size > MAX_PAGE_BYTES || size == 0) return;
        path = path.replace('\\','/');
        if (path.startsWith("/") || path.indexOf(':') >= 0) return;
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.startsWith(".") || part.equalsIgnoreCase("__MACOSX") ||
                    part.chars().anyMatch(c -> c < 32 || c == 127)) return;
        }
        String lower = path.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".webp"))) return;
        if (pages.size() >= MAX_PAGES) throw new IOException("В архиве больше 2000 страниц.");
        pages.add(new Page(path, entry));
    }

    int count() { return pages.size(); }
    String name(int index) {
        String p = pages.get(index).path;
        return p.substring(p.lastIndexOf('/') + 1);
    }

    synchronized byte[] page(int index) throws IOException {
        if (closed) throw new IOException("Архив закрыт.");
        Object entry = pages.get(index).entry;
        BoundedPage bytes = new BoundedPage();
        if (zip != null) {
            try (InputStream in = zip.getInputStream((ZipEntry) entry)) {
                byte[] buffer = new byte[16384];
                int n;
                while ((n = in.read(buffer)) >= 0) bytes.write(buffer, 0, n);
            }
        } else rar.extract(entry, bytes);
        byte[] result = bytes.data.toByteArray();
        if (!WordDocument.raster(result)) throw new IOException("Страница архива повреждена или имеет другой формат.");
        return result;
    }

    @Override public synchronized void close() throws IOException {
        if (closed) return;
        closed = true;
        if (zip != null) zip.close();
        if (rar != null) rar.archive.close();
    }

    private static final class BoundedPage extends OutputStream {
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
        @Override public void write(int b) throws IOException { check(1); data.write(b); }
        @Override public void write(byte[] b, int off, int len) throws IOException {
            check(len); data.write(b,off,len);
        }
        private void check(int len) throws IOException {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            if (len < 0 || len > MAX_PAGE_BYTES - data.size()) throw new IOException("Страница превышает 10 МБ.");
        }
    }

    private static boolean digit(char c) { return c >= '0' && c <= '9'; }
    static int naturalCompare(String a, String b) {
        int i=0,j=0;
        while(i<a.length() && j<b.length()) {
            char x=a.charAt(i), y=b.charAt(j);
            if(digit(x) && digit(y)) {
                int xe=i,ye=j;
                while(xe<a.length() && digit(a.charAt(xe))) xe++;
                while(ye<b.length() && digit(b.charAt(ye))) ye++;
                int xs=i,ys=j;
                while(xs<xe && a.charAt(xs)=='0') xs++;
                while(ys<ye && b.charAt(ys)=='0') ys++;
                if(xe-xs!=ye-ys) return Integer.compare(xe-xs,ye-ys);
                for(int k=0;k<xe-xs;k++) if(a.charAt(xs+k)!=b.charAt(ys+k))
                    return Character.compare(a.charAt(xs+k),b.charAt(ys+k));
                i=xe; j=ye;
            } else {
                int diff=Character.compare(Character.toLowerCase(x),Character.toLowerCase(y));
                if(diff!=0)return diff;
                i++;j++;
            }
        }
        int remain=Integer.compare(a.length()-i,b.length()-j);
        return remain!=0 ? remain : a.compareTo(b);
    }

    // Resolve the optional decoder on demand; ZIP does not depend on its availability.
    private static Object call(Object object, String method) throws IOException {
        try { return object.getClass().getMethod(method).invoke(object); }
        catch (ReflectiveOperationException | LinkageError e) { throw rarError(e); }
    }
    private static boolean bool(Object object, String method) throws IOException {
        return (Boolean) call(object, method);
    }
    private static IOException rarError(Throwable error) {
        Throwable cause=error instanceof InvocationTargetException && error.getCause()!=null ? error.getCause() : error;
        if(cause instanceof InterruptedIOException) return (InterruptedIOException)cause;
        if(cause instanceof ClassNotFoundException || cause instanceof LinkageError)
            return new IOException("В этой сборке недоступен декодер CBR/RAR.",cause);
        return new IOException("Не удалось прочитать RAR: архив повреждён, защищён или слишком сложен.",cause);
    }
    private static final class RarReader {
        final Closeable archive;
        final Method extract;
        RarReader(Closeable a, Method e) { archive=a; extract=e; }
        static RarReader open(File file) throws IOException {
            Closeable opened=null;
            try {
                Class<?> ac=Class.forName("com.github.junrar.Archive");
                Class<?> opts=Class.forName("com.github.junrar.ArchiveOptions");
                Class<?> header=Class.forName("com.github.junrar.rarfile.FileHeader");
                Object builder=opts.getMethod("builder").invoke(null);
                builder.getClass().getMethod("maxDictionarySize",long.class).invoke(builder,32L*1024*1024);
                Object options=builder.getClass().getMethod("build").invoke(builder);
                opened=(Closeable) ac.getConstructor(File.class,opts).newInstance(file,options);
                if(bool(opened,"isEncrypted") || bool(opened,"hasBrokenHeaders"))
                    throw new IOException("RAR повреждён или защищён паролем.");
                return new RarReader(opened,ac.getMethod("extractFile",header,OutputStream.class));
            } catch(ReflectiveOperationException | LinkageError e) {
                if(opened!=null)try{opened.close();}catch(IOException ignored){}
                throw rarError(e);
            } catch(IOException | RuntimeException e) {
                if(opened!=null)try{opened.close();}catch(IOException ignored){}
                throw e;
            }
        }
        List<?> entries() throws IOException { return (List<?>) call(archive,"getFileHeaders"); }
        void extract(Object entry, OutputStream out) throws IOException {
            try { extract.invoke(archive,entry,out); }
            catch(ReflectiveOperationException | LinkageError e) { throw rarError(e); }
        }
    }
}

