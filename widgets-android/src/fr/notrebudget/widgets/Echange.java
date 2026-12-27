package fr.notrebudget.widgets;

import android.content.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Même protocole que l'appli : nf_pull, nf_push, nf_ai. */
final class Echange {
  private static final Object UN = new Object();
  static String rpc(SharedPreferences p, String fn, JSONObject corps, int delai) throws IOException {
    HttpURLConnection h = (HttpURLConnection) new URL(p.getString("u", "") + "/rest/v1/rpc/" + fn).openConnection();
    try {
      String k = p.getString("k", ""); h.setRequestMethod("POST"); h.setConnectTimeout(Math.min(delai, 6000)); h.setReadTimeout(delai); h.setDoOutput(true); h.setInstanceFollowRedirects(false);
      h.setRequestProperty("Content-Type", "application/json"); h.setRequestProperty("apikey", k); if (k.startsWith("eyJ")) h.setRequestProperty("Authorization", "Bearer " + k);
      try (OutputStream o = h.getOutputStream()) { o.write(corps.toString().getBytes(StandardCharsets.UTF_8)); }
      int s = h.getResponseCode(); if (s / 100 != 2) throw new IOException("HTTP " + s);
      try (InputStream in = h.getInputStream()) { return Coffre.lire(in); }
    } finally { h.disconnect(); }
  }
  /** On lit d'abord, puis on rejoue nos gestes sur la version la plus fraîche : rien de ce que l'autre a fait n'est écrasé. */
  static boolean faire(Context c) {
    synchronized (UN) {
      SharedPreferences p = Coffre.p(c); String f = p.getString("f", null); if (f == null) return true;
      try {
        Map<String, JSONObject> m = Coffre.base(c); String since = p.getString("since", null), depuis = since; boolean marge = since != null;
        for (int tour = 0; tour < 40; tour++) {
          JSONObject q = new JSONObject().put("p_foyer", f).put("p_since", depuis == null ? JSONObject.NULL : marge ? moins10s(depuis) : depuis);
          JSONArray r = new JSONArray(rpc(p, "nf_pull", q, 9000)); marge = false; String max = depuis;
          for (int i = 0; i < r.length(); i++) {
            JSONObject x = r.getJSONObject(i); String id = x.getString("id"); JSONObject d = x.optJSONObject("data");
            if (id.equals("__ia")) d = null; // les clés d'IA ne servent pas ici : on ne les garde pas
            if (x.optBoolean("deleted") || d == null) m.remove(id); else m.put(id, d);
            String u = x.getString("updated_at"); if (max == null || instant(u).isAfter(instant(max))) max = u;
          }
          boolean fini = r.length() < 500 || max == null || max.equals(depuis); depuis = max; if (fini) break;
        }
        List<JSONObject> g = Coffre.enAttente(c); Set<String> touches = new LinkedHashSet<>();
        for (JSONObject x : g) { String id = Coffre.appliquer(m, x, Coffre.moi(c)); if (id != null) touches.add(id); }
        if (!touches.isEmpty()) {
          JSONArray a = new JSONArray();
          for (String id : touches) { JSONObject d = m.get(id); a.put(new JSONObject().put("id", id).put("deleted", d == null).put("data", d != null ? d : new JSONObject().put("by", Coffre.moi(c)))); }
          rpc(p, "nf_push", new JSONObject().put("p_foyer", f).put("p_items", a), 9000);
        }
        Coffre.recu(c, f, m, g.size(), depuis); return true;
      } catch (Exception e) { return false; }
    }
  }
  static java.time.Instant instant(String s) { return java.time.OffsetDateTime.parse(s).toInstant(); }
  static String moins10s(String s) { return instant(s).minusSeconds(10).toString(); }

  /** L'IA du foyer range ce qui a été dit ; null si elle n'est pas là, et on découpe alors sans elle. */
  static List<Object[]> ia(Context c, String dit, Collection<String> connus) {
    try {
      JSONArray k = new JSONArray(); for (String s : connus) if (k.length() < 200) k.put(s);
      String t = "Une personne a dicté sa liste de courses en français. Texte reconnu (peut contenir des erreurs) : " + JSONObject.quote(dit) + "\nRéponds uniquement en JSON : {\"l\":[[\"nom du produit\",quantité ou null]]}\nRègles :\n- Une entrée par produit à acheter, dans l'ordre. Ignore les hésitations et les phrases qui ne sont pas des produits.\n- Si la personne se corrige (« non, pas de beurre », « plutôt trois »), garde seulement la version finale.\n- Quantité : nombre entier d'articles à prendre, seulement s'il est dit ; sinon null. « un », « une » = 1.\n- Un poids ou une contenance fait partie du nom, pas de la quantité : « 500 grammes de farine » donne [\"farine 500 g\",1].\n- Nom court, sans article (le, la, des, du), sans marque ni précision qui n'a pas été dite.\n- Si le produit dit est clairement un de ces produits déjà connus du foyer, recopie son nom exactement ; dans le doute, garde les mots de la personne. Produits connus : " + k + "\n- Si aucun produit n'est nommé, rends \"l\":[]. N'invente jamais un produit.";
      JSONObject b = new JSONObject().put("contents", new JSONArray().put(new JSONObject().put("role", "user").put("parts", new JSONArray().put(new JSONObject().put("text", t)))))
        .put("generationConfig", new JSONObject().put("responseMimeType", "application/json").put("thinkingConfig", new JSONObject().put("thinkingLevel", "low")));
      JSONObject r = new JSONObject(rpc(Coffre.p(c), "nf_ai", new JSONObject().put("p_foyer", Coffre.p(c).getString("f", "")).put("p_body", b), 12000));
      if (r.optInt("status") != 200) return null;
      JSONArray parts = r.getJSONObject("body").getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts"); StringBuilder s = new StringBuilder();
      for (int i = 0; i < parts.length(); i++) s.append(parts.getJSONObject(i).optString("text"));
      JSONArray l = new JSONObject(s.substring(s.indexOf("{"), s.lastIndexOf("}") + 1)).getJSONArray("l"); List<Object[]> out = new ArrayList<>();
      for (int i = 0; i < l.length() && i < 60; i++) {
        JSONArray x = l.optJSONArray(i); String n = x == null ? l.optString(i) : x.optString(0); int q = x == null ? 0 : x.optInt(1, 0); n = n.trim(); if (n.length() > 80) n = n.substring(0, 80);
        if (n.length() > 1) out.add(new Object[]{n, q > 0 ? Integer.valueOf(Math.min(99, q)) : null});
      }
      return out;
    } catch (Exception e) { return null; }
  }
}
