#!/usr/bin/env python3
"""Takes the store screenshots of the phone app on a running emulator, in English and German.

    python3 tools/store/screenshots.py <debug APK> <output folder>

The looks in library.json are put into the app first, so every run shows the same content.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape

APP = "io.github.jnbp.watchmixer"
HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "..", "app", "src", "main", "res")
LOCALES = {"en-US": "values", "de-DE": "values-de"}


def adb(*args, **options):
    return subprocess.run(["adb", *args], check=True, capture_output=True, **options).stdout


def shell(command, **options):
    return adb("shell", command, **options).decode()


def strings(folder):
    tree = ET.parse(os.path.join(RES, folder, "strings.xml"))
    return {e.get("name"): (e.text or "").replace("\\'", "'") for e in tree.getroot()}


def find(text):
    """The middle of the first element with this text or description, or None."""
    for _ in range(5):
        shell("uiautomator dump /sdcard/ui.xml || true")
        try:
            root = ET.fromstring(shell("cat /sdcard/ui.xml"))
        except (ET.ParseError, subprocess.CalledProcessError):
            time.sleep(1)
            continue
        for node in root.iter("node"):
            if text in (node.get("text"), node.get("content-desc")):
                left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                return (left + right) // 2, (top + bottom) // 2
        time.sleep(1)
    return None


def tap(text):
    spot = find(text)
    if spot is None:
        print(shell("cat /sdcard/ui.xml || true"))
        raise SystemExit(f"Not on screen: {text}")
    shell(f"input tap {spot[0]} {spot[1]}")
    time.sleep(1.5)


def seed():
    with open(os.path.join(HERE, "library.json"), encoding="utf-8") as f:
        library = escape(f.read().strip())
    xml = f'<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="library">{library}</string></map>\n'
    shell(f"am force-stop {APP}")
    shell(f"run-as {APP} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/library.xml'", input=xml.encode())


def main(apk, out):
    adb("install", "-r", apk)
    shell("settings put global hide_error_dialogs 1")
    shell("settings put global sysui_demo_allowed 1")
    adb("root")
    adb("wait-for-device")
    shell("settings put global auto_time 0")
    for command in ("enter", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e mobile hide", "notifications -e visible false"):
        shell(f"am broadcast -a com.android.systemui.demo -e command {command}")
    for locale, folder in LOCALES.items():
        text = strings(folder)
        target = os.path.join(out, locale)
        os.makedirs(target, exist_ok=True)

        def shot(name):
            # 10:08 on every picture, a moment before the seconds of the drawn watches.
            shell("date $(date +%m%d)1008$(date +%Y).34")
            time.sleep(3)
            with open(os.path.join(target, name + ".png"), "wb") as f:
                f.write(adb("exec-out", "screencap", "-p"))

        def start():
            shell(f"am force-stop {APP}")
            shell(f"am start -W -n {APP}/.MainActivity")
            time.sleep(4)

        seed()
        shell("cmd uimode night no")
        shell(f"cmd locale set-app-locales {APP} --locales {locale}")
        start()
        shot("1_discover")
        tap(text["customize"])
        tap(text["tab_dial"])
        shot("2_mixer")
        tap(text["back"])
        tap(text["page_mine"])
        tap(text["look_dome"])
        tap(text["tab_hands"])
        shot("3_hands")
        tap(text["back"])
        shot("4_looks")
        tap(text["page_watch"])
        shot("5_watch")
        shell("cmd uimode night yes")
        start()
        tap(text["page_mine"])
        tap(text["look_stack"])
        tap(text["tab_colors"])
        shot("6_colors")
    shell("cmd uimode night no")


if __name__ == "__main__":
    main(*sys.argv[1:])
