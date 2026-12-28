package com.eshettahel.footballchampionship3d;

import android.app.*;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public final class GameActivity extends Activity {
    private static final String HOST = "football-championship-3d.springypuffin4.chatgpt.site";
    private static final String ROOT = "https://" + HOST + "/";
    private final Set<String> bundled = new HashSet<>();
    private WebView game;
    private FrameLayout root;
    private TextView status;
    private boolean ready;
    private final Runnable timeout = () -> { if (!ready) fail(); };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.pitch));
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v, wi) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = wi.getInsets(WindowInsets.Type.displayCutout() | WindowInsets.Type.systemBars()
                        | WindowInsets.Type.ime() | WindowInsets.Type.mandatorySystemGestures());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else {
                DisplayCutout c = wi.getDisplayCutout();
                v.setPadding(c == null ? 0 : c.getSafeInsetLeft(), c == null ? 0 : c.getSafeInsetTop(),
                        c == null ? 0 : c.getSafeInsetRight(), c == null ? 0 : c.getSafeInsetBottom());
            }
            return wi;
        });
        if (Build.VERSION.SDK_INT >= 33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setTextSize(21);
        status.setTextColor(0xffcafa56);
        status.setBackgroundColor(getColor(R.color.pitch));
        status.setText("טוענים את המגרש…");
        root.addView(status, -1, -1);
        try {
            for (String name : getAssets().list(""))
                if (name.matches("[a-zA-Z0-9_-]+\\.(html|css|mjs)")) bundled.add("/" + name);
            game = new WebView(this);
        } catch (Exception e) { fail(); return; }
        root.addView(game, 0, new FrameLayout.LayoutParams(-1, -1));
        game.setBackgroundColor(getColor(R.color.pitch));
        WebSettings prefs = game.getSettings();
        prefs.setJavaScriptEnabled(true);
        prefs.setDomStorageEnabled(true);
        prefs.setAllowFileAccess(false);
        prefs.setAllowContentAccess(false);
        prefs.setGeolocationEnabled(false);
        prefs.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager.getInstance().setAcceptThirdPartyCookies(game, false);
        game.setWebViewClient(new LocalClient());
        root.postDelayed(timeout, 20000);
        game.loadUrl(invitation(getIntent()));
    }

    private static boolean trusted(Uri u) {
        return u != null && "https".equals(u.getScheme()) && HOST.equals(u.getEncodedAuthority());
    }
    private static String invitation(Intent i) {
        Uri u = i.getData();
        if (Intent.ACTION_VIEW.equals(i.getAction()) && trusted(u) && "/".equals(u.getEncodedPath())
                && u.getEncodedQuery() != null && u.getEncodedQuery().matches("room=[A-Za-z2-9]{8}"))
            return ROOT + "?room=" + u.getEncodedQuery().substring(5).toUpperCase(Locale.ROOT);
        return ROOT;
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String link = invitation(i);
        if (!ROOT.equals(link) && game != null)
            new AlertDialog.Builder(this).setMessage("לצאת מהמשחק הנוכחי ולפתוח את ההזמנה?")
                .setNegativeButton("ביטול", null).setPositiveButton("פתיחה", (d,b) -> {
                    setIntent(i);
                    game.loadUrl(link);
                }).show();
    }
    private void fail() {
        ready = false;
        status.setText("המשחק לא נטען. בדקו ש־Android System WebView מעודכן.\nלחצו לניסיון נוסף");
        status.setOnClickListener(v -> recreate());
        status.setVisibility(View.VISIBLE);
    }
    private class LocalClient extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (trusted(u)) {
                String path = u.getEncodedPath();
                if (!r.isForMainFrame() && "POST".equals(r.getMethod())
                        && path.matches("/api/rooms/(create|join|exchange|leave)")) return null;
                if ("/".equals(path)) path = "/index.html";
                if ("GET".equals(r.getMethod()) && bundled.contains(path)
                        && (!r.isForMainFrame() || "/index.html".equals(path))) {
                    String type = path.endsWith(".html") ? "text/html" :
                            path.endsWith(".css") ? "text/css" : "text/javascript";
                    Map<String,String> headers = new HashMap<>();
                    headers.put("Cache-Control", "no-store");
                    headers.put("Content-Security-Policy", "default-src 'none'; script-src 'self'; "
                            + "style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; "
                            + "base-uri 'none'; form-action 'none'");
                    try {
                        return new WebResourceResponse(type, "UTF-8", 200, "OK", headers,
                                getAssets().open(path.substring(1)));
                    } catch (IOException ignored) { }
                }
            }
            return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden",
                    Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
        }
        @Override public void onPageFinished(WebView v, String url) {
            v.evaluateJavascript("typeof window.footballBack === 'function'", answer -> {
                if ("true".equals(answer)) {
                    ready = true;
                    root.removeCallbacks(timeout);
                    status.setVisibility(View.GONE);
                } else fail();
            });
        }
        @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
            root.removeView(v);
            game = null;
            v.destroy();
            fail();
            return true;
        }
    }

    private void back() {
        if (!ready || game == null) { finish(); return; }
        game.evaluateJavascript("window.footballBack()", result -> {
            if (!"true".equals(result) && !isFinishing() && !isDestroyed())
                new AlertDialog.Builder(this).setMessage("לצאת מאליפות הכדורגל?")
                    .setNegativeButton("להישאר", null).setPositiveButton("יציאה", (d,b) -> finish()).show();
        });
    }
    @Override public void onBackPressed() { back(); }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (!focus) return;
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());
            }
        } else getWindow().getDecorView().setSystemUiVisibility(5894);
    }
    @Override protected void onPause() {
        if (game != null) {
            game.evaluateJavascript("window.footballSleep?.()", null);
            game.onPause();
        }
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        if (game != null) { game.onResume(); game.evaluateJavascript("window.footballWake?.()", null); }
    }
    @Override protected void onDestroy() {
        root.removeCallbacks(timeout);
        if (game != null) { root.removeView(game); game.destroy(); game = null; }
        super.onDestroy();
    }
}
