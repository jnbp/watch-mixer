#!/usr/bin/env python3
"""Takes the store screenshots of the phone app on a running emulator, in English and German.

    python3 tools/store/screenshots.py <debug APK> <output folder>

The looks in library.json are put into the app first, so every run shows the same content.
"""
import os
import re
import struct
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
import zlib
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


def find(text, tries=5):
    """The middle of the first element with this text or description, or None."""
    for _ in range(tries):
        try:
            # The emulator sometimes loses its connection for a moment.
            shell("uiautomator dump /sdcard/ui.xml || true")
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


def dismiss_hanging():
    """Closes the message that another app hangs, which a slow emulator shows even before the app starts. True if there was one."""
    screen = shell("cat /sdcard/ui.xml || true")
    hanging = re.search(r'text="([^"]*) isn(?:\'|&apos;|&#39;)t responding"', screen)
    if hanging is None or hanging[1] == "Watch Mixer":
        return False
    print(f"{hanging[1]} hangs, waiting for it")
    spot = find("Wait")
    if spot:
        shell(f"input tap {spot[0]} {spot[1]}")
        time.sleep(3)
    return spot is not None


def tap(text):
    print(f"tap {text}", flush=True)
    spot = find(text)
    if spot is None and dismiss_hanging():
        spot = find(text)
    if spot is None:
        print(shell("cat /sdcard/ui.xml || true"))
        raise SystemExit(f"Not on screen: {text}")
    shell(f"input tap {spot[0]} {spot[1]}")
    time.sleep(1.5)


def scroll():
    """Brings the small looks out from under the page bar."""
    shell("input swipe 540 1700 540 900 400")
    time.sleep(1.5)


def seek(text):
    """Looks for a look further down the list."""
    for _ in range(12):
        spot = find(text, tries=1)
        # Further down it lies under the page bar, which would take the tap.
        if spot and spot[1] < 1950:
            break
        shell("input swipe 540 1750 540 1250 400")
        time.sleep(1)
    tap(text)


def seed():
    """Puts the looks into the app and marks the setup guide as seen."""
    with open(os.path.join(HERE, "library.json"), encoding="utf-8") as f:
        library = escape(f.read().strip())
    shell(f"am force-stop {APP}")
    for name, value in (("library", f'<string name="library">{library}</string>'), ("device", '<boolean name="guideSeen" value="true" />')):
        xml = f'<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>{value}</map>\n'
        shell(f"run-as {APP} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/{name}.xml'", input=xml.encode())


def load_own_font():
    """Puts a font where the app keeps one that the user has loaded."""
    with open(os.path.join(HERE, "..", "..", "shared", "res", "font", "wm_lines.ttf"), "rb") as f:
        shell(f"run-as {APP} sh -c 'mkdir -p files; cat > files/own_font.ttf'", input=f.read())


def load_own_photo():
    """Puts a painted evening sky where the app keeps the photo that the user has picked."""
    size = 450
    rows = bytearray()
    for y in range(size):
        rows.append(0)
        for x in range(size):
            sun = max(0.0, 1 - ((x - 300) ** 2 + (y - 250) ** 2) ** 0.5 / 170)
            rows += bytes(int(min(255, low + (high - low) * y / size + sun * 90)) for low, high in ((38, 226), (60, 142), (112, 96)))

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    header = struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(rows))) + chunk(b"IEND", b"")
    shell(f"run-as {APP} sh -c 'cat > files/own_photo.png'", input=png)


def main(apk, out):
    adb("install", "-r", apk)
    shell("settings put global hide_error_dialogs 1")
    shell("settings put global sysui_demo_allowed 1")
    adb("root")
    adb("wait-for-device")
    shell("settings put global auto_time 0")
    for command in ("enter", "clock -e hhmm 1008", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e mobile hide", "notifications -e visible false"):
        shell(f"am broadcast -a com.android.systemui.demo -e command {command}")
    for locale, folder in LOCALES.items():
        text = strings(folder)
        target = os.path.join(out, locale)
        os.makedirs(target, exist_ok=True)

        def shot(name, wait=3):
            # 10:08 on every picture, a moment before the seconds of the drawn watches.
            shell("date $(date +%m%d)1008$(date +%Y).34 || true")
            time.sleep(wait)
            with open(os.path.join(target, name + ".png"), "wb") as f:
                f.write(adb("exec-out", "screencap", "-p"))

        def start():
            shell(f"am force-stop {APP}")
            shell(f"am start -W -n {APP}/.MainActivity")
            time.sleep(4)

        shell("cmd uimode night no")
        shell(f"pm clear {APP}")
        shell(f"cmd locale set-app-locales {APP} --locales {locale}")
        start()
        shot("guide_1_start")
        tap(text["guide_start"])
        shot("guide_2_connect")
        tap(text["guide_without"])
        tap(text["look_dome"])
        shot("guide_3_look")
        seed()
        load_own_font()
        load_own_photo()
        start()
        shot("1_discover")
        tap(text["create_short"])
        shot("create")
        tap(text["back"])
        tap(text["page_mine"])
        tap(text["edit"])
        tap(text["part_display"])
        shot("displays")
        tap(text["part_numerals"])
        shot("2_mixer")
        tap(text["part_font"])
        tap(text["font_own"])
        shot("own_font")
        tap(text["part_surface"])
        shot("surfaces")
        tap(text["surface_photo"])
        shot("own_photo")
        # The bar only shows the neighbours of the chosen part, so it goes step by step.
        for part in ("colors", "seconds", "rim", "bezel", "around"):
            tap(text[f"part_{part}"])
        shot("rings")
        tap(text["part_infos"])
        tap(text["infos_circles"])
        shot("values")
        for part in ("around", "bezel", "rim", "seconds", "phone_colors"):
            tap(text[f"part_{part}"])
        tap(text["part_colors"])
        tap(text["colors_mix"])
        tap(text["own_hands"])
        shot("own_colors")
        tap(text["back"])
        tap(text["discard"])
        tap(text["page_discover"])
        shot("overview")
        tap(text["black"])
        shot("overview_black")
        tap(text["trial"])
        shot("overview_colour")
        # The colours stay when a subject opens and when it closes.
        tap(text["mood_elegant"])
        shot("elegant_colour")
        tap(text["back"])
        tap(text["colors_mix"])
        shot("mix_for_all")
        tap(text["save"])
        shot("mixed_for_all")
        tap(text["trial_none"])
        tap(text["mood_nature"])
        shot("nature")
        tap(text["look_summit"])
        shot("nature_picked")
        tap(text["trial"])
        tap(text["black_dial"])
        shot("nature_black")
        tap(text["colors_forest"])
        shot("nature_colour")
        tap(text["trial_none"])
        tap(text["trial"])
        # A swipe over the large watch leads to the next one.
        shell("input swipe 800 620 300 620 300")
        time.sleep(1)
        shot("nature_next")
        # A tap on the large watch opens it for a moment.
        shell("input tap 540 620")
        time.sleep(1.2)
        shot("opened", wait=0)
        time.sleep(3)
        tap(text["back"])
        shot("overview_picked")
        seek(text["mood_all"])
        tap(text["filter_digits"])
        shot("all_digits")
        tap(text["back"])
        tap(text["mood_retro"])
        shot("retro")
        seek(text["look_field_unit"])
        shot("retro_unit")
        tap(text["back"])
        for subject, look in (("sport", "panda"), ("special", "clockwork"), ("elegant", "opera"), ("light", "breath")):
            tap(text[f"mood_{subject}"])
            shot(subject)
            seek(text[f"look_{look}"])
            shot(look)
            tap(text["back"])
        # Depth has a ring already, and room for a few words.
        for subject in ("digital", "values", "special"):
            seek(text[f"mood_{subject}"])
            shell("input swipe 540 1700 540 1000 400")
            time.sleep(1.5)
            shell("input swipe 540 1700 540 1000 400")
            time.sleep(1.5)
            shot(f"more_{subject}")
            tap(text["back"])
        tap(text["mood_sport"])
        tap(text["adapt"])
        for part in ("display", "numerals", "markers", "surface", "colors", "seconds", "rim", "bezel"):
            tap(text[f"part_{part}"])
        shot("ring")
        tap(text["bezel_month"])
        tap(text["part_inscription"])
        tap(text["inscription_add"])
        shell("input text Hello")
        time.sleep(1)
        shot("words")
        tap(text["save"])
        shot("words_done")
        tap(text["font_bodoni"])
        shot("words_font")
        tap(text["part_infos"])
        tap(text["fields"])
        shot("look_fields")
        tap(text["back"])
        tap(text["discard"])
        tap(text["back"])
        tap(text["mood_retro"])
        seek(text["look_dots"])
        tap(text["adapt"])
        tap(text["part_display"])
        shot("dots")
        tap(text["field_left"])
        shot("dots_left")
        tap(text["display_side"])
        tap(text["field_right"])
        shot("side_right")
        tap(text["back"])
        tap(text["discard"])
        tap(text["page_mine"])
        scroll()
        tap(text["look_dome"])
        shell("input swipe 540 900 540 1900 400")
        time.sleep(1)
        tap(text["edit"])
        tap(text["part_hands"])
        shot("3_hands")
        tap(text["solid"])
        shot("7_solid")
        tap(text["solid_open"])
        shot("8_apart")
        tap(text["solid_wrist"])
        shot("solid_wrist")
        tap(text["back"])
        tap(text["back"])
        shell("input swipe 540 900 540 1900 400")
        shot("4_looks")
        tap(text["settings"])
        shot("settings")
        tap(text["back"])
        tap(text["page_watch"])
        shot("5_watch")
        scroll()
        # The bar with the send button covers the last rows.
        shell("input swipe 540 1500 540 1200 400")
        time.sleep(1)
        tap(text["source_countdown"])
        shot("fields")
        shell("input swipe 540 1500 540 700 400")
        time.sleep(1)
        shot("fields_more")
        shell("input swipe 540 700 540 2000 200")
        for _ in range(4):
            shell("input swipe 540 700 540 1700 200")
        time.sleep(1.5)
        tap(text["change"])
        time.sleep(1)
        shot("change_1")
        shot("change_2")
        tap(text["change_curtain"])
        shot("change_3")
        shell("cmd uimode night yes")
        start()
        tap(text["page_mine"])
        scroll()
        tap(text["look_stack"])
        shell("input swipe 540 900 540 1900 400")
        time.sleep(1)
        tap(text["edit"])
        tap(text["part_font"])
        tap(text["part_markers"])
        tap(text["part_colors"])
        tap(text["black_dial"])
        shot("6_colors")
        for part in ("surface", "markers", "digit_look", "font", "display"):
            tap(text[f"part_{part}"])
        shot("no_hands")
        tap(text["part_numerals"]) if find(text["part_numerals"], tries=1) else None
        tap(text["to_watch"])
        for number in (1, 2, 3):
            shot(f"sending_{number}", wait=0)
    shell("cmd uimode night no")


if __name__ == "__main__":
    main(*sys.argv[1:])
