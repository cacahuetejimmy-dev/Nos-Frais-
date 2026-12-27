package fr.notrebudget.widgets;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import org.json.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class Dessin {
  /** Depuis Android 12, les lignes partent avec le reste du widget. Avec l'ancienne méthode (service + notify), Android récent peut remettre l'ancien titre par-dessus le nouveau. */
  static final boolean DIRECT = android.os.Build.VERSION.SDK_INT >= 31;
  static final String APPLI = "https://cacahuetejimmy-dev.github.io/Nos-Frais-/";
  static final int ENCRE = 0xff1c1a17, BRIQUE = 0xffb4472a, VERT = 0xff2f6b3a, GRIS = 0xff665e53;

  /** un seul dessin à la fois : le dernier affiché est toujours le plus récent */
  static synchronized void tout(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c); Map<String, JSONObject> v = null; long now = System.currentTimeMillis();
    Class<?>[] K = {WDicter.class, WMois.class, WFinir.class, WListe.class};
    for (int i = 0; i < 4; i++) {
      int[] ids = m.getAppWidgetIds(new ComponentName(c, K[i])); if (ids == null || ids.length == 0) continue;
      if (v == null) v = Coffre.vue(c);
      m.updateAppWidget(ids, i == 0 ? dicter(c, v, now) : i == 1 ? mois(c, v, now) : i == 2 ? finir(c, v, now) : liste(c, v, now));
      if (i == 3 && !DIRECT) m.notifyAppWidgetViewDataChanged(ids, R.id.lv);
    }
  }

  // ---------- liens ----------
  static final int FIXE = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
  static Intent versAppli(String h) { return new Intent(Intent.ACTION_VIEW, Uri.parse(APPLI + "#" + h)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }
  static PendingIntent appli(Context c, String h) { return PendingIntent.getActivity(c, 0, versAppli(h), FIXE); }
  static PendingIntent relier(Context c) { return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), FIXE); }
  static PendingIntent micro(Context c) { return PendingIntent.getActivity(c, 0, new Intent(c, DictActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FIXE); }
  static PendingIntent geste(Context c, String a, Modele.Frais f) {
    Intent i = new Intent(c, Actions.class).setAction(a); if (f != null) i.putExtra("id", f.id).putExtra("i", "" + f.i).putExtra("n", f.n);
    return PendingIntent.getBroadcast(c, 0, i, FIXE);
  }

  // ---------- titres dans les polices de l'appli ----------
  static Typeface playfair, caveat;
  static Bitmap titre(Context c, String s, boolean main, float sp, int couleur) {
    if (playfair == null) { playfair = Typeface.createFromAsset(c.getAssets(), "playfair.ttf"); caveat = Typeface.createFromAsset(c.getAssets(), "caveat.ttf"); }
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); p.setTypeface(main ? caveat : playfair); p.setColor(couleur);
    p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, sp, c.getResources().getDisplayMetrics()));
    if (!main) p.setFontFeatureSettings("'lnum'");
    Rect r = new Rect(); p.getTextBounds(s, 0, s.length(), r); Paint.FontMetrics f = p.getFontMetrics(); float haut = Math.min(-r.top, -f.ascent) , bas = Math.max(r.bottom, f.descent * .6f);
    if (haut < p.getTextSize() * .74f) haut = p.getTextSize() * .74f;
    Bitmap b = Bitmap.createBitmap((int) Math.ceil(Math.max(r.right, p.measureText(s))) + 2, (int) Math.ceil(haut + bas) + 2, Bitmap.Config.ARGB_8888);
    new Canvas(b).drawText(s, 1 - Math.min(0, r.left), haut + 1, p); return b;
  }
  static void image(RemoteViews r, int id, Bitmap b, String dit) { r.setImageViewBitmap(id, b); r.setContentDescription(id, dit); }
  static String pl(int n, String s) { return n + " " + s + (n > 1 ? "s" : ""); }
  static int reste(List<Modele.Produit> l) { int n = 0; for (Modele.Produit p : l) if (!p.ck) n++; return n; }

  // ---------- les 4 widgets ----------
  static RemoteViews dicter(Context c, Map<String, JSONObject> v, long now) {
    RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.w_dicter); boolean ok = Coffre.relie(c);
    image(r, R.id.titre, titre(c, ok ? "Dicter la liste" : "Relier le widget", true, 25, ENCRE), ok ? "Dicter la liste de courses" : "Relier le widget");
    int n = ok ? reste(Modele.liste(v, now)) : 0; r.setTextViewText(R.id.sous, !ok ? "Touchez ici" : n == 0 ? "Liste vide" : pl(n, "produit") + " noté" + (n > 1 ? "s" : ""));
    r.setOnClickPendingIntent(android.R.id.background, ok ? micro(c) : relier(c)); return r;
  }
  static RemoteViews mois(Context c, Map<String, JSONObject> v, long now) {
    RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.w_mois); boolean ok = Coffre.relie(c); Modele.Mois m = Modele.mois(v, now);
    r.setTextViewText(R.id.rub, ("Dépensé en " + m.nom).toUpperCase(Locale.FRENCH));
    String t = ok ? Modele.eur(m.total) : "– €"; image(r, R.id.total, titre(c, t, false, 38, ENCRE), t);
    String cmp = ""; int coul = GRIS;
    if (!ok) cmp = "Touchez ici pour relier vos comptes";
    else if (m.total > 0 && m.avant > 0) { long d = m.total - m.avant; boolean egal = Math.abs(d) < 100; cmp = egal ? "Autant qu'en " + m.nomAvant : "Pour le moment, " + Modele.eurR(d) + (d > 0 ? " de plus" : " de moins") + " qu'en " + m.nomAvant; coul = egal ? GRIS : d > 0 ? BRIQUE : VERT; }
    else if (m.total == 0) cmp = "Aucune dépense ce mois-ci";
    r.setTextViewText(R.id.cmp, cmp); r.setTextColor(R.id.cmp, coul); r.setViewVisibility(R.id.cmp, cmp.isEmpty() ? View.GONE : View.VISIBLE);
    boolean b = ok && m.budget > 0; r.setViewVisibility(R.id.jauge, b ? View.VISIBLE : View.GONE);
    if (b) { int pc = (int) Math.round(m.total * 100.0 / m.budget); r.setProgressBar(R.id.jauge, 100, Math.min(100, pc), false); long x = m.budget - m.total; r.setTextViewText(R.id.g, pc + " % du budget"); r.setTextViewText(R.id.d, x >= 0 ? "Reste " + Modele.eur(x) : "Dépassé de " + Modele.eur(-x)); r.setTextColor(R.id.d, x >= 0 ? GRIS : BRIQUE); }
    else { r.setTextViewText(R.id.g, ok && m.tickets > 0 ? pl(m.tickets, "ticket") + " ce mois-ci" : ""); r.setTextViewText(R.id.d, ""); }
    r.setViewVisibility(R.id.photo, ok ? View.VISIBLE : View.GONE);
    r.setOnClickPendingIntent(android.R.id.background, ok ? appli(c, "depenses") : relier(c)); r.setOnClickPendingIntent(R.id.photo, appli(c, "accueil")); return r;
  }
  static RemoteViews finir(Context c, Map<String, JSONObject> v, long now) {
    RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.w_finir); boolean ok = Coffre.relie(c); List<Modele.Frais> l = ok ? Modele.aFinir(v, now) : new ArrayList<Modele.Frais>();
    JSONObject f = null; try { f = new JSONObject(Coffre.p(c).getString("fait", "")); if (now - f.optLong("at") > 10 * 60000) f = null; } catch (JSONException e) { }
    boolean deux = true; r.setOnClickPendingIntent(R.id.corps, ok ? appli(c, "frigo") : relier(c));
    if (ok && f != null) {
      r.setTextViewText(R.id.nom, f.optString("n")); r.setTextViewText(R.id.sous, "jete".equals(f.optString("v")) ? "noté : jeté" : "noté : consommé");
      r.setTextViewText(R.id.b1, l.isEmpty() ? "OK" : "Suivant"); r.setTextViewText(R.id.b2, "Annuler"); r.setOnClickPendingIntent(R.id.b1, geste(c, "suite", null)); r.setOnClickPendingIntent(R.id.b2, geste(c, "annule", null));
    } else if (!l.isEmpty()) {
      Modele.Frais x = l.get(0); int n = l.size() - 1; r.setTextViewText(R.id.nom, x.n); r.setTextViewText(R.id.sous, Modele.quand(x.reste) + (n > 0 ? " · et " + n + (n > 1 ? " autres" : " autre") : ""));
      r.setTextViewText(R.id.b1, "Consommé"); r.setTextViewText(R.id.b2, "Jeté"); r.setOnClickPendingIntent(R.id.b1, geste(c, "mange", x)); r.setOnClickPendingIntent(R.id.b2, geste(c, "jete", x));
    } else { deux = false; r.setTextViewText(R.id.nom, ok ? "Rien d'urgent dans le frigo" : "Touchez ici pour relier"); r.setTextViewText(R.id.sous, ok ? "Bravo !" : "Une seule fois suffit"); }
    r.setViewVisibility(R.id.b1, deux ? View.VISIBLE : View.GONE); r.setViewVisibility(R.id.b2, deux ? View.VISIBLE : View.GONE); return r;
  }
  static RemoteViews liste(Context c, Map<String, JSONObject> v, long now) {
    RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.w_liste); boolean ok = Coffre.relie(c); List<Modele.Produit> l = ok ? Modele.liste(v, now) : new ArrayList<Modele.Produit>();
    int n = reste(l); String t = !ok ? "À relier" : l.isEmpty() ? "Rien à acheter" : n == 0 ? "Tout est pris" : pl(n, "produit"); image(r, R.id.titre, titre(c, t, false, 26, ENCRE), t);
    long maj = Coffre.p(c).getLong("maj", 0); r.setTextViewText(R.id.maj, ok && maj > 0 ? "↻ " + new SimpleDateFormat("H:mm", Locale.FRENCH).format(new Date(maj)) : ""); r.setContentDescription(R.id.maj, "Actualiser");
    r.setOnClickPendingIntent(R.id.maj, geste(c, "actualise", null)); r.setOnClickPendingIntent(R.id.mic, ok ? micro(c) : relier(c)); r.setOnClickPendingIntent(R.id.tete, ok ? appli(c, "frigo") : relier(c));
    r.setTextViewText(R.id.vide, ok ? "Touchez le micro et dites\nce qu'il vous manque." : "Touchez le micro pour relier\nle widget à votre budget."); r.setEmptyView(R.id.lv, R.id.vide);
    if (DIRECT) lignes(c, r, l); else r.setRemoteAdapter(R.id.lv, new Intent(c, ListeService.class));
    r.setPendingIntentTemplate(R.id.lv, PendingIntent.getBroadcast(c, 1, new Intent(c, Actions.class).setAction("coche"), PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)));
    return r;
  }
  private static void lignes(Context c, RemoteViews r, List<Modele.Produit> l) {
    RemoteViews.RemoteCollectionItems.Builder b = new RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1);
    for (int i = 0; i < l.size() && i < 150; i++) b.addItem(l.get(i).k.hashCode(), ligne(c, l.get(i)));
    r.setRemoteAdapter(R.id.lv, b.build());
  }
  static RemoteViews ligne(Context c, Modele.Produit p) {
    RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.ligne); r.setImageViewResource(R.id.coche, p.ck ? R.drawable.case_1 : R.drawable.case_0); r.setContentDescription(R.id.coche, p.ck ? "Pris" : "À prendre");
    r.setTextViewText(R.id.nom, Modele.maj(p.n)); r.setTextColor(R.id.nom, p.ck ? GRIS : ENCRE); r.setInt(R.id.nom, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | (p.ck ? Paint.STRIKE_THRU_TEXT_FLAG : 0)); r.setTextViewText(R.id.q, p.q > 1 ? "× " + p.q : "");
    r.setOnClickFillInIntent(R.id.ligne, new Intent().putExtra("k", p.k).putExtra("n", p.n).putExtra("ck", !p.ck)); return r;
  }
}
