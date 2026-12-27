package fr.notrebudget.widgets;

import android.app.Activity;
import android.graphics.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

/** Petites briques communes aux deux écrans. */
final class Vues {
  static int dp(Activity a, float d) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, d, a.getResources().getDisplayMetrics()); }
  static TextView texte(Activity a, String s, int sp, int coul) { TextView t = new TextView(a); t.setText(s); t.setTextSize(sp); t.setTextColor(coul); t.setLineSpacing(0, 1.12f); return t; }
  static TextView titre(Activity a, String s, int sp) { TextView t = texte(a, s, sp, Dessin.ENCRE); t.setTypeface(Typeface.createFromAsset(a.getAssets(), "playfair.ttf")); return t; }
  static TextView bouton(Activity a, String s, boolean plein, View.OnClickListener l) {
    TextView b = texte(a, s, 16, plein ? 0xffffffff : Dessin.ENCRE); b.setTypeface(Typeface.create("sans-serif-medium", 0)); b.setGravity(Gravity.CENTER); b.setBackgroundResource(plein ? R.drawable.btn : R.drawable.btn_o);
    b.setMinHeight(dp(a, 52)); b.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 10)); b.setOnClickListener(l); b.setAccessibilityDelegate(new View.AccessibilityDelegate() { public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(v, i); i.setClassName("android.widget.Button"); } }); return b;
  }
  static LinearLayout.LayoutParams large(Activity a, int haut) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(a, haut); return p; }
}
