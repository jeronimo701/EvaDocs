package app.evadocs.android;

import java.util.Random;

/** Three-tap groups and a shuffle bag; the previous cycle's last line never opens the next. */
final class EasterEgg {
    private final Random random;
    private final int[] order;
    private int cursor,last=-1,partial;

    EasterEgg(int count,Random random,String snapshot){
        if(count<1)throw new IllegalArgumentException("No lines");
        this.random=random;order=new int[count];cursor=count;
        restore(snapshot);
    }
    void cancelProgress(){partial=0;}
    int tap(){
        if(++partial<3)return -1;
        partial=0;
        if(cursor==order.length)refill();
        last=order[cursor++];
        return last;
    }
    private void refill(){
        for(int i=0;i<order.length;i++)order[i]=i;
        for(int i=order.length-1;i>0;i--)swap(i,random.nextInt(i+1));
        if(order.length>1&&order[0]==last)swap(0,1+random.nextInt(order.length-1));
        cursor=0;
    }
    private void swap(int a,int b){int tmp=order[a];order[a]=order[b];order[b]=tmp;}
    String snapshot(){
        if(last<0)return "";
        StringBuilder s=new StringBuilder().append(cursor).append(':').append(last);
        for(int n:order)s.append(':').append(n);
        return s.toString();
    }
    private void restore(String snapshot){
        if(snapshot==null||snapshot.isEmpty()||snapshot.length()>order.length*12L+24)return;
        String[] fields=snapshot.split(":",-1);
        if(fields.length!=order.length+2)return;
        try{
            int next=Integer.parseInt(fields[0]),previous=Integer.parseInt(fields[1]);
            if(next<1||next>order.length||previous<0||previous>=order.length)return;
            boolean[] seen=new boolean[order.length];
            for(int i=0;i<order.length;i++){
                int n=Integer.parseInt(fields[i+2]);
                if(n<0||n>=order.length||seen[n])return;
                seen[n]=true;order[i]=n;
            }
            if(previous!=order[next-1])return;
            cursor=next;last=previous;
        }catch(NumberFormatException ignored){}
    }
}
