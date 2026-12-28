package com.dz.sveglia;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Memoria {
  private Memoria() {}

  static SharedPreferences p(Context c) { return c.getSharedPreferences("sveglia", Context.MODE_PRIVATE); }

  static String chat(Context c) { return p(c).getString("chat", ""); }
  static void chat(Context c, String t) { p(c).edit().putString("chat", t).apply(); }

  /** La PROVA e arrivata almeno una volta (la chat puo restare vuota, se Telegram non ne passa il nome). */
  static boolean provata(Context c) { return !chat(c).isEmpty() || p(c).getBoolean("provata", false); }
  static void provata(Context c, boolean si) { p(c).edit().putBoolean("provata", si).apply(); }

  /** Suono scelto dall'elenco del telefono; vuoto = rintocco. */
  static String suono(Context c) { return p(c).getString("suono", ""); }
  static String nomeSuono(Context c) { return p(c).getString("nomeSuono", ""); }
  static void suono(Context c, String uri, String nome) { p(c).edit().putString("suono", uri).putString("nomeSuono", nome).apply(); }

  static Set<String> accesi(Context c) {
    Set<String> s = new HashSet<>(p(c).getStringSet("accesi", new HashSet<>(Arrays.asList(Regole.CORRENTE, Regole.SEGNALE))));
    // arrivati dopo (28/12): accesi anche per chi aveva gia scelto fra gli altri, finche non tocca un tasto
    if (!p(c).getBoolean("cassaSuite", false)) { s.add(Regole.CASSA); s.add(Regole.SUITE); }
    return s;
  }
  static void acceso(Context c, String tipo, boolean si) {
    Set<String> s = accesi(c);
    if (si) s.add(tipo); else s.remove(tipo);
    p(c).edit().putStringSet("accesi", s).putBoolean("cassaSuite", true).apply();
  }

  /** Vero solo la prima volta: Telegram ripete i messaggi vecchi a ogni notifica nuova. */
  static synchronized boolean nuovo(Context c, Regole.Msg m) {
    String k = m.ora + ":" + m.testo.hashCode();
    List<String> v = new ArrayList<>(Arrays.asList(p(c).getString("visti", "").split(",")));
    if (v.contains(k)) return false;
    v.add(k);
    while (v.size() > 150) v.remove(0);
    p(c).edit().putString("visti", String.join(",", v)).commit();
    return true;
  }
}
