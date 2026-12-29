#!/usr/bin/env python3
"""Controlla i permessi di un APK APPINSTALL-X. Uso: amici.py APK amici|robot   (serve ANDROID_HOME)
amici = solo i permessi in elenco e nessun servizio; robot = accessibilita ancora presente."""
import glob, os, re, subprocess, sys

APK, TIPO = sys.argv[1:3]
aapt = sorted(glob.glob(os.environ["ANDROID_HOME"] + "/build-tools/*/aapt2"),
              key=lambda p: [int(x) for x in re.findall(r"\d+", p)])[-1]


def leggi(*a):
    return subprocess.run([aapt, "dump", *a], capture_output=True, text=True, check=True).stdout


albero = leggi("xmltree", "--file", "AndroidManifest.xml", APK)
perm = set(re.findall(r"uses-permission: name='([^']+)'", leggi("permissions", APK)))
if TIPO == "robot":
    ok = "BIND_ACCESSIBILITY_SERVICE" in albero and "com.dz.install.Guardiano" in albero and perm
    print("OK   versione robot: accessibilita presente" if ok else "KO   versione robot SENZA accessibilita")
else:
    ammessi = {"android.permission." + p for p in ("INTERNET", "USE_BIOMETRIC", "REQUEST_INSTALL_PACKAGES")}
    troppi = {p for p in perm - ammessi if not p.endswith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")}
    vietati = re.findall(r"BIND_\w+|\w*SMS\w*|E: (?:service|receiver)\b", albero)
    ok = perm and not troppi and not vietati
    print("OK   versione amici: solo %s" % sorted(perm) if ok else "KO   versione amici: in piu %s %s" % (troppi, vietati))
sys.exit(0 if ok else 1)
