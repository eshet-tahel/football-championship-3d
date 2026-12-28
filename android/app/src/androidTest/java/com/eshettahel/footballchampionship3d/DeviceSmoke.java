package com.eshettahel.footballchampionship3d;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.webkit.WebView;
import java.util.concurrent.*;

// Only packaged in the separate instrumentation test APK.
public class DeviceSmoke extends Instrumentation {
    private WebView page;
    private boolean online;
    private WebView find(View v) {
        if (v instanceof WebView) return (WebView)v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup)v;
            for (int i=0; i<g.getChildCount(); i++) {
                WebView child = find(g.getChildAt(i));
                if (child != null) return child;
            }
        }
        return null;
    }
    public void onCreate(Bundle args) { super.onCreate(args); online = "yes".equals(args.getString("network")); start(); }
    private String js(String code) throws Exception {
        CompletableFuture<String> value = new CompletableFuture<>();
        runOnMainSync(() -> page.evaluateJavascript(code, value::complete));
        return value.get(10, TimeUnit.SECONDS);
    }
    private void expect(String condition) throws Exception {
        for (int i=0; i<100; i++) {
            if ("true".equals(js(condition))) return;
            Thread.sleep(250);
        }
        throw new AssertionError(condition);
    }
    public void onStart() {
        Bundle result = new Bundle();
        try {
            Intent launch = getTargetContext().getPackageManager()
                .getLaunchIntentForPackage(getTargetContext().getPackageName());
            Activity activity = startActivitySync(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            runOnMainSync(() -> page = find(activity.getWindow().getDecorView()));
            expect("typeof window.footballBack==='function' && !document.getElementById('menu').hidden");
            if (online) {
                expect("navigator.onLine");
                js("document.getElementById('onlineToggle').click()");
                js("document.getElementById('createRoom').click()");
                expect("!document.getElementById('roomWaiting').hidden && document.getElementById('roomDisplay').textContent.length===8");
                js("document.getElementById('cancelRoom').click()");
                expect("document.getElementById('roomWaiting').hidden");
                Thread.sleep(1000);
                result.putString("stream","ONLINE_ROOM_OK");
                finish(Activity.RESULT_OK,result);
                return;
            }
            // Airplane mode is verified by adb. WebView may report online while disconnected.
            js("document.getElementById('start').click()");
            expect("!document.getElementById('hud').hidden && document.getElementById('pitch').width>0");
            js("window.footballBack()");
            expect("!document.getElementById('breakMenu').hidden");
            js("window.footballBack()");
            expect("!document.getElementById('menu').hidden");
            js("document.getElementById('practice').click()");
            expect("!document.getElementById('hud').hidden");
            js("window.footballSleep()");
            expect("!document.getElementById('breakMenu').hidden");
            result.putString("stream","OFFLINE_GAME_OK");
            finish(Activity.RESULT_OK,result);
        } catch (Throwable failure) {
            result.putString("stream","SMOKE_FAILED " + failure);
            finish(Activity.RESULT_CANCELED,result);
        }
    }
}
