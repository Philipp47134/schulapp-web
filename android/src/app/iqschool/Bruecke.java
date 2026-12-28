package app.iqschool;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** Was die Webseite ueber window.IQ aufrufen kann. */
final class Bruecke {
    private static final int MAX_DATEI = 30 * 1024 * 1024;
    private final Context c;

    Bruecke(Context c) {
        this.c = c;
    }

    @JavascriptInterface
    public void setPlan(String json) {
        if (json == null || json.length() > 4 * 1024 * 1024) return;
        Planer.speichern(c, json);
        Planer.neuPlanen(c);
        Widgets.alle(c);
    }

    @JavascriptInterface
    public String haken() {
        return Planer.haken(c).toString();
    }

    @JavascriptInterface
    public String version() {
        return "2";
    }

    /** Legt eine von der Seite erzeugte Datei (z. B. .ics) im Ordner Downloads ab. */
    @JavascriptInterface
    public boolean datei(String name, String typ, String base64) {
        if (name == null || base64 == null || base64.length() > MAX_DATEI) return false;
        String sauber = name.replaceAll("[^\\p{L}\\p{N} ._-]", "_").replaceAll("^\\.+", "");
        if (sauber.isEmpty() || sauber.length() > 120) sauber = "iQschool.txt";
        boolean ok;
        try {
            byte[] daten = Base64.decode(base64, Base64.DEFAULT);
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, sauber);
                v.put(MediaStore.MediaColumns.MIME_TYPE, typ == null || typ.isEmpty() ? "application/octet-stream" : typ.split(";")[0]);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri u = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                schreiben(c.getContentResolver().openOutputStream(u), daten);
            } else {
                schreiben(new FileOutputStream(new File(c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), sauber)), daten);
            }
            ok = true;
        } catch (Exception e) {
            ok = false;
        }
        final String text = ok ? "Gespeichert in Downloads: " + sauber : "Datei konnte nicht gespeichert werden.";
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(c, text, Toast.LENGTH_LONG).show();
            }
        });
        return ok;
    }

    private static void schreiben(OutputStream o, byte[] daten) throws Exception {
        try {
            o.write(daten);
        } finally {
            o.close();
        }
    }
}
