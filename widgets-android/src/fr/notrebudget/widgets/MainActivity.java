package fr.notrebudget.widgets;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.os.*;
import android.text.*;
import android.view.View; import android.view.WindowInsets; import android.view.Gravity;
import android.widget.*;
import org.json.JSONObject;

/** Relier une fois à l'espace commun, puis poser les widgets. */
public class MainActivity extends Activity {
  private LinearLayout l; private String etat = "";
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); final ScrollView s = new ScrollView(this); l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); s.addView(l); s.setFillViewport(true); setContentView(s);
    s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; } });
    int m = Vues.dp(this, 22); l.setPadding(m, m, m, m); peindre(); if (b == null) recevoir(getIntent());
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); recevoir(i); }
  private void recevoir(Intent i) { if (i != null && Intent.ACTION_SEND.equals(i.getAction())) lien(i.getStringExtra(Intent.EXTRA_TEXT)); }

  private void lien(String txt) {
    final JSONObject o = Coffre.invitation(txt);
    if (o == null) { etat = "Je ne reconnais pas ce lien. Il doit venir de « Envoyer le lien par message », dans Réglages › Espace commun."; peindre(); return; }
    if (Coffre.relie(this) && !o.optString("f").equals(Coffre.p(this).getString("f", "")))
      new AlertDialog.Builder(this).setTitle("Changer d'espace commun ?").setMessage("Ces widgets sont déjà reliés à un autre budget. Voulez-vous le remplacer ?").setNegativeButton("Non", null).setPositiveButton("Remplacer", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { connecter(o); } }).show();
    else connecter(o);
  }
  private void connecter(JSONObject o) {
    Coffre.relier(this, o); etat = "Connexion…"; peindre(); final Context c = getApplicationContext();
    new Thread() { public void run() {
      final boolean ok = Echange.faire(c); if (ok) SyncJob.programmer(c); else Coffre.vider(c); Dessin.tout(c);
      runOnUiThread(new Runnable() { public void run() { etat = ok ? "" : "La connexion a échoué. Vérifiez internet, puis recommencez."; peindre(); } });
    } }.start();
  }

  private void peindre() {
    l.removeAllViews(); boolean ok = Coffre.relie(this) && Coffre.p(this).contains("maj");
    l.addView(Vues.titre(this, ok ? "Vos widgets sont prêts" : "Relier vos widgets", 29));
    if (!etat.isEmpty()) { TextView t = Vues.texte(this, etat, 16, Dessin.BRIQUE); l.addView(t, Vues.large(this, 12)); }
    if (ok) prets(); else relier();
  }
  private void relier() {
    l.addView(Vues.texte(this, "À faire une seule fois, depuis votre appli Notre budget :", 16, Dessin.GRIS), Vues.large(this, 8));
    String[] e = {"1.  Ouvrez Notre budget, puis Réglages.", "2.  Touchez « Espace commun (détails) », puis « Envoyer le lien par message ».", "3.  Dans la liste qui s'ouvre, choisissez « Relier les widgets »."};
    for (String s : e) l.addView(Vues.texte(this, s, 17, Dessin.ENCRE), Vues.large(this, 14));
    l.addView(Vues.bouton(this, "Ouvrir Notre budget", true, new View.OnClickListener() { public void onClick(View v) { ouvrir(); } }), Vues.large(this, 22));
    l.addView(Vues.texte(this, "Vous avez copié le lien ? Collez-le ici :", 15, Dessin.GRIS), Vues.large(this, 26));
    final EditText t = champ("Lien d'invitation", ""); l.addView(t, Vues.large(this, 8));
    l.addView(Vues.bouton(this, "Relier", false, new View.OnClickListener() { public void onClick(View v) { lien(t.getText().toString()); } }), Vues.large(this, 10));
  }
  private EditText champ(String h, String v) { EditText t = new EditText(this); t.setHint(h); t.setText(v); t.setSingleLine(); t.setTextSize(16); t.setTextColor(Dessin.ENCRE); t.setHintTextColor(Dessin.GRIS); t.setBackgroundResource(R.drawable.champ); int p = Vues.dp(this, 13); t.setPadding(p, p, p, p); return t; }
  private void ouvrir() { try { startActivity(Dessin.versAppli("reglages")); } catch (ActivityNotFoundException e) { etat = "Je n'arrive pas à ouvrir l'appli : ouvrez-la depuis son icône."; peindre(); } }

  private void prets() {
    l.addView(Vues.texte(this, "Votre prénom, pour que l'autre téléphone sache qui a ajouté un produit :", 15, Dessin.GRIS), Vues.large(this, 10));
    final EditText t = champ("Prénom", Coffre.moi(this)); t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)}); l.addView(t, Vues.large(this, 8));
    t.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence s, int a, int b, int c) { } public void onTextChanged(CharSequence s, int a, int b, int c) { } public void afterTextChanged(Editable s) { Coffre.p(MainActivity.this).edit().putString("me", s.toString().trim().split("\\s+")[0]).apply(); } });
    l.addView(Vues.texte(this, "Touchez un widget pour le poser sur l'écran d'accueil :", 15, Dessin.GRIS), Vues.large(this, 24));
    pose("Dicter la liste", WDicter.class); pose("Le mois", WMois.class); pose("À finir vite", WFinir.class); pose("Notre liste", WListe.class);
    l.addView(Vues.texte(this, "Les widgets se mettent à jour tout seuls, environ toutes les 15 minutes.", 14, Dessin.GRIS), Vues.large(this, 20));
    TextView d = Vues.texte(this, "Délier ce téléphone", 15, Dessin.BRIQUE); d.setGravity(Gravity.CENTER); d.setMinHeight(Vues.dp(this, 48));
    d.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { new AlertDialog.Builder(MainActivity.this).setTitle("Délier les widgets ?").setMessage("Votre budget ne change pas. Les widgets seront vides jusqu'à ce que vous les reliiez de nouveau.").setNegativeButton("Non", null).setPositiveButton("Délier", new DialogInterface.OnClickListener() { public void onClick(DialogInterface x, int w) { Coffre.vider(MainActivity.this); Dessin.tout(MainActivity.this); peindre(); } }).show(); } });
    l.addView(d, Vues.large(this, 14));
  }
  private void pose(String nom, final Class<?> k) {
    l.addView(Vues.bouton(this, nom, false, new View.OnClickListener() { public void onClick(View v) {
      AppWidgetManager m = AppWidgetManager.getInstance(MainActivity.this);
      if (!m.isRequestPinAppWidgetSupported() || !m.requestPinAppWidget(new ComponentName(MainActivity.this, k), null, null)) Toast.makeText(MainActivity.this, "Appuyez longuement sur l'écran d'accueil, puis Widgets, puis Widgets Notre budget.", Toast.LENGTH_LONG).show();
    } }), Vues.large(this, 10));
  }
}
