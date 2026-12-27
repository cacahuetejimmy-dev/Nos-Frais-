package fr.notrebudget.widgets;

import org.json.*;
import java.text.*;
import java.util.*;
import java.util.regex.*;

/** Les mêmes calculs que l'appli (index.html) : liste, total du mois, produits à finir. Sans Android, pour être testable. */
final class Modele {
  static final long JOUR = 86400000L;
  static final class Produit { String k, n; int q; boolean ck; double due; }
  static final class Frais { String id, n; int i, reste; long fin; }
  static final class Mois { long total, avant, budget; int tickets; String nom, nomAvant; }

  static Pattern saute; static List<Object[]> regles;
  static synchronized void regles(String json) throws JSONException {
    if (regles != null) return;
    JSONObject o = new JSONObject(json); saute = Pattern.compile(o.getString("skip"));
    List<Object[]> l = new ArrayList<>(); JSONArray a = o.getJSONArray("rules");
    for (int i = 0; i < a.length(); i++) { JSONArray r = a.getJSONArray(i); l.add(new Object[]{Pattern.compile(r.getString(0)), r.getString(1), r.getInt(2)}); }
    regles = l;
  }

  static String jour(long t) { return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date(t)); }
  /** midi, comme dOf() dans l'appli */
  static long midi(String d) {
    try { return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).parse(d + " 12:00").getTime(); } catch (ParseException e) { return 0; }
  }
  static String texte(JSONObject o, String k) { return o == null || o.isNull(k) ? "" : o.optString(k, ""); }
  static String cle(String s) { return s.toLowerCase(Locale.FRENCH).replaceAll("[\\s\u00a0\u202f]+", " ").trim(); }
  static String nomLigne(JSONObject l) { String n = texte(l, "n"); return n.isEmpty() ? texte(l, "p") : n; }
  /** comme shopWords() : sans accents ni pluriel */
  static String mots(String n) {
    StringBuilder b = new StringBuilder(); for (String w : Normalizer.normalize(cle(n), Normalizer.Form.NFD).replaceAll("[\u0300-\u036f]", "").replace("œ", "oe").split("[^a-z0-9]+")) if (w.length() > 1) b.append(w.length() > 3 ? w.replaceAll("[sx]$", "") : w).append(' '); return b.toString();
  }
  static String maj(String n) { return n.isEmpty() ? n : n.substring(0, 1).toUpperCase(Locale.FRENCH) + n.substring(1); }
  static boolean depense(String id, JSONObject e) { return !id.startsWith("__") && !"settle".equals(texte(e, "kind")); }

  /** {famille, jours} ou null si le produit n'est pas à surveiller */
  static Object[] frais(JSONObject l, JSONObject cfg) {
    String t = " " + (texte(l, "n") + " " + texte(l, "p")).toLowerCase(Locale.FRENCH) + " ";
    if (saute.matcher(t).find()) return null;
    for (Object[] r : regles) if (((Pattern) r[0]).matcher(t).find()) {
      String fam = (String) r[1]; int base = (Integer) r[2];
      JSONObject perso = cfg == null ? null : cfg.optJSONObject("fresh");
      double o = perso == null ? 0 : perso.optDouble(fam, 0); double d = o > 0 ? o : base;
      if ((fam.equals("fruit") || fam.equals("legume")) && base < 14 && (l.optDouble("q", 1) >= 2 || GROS.matcher(t).find())) d = Math.floor(d * 1.6 + .5) + 2;
      return new Object[]{fam, d};
    }
    return null;
  }
  static final Pattern GROS = Pattern.compile("[0-9] ?kg|(?<![a-z0-9_])kg(?![a-z0-9_])|filet|sachet|(?<![a-z0-9_])sac(?![a-z0-9_])|(?<![a-z0-9_])lot(?![a-z0-9_])|cagette|barquette [0-9]|vrac|x ?[0-9]|[0-9] ?x");

  static List<Frais> aFinir(Map<String, JSONObject> tout, long now) {
    List<Frais> out = new ArrayList<>(); long auj = midi(jour(now)); JSONObject cfg = tout.get("__cfg");
    for (Map.Entry<String, JSONObject> x : tout.entrySet()) {
      JSONObject e = x.getValue(); if (x.getKey().startsWith("__") || e == null) continue;
      JSONArray L = e.optJSONArray("lines"); String cat = texte(e, "cat"), date = texte(e, "date");
      if (L == null || date.isEmpty() || !cat.isEmpty() && !cat.equals("courses")) continue;
      if (auj - midi(date) > 80 * JOUR) continue;
      JSONObject used = e.optJSONObject("used");
      for (int i = 0; i < L.length(); i++) {
        JSONObject l = L.optJSONObject(i); if (l == null || used != null && !texte(used, "" + i).isEmpty()) continue;
        Object[] f = frais(l, cfg); if (f == null) continue;
        long fin = midi(date) + Math.round((Double) f[1] * JOUR); int reste = (int) Math.round((fin - auj) / (double) JOUR);
        String fam = (String) f[0];
        if (reste < (fam.equals("fruit") || fam.equals("legume") || fam.equals("laitier") ? -4 : -2) || reste > 2) continue;
        Frais p = new Frais(); p.id = x.getKey(); p.i = i; p.n = maj(nomLigne(l).replaceAll("\\s*\\(.*\\)$", "")); p.reste = reste; p.fin = fin; out.add(p);
      }
    }
    Collections.sort(out, new Comparator<Frais>() { public int compare(Frais a, Frais b) { int c = Long.compare(a.fin, b.fin); return c != 0 ? c : (a.id + a.i).compareTo(b.id + b.i); } });
    return out;
  }
  static String quand(int r) { return r < 0 ? "à vérifier" : r == 0 ? "aujourd'hui" : r == 1 ? "d'ici demain" : "encore " + r + " jours"; }

  static Mois mois(Map<String, JSONObject> tout, long now) {
    Mois m = new Mois(); Calendar c = Calendar.getInstance(); c.setTimeInMillis(now); c.set(Calendar.DAY_OF_MONTH, 1);
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM", Locale.ROOT), n = new SimpleDateFormat("LLLL", Locale.FRENCH);
    String k = f.format(c.getTime()); m.nom = n.format(c.getTime()); c.add(Calendar.MONTH, -1); String a = f.format(c.getTime()); m.nomAvant = n.format(c.getTime());
    Set<String> t = new HashSet<>();
    for (Map.Entry<String, JSONObject> x : tout.entrySet()) {
      JSONObject e = x.getValue(); if (e == null || !depense(x.getKey(), e)) continue;
      String d = texte(e, "date"); if (d.length() < 7) continue; d = d.substring(0, 7);
      if (d.equals(k)) { m.total += Math.round(e.optDouble("amount", 0)); String tk = texte(e, "ticket"); t.add(tk.isEmpty() ? x.getKey() : tk); }
      else if (d.equals(a)) m.avant += Math.round(e.optDouble("amount", 0));
    }
    m.tickets = t.size(); JSONObject cfg = tout.get("__cfg");
    if (cfg != null) {
      m.budget = Math.round(cfg.optDouble("monthBudget", 0)); JSONObject b = cfg.optJSONObject("budgets");
      if (m.budget <= 0 && b != null) { m.budget = 0; for (Iterator<String> i = b.keys(); i.hasNext(); ) m.budget += Math.round(b.optDouble(i.next(), 0)); }
    }
    return m;
  }
  static String eur(long c) {
    DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.FRENCH); s.setGroupingSeparator('\u00a0'); s.setDecimalSeparator(',');
    return new DecimalFormat("#,##0.00", s).format(c / 100.0) + "\u00a0€";
  }
  /** au-dessus de 10 €, on arrondit à l'euro, comme eurR() */
  static String eurR(long c) { c = Math.abs(c); return c < 1000 ? eur(c) : eur(Math.round(c / 100.0) * 100).replaceAll(",\\d\\d", ""); }

  private static final class Hab { String n, cle; TreeSet<String> dates = new TreeSet<>(); int iv, nd; double due; String last; }
  static final List<String> CATS = Arrays.asList("courses", "hygiene", "enfants", "maison");
  static Map<String, Hab> habitudes(Map<String, JSONObject> tout, long now) {
    Map<String, Hab> H = new LinkedHashMap<>();
    for (Map.Entry<String, JSONObject> x : tout.entrySet()) {
      JSONObject e = x.getValue(); if (e == null || !depense(x.getKey(), e)) continue;
      JSONArray L = e.optJSONArray("lines"); String d = texte(e, "date"); if (L == null || d.isEmpty() || !CATS.contains(texte(e, "cat"))) continue;
      for (int i = 0; i < L.length(); i++) {
        JSONObject l = L.optJSONObject(i); if (l == null || !(l.optDouble("t", 0) > 0)) continue;
        String n = nomLigne(l), k = cle(n); if (k.length() < 3) continue;
        Hab h = H.get(k); if (h == null) { h = new Hab(); h.n = n; h.cle = k; H.put(k, h); } h.dates.add(d);
      }
    }
    long auj = midi(jour(now));
    for (Hab h : H.values()) {
      h.nd = h.dates.size(); h.last = h.dates.last();
      long since = Math.round((auj - midi(h.last)) / (double) JOUR);
      if (h.nd > 1) { h.iv = (int) Math.max(3, Math.round((midi(h.last) - midi(h.dates.first())) / (double) JOUR / (h.nd - 1))); h.due = since / (double) h.iv; }
    }
    return H;
  }
  /** noms des produits déjà achetés, du plus fréquent au moins fréquent */
  static List<String> noms(Map<String, JSONObject> tout, long now) {
    List<Hab> h = new ArrayList<>(habitudes(tout, now).values()); Collections.sort(h, new Comparator<Hab>() { public int compare(Hab a, Hab b) { return b.nd - a.nd; } });
    List<String> l = new ArrayList<>(); for (Hab x : h) l.add(x.n); return l;
  }
  static List<Produit> liste(Map<String, JSONObject> tout, long now) {
    Map<String, Hab> H = habitudes(tout, now); Map<String, JSONObject> shop = new LinkedHashMap<>();
    for (Map.Entry<String, JSONObject> x : tout.entrySet()) if (x.getKey().startsWith("__shop:") && x.getValue() != null) shop.put(x.getKey().substring(7), x.getValue());
    List<Hab> cand = new ArrayList<>(); String auj = jour(now);
    for (Hab h : H.values()) if ((h.nd >= 3 || h.nd == 2 && h.iv <= 21) && h.due >= .85 && h.due <= 2.5) cand.add(h);
    Collections.sort(cand, new Comparator<Hab>() { public int compare(Hab a, Hab b) { return b.nd - a.nd; } });
    if (cand.size() > 12) cand = cand.subList(0, 12);
    List<Produit> out = new ArrayList<>(); Set<String> pris = new HashSet<>();
    for (Hab h : cand) {
      JSONObject v = shop.get(h.cle); String st = texte(v, "st"); boolean ck = v != null && v.optBoolean("ck"); long ts = v == null ? 0 : v.optLong("ts");
      if (st.equals("no") || st.equals("have") && texte(v, "until").compareTo(auj) >= 0) continue;
      if (st.equals("list") && ts > 0 && jour(ts).compareTo(h.last) <= 0 && !ck) continue;
      out.add(produit(h.cle, h.n, st.equals("list") ? v.optInt("q", 1) : 1, ck && st.equals("list"), h.due)); pris.add(h.cle);
    }
    for (Map.Entry<String, JSONObject> x : shop.entrySet()) {
      JSONObject v = x.getValue(); if (!texte(v, "st").equals("list") || pris.contains(x.getKey())) continue;
      Hab h = H.get(x.getKey()); long ts = v.optLong("ts"); boolean ck = v.optBoolean("ck");
      if (h != null && ts > 0 && jour(ts).compareTo(h.last) < 0 && !ck) continue;
      String n = texte(v, "n"); out.add(produit(x.getKey(), n.isEmpty() ? x.getKey() : n, v.optInt("q", 1), ck, h == null ? 9 : h.due));
    }
    Collections.sort(out, new Comparator<Produit>() { public int compare(Produit a, Produit b) { return a.ck != b.ck ? (a.ck ? 1 : -1) : Double.compare(b.due, a.due); } });
    return out;
  }
  private static Produit produit(String k, String n, int q, boolean ck, double due) { Produit p = new Produit(); p.k = k; p.n = n; p.q = Math.max(1, q); p.ck = ck; p.due = due; return p; }

  // ---------- ce qui a été dit ----------
  static final Map<String, Integer> NB = new HashMap<>();
  static { String[] n = {"un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix"}; for (int i = 0; i < n.length; i++) NB.put(n[i], i + 1); NB.put("une", 1); NB.put("douze", 12); }
  static final String N = "(?:un|une|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|douze|[0-9]+)";
  static final Pattern MESURE = Pattern.compile("^([0-9]+) ?(g|gr|grammes?|kg|kilos?|l|litres?|cl|ml) (?:de |d'|d’)(.+)$");
  /** Sans IA : on coupe aux virgules, aux « et », devant les nombres et les articles. */
  static List<Object[]> decoupe(String txt) {
    List<Object[]> out = new ArrayList<>();
    for (String s : txt.toLowerCase(Locale.FRENCH).replace('’', '\'').split("\\s*[,.;]\\s*|\\s+(?:et|puis|plus)\\s+|\\s+(?=(?:" + N + "|des|du)\\s)")) {
      Integer q = null; s = s.trim().replaceAll("^(?:et|puis|il (?:me |nous )?(?:faut|manque)|je veux|ajoute[rz]?)(?:\\s+|$)", "");
      Matcher g = MESURE.matcher(s);
      if (g.matches()) { String u = g.group(2); u = u.startsWith("kilo") ? "kg" : u.startsWith("litre") ? "l" : u.startsWith("g") ? "g" : u; s = g.group(3) + " " + g.group(1) + " " + u; q = 1; }
      else { Matcher m = Pattern.compile("^([0-9]+|[a-z]+)\\s+(.+)").matcher(s); if (m.matches()) { Integer v = NB.get(m.group(1)); if (v == null && m.group(1).matches("[1-9][0-9]?")) v = Integer.valueOf(m.group(1)); if (v != null) { q = v; s = m.group(2); } } }
      s = s.replaceAll("^(?:des |du |de la |de l'|de |le |la |les |l'|d')\\s*(?=\\S)", "").trim();
      if (s.length() > 1) out.add(new Object[]{s, q});
    }
    return out;
  }
}
