package com.dz.sveglia;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Vista {
  private Vista() {}

  static int dp(Context c, int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

  static LinearLayout pagina(Activity a, int colore) {
    LinearLayout l = new LinearLayout(a);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setBackgroundColor(colore);
    int m = dp(a, 18);
    l.setPadding(m, m, m, m);
    l.setOnApplyWindowInsetsListener((v, i) -> {
      v.setPadding(m, m + i.getSystemWindowInsetTop(), m, m + i.getSystemWindowInsetBottom());
      return i;
    });
    return l;
  }

  static TextView testo(Context c, String s, int sp, boolean forte) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(sp);
    t.setTextColor(Color.WHITE);
    if (forte) t.setTypeface(Typeface.DEFAULT_BOLD);
    t.setPadding(0, dp(c, 4), 0, dp(c, 4));
    return t;
  }

  static TextView tasto(Context c, String s, int sfondo, int scritta, Runnable r) {
    TextView t = testo(c, s, 18, true);
    t.setTextColor(scritta);
    t.setGravity(Gravity.CENTER);
    GradientDrawable g = new GradientDrawable();
    g.setColor(sfondo);
    g.setCornerRadius(dp(c, 12));
    t.setBackground(g);
    t.setPadding(dp(c, 10), dp(c, 12), dp(c, 10), dp(c, 12));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.topMargin = dp(c, 8);
    t.setLayoutParams(p);
    t.setClickable(true);
    t.setOnClickListener(v -> r.run());
    return t;
  }
}
