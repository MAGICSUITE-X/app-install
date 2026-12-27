#!/usr/bin/env python3
"""Prova di SVEGLIA-X su un telefono Android simulato: le notifiche di Telegram le finge adb (com.android.shell, solo nell'APK di prova).

Uso: prova.py APK CARTELLA_ESITI
"""
import os, re, shlex, subprocess, sys, time
import xml.etree.ElementTree as ET

APK, D = sys.argv[1:3]
P = "com.dz.sveglia"
A = P + "/" + P + ".Ascolto"
os.makedirs(D, exist_ok=True)
ERR = []


def adb(*a, **k): return subprocess.run(["adb", *a], capture_output=True, text=True, timeout=120, **k).stdout
def sh(c): return adb("shell", c)
def suoni(): return re.findall(r"SUONO (\w+)", adb("logcat", "-d", "-s", "SVEGLIA:I"))
def rintocchi(): return list(map(int, re.findall(r"RINTOCCO (\d+)", adb("logcat", "-d", "-s", "SVEGLIA:I"))))
def foto(n):
    with open(f"{D}/{n}.png", "wb") as f: f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)


def dice(ok, cosa):
    print("OK  " if ok else "NO  ", cosa, flush=True)
    if not ok: ERR.append(cosa); foto(f"errore-{len(ERR)}")


def aspetta(f, sec=20):
    t = time.time() + sec
    while time.time() < t:
        if f(): return True
        time.sleep(0.5)
    return False


def pagina():
    sh("uiautomator dump /sdcard/v.xml")
    try: return [(n.get("text"), n.get("bounds")) for n in ET.fromstring(sh("cat /sdcard/v.xml")).iter("node")]
    except ET.ParseError: return []


def vede(t): return any(t in (x or "") for x, _ in pagina())


def tocca(t):
    for x, b in pagina():
        if t in (x or ""):
            q = list(map(int, re.findall(r"\d+", b)))
            sh(f"input tap {(q[0]+q[2])//2} {(q[1]+q[3])//2}")
            return True
    return False


def manda(chat, testo, tag): sh(f"cmd notification post -t {shlex.quote(chat)} {tag} {shlex.quote(testo)}")
def volume(): return (re.search(r"volume is (\d+)", sh("cmd media_session volume --stream 4 --get")) or [0, "?"])[1]


PROVA = "\U0001F514 PROVA: gli allarmi della corrente arrivano qui."
CAVO = "\u26A1 MANCA CORRENTE in laboratorio da circa le 14:20. Il telefono robot va a batteria (80%)."

print(adb("install", "-r", "-g", APK))
adb("logcat", "-c")
sh(f"am start -n {P}/.MainActivity")
dice(aspetta(lambda: vede("Passo 2 di 7")), "guida: passo Telegram"); foto("1-telegram")
tocca("FATTO, SONO DENTRO")
dice(aspetta(lambda: vede("Passo 4 di 7")), "guida: passo accesso alle notifiche"); foto("2-accesso")
sh(f"cmd notification allow_listener {A}")
dice(aspetta(lambda: vede("Passo 5 di 7")), "guida: passo batteria")
sh(f"dumpsys deviceidle whitelist +{P}")
dice(aspetta(lambda: vede("Passo 7 di 7")), "guida: passo messaggio di prova"); foto("3-prova")

sh("cmd audio set-ringer-mode SILENT"); sh("cmd media_session volume --stream 4 --set 2")
prima = volume()
manda("Claude-X", PROVA, "a")
dice(aspetta(lambda: suoni() == ["PROVA"]), "la PROVA suona")
time.sleep(3)
dice(volume() == prima, "volume della sveglia non toccato")
dice(rintocchi()[:1] == [10], "primo rintocco piano")
dice("USAGE_ALARM" in sh("dumpsys audio | grep -A3 'state:started'"), "suono in corso sul canale sveglia")
sh("cmd statusbar collapse")
sh("cmd statusbar expand-notifications"); time.sleep(2); foto("4-avviso")
dice(tocca("HO VISTO") or tocca("Ho visto"), "tasto HO VISTO nella notifica")
dice(aspetta(lambda: "FERMATA" in adb("logcat", "-d", "-s", "SVEGLIA:I")), "HO VISTO la ferma")
sh("cmd statusbar collapse"); sh(f"am start -n {P}/.MainActivity")
dice(aspetta(lambda: vede("SVEGLIA PRONTA") and vede("Chat: Claude-X")), "guida finita, chat imparata"); foto("5-pronta")

manda("Mamma", CAVO, "b"); time.sleep(4)
dice(suoni() == ["PROVA"], "stesso testo da un'altra chat: non suona")
manda("Claude-X", "\u2705 CORRENTE TORNATA in laboratorio. Mancata circa 12 minuti.", "c")
manda("Claude-X", "\U0001F5A8 3 biglietti fermi da più di 5 minuti.", "d"); time.sleep(4)
dice(suoni() == ["PROVA"], "corrente tornata e biglietti fermi: non suona")

sh("input keyevent KEYCODE_SLEEP"); time.sleep(3)
manda("Claude-X (2 nuovi messaggi)", CAVO, "e")
dice(aspetta(lambda: suoni() == ["PROVA", "CORRENTE"]), "MANCA CORRENTE suona a schermo spento")
dice(aspetta(lambda: "Awake" in sh("dumpsys power | grep mWakefulness=")), "lo schermo si accende")
dice(aspetta(lambda: vede("HO VISTO") and vede("MANCA CORRENTE")), "allarme a tutto schermo a telefono bloccato"); foto("6-allarme"); time.sleep(1.5); foto("6-allarme-dopo")
dice(open(f"{D}/6-allarme.png", "rb").read() != open(f"{D}/6-allarme-dopo.png", "rb").read(), "lo schermo pulsa")
n = len(rintocchi()); time.sleep(215); v = rintocchi()[n - 1:]
print("rintocchi", v)
dice(20 <= len(v) <= 24, "un rintocco ogni 10 secondi")
dice(v == sorted(v) and max(v[:17]) <= 30 and v[-1] >= 45, "piano per 3 minuti, poi piu forte")
tocca("HO VISTO"); time.sleep(2)
dice("state:started" not in sh(f"dumpsys audio | grep 'usage=USAGE_ALARM'"), "suono fermato dalla pagina")

sh("input keyevent KEYCODE_WAKEUP"); sh("wm dismiss-keyguard"); sh(f"am start -n {P}/.MainActivity")
dice(aspetta(lambda: tocca("SCEGLI IL SUONO")), "tasto SCEGLI IL SUONO"); time.sleep(4); foto("8-elenco")
def nodi():
    sh("rm -f /sdcard/v.xml; uiautomator dump /sdcard/v.xml")
    try: return [n for n in ET.fromstring(sh("cat /sdcard/v.xml")).iter("node") if n.get("text")]
    except ET.ParseError: return []
print("elenco", re.findall(r"mCurrentFocus=.*", sh("dumpsys window")), [(n.get("text"), n.get("class"), n.get("resource-id")) for n in nodi()])
if vede("Just once"):   # piu app sanno mostrare i suoni: si prende la prima
    if not vede("Sound picker with"): tocca("Sound") or tocca("Media")
    time.sleep(1); tocca("Just once"); time.sleep(4); foto("8-elenco-2")
    print("dopo la scelta", [(n.get("text"), n.get("class"), n.get("resource-id")) for n in nodi()])
FUORI = ("OK", "Cancel", "Suono dell'allarme", "Add ringtone", "SCEGLI IL SUONO")
voci = [(n.get("text"), list(map(int, re.findall(r"\d+", n.get("bounds"))))) for n in nodi()
        if n.get("package") != P and n.get("text") not in FUORI and n.get("class") in ("android.widget.CheckedTextView", "android.widget.RadioButton", "android.widget.TextView")]
print("suoni", [x for x, _ in voci])
if voci:
    x, q = voci[min(3, len(voci) - 1)]
    sh(f"input tap {(q[0]+q[2])//2} {(q[1]+q[3])//2}"); time.sleep(2); tocca("OK")
    dice(aspetta(lambda: vede("Suono: " + x)), "suono scelto dall'elenco"); foto("9-scelto")
    tocca("PROVA IL SUONO")
    dice(aspetta(lambda: "SCELTO 10" in adb("logcat", "-d", "-s", "SVEGLIA:I")), "suona quello scelto, partendo piano")
    tocca("HO VISTO"); time.sleep(2); tocca("TORNA AL RINTOCCO")
    dice(aspetta(lambda: vede("Suono: rintocco dolce")), "si torna al rintocco")
else: dice(False, "elenco dei suoni vuoto")

sh(f"cmd notification disallow_listener {A}"); time.sleep(2); sh(f"cmd notification allow_listener {A}"); time.sleep(5)
dice(suoni() == ["PROVA", "CORRENTE"], "allarme gia visto: non risuona quando l'ascolto riparte")

sh("input keyevent KEYCODE_WAKEUP"); sh("wm dismiss-keyguard"); sh("input keyevent KEYCODE_HOME")
pid = sh(f"pidof {P}").strip()
sh(f"run-as {P} kill -9 {pid}")
dice(aspetta(lambda: sh(f"pidof {P}").strip() not in ("", pid), 60), "app uccisa: Android la rimette su")
manda("Claude-X", "\U0001F534 NESSUN SEGNALE dal laboratorio dalle 15:00.", "f")
dice(aspetta(lambda: suoni()[-1:] == ["SEGNALE"], 40), "dopo il riavvio dell'app suona ancora")
time.sleep(2); foto("7-in-uso")
dice("FATAL EXCEPTION" not in adb("logcat", "-d", "-b", "crash"), "nessun errore grave")
open(f"{D}/logcat.txt", "w").write(adb("logcat", "-d"))
print("ERRORI:", ERR)
sys.exit(1 if ERR else 0)
