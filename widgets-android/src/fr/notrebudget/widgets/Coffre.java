package fr.notrebudget.widgets;

import android.content.*;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Copie locale de l'espace commun, plus les gestes faits ici et pas encore envoyés. */
final class Coffre {
  private static Map<String, JSONObject> tout; private static JSONArray gestes;
  static SharedPreferences p(Context c) { return c.getSharedPreferences("lien", Context.MODE_PRIVATE); }
  static boolean relie(Context c) { return p(c).contains("f"); }
  static String moi(Context c) { return p(c).getString("me", ""); }

  /** L'invitation envoyée par l'appli : …#rejoindre=<code> */
  static JSONObject invitation(String txt) {
    if (txt == null) return null;
    Matcher m = Pattern.compile("rejoindre=([A-Za-z0-9_-]{40,})").matcher(txt); if (!m.find()) return null;
    try {
      JSONObject o = new JSONObject(new String(Base64.decode(m.group(1), Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING), StandardCharsets.UTF_8));
      return o.optString("u").matches("https://[a-z0-9-]+\\.supabase\\.(co|in)/*") && o.optString("k").length() >= 20 && o.optString("f").length() >= 20 ? o : null;
    } catch (Exception e) { return null; }
  }
  static synchronized void relier(Context c, JSONObject o) {
    vider(c);
    p(c).edit().putString("u", o.optString("u").replaceAll("/+$", "")).putString("k", o.optString("k")).putString("f", o.optString("f")).apply();
  }
  static synchronized void vider(Context c) {
    String me = moi(c); p(c).edit().clear().putString("me", me).apply(); tout = new LinkedHashMap<>(); gestes = new JSONArray();
    new File(c.getFilesDir(), "tout.json").delete(); new File(c.getFilesDir(), "gestes.json").delete();
  }

  private static String lire(Context c, String f) {
    try (InputStream in = new FileInputStream(new File(c.getFilesDir(), f))) { return lire(in); } catch (IOException e) { return null; }
  }
  static String lire(InputStream in) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); return new String(o.toByteArray(), StandardCharsets.UTF_8);
  }
  private static void ecrire(Context c, String f, String s) {
    File t = new File(c.getFilesDir(), f + ".tmp");
    try (OutputStream o = new FileOutputStream(t)) { o.write(s.getBytes(StandardCharsets.UTF_8)); } catch (IOException e) { return; }
    t.renameTo(new File(c.getFilesDir(), f));
  }
  private static void charger(Context c) {
    if (tout == null) {
      tout = new LinkedHashMap<>(); String s = lire(c, "tout.json");
      if (s != null) try { JSONObject o = new JSONObject(s); for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); tout.put(k, o.getJSONObject(k)); } } catch (JSONException e) { tout.clear(); p(c).edit().remove("since").apply(); }
    }
    if (gestes == null) { try { gestes = new JSONArray(lire(c, "gestes.json")); } catch (Exception e) { gestes = new JSONArray(); } }
    try { if (Modele.regles == null) try (InputStream in = c.getAssets().open("regles.json")) { Modele.regles(lire(in)); } } catch (Exception e) { throw new IllegalStateException(e); }
  }

  /** Ce que les widgets montrent : l'espace commun avec nos gestes appliqués par-dessus. */
  static synchronized Map<String, JSONObject> vue(Context c) {
    charger(c); Map<String, JSONObject> m = new LinkedHashMap<>(tout);
    for (int i = 0; i < gestes.length(); i++) appliquer(m, gestes.optJSONObject(i), moi(c));
    return m;
  }
  static synchronized void geste(Context c, JSONObject g) { charger(c); gestes.put(g); ecrire(c, "gestes.json", gestes.toString()); }
  static synchronized List<JSONObject> enAttente(Context c) { charger(c); List<JSONObject> l = new ArrayList<>(); for (int i = 0; i < gestes.length(); i++) l.add(gestes.optJSONObject(i)); return l; }
  static synchronized Map<String, JSONObject> base(Context c) { charger(c); return new LinkedHashMap<>(tout); }

  /** Rejoue un geste ; rend l'identifiant touché, ou null s'il n'a plus lieu d'être. */
  static String appliquer(Map<String, JSONObject> m, JSONObject g, String moi) {
    try {
      String t = g.getString("t");
      if (t.equals("use") || t.equals("unuse")) {
        String id = g.getString("id"), i = g.getString("i"); JSONObject e = m.get(id); if (e == null) return null;
        e = new JSONObject(e.toString()); JSONObject u = e.optJSONObject("used"), a = e.optJSONObject("usedAt"); if (u == null) u = new JSONObject(); if (a == null) a = new JSONObject();
        if (t.equals("use")) { u.put(i, g.getString("v")); a.put(i, g.getString("d")); } else { u.remove(i); a.remove(i); }
        e.put("used", u); e.put("usedAt", a); m.put(id, e); return id;
      }
      String id = "__shop:" + g.getString("k");
      if (t.equals("del")) { if (g.has("prev")) m.put(id, new JSONObject(g.getJSONObject("prev").toString()).put("ts", g.getLong("ts"))); else m.put(id, null); return id; }
      if (t.equals("have")) { m.put(id, new JSONObject().put("n", g.getString("n")).put("st", "have").put("until", g.getString("until")).put("ck", false).put("by", moi).put("ts", g.getLong("ts"))); return id; }
      JSONObject o = m.get(id); o = o == null ? new JSONObject() : new JSONObject(o.toString());
      o.put("n", g.getString("n")).put("st", "list").put("ck", g.optBoolean("ck")).put("by", moi).put("ts", g.getLong("ts"));
      if (g.has("q")) o.put("q", g.getInt("q")); m.put(id, o); return id;
    } catch (JSONException e) { return null; }
  }
  /** Après un échange réussi avec l'espace commun ; f = foyer au départ de l'échange, pour ne rien mélanger si on a changé de lien. */
  static synchronized void recu(Context c, String f, Map<String, JSONObject> neuf, int envoyes, String since) {
    if (!f.equals(p(c).getString("f", ""))) return;
    charger(c); tout = new LinkedHashMap<>(); JSONObject o = new JSONObject();
    try { for (Map.Entry<String, JSONObject> e : neuf.entrySet()) if (e.getValue() != null) { tout.put(e.getKey(), e.getValue()); o.put(e.getKey(), e.getValue()); } } catch (JSONException e) { return; }
    ecrire(c, "tout.json", o.toString());
    if (envoyes > 0) { JSONArray r = new JSONArray(); for (int i = envoyes; i < gestes.length(); i++) r.put(gestes.opt(i)); gestes = r; ecrire(c, "gestes.json", r.toString()); }
    SharedPreferences.Editor e = p(c).edit().putLong("maj", System.currentTimeMillis()); if (since != null) e.putString("since", since); e.apply();
  }
}
