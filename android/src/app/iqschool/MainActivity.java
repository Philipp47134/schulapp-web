package app.iqschool;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Zeigt die Webseite. Alles, was sich oft aendert, steckt in der Webseite und ist damit immer aktuell. */
public final class MainActivity extends Activity {
    static final String HOST = "philipp47134.github.io", SEITE = "https://" + HOST + "/schulapp-web/";
    private static final int DATEI = 7;
    private static final String OFFLINE = "<meta name=viewport content='width=device-width'><body style='background:#121920;color:#dfe7ef;font:17px sans-serif;"
            + "display:flex;flex-direction:column;align-items:center;justify-content:center;height:90vh;text-align:center'><p>Keine Verbindung zum Internet.</p>"
            + "<a href='" + SEITE + "' style='background:#00f2ff;color:#121920;padding:12px 24px;border-radius:12px;text-decoration:none'>Nochmal versuchen</a>";
    private WebView web;
    private ValueCallback<Uri[]> auswahl;

    @Override
    protected void onCreate(Bundle stand) {
        super.onCreate(stand);
        int grund = Color.parseColor("#121920");
        getWindow().setStatusBarColor(grund);
        getWindow().setNavigationBarColor(grund);
        web = new WebView(this);
        web.setBackgroundColor(grund);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bruecke(getApplicationContext()), "IQ");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                Uri u = r.getUrl();
                if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) return false;
                if ("https".equals(u.getScheme()) || "http".equals(u.getScheme()) || "mailto".equals(u.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (Exception e) {
                        // Keine App fuer diesen Link vorhanden.
                    }
                }
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) v.loadDataWithBaseURL(null, OFFLINE, "text/html", "utf-8", null);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> antwort, FileChooserParams p) {
                if (auswahl != null) auswahl.onReceiveValue(null);
                auswahl = antwort;
                try {
                    // Alle Dateien zeigen: Android kennt Endungen wie .ics oft nicht.
                    startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE), DATEI);
                    return true;
                } catch (Exception e) {
                    auswahl = null;
                    return false;
                }
            }
        });
        if (stand == null || web.restoreState(stand) == null) web.loadUrl(SEITE);
        if (Build.VERSION.SDK_INT >= 33 && !Planer.darfMelden(this)) requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override
    protected void onActivityResult(int code, int ergebnis, Intent daten) {
        if (code != DATEI || auswahl == null) return;
        auswahl.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(ergebnis, daten));
        auswahl = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        web.evaluateJavascript("if(window.iqAndroidHolen)iqAndroidHolen()", null);
        Widgets.alle(getApplicationContext());
        Update.suchen(this);
    }

    @Override
    protected void onPause() {
        web.evaluateJavascript("if(window.iqAndroidSenden)iqAndroidSenden()", null);
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        Update.einspielen(getApplicationContext());
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        web.saveState(b);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
