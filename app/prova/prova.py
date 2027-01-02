#!/usr/bin/env python3
"""Prova di APPINSTALL-X su un telefono Android simulato: in DISPENSA un campo file con "capture" apre la fotocamera e la foto arriva alla pagina; nelle altre app resta la scelta dei file.

Uso: prova.py APK CARTELLA_ESITI   (APK debug compilato con -PappId=dz-app -PappUnico=true)
"""
import http.server, json, os, re, subprocess, sys, threading, time

APK, D = sys.argv[1:3]
APP = "com.dz.install.appinstall_x" if "amici" in os.path.basename(APK) else "com.dz.install.dz_app"
os.makedirs(D, exist_ok=True)
foto, chiamate, ponte = [], [], []
ELENCO = [{"id": i, "nome": n, "url": "http://10.0.2.2:8766/", "colore": "#534AB7", "k": "PROV-APRO-VAAA"}
          for i, n in (("dispensa-di-yari", "DISPENSA"), ("altra-app", "ALTRA"))]
CONTI = len(sys.argv) > 3 and sys.argv[3] == "conti"
if CONTI:  # telefono con WebView recente: app apribili con qualsiasi account (02/01/2027)
    ELENCO = [{"id": n.lower(), "nome": n, "url": "http://10.0.2.2:8766/" + n.lower(), "colore": "#534AB7", "k": "PROV-APRO-VAAA"}
              for n in ("CONTO", "APERTA", "PRIVATA", "CODICE", "COLPIN")]
if not CONTI:
    ELENCO.append(dict(ELENCO[1], id="app-nuova", nome="NUOVA"))  # nessuna scelta: dal 02/01/2027 chiede l'impronta (non agli amici)
    ELENCO[1]["blocco"] = False  # tolto dalla persona
ELENCO.append(dict(ELENCO[1], id="app-bloccata", nome="BLOCCATA", blocco=True))
COD = "c0" * 32

# «Scatta» = stesso campo di DISPENSA; «Galleria» = campo senza capture, deve restare la scelta dei file.
PAGINA = b"""<!DOCTYPE html><meta name="viewport" content="width=device-width"><title>Prova</title>
<style>body{margin:0;background:#fff}label{display:block;height:40vh;font:40px sans-serif;border:2px solid}input{position:absolute;opacity:0;width:1px;height:1px}</style>
<label>SCATTA<input id="a" type="file" accept="image/*" capture="environment"></label>
<label>GALLERIA<input id="b" type="file" accept="image/*"></label><p id="e">pronta</p><iframe hidden></iframe>
<script>a.onchange=async()=>{const f=a.files[0];a.value='';let m;try{const i=await createImageBitmap(f);m=[f.type,f.size,i.width,i.height].join(' ')}catch(x){m='errore '+x}
e.textContent=m;fetch('/foto',{method:'POST',body:m})}</script>"""


class S(http.server.BaseHTTPRequestHandler):
    def conti(self):
        """Google finto: CONTO collega un account sbagliato; APERTA (per tutti) con un account collegato da errore; PRIVATA vuole l'account 1."""
        u, c = self.path, self.headers.get("Cookie") or ""
        chiamate.append((u, c))
        testa, corpo = [], "<iframe hidden></iframe><h1>%s</h1>"
        if u == "/conto":
            testa, t = [("Set-Cookie", "conto=2; Path=/; Max-Age=9999")], "COLLEGATO DUE"
        elif u == "/entra":
            testa, t = [("Set-Cookie", "conto=1; Path=/; Max-Age=9999"), ("Location", "/privata")], ""
        elif u == "/accounts":
            corpo, t = "<a href='/entra' style='display:block;font:60px sans-serif;height:50vh'>%s</a>", "ENTRA"
        elif "conto=" not in c and u == "/privata":
            testa, t = [("Location", "/accounts")], ""
        elif u == "/privata" and "conto=1" in c:
            t = "PRIVATA VISIBILE"
        elif u in ("/codice?i=" + COD, "/colpin?k=PROVA123"):
            t = "RICORDATO"
        elif u == "/codice":
            corpo, t = corpo + "<script>DZ.msg('dz-codice:" + COD + "')</script>", "PRIMA VOLTA"
        elif u == "/colpin":
            corpo, t = corpo + "<script>DZ.msg('dz-browser:PROVA123|https://script.google.com/macros/s/AKfycbxPROVAPROVAPROVAPROVA/exec')</script>", "PRIMA VOLTA"
        elif u == "/aperta" and "conto=" not in c:
            t = "APERTA VISIBILE"
        else:
            corpo, t = "<p>%s</p>", "Impossibile aprire il file in questo momento."
        self.send_response(302 if "Location" in dict(testa) else 200)
        for n, v in testa + [("Content-Type", "text/html; charset=utf-8"), ("Cache-Control", "no-store")]:
            self.send_header(n, v)
        self.end_headers()
        self.wfile.write(("<!DOCTYPE html><html><meta name=viewport content='width=device-width'><body style='background:#fff'>" + corpo % t).encode())

    def do_GET(self):
        if CONTI:
            return self.conti()
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.end_headers()
        self.wfile.write(PAGINA)

    def do_POST(self):
        if CONTI:  # ponte di MAGICBROWSER-X: coi cookie di un account risponde la pagina di errore
            b, c = json.loads(self.rfile.read(int(self.headers["Content-Length"]))), self.headers.get("Cookie") or ""
            ponte.append((b["cmd"], bool(c)))
            self.send_response(200)
            self.end_headers()
            self.wfile.write(b"<!DOCTYPE html><html>Impossibile aprire il file" if c else b'{"ok":true,"comandi":[]}')
            return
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


def salvate():
    return sh("run-as %s cat shared_prefs/cfg.xml" % APP, ok=False).replace("&quot;", '"')


if CONTI:
    print("     WebView:", sh("dumpsys webviewupdate | grep -i 'current webview'", ok=False), flush=True)
    testo = lambda t: (lambda: trova(r'(text|content-desc)="%s' % t))
    apri("CONTO")
    aspetta("1. account sbagliato collegato", testo("COLLEGATO DUE"), 90)
    assert '"senza"' not in salvate(), "KO   1. una app che va non deve cambiare profilo"
    apri("APERTA")
    aspetta("2. app per tutti: si apre anche con l'account sbagliato", testo("APERTA VISIBILE"), 60)
    schermata("conti-2-aperta")
    time.sleep(3)
    assert '"senza":true' in salvate(), "KO   2. non ricordato"
    chiamate.clear()
    apri("APERTA")
    aspetta("3. la volta dopo si apre subito", testo("APERTA VISIBILE"), 60)
    k = [c for u, c in chiamate if u == "/aperta"]
    assert k == [""], "KO   3. chiamate: %s" % k
    apri("PRIVATA")
    cambia = aspetta("4. app privata: spiega e propone di cambiare account", testo("CAMBIA ACCOUNT"), 60)
    schermata("conti-4-privata")
    tocca(cambia)
    tocca(aspetta("5. uscito: si puo entrare con un altro", testo("ENTRA"), 60))
    aspetta("6. con l'account giusto si apre", testo("PRIVATA VISIBILE"), 60)
    time.sleep(3)
    assert salvate().count('"senza":true') == 1, "KO   6. la privata non deve restare senza account"
    apri("CODICE")
    aspetta("6b. prima apertura: la pagina consegna il codice", testo("PRIMA VOLTA"), 60)
    time.sleep(3)
    apri("CODICE")
    aspetta("6c. poi il telefono mette il codice da solo", testo("RICORDATO"), 60)
    if "amici" not in os.path.basename(APK):
        apri("COLPIN")
        aspetta("6d. PIN scritto: si apre il browser", lambda: "BrowserActivity" in davanti(), 60)
        time.sleep(3)
        apri("COLPIN")
        aspetta("6e. poi il PIN non si scrive piu", testo("RICORDATO"), 60)
        adb("root")
        time.sleep(5)
        adb("wait-for-device")
        sh("am force-stop " + APP)
        sh("am start -W -n %s/com.dz.install.BrowserActivity --es ponte http://10.0.2.2:8766/ponte --es pin PROVA123" % APP)
        time.sleep(8)
        schermata("conti-7-browser")
        if not trova(r'text="[^"]*CONDIVIDI CON CLAUDE'):
            tocca(aspetta("   cerchietto del browser", testo("⚙"), 60))
        tocca(aspetta("   tasto CONDIVIDI", lambda: trova(r'text="[^"]*CONDIVIDI CON CLAUDE'), 30))
        aspetta("7. il ponte risponde anche con l'account sbagliato", lambda: len([1 for _, c in ponte if not c]) > 3, 60)
        schermata("conti-7-condiviso")
        time.sleep(5)
        print("     ", ponte, flush=True)
        assert not any(c for _, c in ponte[-4:]), "KO   7. continua a provare con l'account"
    assert APP not in sh("logcat -d -b crash", ok=False), "KO   l'app si e chiusa"
    print("TUTTO OK", flush=True)
    sys.exit(0)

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
apri("NUOVA")
if "amici" in os.path.basename(APK):
    aspetta("7b. amici: le altre app come prima, senza blocco", lambda: trova(PAG), 90)
else:
    aspetta("7b. app senza scelta: chiede impronta o PIN", lambda: trova(PIN), 40)
    adb("shell", "run-as %s sh -c 'cat > shared_prefs/abx.xml'" % APP, entra='<?xml version="1.0" encoding="utf-8"?><map><boolean name="robot" value="true" /></map>')
    apri("NUOVA")
    aspetta("7c. telefono robot: mai la richiesta", lambda: trova(PAG) and not trova(PIN), 90)
    sh("am force-stop " + APP)
    sh("run-as %s rm shared_prefs/abx.xml" % APP)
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
