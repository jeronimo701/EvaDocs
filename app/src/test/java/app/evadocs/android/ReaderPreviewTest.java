package app.evadocs.android;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReaderPreviewTest {
    @Test public void markdownRendersHeadingsTasksAndEmphasis(){
        MarkdownPreview.Result d=MarkdownPreview.parse("# План\n\n- [x] **Сделано**\n- [ ] *Проверить*\n\n> Цитата\n\nЧасть с **жирным** и ~~старым~~.\n");
        assertTrue(d.text.contains("☑ Сделано"));
        assertTrue(d.text.contains("☐ Проверить"));
        assertFalse(d.text.contains("**"));
        assertTrue(d.marks.stream().anyMatch(m->m.kind==MarkdownPreview.Kind.BOLD&&d.text.substring(m.start,m.end).equals("Сделано")));
        assertTrue(d.marks.stream().anyMatch(m->m.kind==MarkdownPreview.Kind.STRIKE));
        assertTrue(d.marks.stream().anyMatch(m->m.kind==MarkdownPreview.Kind.HEADING));
    }
    @Test public void markdownTableCodeAndRawHtmlAreLocalText(){
        MarkdownPreview.Result d=MarkdownPreview.parse("| А | Б |\n| --- | --- |\n| 1 | 2 |\n\n`**как есть**`\n\n![подпись](https://example.invalid/secret)\n\n<script>never()</script>");
        assertTrue(d.text.contains("А │ Б"));
        assertTrue(d.text.contains("1 │ 2"));
        assertTrue(d.text.contains("**как есть**"));
        assertTrue(d.text.contains("подпись"));
        assertFalse(d.text.contains("example.invalid"));
        assertTrue(d.text.contains("<script>never()</script>"));
        for(MarkdownPreview.Mark m:d.marks)assertTrue(m.start<Math.min(m.end,d.text.length()));
    }
    @Test public void csvReadsQuotedCellsWithNewlinesAndDelimiters(){
        CsvPreview.Grid g=CsvPreview.parse("имя;текст;цена\r\nА;\"строка 1\r\nстрока 2; \"\"да\"\"\";10",';');
        assertEquals(2,g.rows.size());
        assertEquals("строка 1\nстрока 2; \"да\"",g.rows.get(1).get(1));
        assertTrue(CsvPreview.render("имя;текст;цена\nА;\"одно, два\";10").contains("│ одно, два │"));
    }
    @Test public void formatsRecognizeContentUrisAndExtensions(){
        assertEquals("epub",DocumentFormat.detect("Book.EPUB",null,"text/plain",null));
        assertEquals("fb2",DocumentFormat.detect(null,"25",null,"application/x-fictionbook+xml"));
        assertEquals("cbz",DocumentFormat.detect("01.CBZ",null,"application/octet-stream",null));
        assertEquals("cbr",DocumentFormat.detect(null,"25","application/vnd.rar",null));
        assertEquals("markdown",DocumentFormat.detect("plan.md",null,"text/plain",null));
        assertEquals("xlsx",DocumentFormat.detect("financials.xlsx",null,"application/octet-stream",null));
    }
}

