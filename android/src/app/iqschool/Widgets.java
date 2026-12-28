package app.iqschool;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import app.iqschool.plan.R;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

final class Widgets {
    private Widgets() {}

    static void alle(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        tagesplan(c, m, m.getAppWidgetIds(new ComponentName(c, TagesplanWidget.class)));
        stundenplan(c, m, m.getAppWidgetIds(new ComponentName(c, StundenplanWidget.class)));
    }

    static void tagesplan(Context c, AppWidgetManager m, int[] ids) {
        if (ids.length == 0) return;
        LocalDate h = LocalDate.now();
        String titel = h.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.GERMAN).replace(".", "") + " " + h.getDayOfMonth() + "." + h.getMonthValue() + ".";
        zeichnen(c, m, ids, TagesplanService.class, titel, fortschritt(c, h.toString()));
    }

    static void stundenplan(Context c, AppWidgetManager m, int[] ids) {
        if (ids.length > 0) zeichnen(c, m, ids, StundenplanService.class, "Stundenplan", "");
    }

    static String fortschritt(Context c, String datum) {
        JSONObject plan = Planer.laden(c), tag = Planer.tag(plan, datum), haken = Planer.haken(c);
        JSONArray w = tag == null ? null : tag.optJSONArray("w");
        int alle = 0, fertig = 0;
        for (int i = 0; w != null && i < w.length(); i++) {
            JSONObject b = w.optJSONObject(i);
            if (b == null || !b.optBoolean("tick")) continue;
            Boolean neu = Planer.hakenNeu(haken, plan, datum, b.optString("k"));
            alle++;
            if (neu != null ? neu : b.optBoolean("done")) fertig++;
        }
        return alle == 0 ? "" : fertig + "/" + alle + " ✓";
    }

    private static void zeichnen(Context c, AppWidgetManager m, int[] ids, Class<?> dienst, String titel, String stand) {
        PendingIntent oeffnen = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // Veraenderbar, weil jede Zeile ihre eigenen Angaben ergaenzt; das Ziel ist fest vorgegeben.
        PendingIntent zeile = PendingIntent.getBroadcast(c, 3, new Intent(c, HakenReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_liste);
            v.setTextViewText(R.id.titel, titel);
            v.setTextViewText(R.id.stand, stand);
            v.setOnClickPendingIntent(R.id.kopf, oeffnen);
            Intent i = new Intent(c, dienst).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            i.setData(Uri.parse(i.toUri(Intent.URI_INTENT_SCHEME)));
            v.setRemoteAdapter(R.id.liste, i);
            v.setPendingIntentTemplate(R.id.liste, zeile);
            m.updateAppWidget(id, v);
        }
        m.notifyAppWidgetViewDataChanged(ids, R.id.liste);
    }

    static String zeit(int min) {
        return String.format(Locale.ROOT, "%02d:%02d", min / 60 % 24, min % 60);
    }
}
