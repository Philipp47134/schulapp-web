package app.iqschool;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

public final class TagesplanWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Widgets.tagesplan(c, m, ids);
    }

    /** Neue Groesse: schmale Widgets bekommen ein anderes Zeilen-Layout. */
    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle neu) {
        Widgets.tagesplan(c, m, new int[] {id});
    }
}
