package app.iqschool;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import app.iqschool.plan.R;
import java.time.LocalDate;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Stundenplan Mo–Fr, heutige Spalte hervorgehoben. */
public final class StundenplanService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent i) {
        return new Zeilen(getApplicationContext());
    }

    static final class Zeilen extends Liste {
        private static final int[] FELDER = {R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5};

        Zeilen(Context c) {
            super(c);
        }

        @Override
        void fuellen(List<RemoteViews> zeilen) throws Exception {
            JSONObject plan = Planer.laden(c), sp = plan == null ? null : plan.optJSONObject("sp");
            JSONArray raster = sp == null ? null : sp.optJSONArray("raster");
            if (raster == null || raster.length() == 0) {
                zeilen.add(hinweis("Öffne die App einmal, damit der Stundenplan geladen wird."));
                return;
            }
            JSONObject tage = sp.optJSONObject("tage");
            zeilen.add(zeile(new String[] {"", "Mo", "Di", "Mi", "Do", "Fr"}, true));
            for (int i = 0; i < raster.length(); i++) {
                String[] z = new String[6];
                z[0] = (i + 1) + " " + raster.getJSONArray(i).getString(0);
                for (int t = 1; t < 6; t++) {
                    JSONObject tag = tage == null ? null : tage.optJSONObject(String.valueOf(t));
                    z[t] = tag == null ? "" : tag.optString(String.valueOf(i + 1), "");
                }
                zeilen.add(zeile(z, false));
            }
        }

        private RemoteViews zeile(String[] z, boolean kopf) {
            int heute = LocalDate.now().getDayOfWeek().getValue();
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.item_stunde);
            for (int i = 0; i < 6; i++) {
                v.setTextViewText(FELDER[i], z[i]);
                v.setTextColor(FELDER[i], i > 0 && i == heute ? 0xff00f2ff : i == 0 || kopf ? 0xff8fa1b2 : 0xffdfe7ef);
            }
            v.setOnClickFillInIntent(R.id.zeile, new Intent());
            return v;
        }
    }
}
