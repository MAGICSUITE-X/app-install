package com.dz.sveglia;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Quali messaggi fanno suonare. I testi sono quelli di robotGuardia (Claude-X) e di ALLARMI-X: se cambiano la, vanno cambiati qui. */
final class Regole {
  static final String CORRENTE = "CORRENTE", SEGNALE = "SEGNALE", MUTO = "MUTO", WIFI = "WIFI", STAMPE = "STAMPE", PROVA = "PROVA", NIENTE = "";

  static final class Msg {
    final String testo; final long ora;
    Msg(String testo, long ora) { this.testo = testo; this.ora = ora; }
  }

  private Regole() {}

  static String primaRiga(String t) {
    for (String r : String.valueOf(t).split("\n")) if (!r.trim().isEmpty()) return r.trim();
    return "";
  }

  /** Tipo di allarme, guardando solo la prima riga: sotto ci sono spiegazioni che nominano gli altri guasti. */
  static String tipo(String testo) {
    String r = primaRiga(testo).toUpperCase(Locale.ITALIAN);
    if (r.contains("\u2705")) return NIENTE;   // spunta verde = tornato tutto a posto
    if (r.contains("PROVA: GLI ALLARMI") || r.contains("PROVA: L'AVVISO")) return PROVA;
    if (r.contains("MANCA CORRENTE") || r.contains("NON ARRIVA CORRENTE")) return CORRENTE;
    if (r.contains("NESSUN SEGNALE")) return SEGNALE;
    if (r.contains("PROBLEMA ALLA WI-FI")) return WIFI;
    if (r.contains("BIGLIETTI FERMI") || r.contains("BIGLIETTO FERMO")) return STAMPE;
    if (r.contains("ROBOT-X MUTO") || (r.contains("ROBOT B") && r.contains(" MUTO "))) return MUTO;
    return NIENTE;
  }

  /** Scritta grande dello schermo. */
  static String titolo(String testo) {
    switch (tipo(testo)) {
      case CORRENTE: return "MANCA CORRENTE";
      case SEGNALE: return "NESSUN SEGNALE";
      case WIFI: return "PROBLEMA WI-FI";
      case STAMPE: return "BIGLIETTI FERMI";
      case MUTO: return "ROBOT MUTO";
      default: return "PROVA";
    }
  }

  /** Il messaggio verde dice che l'allarme di quel tipo e finito? */
  static boolean chiude(String testo, String tipo) {
    String r = primaRiga(testo).toUpperCase(Locale.ITALIAN);
    if (!r.contains("\u2705")) return false;
    switch (tipo) {
      case CORRENTE: case SEGNALE: return r.contains("CORRENTE TORNATA") || r.contains("SEGNALE TORNATO");
      case WIFI: return r.contains("WI-FI") && r.contains("TORNATA");
      case STAMPE: return r.contains("STAMPE RIPARTITE");
      case MUTO: return r.contains("DI NUOVO");
      default: return false;
    }
  }

  /** "Claude-X (3 nuovi messaggi)" e "Claude-X" sono la stessa chat. */
  static String chat(String titolo) {
    return String.valueOf(titolo == null ? "" : titolo).replaceAll("\\s*\\([^()]*\\d[^()]*\\)\\s*$", "").trim();
  }

  /** L'allarme piu recente ancora aperto fra i messaggi nuovi, o null. */
  static Msg daSuonare(List<Msg> nuovi, Set<String> accesi) {
    Msg a = null;
    for (Msg m : nuovi) {
      String t = tipo(m.testo);
      if (t.equals(PROVA) || accesi.contains(t)) a = m;
      else if (a != null && chiude(m.testo, tipo(a.testo))) a = null;
    }
    return a;
  }
}
