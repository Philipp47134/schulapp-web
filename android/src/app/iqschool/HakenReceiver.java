package app.iqschool;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Tippen auf eine Zeile im Widget: abhaken oder die App oeffnen. */
public final class HakenReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String k = i.getStringExtra("k"), datum = i.getStringExtra("datum");
        if (k == null || datum == null) {
            c.startActivity(new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        Planer.hakenSetzen(c, datum, k, i.getBooleanExtra("an", true));
        Widgets.alle(c);
    }
}
