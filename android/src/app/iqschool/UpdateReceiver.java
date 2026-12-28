package app.iqschool;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/** Android meldet, ob es die neue Version still einspielt oder eine Bestaetigung will. */
public final class UpdateReceiver extends BroadcastReceiver {
    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context c, Intent i) {
        if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE) != PackageInstaller.STATUS_PENDING_USER_ACTION) return;
        Intent frage = i.getParcelableExtra(Intent.EXTRA_INTENT);
        if (frage == null) return;
        PendingIntent pi = PendingIntent.getActivity(c, 5, frage.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Planer.zeigen(c, "update", 200000, "Neue Version der App", "Tippen zum Installieren.", pi);
    }
}
