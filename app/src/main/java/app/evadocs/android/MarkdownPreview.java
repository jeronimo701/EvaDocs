package app.evadocs.android;
import java.util.*;
import org.commonmark.node.*;
import org.commonmark.parser.Parser;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.ext.task.list.items.TaskListItemMarker;
import org.commonmark.ext.gfm.tables.*;
import org.commonmark.ext.gfm.strikethrough.*;

final class MarkdownPreview {
    enum Kind { BOLD, ITALIC, STRIKE, HEADING, CODE, QUOTE, LINK }
    static final class Mark {
        final int start,end; final Kind kind;
        Mark(int a,int b,Kind k){start=a;end=b;kind=k;}
    }
    static final class Result {
        final String text; final List<Mark> marks;
        Result(String t,List<Mark> m){text=t;marks=Collections.unmodifiableList(m);}
    }
    private static final Parser PARSER=Parser.builder().extensions(Arrays.asList(
        TaskListItemsExtension.create(), TablesExtension.create(), StrikethroughExtension.create())).build();
    static Result parse(String value){
        if(value.length()>Office.OUT_MAX)throw new IllegalArgumentException("Markdown слишком большой для просмотра.");
        Builder b=new Builder();
        b.visit(PARSER.parse(value),0,0);
        int n=b.text.length();
        while(n>0&&b.text.charAt(n-1)=='\n')n--;
        return new Result(b.text.substring(0,n),b.marks);
    }
    private static final class Builder {
        final StringBuilder text=new StringBuilder(); final List<Mark> marks=new ArrayList<>();
        void mark(int start,Kind k){if(start<text.length())marks.add(new Mark(start,text.length(),k));}
        void nl(int n){
            if(text.length()==0)return;
            int i=text.length()-1;while(i>=0&&text.charAt(i)=='\n')i--;
            for(int have=text.length()-i-1;have<n;have++)text.append('\n');
        }
        void walk(Node n,int depth,int list){
            for(Node c=n.getFirstChild();c!=null;c=c.getNext())visit(c,depth+1,list);
        }
        void visit(Node n,int depth,int list){
            if(depth>80||text.length()>Office.OUT_MAX)throw new IllegalArgumentException("Слишком сложный документ Markdown.");
            int start=text.length();Kind style=null;
            if(n instanceof Text){text.append(((Text)n).getLiteral());return;}
            if(n instanceof SoftLineBreak){text.append(' ');return;}
            if(n instanceof HardLineBreak){text.append('\n');return;}
            if(n instanceof HtmlInline){text.append(((HtmlInline)n).getLiteral());return;}
            if(n instanceof HtmlBlock){text.append(((HtmlBlock)n).getLiteral());nl(2);return;}
            if(n instanceof Code){text.append(((Code)n).getLiteral());mark(start,Kind.CODE);return;}
            if(n instanceof FencedCodeBlock||n instanceof IndentedCodeBlock){
                text.append(n instanceof FencedCodeBlock?((FencedCodeBlock)n).getLiteral():((IndentedCodeBlock)n).getLiteral());
                mark(start,Kind.CODE);nl(2);return;
            }
            if(n instanceof ThematicBreak){text.append("────────");nl(2);return;}
            if(n instanceof ListBlock){
                Integer begin=n instanceof OrderedList?((OrderedList)n).getMarkerStartNumber():null;
                int index=begin==null?1:begin;
                for(Node item=n.getFirstChild();item!=null;item=item.getNext()){
                    nl(1);for(int i=0;i<Math.min(6,list);i++)text.append("  ");
                    Node head=item.getFirstChild();
                    if(head instanceof TaskListItemMarker)
                        text.append(((TaskListItemMarker)head).isChecked()?"☑ ":"☐ ");
                    else text.append(n instanceof OrderedList?(index++)+". ":"• ");
                    for(Node c=head;c!=null;c=c.getNext()){
                        if(c instanceof TaskListItemMarker)continue;
                        if(c instanceof Paragraph){walk(c,depth+1,list+1);nl(1);}
                        else visit(c,depth+1,list+1);
                    }
                }
                nl(list==0?2:1);return;
            }
            if(n instanceof TableRow){
                for(Node c=n.getFirstChild();c!=null;c=c.getNext()){
                    if(c.getPrevious()!=null)text.append(" │ ");
                    visit(c,depth+1,list);
                }
                nl(1);return;
            }
            if(n instanceof BlockQuote){text.append("│ ");style=Kind.QUOTE;}
            else if(n instanceof Heading)style=Kind.HEADING;
            else if(n instanceof StrongEmphasis)style=Kind.BOLD;
            else if(n instanceof Emphasis)style=Kind.ITALIC;
            else if(n instanceof Strikethrough)style=Kind.STRIKE;
            else if(n instanceof Link)style=Kind.LINK;
            else if(n instanceof TableCell&&((TableCell)n).isHeader())style=Kind.BOLD;
            // Image descriptions only; never fetch remote or local references automatically.
            walk(n,depth,list);
            if(style!=null)mark(start,style);
            if(n instanceof Heading||n instanceof Paragraph||n instanceof BlockQuote||n instanceof TableBlock)nl(2);
        }
    }
}
