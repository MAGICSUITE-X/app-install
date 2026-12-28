#!/usr/bin/env python3
"""Prova di APPINSTALL-X su un telefono Android simulato: un campo file con "capture" apre la fotocamera e la foto arriva alla pagina.

Uso: prova.py APK CARTELLA_ESITI   (APK debug compilato con -PappId=prova -PappUrl=http://10.0.2.2:8766/)
"""
import http.server, os, re, subprocess, sys, threading, time

APK, D = sys.argv[1:3]
APP = "com.dz.install.prova"
os.makedirs(D, exist_ok=True)
foto = []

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


def adb(*a, ok=True):
    r = subprocess.run(["adb", *a], capture_output=True, text=True, timeout=180)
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
    raise SystemExit(1)


def davanti():
    return sh("dumpsys activity activities | grep -E 'ResumedActivity'", ok=False)


def trova(modello):
    """Centro del primo elemento sullo schermo che corrisponde (testo o id)."""
    sh("uiautomator dump /sdcard/v.xml", ok=False)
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
sh("am start -W -n %s/com.dz.install.MainActivity" % APP)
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
assert APP not in sh("logcat -d -b crash", ok=False), "KO   l'app si e chiusa"
print("TUTTO OK", flush=True)
