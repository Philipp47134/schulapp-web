package app.iqschool;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import app.iqschool.plan.R;
import java.util.ArrayList;
import java.util.List;

/** Gemeinsames fuer beide Widget-Listen: fertige Zeilen vorhalten. */
abstract class Liste implements RemoteViewsService.RemoteViewsFactory {
    final Context c;
    private List<RemoteViews> zeilen = new ArrayList<RemoteViews>();

    Liste(Context c) {
        this.c = c;
    }

    abstract void fuellen(List<RemoteViews> zeilen) throws Exception;

    RemoteViews hinweis(String text) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.item_hinweis);
        v.setTextViewText(R.id.text, text);
        v.setOnClickFillInIntent(R.id.text, new Intent());
        return v;
    }

    @Override
    public void onDataSetChanged() {
        List<RemoteViews> neu = new ArrayList<RemoteViews>();
        try {
            fuellen(neu);
        } catch (Exception e) {
            neu.clear();
            neu.add(hinweis("Öffne die App einmal, damit der Plan neu geladen wird."));
        }
        zeilen = neu;
    }

    @Override
    public RemoteViews getViewAt(int i) {
        List<RemoteViews> z = zeilen;
        return i < z.size() ? z.get(i) : null;
    }

    @Override
    public int getCount() {
        return zeilen.size();
    }

    @Override
    public long getItemId(int i) {
        return i;
    }

    @Override
    public int getViewTypeCount() {
        return 3;
    }

    @Override
    public boolean hasStableIds() {
        return true;
    }

    @Override
    public RemoteViews getLoadingView() {
        return null;
    }

    @Override
    public void onCreate() {}

    @Override
    public void onDestroy() {}
}
