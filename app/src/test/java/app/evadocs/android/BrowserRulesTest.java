package app.evadocs.android;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import java.io.*;

public class BrowserRulesTest {
    @Rule public TemporaryFolder sandbox=new TemporaryFolder();

    @Test public void stripsUnsupportedAndUsesFileTypeFilter(){
        assertTrue(BrowserRules.matches("report.PDF",1));
        assertTrue(BrowserRules.matches("table.xlsx",0));
        assertTrue(BrowserRules.matches("memo.markdown",4));
        assertFalse(BrowserRules.matches("report.pdf",2));
        assertFalse(BrowserRules.matches("legacy.doc",2));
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
        BrowserRules.Result r=BrowserRules.entries(root,root,root,true,1);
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
}
