package app.iqschool;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONObject;

/**
 * Haelt die App-Huelle selbst aktuell. Neben der Webseite liegt app/version.json:
 * {"code": 4, "datei": "iqschool-4.apk", "sha256": "..."}.
 * Geladen wird im Hintergrund, eingespielt beim Verlassen der App. Android nimmt nur Dateien mit derselben Signatur an.
 */
final class Update {
    private static final long PAUSE = 60 * 60 * 1000L;
    private static final int MAX = 40 * 1024 * 1024;
    private static boolean laeuft;

    private Update() {}

    private static File datei(Context c) {
        return new File(c.getCacheDir(), "update.apk");
    }

    static void suchen(final Activity a) {
        final Context c = a.getApplicationContext();
        long jetzt = System.currentTimeMillis();
        synchronized (Update.class) {
            if (laeuft || Math.abs(jetzt - Planer.prefs(c).getLong("updateZeit", 0)) < PAUSE) return;
            laeuft = true;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (laden(c)) a.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            erlaubnis(a);
                        }
                    });
                    Planer.prefs(c).edit().putLong("updateZeit", System.currentTimeMillis()).apply();
                } catch (Exception e) {
                    // Kein Netz oder unvollstaendig: beim naechsten Oeffnen wieder.
                } finally {
                    synchronized (Update.class) {
                        laeuft = false;
                    }
                }
            }
        }).start();
    }

    /** Laedt eine neuere Version; true, wenn sie geprueft bereitliegt. */
    private static boolean laden(Context c) throws Exception {
        JSONObject v = new JSONObject(new String(holen(MainActivity.SEITE + "app/version.json?" + System.currentTimeMillis(), 10000), "UTF-8"));
        String name = v.getString("datei");
        if (v.getInt("code") <= eigene(c) || !name.matches("[A-Za-z0-9._-]+\\.apk")) {
            datei(c).delete();
            return false;
        }
        if (bereit(c)) return true;
        byte[] apk = holen(MainActivity.SEITE + "app/" + name, MAX);
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(apk)) hex.append(String.format("%02x", b));
        if (!hex.toString().equalsIgnoreCase(v.getString("sha256"))) return false;
        File teil = new File(c.getCacheDir(), "update.teil");
        OutputStream o = new FileOutputStream(teil);
        try {
            o.write(apk);
        } finally {
            o.close();
        }
        return teil.renameTo(datei(c)) && bereit(c);
    }

    private static byte[] holen(String url, int max) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setUseCaches(false);
        try {
            if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode());
            InputStream i = h.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] p = new byte[16384];
            for (int n; (n = i.read(p)) > 0; ) {
                o.write(p, 0, n);
                if (o.size() > max) throw new Exception("zu gross");
            }
            return o.toByteArray();
        } finally {
            h.disconnect();
        }
    }

    private static long eigene(Context c) throws Exception {
        return code(c.getPackageManager().getPackageInfo(c.getPackageName(), 0));
    }

    @SuppressWarnings("deprecation")
    private static long code(PackageInfo p) {
        return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
    }

    /** Liegt eine neuere Version dieser App bereit? */
    private static boolean bereit(Context c) throws Exception {
        if (!datei(c).exists()) return false;
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(datei(c).getPath(), 0);
        return p != null && c.getPackageName().equals(p.packageName) && code(p) > eigene(c);
    }

    /** Einmalig noetig: Android laesst Apps nur mit dieser Erlaubnis etwas installieren. */
    private static void erlaubnis(final Activity a) {
        if (a.isFinishing() || a.isDestroyed() || a.getPackageManager().canRequestPackageInstalls()) return;
        new AlertDialog.Builder(a).setTitle("Neue Version der App")
                .setMessage("Erlaube einmal „Aus dieser Quelle zulassen“. Danach aktualisiert sich die App selbst.")
                .setNegativeButton("Später", null)
                .setPositiveButton("Erlauben", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        try {
                            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
                        } catch (Exception e) {
                            // Einstellung auf diesem Geraet nicht direkt erreichbar.
                        }
                    }
                }).show();
    }

    /** Beim Verlassen der App: bereitliegende Version einspielen. */
    static void einspielen(final Context c) {
        synchronized (Update.class) {
            if (laeuft) return;
            laeuft = true;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (bereit(c) && c.getPackageManager().canRequestPackageInstalls()) uebergeben(c);
                } catch (Exception e) {
                    // Beim naechsten Verlassen wieder.
                } finally {
                    synchronized (Update.class) {
                        laeuft = false;
                    }
                }
            }
        }).start();
    }

    private static void uebergeben(Context c) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo s : pi.getMySessions()) pi.abandonSession(s.getSessionId());
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int nr = pi.createSession(p);
        PackageInstaller.Session s = pi.openSession(nr);
        try {
            OutputStream o = s.openWrite("app", 0, datei(c).length());
            InputStream i = new FileInputStream(datei(c));
            try {
                byte[] b = new byte[16384];
                for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n);
                s.fsync(o);
            } finally {
                i.close();
                o.close();
            }
            // Veraenderbar, weil Android das Ergebnis dazuschreibt; das Ziel ist fest vorgegeben.
            PendingIntent antwort = PendingIntent.getBroadcast(c, 4, new Intent(c, UpdateReceiver.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
            s.commit(antwort.getIntentSender());
        } finally {
            s.close();
        }
    }
}
