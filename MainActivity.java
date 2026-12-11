package org.example.maigretui;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

public class MainActivity extends Activity {
    static final String HOME = "http://127.0.0.1:8800/";
    static final String PERM = "com.termux.permission.RUN_COMMAND";
    static final int REQ_FILE = 1, REQ_PERM = 2;
    WebView wv;
    ValueCallback<Uri[]> fileCb;

    static final String ERROR_HTML =
        "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
        + "<style>body{font:16px sans-serif;background:#0f1115;color:#e8eaed;padding:24px}"
        + "a{display:block;margin:12px 0;padding:14px;border-radius:12px;background:#3b6cf6;color:#fff;"
        + "text-align:center;text-decoration:none;font-weight:600}a.g{background:#2a2e37}"
        + "code{background:#1a1d24;padding:2px 6px;border-radius:6px;word-break:break-all}</style></head><body>"
        + "<h2>Server isn't running</h2>"
        + "<p>Maigret runs inside Termux. Tap <b>Start server</b>, or start it yourself in Termux:</p>"
        + "<p><code>cd ~/maigret-ui &amp;&amp; MAIGRET_UI_PORT=8800 python maigret_ui.py</code></p>"
        + "<a href='app://start'>Start server</a>"
        + "<a class='g' href='app://termux'>Open Termux</a>"
        + "<a class='g' href='app://retry'>Try again</a></body></html>";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        wv = new WebView(this);
        setContentView(wv);
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUserAgentString(s.getUserAgentString() + " MaigretApp");
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return handle(r.getUrl());
            }
            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) {
                    v.loadDataWithBaseURL(HOME, ERROR_HTML, "text/html", "utf-8", null);
                }
            }
        });
        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    startActivityForResult(p.createIntent(), REQ_FILE);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }
        });
        wv.loadUrl(HOME);
    }

    boolean handle(Uri u) {
        String scheme = u.getScheme() == null ? "" : u.getScheme();
        String host = u.getHost() == null ? "" : u.getHost();
        if (scheme.equals("app")) {
            if (host.equals("start")) startServer();
            else if (host.equals("termux")) openTermux();
            else wv.loadUrl(HOME);
            return true;
        }
        if (host.equals("127.0.0.1") || host.equals("localhost")) return false;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (Exception e) {
            toast("Could not open link");
        }
        return true;
    }

    void openTermux() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.termux");
        if (i != null) startActivity(i);
        else toast("Termux not found");
    }

    void startServer() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{PERM}, REQ_PERM);
            return;
        }
        try {
            Intent i = new Intent("com.termux.RUN_COMMAND");
            i.setClassName("com.termux", "com.termux.app.RunCommandService");
            i.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
            i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-lc",
                "cd ~/maigret-ui && MAIGRET_UI_PORT=8800 nohup python maigret_ui.py >/dev/null 2>&1 &"});
            i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true);
            startService(i);
            toast("Starting server…");
            new Handler(Looper.getMainLooper()).postDelayed(() -> wv.loadUrl(HOME), 4000);
        } catch (Exception e) {
            toast("Could not start it from here. Start it in Termux instead.");
        }
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] p, int[] g) {
        if (rc != REQ_PERM) return;
        if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) startServer();
        else toast("Permission denied. Start the server from Termux instead.");
    }

    @Override
    protected void onActivityResult(int rc, int res, Intent data) {
        if (rc == REQ_FILE && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        } else {
            super.onActivityResult(rc, res, data);
        }
    }

    @Override
    public void onBackPressed() {
        if (wv.canGoBack()) wv.goBack();
        else super.onBackPressed();
    }

    void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_LONG).show();
    }
}
