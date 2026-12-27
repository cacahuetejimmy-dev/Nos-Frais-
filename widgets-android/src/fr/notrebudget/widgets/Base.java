package fr.notrebudget.widgets;

import android.appwidget.*;
import android.content.*;
import android.os.Bundle;

abstract class Base extends AppWidgetProvider {
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Actions.enFond(this, c.getApplicationContext(), true, false); }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { Actions.enFond(this, c.getApplicationContext(), false, false); }
}
