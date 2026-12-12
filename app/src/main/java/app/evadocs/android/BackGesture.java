package app.evadocs.android;

import android.os.Build;
import android.view.Window;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

final class BackGesture {
    private BackGesture(){}
    static Runnable install(Window window,Runnable action){
        return Build.VERSION.SDK_INT>=33?Api33.install(window,action):()->{};
    }
    private static final class Api33 {
        static Runnable install(Window window,Runnable action){
            OnBackInvokedDispatcher dispatcher=window.getOnBackInvokedDispatcher();
            if(dispatcher==null)return ()->{};
            OnBackInvokedCallback callback=action::run;
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,callback);
            return ()->dispatcher.unregisterOnBackInvokedCallback(callback);
        }
    }
}
