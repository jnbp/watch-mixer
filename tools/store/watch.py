#!/usr/bin/env python3
"""Takes the store pictures of the watch on a running Wear OS emulator.

    python3 tools/store/watch.py <watch app APK> <watch face APK> <fastlane metadata folder>
"""
import os
import subprocess
import sys
import time

APP = "io.github.jnbp.watchmixer"


def adb(*args):
    return subprocess.run(["adb", *args], check=True, capture_output=True).stdout


def main(app, face, metadata):
    adb("root")
    adb("wait-for-device")
    for apk in (app, face):
        adb("install", "-r", apk)
    packages = adb("shell", "pm", "list", "packages", APP).decode().split()
    face_package = next(p[len("package:"):] for p in packages if "watchfacepush" in p)
    adb("shell", "settings put global auto_time 0; date $(date +%m%d)1008$(date +%Y).30")
    adb("shell", f"am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-watchface --es watchFaceId {face_package}")
    time.sleep(20)
    adb("shell", "input keyevent KEYCODE_WAKEUP")
    adb("shell", "date $(date +%m%d)1008$(date +%Y).34")
    time.sleep(3)
    pictures = {"1_face": adb("exec-out", "screencap", "-p")}
    for locale in ("en-US", "de-DE"):
        adb("shell", f"am force-stop {APP}; cmd locale set-app-locales {APP} --locales {locale}")
        adb("shell", f"am start -W -n {APP}/.wear.MainActivity")
        time.sleep(6)
        target = os.path.join(metadata, locale, "images", "wearScreenshots")
        os.makedirs(target, exist_ok=True)
        for name, picture in {**pictures, "2_app": adb("exec-out", "screencap", "-p")}.items():
            with open(os.path.join(target, name + ".png"), "wb") as f:
                f.write(picture)


if __name__ == "__main__":
    main(*sys.argv[1:])
