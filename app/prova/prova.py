#!/usr/bin/env python3
"""Prova di APPINSTALL-X su un telefono Android simulato: in DISPENSA un campo file con "capture" apre la fotocamera e la foto arriva alla pagina; nelle altre app resta la scelta dei file.

Uso: prova.py APK CARTELLA_ESITI   (APK debug compilato con -PappId=dz-app -PappUnico=true)
"""
import http.server, json, os, re, subprocess, sys, threading, time

APK, D = sys.argv[1:3]
APP = "com.dz.install.appinstall_x" if "amici" in os.path.basename(APK) else "com.dz.install.dz_app"
os.makedirs(D, exist_ok=True)
foto = []
ELENCO = [{"id": i, "nome": n, "url": "http://10.0.2.2:8766/", "colore": "#534AB7", "k": "PROV-APRO-VAAA"}
          for i, n in (("dispensa-di-yari", "DISPENSA"), ("altra-app", "ALTRA"))]
ELENCO.append(dict(ELENCO[1], id="app-bloccata", nome="BLOCCATA", blocco=True))

# «Scatta» = stesso campo di DISPENSA; «Galleria» = campo senza capture, deve restare la scelta dei file.
PAGINA = b"""<!DOCTYPE html><meta name="viewport" content="width=device-width"><title>Prova</title>
<style>body{margin:0;background:#fff}label{display:block;height:40vh;font:40px sans-serif;border:2px solid}input{position:absolute;opacity:0;width:1px;height:1px}</style>
<label>SCATTA<input id="a" type="file" accept="image/*" capture="environment"></label>
<label>GALLERIA<input id="b" type="file" accept="image/*"></label><p id="e">pronta</p>
<script>a.onchange=async()=>{const f=a.files[0];a.value='';let m;try{const i=await createImageBitmap(f);m=[f.type,f.size,i.width,i.height].join(' ')}catch(x){m='errore '+x}
e.textContent=m;fetch('/foto',{method:'POST',body:m})}</script>"""


class S(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.end_headers()
        self.wfile.write(PAGINA)

    def do_POST(self):
        foto.append(self.rfile.read(int(self.headers["Content-Length"])).decode())
        self.send_response(204)
        self.end_headers()

    def log_message(self, *a):
        pass


def adb(*a, ok=True, entra=None):
    r = subprocess.run(["adb", *a], input=entra, capture_output=True, text=True, timeout=180)
    if ok and r.returncode:
        raise SystemExit("adb %s: %s %s" % (" ".join(a), r.stdout, r.stderr))
    return r.stdout.strip()


def sh(c, ok=True):
    return adb("shell", c, ok=ok)


def schermata(nome):
    with open(os.path.join(D, nome + ".png"), "wb") as o:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=o, timeout=60)


def aspetta(cosa, f, sec):
    t = time.time()
    while time.time() - t < sec:
        r = f()
        if r:
            print("OK   %s (%.0f s)" % (cosa, time.time() - t), flush=True)
            return r
        time.sleep(1)
    schermata("ko")
    print("KO   %s: non successo in %d s\n%s" % (cosa, sec, davanti()), flush=True)
    trova("^$")
    print("     testi:", re.findall(r'(?:text|content-desc)="([^"]+)"', sh("cat /sdcard/v.xml", ok=False)), flush=True)
    # Perche l'app non e piu davanti: errore dell'app o chiusura decisa dal telefono simulato
    print(sh("logcat -d -b crash | tail -40; logcat -d -b events,system | grep -E 'am_|wm_|Force stop|Killing' | grep '%s' | tail -40" % APP, ok=False), flush=True)
    raise SystemExit(1)


def davanti():
    return sh("dumpsys activity activities | grep -E 'ResumedActivity'", ok=False)


def trova(modello):
    """Centro del primo elemento sullo schermo che corrisponde (testo o id)."""
    sh("rm -f /sdcard/v.xml; uiautomator dump /sdcard/v.xml", ok=False)  # senza rm resterebbe la schermata di prima
    for n in re.findall(r"<node [^>]*>", sh("cat /sdcard/v.xml", ok=False)):
        if re.search(modello, n):
            x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
            if x2 > x1 and y2 > y1:
                return (x1 + x2) // 2, (y1 + y2) // 2


def tocca(p):
    sh("input tap %d %d" % p)


threading.Thread(target=http.server.ThreadingHTTPServer(("0.0.0.0", 8766), S).serve_forever, daemon=True).start()
adb("install", "-r", APK)
# I Google Play Services del telefono simulato si riavviano da soli e Android chiude con loro l'app aperta
# ("depends on provider ...FontsProvider in dying proc com.google.android.gms.persistent"): qui non servono, via.
print("    ", sh("pm disable-user --user 0 com.google.android.gms", ok=False), flush=True)
time.sleep(5)
cam = sh("cmd package resolve-activity --brief -a android.media.action.IMAGE_CAPTURE").splitlines()[-1].split("/")[0]
print("     fotocamera del telefono simulato:", cam, flush=True)
for p in ("CAMERA", "RECORD_AUDIO", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"):
    sh("pm grant %s android.permission.%s" % (cam, p), ok=False)
adb("logcat", "-c", ok=False)
prefs = '<?xml version="1.0" encoding="utf-8"?><map><string name="apps">%s</string></map>' % json.dumps(ELENCO).replace('"', "&quot;")
adb("shell", "run-as %s sh -c 'mkdir -p shared_prefs && cat > shared_prefs/cfg.xml'" % APP, entra=prefs)


def apri(nome):
    sh("am force-stop " + APP)
    # 0x10008000 = attivita nuova e pulita: se no resta davanti la galleria aperta da una prova precedente
    sh("am start -W -f 0x10008000 -n %s/com.dz.install.MainActivity" % APP)
    tocca(aspetta("elenco delle app: " + nome, lambda: trova(r'text="%s"' % nome), 90))


apri("DISPENSA")
scatta = aspetta("pagina aperta", lambda: trova(r'(text|content-desc)="SCATTA'), 90)
schermata("1-pagina")

tocca(scatta)
aspetta("1. «Scatta» apre la fotocamera", lambda: cam in davanti(), 30)
time.sleep(4)
schermata("2-fotocamera")
sh("input keyevent KEYCODE_BACK")
aspetta("2. indietro senza foto: torna alla pagina", lambda: APP in davanti(), 20)
time.sleep(2)
assert not foto, "KO   2. foto arrivata senza scattare"

tocca(scatta)
aspetta("3. dopo l'annullamento si riapre", lambda: cam in davanti(), 30)
time.sleep(4)
sh("input keyevent KEYCODE_CAMERA")
conferma = aspetta("   foto scattata", lambda: trova(r'resource-id="[^"]*(done_button|btn_done)"'), 40)
schermata("3-conferma")
tocca(conferma)
aspetta("4. la foto arriva alla pagina", lambda: foto, 40)
print("     ", foto, flush=True)
tipo, byte, w, h = foto[0].split()
assert tipo == "image/jpeg" and int(byte) > 5000 and min(int(w), int(h)) >= 480, "KO   4. foto troppo piccola"
schermata("4-foto")

tocca(aspetta("   pagina di nuovo davanti", lambda: trova(r'(text|content-desc)="GALLERIA'), 30))
aspetta("5. senza capture resta la scelta dei file", lambda: davanti() and APP not in davanti() and cam not in davanti(), 30)
schermata("5-galleria")

apri("ALTRA")
tocca(aspetta("   pagina di un'altra app", lambda: trova(r'(text|content-desc)="SCATTA'), 90))
aspetta("6. nelle altre app «Scatta» resta la scelta dei file", lambda: davanti() and APP not in davanti() and cam not in davanti(), 30)
schermata("6-altra-app")
# Blocco con impronta o PIN del telefono (29/12/2026): solo l'app che lo ha acceso.
PIN = r'(resource-id="[^"]*(lockPassword|password_entry|pinEntry)[^"]*"|text="Impronta o PIN del telefono")'
PAG, CASA = r'(text|content-desc)="SCATTA', r'text="BLOCCATA"'
sh("locksettings set-pin 1234")
apri("ALTRA")
aspetta("7. app senza blocco: si apre subito anche con il PIN sul telefono", lambda: trova(PAG), 90)
apri("BLOCCATA")
aspetta("8. app con blocco: chiede impronta o PIN", lambda: trova(PIN), 40)
schermata("8-blocco")
assert not trova(PAG), "KO   8. pagina visibile prima dello sblocco"
sh("input keyevent KEYCODE_BACK")
time.sleep(3)
if trova(PIN):
    sh("input keyevent KEYCODE_BACK")  # il primo indietro puo chiudere solo la tastiera
aspetta("9. annullato: torna all'elenco", lambda: not trova(PIN) and trova(CASA) and not trova(PAG), 30)


def scrivi_pin(cosa):
    aspetta(cosa + ": chiede il PIN", lambda: trova(PIN), 40)
    time.sleep(2)
    sh("input text 1234")
    sh("input keyevent KEYCODE_ENTER")


tocca(aspetta("   elenco", lambda: trova(CASA), 20))
scrivi_pin("10")
aspetta("10. PIN giusto: l'app si apre", lambda: trova(PAG), 90)
schermata("10-aperta")


def fuori(sec):
    sh("input keyevent KEYCODE_HOME")
    time.sleep(sec)
    sh("am start -W -n %s/com.dz.install.MainActivity" % APP)


fuori(3)
aspetta("11. rientro subito: niente richiesta", lambda: trova(PAG) and not trova(PIN), 30)
fuori(13)
scrivi_pin("12. rientro dopo un po'")
aspetta("12. sbloccata: la pagina e ancora li", lambda: trova(PAG), 30)
fuori(13)
aspetta("13. rientro dopo un po', annullato", lambda: trova(PIN), 40)
sh("input keyevent KEYCODE_BACK")
time.sleep(3)
if trova(PIN):
    sh("input keyevent KEYCODE_BACK")
aspetta("13. torna all'elenco, pagina chiusa", lambda: trova(CASA) and not trova(PAG), 30)
schermata("13-elenco")
sh("locksettings clear --old 1234")
apri("BLOCCATA")
aspetta("14. telefono senza blocco schermo: si apre", lambda: trova(PAG), 90)
assert APP not in sh("logcat -d -b crash", ok=False), "KO   l'app si e chiusa"
print("TUTTO OK", flush=True)
