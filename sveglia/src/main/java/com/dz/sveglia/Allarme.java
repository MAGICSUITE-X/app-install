package com.dz.sveglia;

import android.app.Activity;
import android.app.KeyguardManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;

/** L'allarme a tutto schermo, anche a telefono bloccato: arancione che pulsa piano finche non si tocca HO VISTO. */
public class Allarme extends Activity {
  static final int ARANCIO = 0xFFD84F00;
  private static final int SCURO = 0xFF4A1B00;
  private static final long RESPIRO = 3000;
  private final Handler h = new Handler(Looper.getMainLooper());
  private LinearLayout l;
  private TextView titolo, t;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
    else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    l = Vista.pagina(this, SCURO);
    TextClock o = new TextClock(this);
    o.setFormat12Hour("HH:mm");
    o.setFormat24Hour("HH:mm");
    o.setTextSize(30);
    o.setTextColor(Color.WHITE);
    l.addView(o);
    titolo = Vista.testo(this, "", 44, true);
    l.addView(titolo);
    t = Vista.testo(this, "", 24, false);
    ScrollView s = new ScrollView(this);
    s.addView(t);
    l.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
    TextView v = Vista.tasto(this, "HO VISTO", Color.WHITE, SCURO, () -> { Suona.ferma(this); finish(); });
    v.setTextSize(30);
    v.setGravity(Gravity.CENTER);
    v.setPadding(0, Vista.dp(this, 26), 0, Vista.dp(this, 26));
    l.addView(v);
    setContentView(l);
  }

  // fermata dalla notifica: la pagina si chiude da sola
  private final Runnable giro = new Runnable() { @Override public void run() {
    if (!Sirena.attiva()) { finish(); return; }
    if (!Sirena.testo.contentEquals(t.getText())) { t.setText(Sirena.testo); titolo.setText(Regole.titolo(Sirena.testo)); }
    double k = (1 - Math.cos(2 * Math.PI * (SystemClock.uptimeMillis() % RESPIRO) / RESPIRO)) / 2;   // 0 scuro, 1 arancione
    l.setBackgroundColor(Color.rgb(tra(Color.red(SCURO), Color.red(ARANCIO), k), tra(Color.green(SCURO), Color.green(ARANCIO), k), tra(Color.blue(SCURO), Color.blue(ARANCIO), k)));
    h.postDelayed(this, 40);
  } };
  private static int tra(int a, int b, double k) { return (int) Math.round(a + (b - a) * k); }
  @Override protected void onResume() { super.onResume(); h.post(giro); }
  @Override protected void onPause() { super.onPause(); h.removeCallbacks(giro); }
}
