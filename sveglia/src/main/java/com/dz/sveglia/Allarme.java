package com.dz.sveglia;

import android.app.Activity;
import android.app.KeyguardManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** L'allarme a tutto schermo, anche a telefono bloccato. */
public class Allarme extends Activity {
  private final Handler h = new Handler(Looper.getMainLooper());
  private TextView t;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
    else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    LinearLayout l = Vista.pagina(this, 0xFFB3261E);
    l.addView(Vista.testo(this, "ALLARME", 34, true));
    t = Vista.testo(this, "", 24, false);
    ScrollView s = new ScrollView(this);
    s.addView(t);
    l.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
    TextView v = Vista.tasto(this, "HO VISTO", Color.WHITE, 0xFFB3261E, () -> { Suona.ferma(this); finish(); });
    v.setTextSize(30);
    v.setGravity(Gravity.CENTER);
    v.setPadding(0, Vista.dp(this, 26), 0, Vista.dp(this, 26));
    l.addView(v);
    setContentView(l);
  }

  // fermata dalla notifica: la pagina si chiude da sola
  private final Runnable giro = new Runnable() { @Override public void run() {
    t.setText(Sirena.testo);
    if (!Sirena.attiva()) finish(); else h.postDelayed(this, 500);
  } };
  @Override protected void onResume() { super.onResume(); h.post(giro); }
  @Override protected void onPause() { super.onPause(); h.removeCallbacks(giro); }
}
