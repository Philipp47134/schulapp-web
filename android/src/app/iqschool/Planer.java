package app.iqschool;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import app.iqschool.plan.R;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Speichert den Plan der Webseite, merkt sich Haken aus dem Widget und stellt die Wecker. */
final class Planer {
    private static final String PREFS = "iq";
    private static final int MAX_WECKER = 90;

    private Planer() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void speichern(Context c, String json) {
        prefs(c).edit().putString("plan", json).commit();
    }

    static JSONObject laden(Context c) {
        return lesen(prefs(c).getString("plan", null));
    }

    private static JSONObject lesen(String s) {
        if (s == null) return null;
        try {
            return new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    /** Der Plan eines Tages oder null. */
    static JSONObject tag(JSONObject plan, String datum) {
        JSONObject tage = plan == null ? null : plan.optJSONObject("tage");
        return tage == null ? null : tage.optJSONObject(datum);
    }

    // ---------- Haken aus dem Widget: {"2026-12-28": {"gw:g0": {"an": true, "t": 1798...}}} ----------

    static synchronized JSONObject haken(Context c) {
        JSONObject h = lesen(prefs(c).getString("haken", null));
        return h == null ? new JSONObject() : h;
    }

    static synchronized void hakenSetzen(Context c, String datum, String k, boolean an) {
        try {
            JSONObject h = haken(c);
            String grenze = LocalDate.now().minusDays(3).toString();
            List<String> alt = new ArrayList<String>();
            for (Iterator<String> i = h.keys(); i.hasNext(); ) {
                String d = i.next();
                if (d.compareTo(grenze) < 0) alt.add(d);
            }
            for (String d : alt) h.remove(d);
            JSONObject tag = h.optJSONObject(datum);
            if (tag == null) {
                tag = new JSONObject();
                h.put(datum, tag);
            }
            tag.put(k, new JSONObject().put("an", an).put("t", System.currentTimeMillis()));
            prefs(c).edit().putString("haken", h.toString()).commit();
        } catch (Exception e) {
            // Haken nicht gespeichert: das Widget zeigt weiter den alten Stand.
        }
    }

    /** Haken aus dem Widget, den die Webseite noch nicht kennt; sonst null. */
    static Boolean hakenNeu(JSONObject haken, JSONObject plan, String datum, String k) {
        JSONObject tag = haken.optJSONObject(datum);
        JSONObject h = tag == null ? null : tag.optJSONObject(k);
        if (h == null || plan == null || h.optLong("t") <= plan.optLong("zeit")) return null;
        return h.optBoolean("an");
    }

    // ---------- Wecker ----------

    private static final class Ereignis {
        final long zeit;
        final boolean notiz;
        final String titel, text, datum, k;

        Ereignis(long zeit, boolean notiz, String titel, String text, String datum, String k) {
            this.zeit = zeit;
            this.notiz = notiz;
            this.titel = titel;
            this.text = text;
            this.datum = datum;
            this.k = k;
        }
    }

    private static PendingIntent wecker(Context c, int nr, Intent extras) {
        Intent i = new Intent(c, WeckerReceiver.class).setAction("app.iqschool.WECKER");
        if (extras != null) i.putExtras(extras);
        return PendingIntent.getBroadcast(c, 2000 + nr, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static synchronized void neuPlanen(Context c) {
        SharedPreferences p = prefs(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        int alt = p.getInt("anzahl", 0);
        for (int i = 0; i < alt; i++) am.cancel(wecker(c, i, null));

        List<Ereignis> alle = new ArrayList<Ereignis>();
        JSONObject plan = laden(c);
        long jetzt = System.currentTimeMillis();
        boolean ton = plan == null || plan.optBoolean("ton", true);
        if (plan != null) sammeln(plan, jetzt, alle);
        Collections.sort(alle, new Comparator<Ereignis>() {
            @Override
            public int compare(Ereignis a, Ereignis b) {
                return Long.compare(a.zeit, b.zeit);
            }
        });

        boolean genau = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        long letzteMinute = -1;
        int n = 0;
        for (Ereignis e : alle) {
            if (n >= MAX_WECKER) break;
            if (!e.notiz) {
                long minute = e.zeit / 60000;
                if (minute == letzteMinute) continue;
                letzteMinute = minute;
            }
            Intent x = new Intent().putExtra("notiz", e.notiz).putExtra("titel", e.titel).putExtra("text", e.text)
                    .putExtra("ton", ton).putExtra("datum", e.datum).putExtra("k", e.k);
            PendingIntent pi = wecker(c, n++, x);
            if (genau) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, e.zeit, pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, e.zeit, pi);
        }
        p.edit().putInt("anzahl", n).apply();
    }

    private static void sammeln(JSONObject plan, long jetzt, List<Ereignis> alle) {
        JSONObject tage = plan.optJSONObject("tage");
        if (tage == null) return;
        boolean erinnern = plan.optBoolean("erinnern", true);
        for (Iterator<String> i = tage.keys(); i.hasNext(); ) {
            String datum = i.next();
            try {
                LocalDate d = LocalDate.parse(datum);
                JSONObject t = tage.getJSONObject(datum);
                JSONArray b = t.optJSONArray("b"), r = t.optJSONArray("r");
                dazu(alle, d, 0, jetzt, false, "", "", datum, "");
                for (int j = 0; b != null && j < b.length(); j++) {
                    dazu(alle, d, b.getJSONArray(j).getInt(0), jetzt, false, "", "", datum, "");
                    dazu(alle, d, b.getJSONArray(j).getInt(1), jetzt, false, "", "", datum, "");
                }
                for (int j = 0; erinnern && r != null && j < r.length(); j++) {
                    JSONArray x = r.getJSONArray(j);
                    dazu(alle, d, x.getInt(0), jetzt, true, x.getString(1), x.getString(2), datum, x.optString(3, ""));
                }
            } catch (Exception e) {
                // Ein fehlerhafter Tag darf die anderen nicht verhindern.
            }
        }
    }

    private static void dazu(List<Ereignis> alle, LocalDate d, int min, long jetzt, boolean notiz, String titel, String text, String datum, String k) {
        // Ueber die Uhrzeit statt „Mitternacht + Minuten“, damit es auch am Tag der Zeitumstellung stimmt.
        long zeit = d.plusDays(min / 1440).atTime(min % 1440 / 60, min % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if (zeit > jetzt) alle.add(new Ereignis(zeit, notiz, titel, text, datum, k));
    }

    // ---------- Benachrichtigungen ----------

    static boolean darfMelden(Context c) {
        return Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private static void kanal(NotificationManager nm, String id, String name, int wichtig, boolean stumm) {
        if (nm.getNotificationChannel(id) != null) return;
        NotificationChannel k = new NotificationChannel(id, name, wichtig);
        if (stumm) k.setSound(null, null);
        k.enableVibration(!"update".equals(id));
        nm.createNotificationChannel(k);
    }

    static void zeigen(Context c, String kanal, int nr, String titel, String text, PendingIntent ziel) {
        if (!darfMelden(c)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        kanal(nm, "erinnerung_ton", "Erinnerungen (mit Ton)", NotificationManager.IMPORTANCE_HIGH, false);
        kanal(nm, "erinnerung_stumm", "Erinnerungen (leise)", NotificationManager.IMPORTANCE_DEFAULT, true);
        kanal(nm, "update", "Neue Version der App", NotificationManager.IMPORTANCE_DEFAULT, true);
        nm.notify(nr, new Notification.Builder(c, kanal).setSmallIcon(R.drawable.ic_stat).setContentTitle(titel).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(ziel).setAutoCancel(true).build());
    }

    static void erinnern(Context c, String titel, String text, boolean ton) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        zeigen(c, ton ? "erinnerung_ton" : "erinnerung_stumm", (int) (System.currentTimeMillis() % 100000), titel, text, pi);
    }
}
