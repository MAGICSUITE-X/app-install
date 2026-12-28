package com.dz.sveglia;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/** Testi copiati da robotGuardia di Claude-X 5.49 (uguali in ALLARMI-X). */
public class RegoleTest {
  static final String CAVO = "\u26A1 MANCA CORRENTE in laboratorio da circa le 14:20.\nIl telefono robot va a batteria (80%). Controlla quadro e frigoriferi.";
  static final String MUTO = "\uD83D\uDD34 NESSUN SEGNALE dal laboratorio dalle 14:20.\nForse manca la corrente generale, oppure internet o il Wi-Fi.";
  static final String TORNATA = "\u2705 CORRENTE TORNATA in laboratorio. \u00C8 mancata circa 12 minuti (dalle 14:20).\nBatteria robot 78%.";
  static final String PROVA = "\uD83D\uDD14 PROVA: gli allarmi della corrente arrivano qui.";
  static final Set<String> DUE = new HashSet<>(Arrays.asList(Regole.CORRENTE, Regole.SEGNALE));

  private static Regole.Msg m(String t, long o) { return new Regole.Msg(t, o); }

  @Test public void tipi() {
    assertEquals(Regole.CORRENTE, Regole.tipo(CAVO));
    assertEquals(Regole.CORRENTE, Regole.tipo("\u26A1 Il telefono robot risponde di nuovo, ma al cavo NON arriva corrente (batteria 60%)."));
    assertEquals(Regole.SEGNALE, Regole.tipo(MUTO));
    assertEquals(Regole.PROVA, Regole.tipo(PROVA));
    assertEquals(Regole.WIFI, Regole.tipo("\uD83D\uDCF6 PROBLEMA ALLA WI-FI ZAVAN dalle 10:00.\nIl telefono robot"));
    assertEquals(Regole.STAMPE, Regole.tipo("\uD83D\uDDA8 3 biglietti fermi da pi\u00F9 di 5 minuti (il pi\u00F9 vecchio da 9 min)."));
    assertEquals(Regole.MUTO, Regole.tipo("\u26A0\uFE0F ROBOT-X MUTO da 31 minuti (ultimo segno di vita 10:00)."));
    assertEquals(Regole.MUTO, Regole.tipo("\u26A0\uFE0F ROBOT B (guardiano del robot) muto da 31 minuti: accessibilita spenta"));
  }

  @Test public void nonSuona() {
    assertEquals("", Regole.tipo(TORNATA));
    assertEquals("", Regole.tipo("\u2705 SEGNALE TORNATO dal laboratorio dopo circa 1 ora.\nMancava la corrente: manca corrente"));
    assertEquals("", Regole.tipo("Claude-X, ordine di Drive: 2 file nuovi\nmanca corrente"));
    assertEquals("", Regole.tipo(""));
  }

  @Test public void sceglie() {
    assertEquals(CAVO, Regole.daSuonare(Arrays.asList(m(CAVO, 1)), DUE).testo);
    assertNull("gia tornata", Regole.daSuonare(Arrays.asList(m(CAVO, 1), m(TORNATA, 2)), DUE));
    assertEquals("mancata di nuovo", CAVO, Regole.daSuonare(Arrays.asList(m(TORNATA, 1), m(CAVO, 2)), DUE).testo);
    assertNull("tipo spento", Regole.daSuonare(Arrays.asList(m("\uD83D\uDDA8 1 biglietto fermo da", 1)), DUE));
    assertEquals("la prova suona sempre", PROVA, Regole.daSuonare(Arrays.asList(m(PROVA, 1)), new HashSet<>()).testo);
  }

  @Test public void chat() {
    assertEquals("Claude-X", Regole.chat("Claude-X (3 nuovi messaggi)"));
    assertEquals("Claude-X", Regole.chat("Claude-X"));
    assertEquals("Allarmi (laboratorio)", Regole.chat("Allarmi (laboratorio)"));
  }

  /** Testi di IPRATICO-X 1.32.0 (controllo delle 07:30 e 15:30). */
  @Test public void cassaESuite() {
    String cassa = "ALLARME CASSA: PREZZI SBAGLIATI (controllo delle 07:30)\nin cassa NON ci sono i prezzi A (mattina).";
    assertEquals(Regole.CASSA, Regole.tipo(cassa));
    assertEquals(Regole.CASSA, Regole.tipo("\uD83D\uDD34 ALLARME CASSA: PREZZI SBAGLIATI"));
    assertEquals(Regole.SUITE, Regole.tipo("ALLARME SUITE\n2 app in rosso"));
    assertEquals(Regole.PROVA, Regole.tipo("PROVA ALLARME CASSA da IPRATICO-X: nessun problema vero, solo una prova del messaggio."));
    assertEquals("nota di pubblicazione", "", Regole.tipo("Pubblicata IPRATICO-X: ora manda un Telegram ALLARME CASSA"));
    assertEquals("ALLARME CASSA", Regole.titolo(cassa));
    assertEquals(cassa, Regole.daSuonare(Arrays.asList(m(cassa, 1)), new HashSet<>(Arrays.asList(Regole.CASSA))).testo);
    assertNull("spento", Regole.daSuonare(Arrays.asList(m(cassa, 1)), DUE));
  }

  @Test public void titoli() {
    assertEquals("MANCA CORRENTE", Regole.titolo(CAVO));
    assertEquals("NESSUN SEGNALE", Regole.titolo(MUTO));
    assertEquals("PROVA", Regole.titolo("Prova del suono: non \u00E8 un allarme vero."));
  }

  @Test public void dolcePoiPiuForte() {
    assertEquals(0.10f, Sirena.forza(1, 0), 0.001f);
    assertEquals(0.30f, Sirena.forza(1, 180000), 0.001f);
    assertEquals(0.80f, Sirena.forza(1, 240000), 0.001f);
    assertEquals(0.80f, Sirena.forza(1, Sirena.SUONO), 0.001f);
    assertEquals(0.30f, Sirena.forza(2, 0), 0.001f);
    for (long ms = 1000, p = 0; ms < Sirena.SUONO; p = ms, ms += 1000) {
      assertTrue(Sirena.forza(1, ms) >= Sirena.forza(1, p));
      assertTrue("mai uno scatto", Sirena.forza(1, ms) - Sirena.forza(1, p) < 0.02f);
    }
  }

  @Test public void rintocco() {
    short[] s = Sirena.onda();
    assertEquals(Sirena.HZ * 3, s.length);
    int max = 0;
    for (short x : s) max = Math.max(max, Math.abs(x));
    assertTrue("si sente", max > 12000);
    assertTrue("non distorce", max < 32000);
    assertTrue("attacco morbido", Math.abs(s[20]) < 2000);
    assertTrue("finisce in silenzio", Math.abs(s[s.length - 1]) < 50);
  }
}
