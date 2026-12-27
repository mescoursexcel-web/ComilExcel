"""Essai de bout en bout sur émulateur : python3 essai.py chemin/app.apk dossier_captures"""
import os, re, subprocess, sys, time

APK, OUT = sys.argv[1], sys.argv[2]
P = "com.verroutactile"
os.makedirs(OUT, exist_ok=True)

def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace").stdout

def sh(cmd):
    return adb("shell", cmd)

def shot(name):
    time.sleep(1.2)
    with open(f"{OUT}/{name}.png", "wb") as f:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, check=True)

def find(rid):
    for _ in range(10):
        sh("uiautomator dump /sdcard/u.xml")
        xml = sh("cat /sdcard/u.xml")
        m = re.search(rf'resource-id="{P}:id/{rid}".*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            if y2 - y1 > 20:
                return (x1 + x2) // 2, (y1 + y2) // 2
        W, H = screen()
        sh(f"input swipe {W // 2} {H * 3 // 4} {W // 2} {H * 2 // 5} 400")
        time.sleep(1)
    shot("erreur")
    raise SystemExit(f"ECHEC : élément introuvable : {rid}")

def tap(rid):
    x, y = find(rid)
    sh(f"input tap {x} {y}")
    time.sleep(1)

def dump():
    return sh(f"dumpsys activity service {P}/.lock.LockService")

def buttons():
    return {n: (int(x) + int(w) // 2, int(y) + int(h) // 2, int(x), int(y), int(w), int(h))
            for n, x, y, w, h in re.findall(r"bouton=([^;\n]+);(-?\d+);(-?\d+);(\d+);(\d+)", dump())}

def expect(cond, label):
    print(("OK    " if cond else "ECHEC ") + label, flush=True)
    if not cond:
        shot("erreur")
        print(dump())
        print(adb("logcat", "-d", "-t", "300", "AndroidRuntime:E", "*:S"))
        sys.exit(1)

def start():
    sh(f"am start -W -n {P}/.ui.MainActivity")
    time.sleep(2)

def open_keypad():
    x, y = buttons()["Déverrouiller"][:2]
    sh(f"input swipe {x} {y} {x} {y} 2600")
    time.sleep(1)

def type_code(code):
    b = buttons()
    for c in code:
        x, y = b[f"Touche {c}"][:2]
        sh(f"input tap {x} {y}")
        time.sleep(0.4)

def screen():
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    return int.from_bytes(png[16:20], "big"), int.from_bytes(png[20:24], "big")

def all_keys_visible():
    W, H = screen()
    b = buttons()
    keys = [v for n, v in b.items() if n.startswith("Touche") or n in ("Fermer", "Effacer")]
    return len(keys) == 12 and all(x >= 0 and y >= 0 and x + w <= W and y + h <= H for _, _, x, y, w, h in keys)

adb("root"); time.sleep(3); adb("wait-for-device")
print(adb("install", "-r", APK))
sh("settings put global window_animation_scale 0")
sh("settings put global animator_duration_scale 0")
sh("settings put global transition_animation_scale 0")
sh(f"appops set {P} SYSTEM_ALERT_WINDOW allow")
sh(f"pm grant {P} android.permission.POST_NOTIFICATIONS")

start(); shot("01_accueil")
tap("editPin"); sh("input text 1234"); sh("input keyevent KEYCODE_BACK"); time.sleep(1)
tap("btnSavePin"); time.sleep(2)
tap("delay3")
find("btnLock"); shot("02_accueil_bas")
tap("btnLock"); time.sleep(5)
expect("etat=LOCKED" in dump(), "verrouillage actif après le délai")
start(); shot("03_verrouille")
sh("uiautomator dump /sdcard/u.xml")
xml = sh("cat /sdcard/u.xml")
m = re.search(rf'resource-id="{P}:id/btnStop|resource-id="{P}:id/btnSettings"', xml)
W, H = screen()
sh(f"input tap {W // 6} {H // 2}")
g = re.search(rf'resource-id="{P}:id/btnSettings".*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
if g:
    x1, y1, x2, y2 = map(int, g.groups())
    sh(f"input tap {x1 + 10} {y2 - 10}"); time.sleep(2)
    expect("SettingsActivity" not in sh("dumpsys activity activities | grep -i resumedactivity"), "les touchers sont bloqués")
open_keypad(); shot("04_clavier")
expect(all_keys_visible(), "les 12 touches sont entièrement visibles (portrait)")
type_code("0000"); shot("05_code_faux")
expect("etat=LOCKED" in dump(), "un code faux ne déverrouille pas")
type_code("1234"); time.sleep(1)
expect("etat=IDLE" in dump(), "le bon code déverrouille")

# Paysage
sh("settings put system accelerometer_rotation 0")
sh("settings put system user_rotation 1"); time.sleep(3)
start(); tap("btnLock"); time.sleep(5)
start()
expect("etat=LOCKED" in dump(), "verrouillage en paysage")
open_keypad(); shot("06_clavier_paysage")
expect(all_keys_visible(), "les 12 touches sont entièrement visibles (paysage)")
type_code("1234"); time.sleep(1)
expect("etat=IDLE" in dump(), "déverrouillage en paysage")
sh("settings put system user_rotation 0"); time.sleep(3)

sh(f"am force-stop {P}"); start(); tap("btnSettings"); shot("07_parametres")
tap("btnHelp"); shot("08_mode_emploi")
sh("cmd uimode night yes"); sh(f"am force-stop {P}"); start(); shot("09_sombre")
expect("FATAL EXCEPTION" not in adb("logcat", "-d", "AndroidRuntime:E", "*:S"), "aucun plantage")
