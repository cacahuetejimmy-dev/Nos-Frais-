package fr.notrebudget.widgets;

import android.content.*;
import org.json.*;

/** Les gestes faits dans les widgets : cocher, consommé, jeté, annuler, actualiser. */
public class Actions extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    c = c.getApplicationContext(); String a = i.getAction(); if (a == null || !Coffre.relie(c)) return;
    SharedPreferences p = Coffre.p(c);
    try {
      long t = System.currentTimeMillis();
      if (a.equals("coche")) Coffre.geste(c, new JSONObject().put("t", "ck").put("k", i.getStringExtra("k")).put("n", i.getStringExtra("n")).put("ck", i.getBooleanExtra("ck", true)).put("ts", t));
      else if (a.equals("mange") || a.equals("jete")) {
        Coffre.geste(c, new JSONObject().put("t", "use").put("id", i.getStringExtra("id")).put("i", i.getStringExtra("i")).put("v", a).put("d", Modele.jour(t)));
        p.edit().putString("fait", new JSONObject().put("id", i.getStringExtra("id")).put("i", i.getStringExtra("i")).put("n", i.getStringExtra("n")).put("v", a).put("at", t).toString()).apply();
      } else if (a.equals("annule")) {
        JSONObject f = new JSONObject(p.getString("fait", "{}")); p.edit().remove("fait").apply();
        if (f.has("id")) Coffre.geste(c, new JSONObject().put("t", "unuse").put("id", f.getString("id")).put("i", f.getString("i")));
      } else if (a.equals("suite")) { p.edit().remove("fait").apply(); }
    } catch (JSONException e) { return; }
    enFond(this, c, true, true);
  }
  static void enFond(BroadcastReceiver r, final Context c, final boolean reseau, final boolean vite) {
    final PendingResult pr = r.goAsync();
    new Thread() { public void run() {
      try {
        Dessin.tout(c);
        if (reseau && Coffre.relie(c)) { SyncJob.programmer(c); SyncJob.bientot(c, vite); }
      } finally { if (pr != null) pr.finish(); }
    } }.start();
  }
}
