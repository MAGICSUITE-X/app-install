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
dice(aspetta(lambda: vede("Passo 2 di 6")), "guida: passo Telegram"); foto("1-telegram")
tocca("FATTO, SONO DENTRO")
dice(aspetta(lambda: vede("Passo 4 di 6")), "guida: passo accesso alle notifiche"); foto("2-accesso")
sh(f"cmd notification allow_listener {A}")
dice(aspetta(lambda: vede("Passo 5 di 6")), "guida: passo batteria")
sh(f"dumpsys deviceidle whitelist +{P}")
dice(aspetta(lambda: vede("MANCA LA PROVA") and vede("SCEGLI IL SUONO")), "impostazioni aperte anche senza la PROVA"); foto("3-prova")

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

# elenco dei suoni: quello di Google (telefono simulato) ha le raccolte, poi i suoni, poi il salvataggio
def nodi():
    sh("rm -f /sdcard/v.xml; uiautomator dump /sdcard/v.xml")
    try: return [(n.get("text") or n.get("content-desc"), n.get("bounds"), n.get("resource-id").split("/")[-1], n.get("package")) for n in ET.fromstring(sh("cat /sdcard/v.xml")).iter("node") if n.get("text") or n.get("content-desc")]
    except ET.ParseError: return []
def premi(b): q = list(map(int, re.findall(r"\d+", b))); sh(f"input tap {(q[0]+q[2])//2} {(q[1]+q[3])//2}"); time.sleep(2)
def mostra(n): v = nodi(); print(n, [(x, i) for x, _, i, _ in v], flush=True); return v
def fuori(): return P not in "".join(re.findall(r"mCurrentFocus=.*", sh("dumpsys window")))


dice(tocca("SCEGLI IL SUONO") and aspetta(fuori), "SCEGLI IL SUONO apre l'elenco"); time.sleep(3)
tocca("Pixel Sounds"); time.sleep(3); foto("8-elenco")
def brani(): return [n for n in nodi() if n[2] == "track_title"]
aspetta(lambda: len(brani()) > 2, 40)   # l'elenco si riempie con calma
v = brani()
if len(v) > 2: premi(v[2][1])
mostra("toccato"); tocca("SAVE"); time.sleep(3)
for _ in range(3):
    if fuori(): sh("input keyevent KEYCODE_BACK"); time.sleep(2)
mostra("tornato"); foto("9-scelto")
dice(vede("TORNA AL RINTOCCO"), "suono scelto dall'elenco")
tocca("PROVA IL SUONO")
dice(aspetta(lambda: "SCELTO 10" in adb("logcat", "-d", "-s", "SVEGLIA:I")), "suona quello scelto, partendo piano")
tocca("HO VISTO"); time.sleep(2); tocca("TORNA AL RINTOCCO")
dice(aspetta(lambda: vede("Suono: rintocco dolce")), "si torna al rintocco")

manda("Mamma", CAVO, "b"); time.sleep(4)
dice(suoni() == ["PROVA"], "stesso testo da un'altra chat: non suona")
manda("Claude-X", "\u2705 CORRENTE TORNATA in laboratorio. Mancata circa 12 minuti.", "c")
manda("Claude-X", "\U0001F5A8 3 biglietti fermi da più di 5 minuti.", "d"); time.sleep(4)
dice(suoni() == ["PROVA"], "corrente tornata e biglietti fermi: non suona")

manda("Claude-X", "ALLARME CASSA: PREZZI SBAGLIATI (controllo delle 07:30)", "g")
dice(aspetta(lambda: suoni() == ["PROVA", "CASSA"]), "ALLARME CASSA suona")
sh("cmd statusbar expand-notifications"); time.sleep(2); tocca("HO VISTO") or tocca("Ho visto"); sh("cmd statusbar collapse")

sh("input keyevent KEYCODE_SLEEP"); time.sleep(3)
manda("Claude-X (2 nuovi messaggi)", CAVO, "e")
dice(aspetta(lambda: suoni() == ["PROVA", "CASSA", "CORRENTE"]), "MANCA CORRENTE suona a schermo spento")
dice(aspetta(lambda: "Awake" in sh("dumpsys power | grep mWakefulness=")), "lo schermo si accende")
dice(aspetta(lambda: vede("HO VISTO") and vede("MANCA CORRENTE")), "allarme a tutto schermo a telefono bloccato"); foto("6-allarme"); time.sleep(1.5); foto("6-allarme-dopo")
dice(open(f"{D}/6-allarme.png", "rb").read() != open(f"{D}/6-allarme-dopo.png", "rb").read(), "lo schermo pulsa")
n = len(rintocchi()); time.sleep(215); v = rintocchi()[n - 1:]
print("rintocchi", v)
dice(20 <= len(v) <= 24, "un rintocco ogni 10 secondi")
dice(v == sorted(v) and max(v[:17]) <= 30 and v[-1] >= 45, "piano per 3 minuti, poi piu forte")
tocca("HO VISTO"); time.sleep(2)
dice("state:started" not in sh(f"dumpsys audio | grep 'usage=USAGE_ALARM'"), "suono fermato dalla pagina")

sh(f"cmd notification disallow_listener {A}"); time.sleep(2); sh(f"cmd notification allow_listener {A}"); time.sleep(5)
dice(suoni() == ["PROVA", "CASSA", "CORRENTE"], "allarme gia visto: non risuona quando l'ascolto riparte")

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
