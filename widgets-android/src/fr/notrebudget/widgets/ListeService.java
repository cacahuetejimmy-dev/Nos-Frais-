package fr.notrebudget.widgets;

import android.content.*;
import android.widget.*;
import java.util.*;

public class ListeService extends RemoteViewsService {
  @Override public RemoteViewsFactory onGetViewFactory(Intent i) { return new Lignes(getApplicationContext()); }
  static final class Lignes implements RemoteViewsFactory {
    final Context c; List<Modele.Produit> l = new ArrayList<>();
    Lignes(Context c) { this.c = c; }
    public void onCreate() { }
    public void onDestroy() { }
    public void onDataSetChanged() { l = Coffre.relie(c) ? Modele.liste(Coffre.vue(c), System.currentTimeMillis()) : new ArrayList<Modele.Produit>(); }
    public int getCount() { return l.size(); }
    public RemoteViews getViewAt(int i) { return i < l.size() ? Dessin.ligne(c, l.get(i)) : null; }
    public RemoteViews getLoadingView() { return null; }
    public int getViewTypeCount() { return 1; }
    public long getItemId(int i) { return i < l.size() ? l.get(i).k.hashCode() : i; }
    public boolean hasStableIds() { return true; }
  }
}
