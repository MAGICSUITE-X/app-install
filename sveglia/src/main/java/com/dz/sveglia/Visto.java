package com.dz.sveglia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Tasto HO VISTO della notifica. */
public class Visto extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) { Suona.ferma(c); }
}
