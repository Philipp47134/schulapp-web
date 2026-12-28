package app.iqschool;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import app.iqschool.plan.R;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Zeilen des Tagesplan-Widgets im Aussehen der App. Zeichen, Farben und Texte liefert die Webseite (Feld „w“). */
public final class TagesplanService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent i) {
        return new Zeilen(getApplicationContext(), i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
    }

    static final class Zeilen extends Liste {
        private static final int TEXT = 0xffdfe7ef, MATT = 0xff8fa1b2, FREI = 0xff5ff0b0;
        private static final int SCHMAL = 230;
        private final int id;

        Zeilen(Context c, int id) {
            super(c);
            this.id = id;
        }

        @Override
        void fuellen(List<RemoteViews> zeilen) throws Exception {
            String datum = LocalDate.now().toString();
            JSONObject plan = Planer.laden(c), tag = Planer.tag(plan, datum), haken = Planer.haken(c);
            JSONArray w = tag == null ? null : tag.optJSONArray("w");
            if (w == null) {
                zeilen.add(hinweis("Öffne die App einmal, damit der Plan geladen wird."));
                return;
            }
            LocalTime uhr = LocalTime.now();
            int jetzt = uhr.getHour() * 60 + uhr.getMinute();
            int breite = AppWidgetManager.getInstance(c).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            // Was laeuft, steht oben; Versaeumtes haengt unten dran.
            List<RemoteViews> spaeter = new ArrayList<RemoteViews>();
            for (int i = 0; i < w.length(); i++) {
                JSONObject b = w.getJSONObject(i);
                int von = b.getInt("von"), bis = b.getInt("bis");
                boolean tick = b.optBoolean("tick");
                Boolean neu = tick ? Planer.hakenNeu(haken, plan, datum, b.optString("k")) : null;
                boolean fertig = neu != null ? neu : b.optBoolean("done"), vorbei = Math.max(bis, von + 1) <= jetzt;
                // Vergangenes nur zeigen, wenn es noch offen ist oder gerade erst im Widget angetippt wurde.
                if (vorbei && (!tick || (fertig && neu == null))) continue;
                (vorbei ? spaeter : zeilen).add(zeile(b, datum, von, bis, tick, fertig, vorbei, !vorbei && von <= jetzt && bis > von, breite > 0 && breite < SCHMAL));
            }
            zeilen.addAll(spaeter);
            if (zeilen.isEmpty()) zeilen.add(hinweis("Für heute ist alles geschafft. 🌙"));
        }

        private RemoteViews zeile(JSONObject b, String datum, int von, int bis, boolean tick, boolean fertig, boolean vorbei, boolean laeuft, boolean schmal) {
            RemoteViews v = new RemoteViews(c.getPackageName(), schmal ? R.layout.item_block_schmal : R.layout.item_block);
            boolean frei = "frei".equals(b.optString("t"));
            int schrift = fertig || vorbei ? MATT : frei ? FREI : TEXT;
            v.setInt(R.id.zeile, "setBackgroundResource", laeuft ? R.drawable.zeile_jetzt : R.drawable.zeile_normal);
            v.setInt(R.id.streifen, "setColorFilter", frei ? 0xff33404c : farbe(b.optString("s"), MATT));
            v.setInt(R.id.streifen, "setImageAlpha", fertig || vorbei ? 110 : 255);
            v.setTextViewText(R.id.zeit, (schmal ? "" : laeuft ? "Jetzt · " : vorbei && !fertig ? "Noch offen · " : "") + Widgets.zeit(von) + (bis > von ? "–" + Widgets.zeit(bis) : ""));
            v.setTextColor(R.id.zeit, laeuft && !fertig ? 0xff00f2ff : MATT);
            String fach = b.optString("f"), titel = b.optString("n");
            int fachFarbe = farbe(b.optString("c"), 0xff00f2ff);
            boolean matt = fertig || vorbei;
            if (schmal) {
                // Wenig Breite: alles in einen Text, der umbrechen darf, damit nichts abgeschnitten wird.
                v.setTextViewText(R.id.text, zusammen(b.optString("z"), fach, titel, fachFarbe, matt));
            } else {
                v.setTextViewText(R.id.zeichen, b.optString("z"));
                v.setTextColor(R.id.zeichen, schrift);
                v.setTextViewText(R.id.text, titel);
                fach(v, fach, fachFarbe, matt);
            }
            v.setTextColor(R.id.text, schrift);
            v.setInt(R.id.text, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | (fertig ? Paint.STRIKE_THRU_TEXT_FLAG : 0));
            v.setOnClickFillInIntent(R.id.zeile, new Intent());
            if (tick) {
                v.setViewVisibility(R.id.haken, View.VISIBLE);
                v.setImageViewResource(R.id.haken, fertig ? R.drawable.haken_voll : R.drawable.haken_leer);
                v.setContentDescription(R.id.haken, (fertig ? "Fertig, zurücknehmen: " : "Abhaken: ") + b.optString("f") + " " + b.optString("n"));
                v.setOnClickFillInIntent(R.id.haken, new Intent().putExtra("k", b.optString("k")).putExtra("datum", datum).putExtra("an", !fertig));
            } else {
                v.setViewVisibility(R.id.haken, View.GONE);
            }
            return v;
        }

        private static CharSequence zusammen(String zeichen, String fach, String titel, int farbe, boolean matt) {
            SpannableStringBuilder t = new SpannableStringBuilder(zeichen).append(' ');
            if (!fach.isEmpty()) {
                int von = t.length();
                t.append('\u00a0').append(fach).append('\u00a0');
                t.setSpan(new BackgroundColorSpan(matt ? (farbe & 0xffffff) | 0x66000000 : farbe), von, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                t.setSpan(new ForegroundColorSpan(aufFarbe(farbe, matt)), von, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                t.setSpan(new StyleSpan(Typeface.BOLD), von, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                t.append(' ');
            }
            return t.append(titel);
        }

        private static int aufFarbe(int farbe, boolean matt) {
            double hell = (0.299 * Color.red(farbe) + 0.587 * Color.green(farbe) + 0.114 * Color.blue(farbe)) / 255;
            return matt ? TEXT : hell > 0.55 ? 0xff121920 : Color.WHITE;
        }

        /** Fach als farbiges Schild wie in der App; vor Android 12 nur als farbige Schrift. */
        private static void fach(RemoteViews v, String name, int farbe, boolean matt) {
            v.setViewVisibility(R.id.fach, name.isEmpty() ? View.GONE : View.VISIBLE);
            if (name.isEmpty()) return;
            v.setTextViewText(R.id.fach, name);
            if (Build.VERSION.SDK_INT >= 31) {
                int grund = matt ? (farbe & 0xffffff) | 0x66000000 : farbe;
                v.setColorStateList(R.id.fach, "setBackgroundTintList", ColorStateList.valueOf(grund));
                v.setTextColor(R.id.fach, aufFarbe(farbe, matt));
            } else {
                v.setInt(R.id.fach, "setBackgroundColor", Color.TRANSPARENT);
                v.setTextColor(R.id.fach, matt ? MATT : farbe);
            }
        }

        private static int farbe(String s, int sonst) {
            try {
                return Color.parseColor(s);
            } catch (Exception e) {
                return sonst;
            }
        }
    }
}
