package com.dz.sveglia;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

/**
 * Avviso dolce sul canale della sveglia: un rintocco (o il suono scelto) e un colpetto ogni 10 secondi, da piano a poco piu forte;
 * dopo 3 minuti senza HO VISTO sale. 6 minuti, pausa 5, per tre volte. Il volume della sveglia del telefono non si tocca.
 */
final class Sirena {
  static final long SUONO = 6 * 60000L, PAUSA = 5 * 60000L, OGNI = 10000L;
  static final int GIRI = 3, HZ = 22050;
  static volatile String testo = "";

  private static final Handler H = new Handler(Looper.getMainLooper());
  private static Context c;
  private static AudioTrack a;
  private static Ringtone r;
  private static PowerManager.WakeLock w;
  private static int giro;
  private static long inizio, colpo;
  private static boolean attiva;

  private Sirena() {}

  static synchronized boolean attiva() { return attiva; }

  static synchronized void avvia(Context ctx, String t) {
    spegni();
    c = ctx; testo = t; giro = 0; attiva = true;
    w = c.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sveglia:suona");
    w.acquire(GIRI * (SUONO + PAUSA));
    accendi();
  }

  static synchronized void ferma() { spegni(); }

  /** Quanto forte, da 0 a 1, dopo tanti millisecondi dall'inizio del giro. */
  static float forza(int giro, long ms) {
    if (giro > 1) return tra(0.30f, 0.80f, ms, 60000);
    return ms < 180000 ? tra(0.10f, 0.30f, ms, 180000) : tra(0.30f, 0.80f, ms - 180000, 60000);
  }
  private static float tra(float da, float a, long ms, long in) { return da + (a - da) * Math.min(1f, ms / (float) in); }

  private static AudioAttributes canale() {
    return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
  }

  private static synchronized void accendi() {
    if (!attiva) return;
    giro++;
    inizio = SystemClock.elapsedRealtime();
    colpo = 0;
    String s = Memoria.suono(c);
    if (!s.isEmpty()) try {
      r = RingtoneManager.getRingtone(c, Uri.parse(s));
      if (r != null) r.setAudioAttributes(canale());
    } catch (Exception e) { Log.w("SVEGLIA", "suono scelto: " + e); r = null; }
    Log.i("SVEGLIA", "GIRO " + giro);
    passo();
  }

  /** Una volta al secondo: aggiorna il volume e, ogni 10 secondi, fa ripartire il suono se e finito. */
  private static synchronized void passo() {
    if (!attiva) return;
    long ms = SystemClock.elapsedRealtime() - inizio;
    if (ms >= SUONO) {
      zitta();
      if (giro < GIRI) H.postDelayed(Sirena::accendi, PAUSA);   // dopo l'ultimo giro resta l'avviso sullo schermo
      return;
    }
    float f = forza(giro, ms);
    try {
      if (r != null) r.setVolume(f);
      if (a != null) a.setVolume(f);
    } catch (Exception e) { Log.w("SVEGLIA", "volume: " + e); }
    if (ms >= colpo) {
      colpo = ms + OGNI - 500;   // i passi sono di un secondo, con qualche ritardo
      suona(f);
      try { c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE), canale()); }
      catch (Exception e) { Log.w("SVEGLIA", "vibrazione: " + e); }
    }
    H.postDelayed(Sirena::passo, 1000);
  }

  private static void suona(float f) {
    if (r != null) try {
      if (!r.isPlaying()) r.play();
      if (r.isPlaying()) { Log.i("SVEGLIA", "SCELTO " + Math.round(f * 100)); return; }
      Log.w("SVEGLIA", "il suono scelto non parte: rintocco");
      r = null;
    } catch (Exception e) { Log.w("SVEGLIA", "suono scelto: " + e); r = null; }
    try {
      if (a == null) {
        short[] s = onda();
        a = new AudioTrack.Builder().setAudioAttributes(canale())
          .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(HZ).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
          .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.length * 2).build();
        a.write(s, 0, s.length);
      } else { a.stop(); a.reloadStaticData(); }
      a.setVolume(f);
      a.play();
      Log.i("SVEGLIA", "RINTOCCO " + Math.round(f * 100));
    } catch (Exception e) { Log.e("SVEGLIA", "suono", e); }
  }

  private static void zitta() {
    if (r != null) { try { r.stop(); } catch (Exception e) { Log.w("SVEGLIA", "stop: " + e); } r = null; }
    if (a != null) { try { a.stop(); } catch (Exception e) { Log.w("SVEGLIA", "stop: " + e); } a.release(); a = null; }
    if (c != null) c.getSystemService(Vibrator.class).cancel();
  }

  private static void spegni() {
    attiva = false;
    H.removeCallbacksAndMessages(null);
    zitta();
    if (w != null && w.isHeld()) w.release();
    w = null;
  }

  /** Rintocco di campana di 3 secondi: attacco morbido, poi si spegne da solo. */
  static short[] onda() {
    short[] s = new short[HZ * 3];
    for (int i = 0; i < s.length; i++) {
      double t = i / (double) HZ, k = 2 * Math.PI * 523.25 * t;
      double v = Math.sin(k) * Math.exp(-1.6 * t) + 0.35 * Math.sin(2 * k) * Math.exp(-2.6 * t) + 0.12 * Math.sin(3 * k) * Math.exp(-4 * t);
      double bordi = Math.min(1, t / 0.03) * Math.min(1, (3 - t) / 0.2);
      s[i] = (short) (v * bordi * 21000);
    }
    return s;
  }
}
