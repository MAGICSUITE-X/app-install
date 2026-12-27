package com.dz.sveglia;

import android.app.Notification;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Legge solo le notifiche di Telegram, solo per riconoscere gli allarmi. Non salva e non manda i testi da nessuna parte. */
public class Ascolto extends NotificationListenerService {
  static final List<String> TELEGRAM = Arrays.asList("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram");
  static final long VECCHIO = 60 * 60 * 1000L;
  static volatile boolean vivo;

  @Override public void onListenerConnected() {
    vivo = true;
    // allarmi arrivati mentre l'ascolto era fermo
    try { for (StatusBarNotification s : getActiveNotifications()) guarda(s); } catch (Exception e) { Log.w("SVEGLIA", "notifiche presenti", e); }
  }

  @Override public void onListenerDisconnected() { vivo = false; }

  @Override public void onNotificationPosted(StatusBarNotification s) {
    try { guarda(s); } catch (Exception e) { Log.e("SVEGLIA", "notifica", e); }
  }

  private void guarda(StatusBarNotification s) {
    String pk = s.getPackageName();
    if (!TELEGRAM.contains(pk) && !(BuildConfig.PACCHETTO_PROVA.length() > 0 && BuildConfig.PACCHETTO_PROVA.equals(pk))) return;
    Notification n = s.getNotification();
    if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;   // riassunto: il messaggio c'e anche nella notifica della chat
    String chat = Regole.chat(titolo(n.extras)), nostra = Memoria.chat(this);
    if (!nostra.isEmpty() && !nostra.equals(chat)) return;
    List<Regole.Msg> nuovi = new ArrayList<>();
    for (Regole.Msg m : messaggi(n, s.getPostTime())) {
      if (Regole.tipo(m.testo).isEmpty() && !Regole.primaRiga(m.testo).contains("\u2705")) continue;
      if (System.currentTimeMillis() - m.ora < VECCHIO && Memoria.nuovo(this, m)) nuovi.add(m);
    }
    Regole.Msg a = Regole.daSuonare(nuovi, Memoria.accesi(this));
    if (a == null) return;
    // la prima PROVA insegna qual e la chat degli allarmi
    if (nostra.isEmpty() && Regole.tipo(a.testo).equals(Regole.PROVA)) { Memoria.chat(this, chat); Memoria.provata(this, true); }
    Log.i("SVEGLIA", "SUONO " + Regole.tipo(a.testo));
    Suona.avvia(this, a.testo);
  }

  private static String titolo(Bundle x) {
    CharSequence t = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
    if (t == null || t.length() == 0) t = x.getCharSequence(Notification.EXTRA_TITLE);
    return t == null ? "" : t.toString();
  }

  private static List<Regole.Msg> messaggi(Notification n, long arrivo) {
    List<Regole.Msg> r = new ArrayList<>();
    Parcelable[] mm = n.extras.getParcelableArray(Notification.EXTRA_MESSAGES);
    if (mm != null) for (Parcelable q : mm) {
      if (!(q instanceof Bundle)) continue;
      CharSequence t = ((Bundle) q).getCharSequence("text");
      if (t != null) r.add(new Regole.Msg(t.toString(), ((Bundle) q).getLong("time", arrivo)));
    }
    if (r.isEmpty()) {
      CharSequence t = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
      if (t == null) t = n.extras.getCharSequence(Notification.EXTRA_TEXT);
      if (t != null) r.add(new Regole.Msg(t.toString(), n.when > 0 ? n.when : arrivo));
    }
    return r;
  }
}
