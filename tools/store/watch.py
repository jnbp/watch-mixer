#!/usr/bin/env python3
"""Takes the store pictures of the watch on a running Wear OS emulator.

    python3 tools/store/watch.py <watch app APK> <fastlane metadata folder>
"""
import os
import subprocess
import sys
import time

APP = "io.github.jnbp.watchmixer"
HERE = os.path.dirname(os.path.abspath(__file__))


def adb(*args, must=True):
    result = subprocess.run(["adb", *args], capture_output=True)
    print(args[:3], result.returncode, result.stderr.decode(errors="replace")[:300])
    if must and result.returncode:
        raise SystemExit(result.stdout.decode(errors="replace")[:1000])
    return result.stdout


def main(app, metadata):
    adb("wait-for-device")
    adb("install", "-r", app)
    seed()
    for locale in ("en-US", "de-DE"):
        folder = os.path.join(metadata, locale, "images", "wearScreenshots")
        os.makedirs(folder, exist_ok=True)

        def shot(name):
            with open(os.path.join(folder, name + ".png"), "wb") as f:
                f.write(adb("exec-out", "screencap", "-p"))

        adb("shell", "input keyevent KEYCODE_WAKEUP")
        adb("shell", f"am force-stop {APP}; cmd locale set-app-locales {APP} --locales {locale}")
        adb("shell", f"am start -W -n {APP}/.wear.MainActivity")
        time.sleep(8)
        shot("1_app")
        adb("shell", "input swipe 225 340 225 150 500")
        time.sleep(2)
        shot("2_looks")
        adb("shell", "input keyevent KEYCODE_HOME")
        for number, tile in enumerate(("BatteryTile", "CountdownTile", "CounterTile", "LooksTile"), 3):
            surface(f"--es operation remove-tile --ecn component {APP}/.wear.{tile}")
            surface(f"--es operation add-tile --ecn component {APP}/.wear.{tile}")
            time.sleep(4)
            surface("--es operation show-tile --ei index 0", "DEBUG_SYSUI")
            time.sleep(9)
            shot(f"{number}_{tile}")
            surface(f"--es operation remove-tile --ecn component {APP}/.wear.{tile}")


def check(app):
    """Starts the finished app, which is smaller than the one for the pictures, and shows its tiles."""
    adb("uninstall", APP, must=False)
    adb("install", app)
    adb("logcat", "-c")
    adb("shell", f"am start -W -n {APP}/.wear.MainActivity")
    time.sleep(8)
    for tile in ("BatteryTile", "CountdownTile", "CounterTile", "LooksTile"):
        surface(f"--es operation add-tile --ecn component {APP}/.wear.{tile}")
        time.sleep(4)
        surface("--es operation show-tile --ei index 0", "DEBUG_SYSUI")
        time.sleep(6)
        surface(f"--es operation remove-tile --ecn component {APP}/.wear.{tile}")
    crashes = adb("logcat", "-d", "-b", "crash").decode(errors="replace")
    if APP in crashes:
        raise SystemExit(f"The app crashed:\n{crashes}")
    print("The finished watch app starts and shows its tiles.")


def surface(command, action="DEBUG_SURFACE"):
    print(adb("shell", f"am broadcast -a com.google.android.wearable.app.{action} {command}", must=False).decode()[-200:])


def seed():
    """Gives the watch app what the phone would send: a few looks with their pictures, and values for the fields."""
    names = ("Ink", "Dome", "Evening hills", "Stack", "Summit")
    looks = "\n".join(f"{number} {name}" for number, name in enumerate(names, 1))
    today = int(time.time() // 86400)
    adb("shell", f"am force-stop {APP}")
    xml = (
        "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>"
        f'<string name="looks">{looks}</string><long name="countdown" value="{today + 12}" />'
        f'<int name="goal" value="8" /><int name="count" value="3" /><long name="countDay" value="{today}" /></map>\n'
    )
    write("shared_prefs/fields.xml", xml.encode())
    for number in range(1, len(names) + 1):
        with open(os.path.join(HERE, "looks", f"{number}.png"), "rb") as f:
            write(f"files/looks/{number}.png", f.read())


def write(path, data):
    subprocess.run(["adb", "shell", f"run-as {APP} sh -c 'mkdir -p {os.path.dirname(path)}; cat > {path}'"], input=data, check=True)


if __name__ == "__main__":
    if sys.argv[1] == "--check":
        check(sys.argv[2])
    else:
        main(*sys.argv[1:])
