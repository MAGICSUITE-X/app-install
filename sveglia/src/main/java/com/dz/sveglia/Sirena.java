package com.dz.sveglia;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

/** Sirena a due toni sul volume della sveglia: 5 minuti, pausa 5, per tre volte, finche non si tocca HO VISTO. */
final class Sirena {
  static final long SUONO = 5 * 60000L, PAUSA = 5 * 60000L;
  static final int GIRI = 3, HZ = 22050;
  static volatile String testo = "";

  private static final Handler H = new Handler(Looper.getMainLooper());
  private static Context c;
  private static AudioTrack a;
  private static PowerManager.WakeLock w;
  private static int giro, volume = -1;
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

  private static synchronized void accendi() {
    if (!attiva) return;
    giro++;
    AudioManager m = c.getSystemService(AudioManager.class);
    try {
      if (volume < 0) volume = m.getStreamVolume(AudioManager.STREAM_ALARM);
      m.setStreamVolume(AudioManager.STREAM_ALARM, m.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
    } catch (Exception e) { Log.w("SVEGLIA", "volume: " + e); }   // Non disturbare totale: Android non lascia toccare il volume
    AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    try {
      short[] s = onda();
      a = new AudioTrack.Builder().setAudioAttributes(at)
        .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(HZ).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.length * 2).build();
      a.write(s, 0, s.length);
      a.setLoopPoints(0, s.length, -1);
      a.play();
    } catch (Exception e) { Log.e("SVEGLIA", "suono", e); }
    try { c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 300}, 0), at); }
    catch (Exception e) { Log.w("SVEGLIA", "vibrazione: " + e); }
    Log.i("SVEGLIA", "GIRO " + giro);
    H.postDelayed(Sirena::pausa, SUONO);
  }

  private static synchronized void pausa() {
    if (!attiva) return;
    zitta();
    if (giro < GIRI) H.postDelayed(Sirena::accendi, PAUSA);   // dopo l'ultimo giro resta l'avviso sullo schermo
  }

  private static void zitta() {
    if (a != null) { try { a.stop(); } catch (Exception e) { Log.w("SVEGLIA", "stop: " + e); } a.release(); a = null; }
    if (c == null) return;
    c.getSystemService(Vibrator.class).cancel();
    if (volume >= 0) {
      try { c.getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_ALARM, volume, 0); } catch (Exception e) { Log.w("SVEGLIA", "volume: " + e); }
      volume = -1;
    }
  }

  private static void spegni() {
    attiva = false;
    H.removeCallbacksAndMessages(null);
    zitta();
    if (w != null && w.isHeld()) w.release();
    w = null;
  }

  /** Due secondi: mezzo secondo acuto, mezzo grave, due volte. */
  static short[] onda() {
    short[] s = new short[HZ * 2];
    double f = 0;
    for (int i = 0; i < s.length; i++) {
      f += 2 * Math.PI * ((i / (HZ / 2)) % 2 == 0 ? 1240 : 880) / HZ;
      double v = Math.sin(f) + 0.4 * Math.sin(3 * f);
      s[i] = (short) (Math.max(-1, Math.min(1, v)) * 30000);
    }
    return s;
  }
}
