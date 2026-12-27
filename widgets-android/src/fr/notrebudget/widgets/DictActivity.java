package fr.notrebudget.widgets;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.speech.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** La petite fenêtre qui écoute, note, puis montre ce qui est parti sur la liste. */
public class DictActivity extends Activity implements RecognitionListener {
  private final Handler h = new Handler(Looper.getMainLooper());
  private SpeechRecognizer sr; private LinearLayout l; private TextView dit; private View halo; private String txt = "", partiel = ""; private boolean ecoute, fin;
  private final List<JSONObject> notes = Collections.synchronizedList(new ArrayList<JSONObject>());

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); FrameLayout f = new FrameLayout(this); l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER_HORIZONTAL); l.setBackgroundResource(R.drawable.feuille); l.setClickable(true);
    int p = Vues.dp(this, 22), m = Vues.dp(this, 14); l.setPadding(p, p, p, p); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM); q.setMargins(m, m, m, m); f.addView(l, q);
    f.setFitsSystemWindows(true); f.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } }); setContentView(f);
    if (!Coffre.relie(this)) { startActivity(new Intent(this, MainActivity.class)); finish(); return; }
    demarrer();
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (!ecoute) demarrer(); }
  private void demarrer() {
    txt = ""; partiel = "";
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { message("Un instant…", "Autorisez le micro pour dicter votre liste.", false); requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); return; }
    if (!SpeechRecognizer.isRecognitionAvailable(this)) { message("La dictée n'est pas disponible", "Ce téléphone n'a pas de reconnaissance vocale. Installez ou activez l'appli Google, puis recommencez.", false); return; }
    peindreEcoute(); ecouter();
  }
  @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) demarrer(); else if (r.length > 0) message("Je n'ai pas accès au micro", "Autorisez le micro pour « Widgets Notre budget » dans les réglages du téléphone, puis recommencez.", true); }

  // ---------- écoute ----------
  private void ecouter() {
    ecoute = true; fin = false; partiel = ""; if (sr == null) { sr = SpeechRecognizer.createSpeechRecognizer(this); sr.setRecognitionListener(this); }
    sr.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName()).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L));
  }
  private static String premier(Bundle b) { ArrayList<String> a = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return a == null || a.isEmpty() || a.get(0) == null ? "" : a.get(0).trim(); }
  private void joindre(String s) { if (!s.isEmpty()) txt = txt.isEmpty() ? s : txt + ", " + s; partiel = ""; montrer(); }
  private void montrer() { String s = txt.isEmpty() ? partiel : partiel.isEmpty() ? txt : txt + ", " + partiel; if (dit != null && !s.isEmpty()) dit.setText("« " + s + " »"); }
  @Override public void onPartialResults(Bundle b) { if (!ecoute) return; String s = premier(b); if (!s.isEmpty()) { partiel = s; montrer(); } }
  /** Une pause ne coupe pas la dictée : on garde ce qui est dit et on réécoute, jusqu'au silence ou à « C'est tout ». */
  @Override public void onResults(Bundle b) { if (!ecoute) return; String s = premier(b); joindre(s.isEmpty() ? partiel : s); if (fin || s.isEmpty()) noter(); else ecouter(); }
  @Override public void onError(int e) {
    if (!ecoute) return; joindre(partiel); if (!txt.isEmpty()) { noter(); return; } ecoute = false;
    if (e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == SpeechRecognizer.ERROR_SERVER) message("Pas de connexion", "La dictée a besoin d'internet. Réessayez dans un instant.", true);
    else if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) message("Je n'ai pas accès au micro", "Autorisez le micro dans les réglages du téléphone, aussi pour l'appli Google.", true);
    else if (e == 12 || e == 13) message("Le français manque", "Ajoutez le français dans la saisie vocale Google, puis recommencez.", true);
    else message("Je n'ai rien entendu", "Parlez près du téléphone, puis recommencez.", true);
  }
  @Override public void onRmsChanged(float r) { if (halo != null) { float s = 1 + Math.max(0, Math.min(10, r)) / 35; halo.setScaleX(s); halo.setScaleY(s); } }
  @Override public void onReadyForSpeech(Bundle b) { }
  @Override public void onBeginningOfSpeech() { }
  @Override public void onBufferReceived(byte[] b) { }
  @Override public void onEndOfSpeech() { }
  @Override public void onEvent(int t, Bundle b) { }
  private void cestTout() { if (!ecoute || fin) return; fin = true; sr.stopListening(); h.postDelayed(new Runnable() { public void run() { if (ecoute && fin) { joindre(partiel); if (txt.isEmpty()) { ecoute = false; sr.cancel(); message("Je n'ai rien entendu", "Parlez près du téléphone, puis recommencez.", true); } else noter(); } } }, 1500); }
  @Override protected void onStop() { super.onStop(); if (ecoute) { joindre(partiel); if (txt.isEmpty()) { ecoute = false; sr.cancel(); finish(); } else noter(); } else if (!notes.isEmpty()) finish(); }
  @Override protected void onDestroy() { super.onDestroy(); h.removeCallbacksAndMessages(null); if (sr != null) sr.destroy(); }

  // ---------- noter ----------
  private void noter() {
    ecoute = false; sr.cancel(); final String t = txt; vide(); l.addView(centre(this, "Je note…", 27)); l.addView(new ProgressBar(this), Vues.large(this, 20)); final Context c = getApplicationContext();
    new Thread() { public void run() {
      Echange.faire(c); long now = System.currentTimeMillis(); LinkedHashSet<String> liste = new LinkedHashSet<>(); // d'abord ce que l'autre téléphone vient de changer
      Map<String, JSONObject> v = Coffre.vue(c); for (Modele.Produit p : Modele.liste(v, now)) if (!p.ck) liste.add(p.n); LinkedHashSet<String> connus = new LinkedHashSet<>(liste); connus.addAll(Modele.noms(v, now));
      List<Modele.Dit> r = Echange.ia(c, t, liste, connus); if (r == null) r = Modele.decoupe(t);
      final List<String> rien = new ArrayList<>(); changer(c, r, notes, rien); if (!notes.isEmpty()) { Dessin.tout(c); SyncJob.bientot(c, true); Echange.faire(c); Dessin.tout(c); }
      runOnUiThread(new Runnable() { public void run() { if (isDestroyed()) return; String m = rien.isEmpty() ? "" : "Pas sur la liste : " + android.text.TextUtils.join(", ", rien); if (notes.isEmpty()) message(rien.isEmpty() ? "Je n'ai pas entendu de produit" : "Rien à changer", rien.isEmpty() ? "J'ai compris : « " + t + " »" : m, true); else resultat(t, m); } });
    } }.start();
  }
  /** Ajoute et enlève, dans l'ordre où c'est dit. tous = ce qui a changé depuis l'ouverture ; rien = produits introuvables. */
  static void changer(Context c, List<Modele.Dit> r, List<JSONObject> tous, List<String> rien) {
    try {
      long now = System.currentTimeMillis();
      for (Modele.Produit p : Modele.liste(Coffre.vue(c), now)) if (!p.auto && Modele.aVerbe(p.n)) enlever(c, p, tous); // phrases écrites telles quelles par la première version
      for (Modele.Dit x : Modele.relire(r)) {
        List<Modele.Produit> l = Modele.liste(Coffre.vue(c), now); String n = x.n, k = Modele.cle(n); if (k.isEmpty()) continue;
        if (!x.plus) { Modele.Produit p = Modele.trouver(n, l); if (p != null) { enlever(c, p, tous); continue; } boolean deja = false; for (JSONObject g : tous) if (!g.getBoolean("plus") && Modele.pareil(g.getString("n"), n)) deja = true; if (!deja) rien.add(n); continue; }
        Modele.Produit on = null; for (Modele.Produit p : l) if (p.k.equals(k)) on = p; if (on == null) for (Modele.Produit p : l) if (Modele.pareil(p.n, n)) { on = p; break; } if (on != null) { k = on.k; n = on.n; }
        noter(c, new JSONObject().put("t", "add").put("k", k).put("n", n).put("q", x.q != null ? Math.min(99, x.q) : on != null && !on.ck ? on.q : 1).put("ts", now), true, tous);
      }
    } catch (JSONException e) { throw new IllegalStateException(e); }
  }
  private static void enlever(Context c, Modele.Produit p, List<JSONObject> tous) throws JSONException {
    long now = System.currentTimeMillis(); String u = Modele.pause(Coffre.vue(c), p.k, now); JSONObject g = new JSONObject().put("t", u == null ? "del" : "have").put("k", p.k).put("n", p.n).put("ts", now); if (u != null) g.put("until", u); noter(c, g, false, tous);
  }
  private static void noter(Context c, JSONObject g, boolean plus, List<JSONObject> tous) throws JSONException {
    String k = g.getString("k"); JSONObject avant = Coffre.vue(c).get("__shop:" + k); for (Iterator<JSONObject> i = tous.iterator(); i.hasNext(); ) { JSONObject x = i.next(); if (x.getString("k").equals(k)) { avant = x.optJSONObject("prev"); i.remove(); } }
    Coffre.geste(c, g); JSONObject n = new JSONObject().put("k", k).put("n", g.getString("n")).put("q", g.optInt("q", 1)).put("plus", plus); if (avant != null) n.put("prev", avant); tous.add(n);
  }
  private void annuler(final JSONObject g, View ligne) {
    try { JSONObject d = new JSONObject().put("t", "del").put("k", g.getString("k")).put("ts", System.currentTimeMillis()); if (g.has("prev")) d.put("prev", g.getJSONObject("prev")); Coffre.geste(this, d); } catch (JSONException e) { return; }
    notes.remove(g); ((ViewGroup) ligne.getParent()).removeView(ligne); envoyer(); if (notes.isEmpty()) finish();
  }
  private void envoyer() { final Context c = getApplicationContext(); new Thread() { public void run() { Dessin.tout(c); SyncJob.bientot(c, true); } }.start(); }

  // ---------- écrans ----------
  private static TextView centre(Activity a, String s, int sp) { TextView t = Vues.titre(a, s, sp); t.setGravity(Gravity.CENTER); return t; }
  private void vide() { l.removeAllViews(); dit = null; halo = null; }
  private void peindreEcoute() {
    vide(); l.addView(centre(this, "Je vous écoute", 27)); FrameLayout f = new FrameLayout(this); halo = new View(this); halo.setBackgroundResource(R.drawable.halo); int g = Vues.dp(this, 120), p = Vues.dp(this, 78);
    f.addView(halo, new FrameLayout.LayoutParams(g, g, Gravity.CENTER)); ImageView i = new ImageView(this); i.setImageResource(R.drawable.mic_rond); f.addView(i, new FrameLayout.LayoutParams(p, p, Gravity.CENTER)); f.setClipChildren(false); l.setClipChildren(false); l.addView(f, new LinearLayout.LayoutParams(-1, Vues.dp(this, 160)));
    dit = Vues.texte(this, "« Enlever les oignons, ajouter des pommes et deux laits »", 21, Dessin.ENCRE); dit.setTypeface(android.graphics.Typeface.createFromAsset(getAssets(), "caveat.ttf")); dit.setGravity(Gravity.CENTER); dit.setMaxLines(4); dit.setEllipsize(android.text.TextUtils.TruncateAt.START); dit.setBackgroundResource(R.drawable.pi); int m = Vues.dp(this, 14); dit.setPadding(m, m, m, m); dit.setRotation(-1.2f); l.addView(dit, Vues.large(this, 0));
    l.addView(Vues.bouton(this, "C'est tout", true, new View.OnClickListener() { public void onClick(View v) { cestTout(); } }), Vues.large(this, 24));
  }
  private void message(String t, String s, boolean encore) {
    vide(); l.addView(centre(this, t, 25)); TextView x = Vues.texte(this, s, 16, Dessin.GRIS); x.setGravity(Gravity.CENTER); l.addView(x, Vues.large(this, 10));
    if (encore) l.addView(Vues.bouton(this, "Recommencer", true, new View.OnClickListener() { public void onClick(View v) { demarrer(); } }), Vues.large(this, 20));
    l.addView(Vues.bouton(this, "Fermer", false, new View.OnClickListener() { public void onClick(View v) { finish(); } }), Vues.large(this, 10));
  }
  void resultat(String t, String rien) {
    vide(); l.addView(centre(this, "C'est noté", 27)); TextView x = Vues.texte(this, "J'ai entendu : « " + t + " »", 14, Dessin.GRIS); x.setGravity(Gravity.CENTER); x.setMaxLines(3); x.setEllipsize(android.text.TextUtils.TruncateAt.END); l.addView(x, Vues.large(this, 6));
    if (!rien.isEmpty()) { TextView y = Vues.texte(this, rien, 14, Dessin.BRIQUE); y.setGravity(Gravity.CENTER); l.addView(y, Vues.large(this, 6)); }
    LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.VERTICAL);
    for (final JSONObject g : notes) {
      final LinearLayout o = new LinearLayout(this); o.setGravity(Gravity.CENTER_VERTICAL); int q = g.optInt("q", 1); String n = Modele.maj(g.optString("n"));
      final boolean plus = g.optBoolean("plus"); TextView e = Vues.texte(this, (plus ? "+  " : "−  ") + n + (plus && q > 1 ? "  × " + q : ""), 17, plus ? Dessin.VERT : Dessin.GRIS); if (!plus) e.setPaintFlags(e.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
      o.addView(e, new LinearLayout.LayoutParams(0, -2, 1)); TextView s = Vues.texte(this, plus ? "✕" : "Remettre", plus ? 18 : 15, Dessin.BRIQUE); s.setGravity(Gravity.CENTER); s.setContentDescription((plus ? "Retirer " : "Remettre ") + n); int d = Vues.dp(this, 48); s.setMinWidth(d); o.addView(s, new LinearLayout.LayoutParams(-2, d));
      s.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { annuler(g, o); } }); r.addView(o);
    }
    ScrollView sv = new ScrollView(this); sv.addView(r); l.addView(sv, new LinearLayout.LayoutParams(-1, notes.size() > 6 ? Vues.dp(this, 300) : -2));
    l.addView(Vues.bouton(this, "C'est bon", true, new View.OnClickListener() { public void onClick(View v) { finish(); } }), Vues.large(this, 12));
    l.addView(Vues.bouton(this, "Dicter encore", false, new View.OnClickListener() { public void onClick(View v) { demarrer(); } }), Vues.large(this, 10));
  }
}
