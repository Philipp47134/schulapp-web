package app.iqschool;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Nach Neustart, App-Update oder Zeitumstellung: Wecker und Widgets neu. */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Planer.neuPlanen(c);
        Widgets.alle(c);
    }
}
