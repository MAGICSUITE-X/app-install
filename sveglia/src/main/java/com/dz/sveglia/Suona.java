package com.dz.sveglia;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/** Tiene accesa l'app mentre suona e mostra l'allarme a tutto schermo. */
public class Suona extends Service {
  static final int ID = 7;

  static void avvia(Context c, String testo) {
    Context a = c.getApplicationContext();
    Sirena.avvia(a, testo);
    try {
      if (Build.VERSION.SDK_INT >= 26) a.startForegroundService(new Intent(a, Suona.class));
    } catch (Exception e) {   // risparmio batteria ancora acceso: suona lo stesso, tenuta viva dall'ascolto notifiche
      Log.w("SVEGLIA", "senza servizio: " + e);
      a.getSystemService(NotificationManager.class).notify(ID, avviso(a));
    }
  }

  static void ferma(Context c) {
    Context a = c.getApplicationContext();
    Sirena.ferma();
    a.stopService(new Intent(a, Suona.class));
    a.getSystemService(NotificationManager.class).cancel(ID);
    Log.i("SVEGLIA", "FERMATA");
  }

  static Notification avviso(Context c) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    NotificationChannel k = new NotificationChannel("allarme", "Allarmi", NotificationManager.IMPORTANCE_HIGH);
    k.setSound(null, null);   // il suono lo fa Sirena, sul volume della sveglia
    k.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    nm.createNotificationChannel(k);
    int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    PendingIntent apri = PendingIntent.getActivity(c, 1, new Intent(c, Allarme.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), f);
    PendingIntent visto = PendingIntent.getBroadcast(c, 2, new Intent(c, Visto.class), f);
    String t = Sirena.testo;
    return new Notification.Builder(c, "allarme")
      .setSmallIcon(R.drawable.ic_fg)
      .setColor(Allarme.ARANCIO)
      .setContentTitle(Regole.titolo(t))
      .setContentText(Regole.primaRiga(t))
      .setStyle(new Notification.BigTextStyle().bigText(t))
      .setCategory(Notification.CATEGORY_ALARM)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setOngoing(true)
      .setContentIntent(apri)
      .setFullScreenIntent(apri, true)
      .addAction(new Notification.Action.Builder(null, "HO VISTO", visto).build())
      .build();
  }

  @Override public int onStartCommand(Intent i, int flags, int id) {
    if (Build.VERSION.SDK_INT >= 29) startForeground(ID, avviso(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
    else startForeground(ID, avviso(this));
    if (!Sirena.attiva()) { stopForeground(true); stopSelf(); }
    return START_NOT_STICKY;
  }

  @Override public IBinder onBind(Intent i) { return null; }
}
