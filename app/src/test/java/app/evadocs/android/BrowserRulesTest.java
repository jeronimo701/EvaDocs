package app.evadocs.android;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import java.io.*;

public class BrowserRulesTest {
    @Rule public TemporaryFolder sandbox=new TemporaryFolder();

    @Test public void stripsUnsupportedAndUsesFileTypeFilter(){
        assertTrue(BrowserRules.matches("report.PDF",BrowserRules.TEXT,2));
        assertTrue(BrowserRules.matches("table.xlsx",0));
        assertTrue(BrowserRules.matches("memo.markdown",BrowserRules.TEXT,3));
        assertFalse(BrowserRules.matches("report.pdf",BrowserRules.TABLES));
        assertFalse(BrowserRules.matches("legacy.doc",BrowserRules.TEXT));
        assertFalse(BrowserRules.matches(".hidden.pdf",0));
        assertFalse(BrowserRules.matches("pdf",0));
    }

    @Test public void excludesAndroidProtectedTreeAndSiblingPrefix()throws Exception{
        File root=sandbox.newFolder("shared");
        File allowed=new File(root,"Download/app.pdf");assertTrue(allowed.getParentFile().mkdirs());assertTrue(allowed.createNewFile());
        File protectedFile=new File(root,"Android/data/com.unknown/secret.pdf");assertTrue(protectedFile.getParentFile().mkdirs());assertTrue(protectedFile.createNewFile());
        File sibling=sandbox.newFolder("shared2");
        File elsewhere=new File(sibling,"external.txt");assertTrue(elsewhere.createNewFile());
        assertEquals(allowed.getCanonicalFile(),BrowserRules.checked(root,root,allowed,true));
        assertThrows(IOException.class,()->BrowserRules.checked(root,root,protectedFile,true));
        assertThrows(IOException.class,()->BrowserRules.checked(root,root,new File(root,"Android/obb"),true));
        assertThrows(IOException.class,()->BrowserRules.checked(root,root,elsewhere,true));
        assertThrows(IOException.class,()->BrowserRules.checked(root,root,new File(root,"Download/../Download/app.pdf"),true));
    }

    @Test public void listsFoldersAndFiltersDocuments()throws Exception{
        File root=sandbox.newFolder("storage");
        assertTrue(new File(root,"More").mkdir());
        assertTrue(new File(root,"Android").mkdir());
        assertTrue(new File(root,"notes.txt").createNewFile());
        assertTrue(new File(root,"plan.pdf").createNewFile());
        assertTrue(new File(root,"office.docx").createNewFile());
        BrowserRules.Result r=BrowserRules.entries(root,root,root,true,BrowserRules.TEXT,2);
        assertFalse(r.capped);
        assertEquals(2,r.items.size());
        assertTrue(r.items.get(0).dir);
        assertEquals("More",r.items.get(0).title);
        assertEquals("plan.pdf",r.items.get(1).title);
    }

    @Test public void largeFoldersAreCapped()throws Exception{
        File r=sandbox.newFolder("large");
        for(int i=0;i<=BrowserRules.MAX_RESULTS;i++)assertTrue(new File(r,i+".pdf").createNewFile());
        BrowserRules.Result view=BrowserRules.entries(r,r,r,true,1);
        assertTrue(view.capped);assertEquals(BrowserRules.MAX_RESULTS,view.items.size());
    }

    @Test public void groupsFormatsAndKeepsAliasesTogether(){
        assertEquals(BrowserRules.TEXT,BrowserRules.category("draft.docx"));
        assertEquals(BrowserRules.TABLES,BrowserRules.category("data.csv"));
        assertEquals(BrowserRules.BOOKS,BrowserRules.category("book.fb2"));
        assertEquals(BrowserRules.ARCHIVES,BrowserRules.category("comic.rar"));
        assertTrue(BrowserRules.matches("draft.DOCX",BrowserRules.TEXT,1));
        assertFalse(BrowserRules.matches("draft.pdf",BrowserRules.TEXT,1));
        assertTrue(BrowserRules.matches("data.xlsx",BrowserRules.TABLES,1));
        assertFalse(BrowserRules.matches("data.csv",BrowserRules.TABLES,1));
        assertTrue(BrowserRules.matches("data.csv",BrowserRules.TABLES,2));
        assertTrue(BrowserRules.matches("notes.MARKDOWN",BrowserRules.TEXT,3));
        assertTrue(BrowserRules.matches("photo.JPEG",BrowserRules.IMAGES,2));
        assertTrue(BrowserRules.matches("photo.jpg",BrowserRules.IMAGES,2));
        assertTrue(BrowserRules.matches("comic.zip",BrowserRules.ARCHIVES,3));
        assertFalse(BrowserRules.matches("comic.cbz",BrowserRules.ARCHIVES,3));
        assertFalse(BrowserRules.matches("legacy.xls",BrowserRules.ALL));
        assertFalse(BrowserRules.matches("book.djvu",BrowserRules.ALL));
    }

    @Test public void everyCategoryAndSubfilterKeepsFoldersVisible()throws Exception{
        File root=sandbox.newFolder("categories");
        assertTrue(new File(root,"Subfolder").mkdir());
        for(String name:new String[]{"draft.docx","data.xlsx","data.csv","book.epub","photo.png","comic.cbr"})
            assertTrue(new File(root,name).createNewFile());
        int[] counts={1,8,3,3,4,5};
        for(int group=0;group<counts.length;group++)for(int sub=0;sub<counts[group];sub++){
            BrowserRules.Result r=BrowserRules.entries(root,root,root,false,group,sub);
            assertFalse(r.items.isEmpty());assertTrue(r.items.get(0).dir);
            assertEquals("Subfolder",r.items.get(0).title);
            for(int i=1;i<r.items.size();i++)assertTrue(BrowserRules.matches(r.items.get(i).title,group,sub));
        }
    }
}
