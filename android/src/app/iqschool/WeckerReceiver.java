package app.iqschool;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Zu jedem Blockwechsel: Widgets neu zeichnen, eventuell erinnern. */
public final class WeckerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String k = text(i, "k");
        boolean fertig = !k.isEmpty() && Boolean.TRUE.equals(Planer.hakenNeu(Planer.haken(c), Planer.laden(c), text(i, "datum"), k));
        if (i.getBooleanExtra("notiz", false) && !fertig) Planer.erinnern(c, text(i, "titel"), text(i, "text"), i.getBooleanExtra("ton", true));
        Widgets.alle(c);
    }

    private static String text(Intent i, String name) {
        String s = i.getStringExtra(name);
        return s == null ? "" : s;
    }
}
