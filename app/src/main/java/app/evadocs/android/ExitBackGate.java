package app.evadocs.android;

final class ExitBackGate {
    static final long WINDOW_MS=2200L;
    private long previous=-1;

    boolean press(long now){
        if(previous>=0&&now>=previous&&now-previous<=WINDOW_MS){
            reset();
            return true;
        }
        previous=now;
        return false;
    }
    void reset(){previous=-1;}
}
