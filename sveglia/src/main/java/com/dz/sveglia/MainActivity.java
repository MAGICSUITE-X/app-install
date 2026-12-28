package com.dz.sveglia;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Guida: un passo alla volta, col segno di fatto. Finita la guida mostra se la sveglia e pronta. */
public class MainActivity extends Activity {
  static final int VERDE = 0xFF1E7D34, BLU = 0xFF1565C0, SCURO = 0xFF37474F, BIANCO = 0xFFFFFFFF;
  private final Handler h = new Handler(Looper.getMainLooper());
  private LinearLayout l;
  private String mostrato = "";

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout fuori = Vista.pagina(this, 0xFF0A0A0A);
    ScrollView s = new ScrollView(this);
    l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    s.addView(l);
    fuori.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
    TextView f = Vista.testo(this, "idea e sviluppo by Daniel Zavan · " + BuildConfig.VERSION_NAME, 12, false);
    fuori.addView(f);
    setContentView(fuori);
  }

  private final Runnable giro = new Runnable() { @Override public void run() { mostra(); h.postDelayed(this, 1000); } };
  @Override protected void onResume() {
    super.onResume();
    if (ascolta() && !Ascolto.vivo) NotificationListenerService.requestRebind(new ComponentName(this, Ascolto.class));
    h.post(giro);
  }
  @Override protected void onPause() { super.onPause(); h.removeCallbacks(giro); }

  // ---- controlli
  private boolean telegram() {
    if (BuildConfig.PACCHETTO_PROVA.length() > 0) return true;   // telefono simulato: Telegram non c'e
    for (String p : Ascolto.TELEGRAM) if (getPackageManager().getLaunchIntentForPackage(p) != null) return true;
    return false;
  }
  private boolean notifiche() { return getSystemService(NotificationManager.class).areNotificationsEnabled(); }
  private boolean ascolta() {
    String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
    if (s != null) for (String x : s.split(":")) {
      ComponentName n = ComponentName.unflattenFromString(x);
      if (n != null && n.getPackageName().equals(getPackageName())) return true;
    }
    return false;
  }
  private boolean batteria() { return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()); }
  private boolean schermo() { return Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager.class).canUseFullScreenIntent(); }

  /** Primo passo da fare, 0 = permessi a posto: si apre la pagina delle impostazioni, anche se manca ancora la PROVA. */
  private int passo() {
    if (!telegram()) return 1;
    if (!Memoria.p(this).getBoolean("entrato", false)) return 2;
    if (!notifiche()) return 3;
    if (!ascolta()) return 4;
    if (!batteria()) return 5;
    if (!schermo()) return 6;
    return 0;
  }

  private void mostra() {
    int p = passo();
    String ora = p + "|" + Ascolto.vivo + "|" + Memoria.chat(this) + "|" + Memoria.accesi(this) + "|" + disturbo() + "|" + Memoria.suono(this) + "|" + Memoria.provata(this);
    if (ora.equals(mostrato)) return;
    mostrato = ora;
    l.removeAllViews();
    if (p == 0) { pronta(); return; }
    l.addView(Vista.testo(this, "SVEGLIA-X", 24, true));
    l.addView(Vista.testo(this, "Passo " + p + " di 6", 18, false));
    switch (p) {
      case 1:
        dice("Installa Telegram", "Si apre il Play Store: tocca INSTALLA, poi torna qui.");
        fa("APRI PLAY STORE", this::playStore);
        break;
      case 2:
        dice("Entra in Telegram", "1. Apri Telegram ed entra col tuo numero.\n2. Controlla che ci sia la chat dove arrivano gli allarmi.\n3. In Telegram, Impostazioni, Notifiche: lascia accesa l'anteprima dei messaggi.\n4. Non silenziare la chat.");
        fa("APRI TELEGRAM", this::apriTelegram);
        fa2("FATTO, SONO DENTRO", () -> Memoria.p(this).edit().putBoolean("entrato", true).apply());
        break;
      case 3:
        dice("Permetti gli avvisi", "Serve per mostrare l'allarme sullo schermo.");
        fa("PERMETTI", this::chiediNotifiche);
        break;
      case 4:
        dice("Fai leggere le notifiche", "Accendi SVEGLIA-X nell'elenco. Guarda solo gli allarmi di Telegram e non ha accesso a internet.\n\nSe Android dice che è un'impostazione con restrizioni:\n1. tocca SBLOCCA qui sotto;\n2. tocca i tre puntini in alto;\n3. scegli \"Consenti impostazioni con restrizioni\";\n4. torna qui e riprova.");
        fa("APRI L'ELENCO", this::apriAscolto);
        fa2("SBLOCCA", this::scheda);
        break;
      case 5:
        dice("Togli il risparmio batteria", "Tocca CONSENTI, se no Android può fermare la sveglia.\n\nSu Samsung aggiungi SVEGLIA-X anche in Impostazioni, Batteria, Limiti utilizzo in background, App mai in sospensione.");
        fa("APRI", () -> apri(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pacchetto())));
        break;
      default:
        dice("Permetti lo schermo intero", "Così l'allarme si vede anche a telefono bloccato.");
        fa("APRI", () -> { if (Build.VERSION.SDK_INT >= 34) apri(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pacchetto())); });
    }
  }

  private void pronta() {
    boolean ok = Ascolto.vivo && !disturbo(), provata = Memoria.provata(this);
    TextView t = Vista.testo(this, !ok ? "! SVEGLIA DA CONTROLLARE" : provata ? "✓ SVEGLIA PRONTA" : "! MANCA LA PROVA", 26, true);
    t.setTextColor(ok && provata ? 0xFF66E08A : 0xFFFFB74D);
    l.addView(t);
    if (!Ascolto.vivo) l.addView(Vista.testo(this, "L'ascolto delle notifiche non è partito. Aspetta qualche secondo; se resta così, riavvia il telefono.", 18, false));
    if (disturbo()) l.addView(Vista.testo(this, "Non disturbare adesso blocca anche le sveglie: permettile nelle impostazioni di Non disturbare.", 18, false));
    if (!provata) l.addView(Vista.testo(this, "Tocca PROVA in ORDINI-X, ROBOT, ALLARMI e tieni chiusa la chat di Telegram: entro circa 5 minuti il telefono suona. Se il messaggio arriva ma non suona, accendi l'anteprima dei messaggi nelle notifiche di Telegram.", 18, false));
    else l.addView(Vista.testo(this, "Chat: " + (Memoria.chat(this).isEmpty() ? "tutte quelle di Telegram" : Memoria.chat(this)), 18, false));
    boolean mio = !Memoria.suono(this).isEmpty();
    l.addView(Vista.testo(this, "Suono: " + (mio ? Memoria.nomeSuono(this) : "rintocco dolce"), 18, false));
    fa("PROVA IL SUONO", this::provaSuono);
    fa("SCEGLI IL SUONO", this::scegliSuono);
    if (mio) fa2("TORNA AL RINTOCCO DOLCE", () -> Memoria.suono(this, "", ""));
    l.addView(Vista.testo(this, "Tocca per accendere o spegnere:", 16, false));
    scelta(Regole.CORRENTE, "Manca la corrente");
    scelta(Regole.SEGNALE, "Nessun segnale dal laboratorio");
    scelta(Regole.CASSA, "Allarme cassa (prezzi sbagliati)");
    scelta(Regole.SUITE, "Allarme suite");
    scelta(Regole.MUTO, "Robot muto");
    scelta(Regole.WIFI, "Problema alla Wi-Fi");
    scelta(Regole.STAMPE, "Biglietti fermi");
    if (provata) fa2("CAMBIA CHAT", () -> { Memoria.chat(this, ""); Memoria.provata(this, false); toast("Ora serve un messaggio di prova dalla chat nuova"); });
  }

  /** Non disturbare impostato in modo che nemmeno le sveglie suonano. */
  private boolean disturbo() {
    return getSystemService(NotificationManager.class).getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_NONE;
  }

  private void scelta(String tipo, String nome) {
    boolean si = Memoria.accesi(this).contains(tipo);
    l.addView(Vista.tasto(this, (si ? "✓ SUONA: " : "✕ NON SUONA: ") + nome, si ? VERDE : SCURO, BIANCO, () -> { Memoria.acceso(this, tipo, !si); mostra(); }));
  }
  private void dice(String titolo, String testo) {
    l.addView(Vista.testo(this, titolo, 26, true));
    l.addView(Vista.testo(this, testo, 18, false));
  }
  private void fa(String s, Runnable r) { l.addView(Vista.tasto(this, s, BLU, BIANCO, r)); }
  private void fa2(String s, Runnable r) { l.addView(Vista.tasto(this, s, SCURO, BIANCO, () -> { r.run(); mostra(); })); }
  private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

  // ---- azioni
  private Uri pacchetto() { return Uri.parse("package:" + getPackageName()); }
  private boolean apri(Intent i) {
    try { startActivity(i); return true; } catch (Exception e) { return false; }
  }
  private void playStore() {
    if (!apri(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=org.telegram.messenger"))))
      apri(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=org.telegram.messenger")));
  }
  private void apriTelegram() {
    for (String p : Ascolto.TELEGRAM) {
      Intent i = getPackageManager().getLaunchIntentForPackage(p);
      if (i != null && apri(i)) return;
    }
  }
  private void chiediNotifiche() {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        && (!Memoria.p(this).getBoolean("chiesto", false) || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
      Memoria.p(this).edit().putBoolean("chiesto", true).apply();
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    } else apri(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
  }
  private void apriAscolto() { apri(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
  private void scheda() { apri(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pacchetto())); }
  private void scegliSuono() {
    Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
      .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
      .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Suono dell'allarme")
      .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
      .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false);
    if (!Memoria.suono(this).isEmpty()) i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(Memoria.suono(this)));
    try { startActivityForResult(i, 2); } catch (Exception e) { toast("Questo telefono non apre l'elenco dei suoni"); }
  }
  @Override protected void onActivityResult(int n, int esito, Intent i) {
    super.onActivityResult(n, esito, i);
    Uri u = n == 2 && esito == RESULT_OK && i != null ? (Uri) i.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI) : null;
    if (u == null) return;
    String nome = "suono scelto";
    try { nome = RingtoneManager.getRingtone(this, u).getTitle(this); } catch (Exception e) { android.util.Log.w("SVEGLIA", "nome: " + e); }
    Memoria.suono(this, u.toString(), nome);
  }
  private void provaSuono() {
    Suona.avvia(this, "Prova del suono: non è un allarme vero.");
    apri(new Intent(this, Allarme.class));
  }
}
