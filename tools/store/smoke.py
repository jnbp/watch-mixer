#!/usr/bin/env python3
"""Starts the signed phone app on a running emulator, goes from a template to sending, and fails if it crashes.

    python3 tools/store/smoke.py <APK>
"""
import subprocess
import sys
import time

from screenshots import APP, adb, find, shell, strings, tap


def main(apk):
    adb("install", "-r", apk)
    # On a slow emulator the launcher may hang for a moment, and its message would cover the app.
    shell("settings put global hide_error_dialogs 1")
    adb("logcat", "-c")
    text = strings("values")
    shell(f"am start -W -n {APP}/.MainActivity")
    time.sleep(4)
    # The first start begins with the setup guide.
    tap(text["guide_start"])
    tap(text["guide_without"])
    tap(text["guide_skip"])
    # From a template into the mixer, save it and send it. There is no watch here, and the app has
    # to say so.
    tap(text["look_shadow"])
    tap(text["tab_hands"])
    tap(text["save"])
    tap(text["page_watch"])
    tap(text["send_all"])
    if find(text["state_no_watch"]) is None:
        raise SystemExit("The app did not answer after sending.\n" + shell(f"logcat -d --pid=$(pidof {APP}) | tail -60"))
    # The watch opens the phone app with this link.
    shell("input keyevent KEYCODE_HOME")
    answer = shell("am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE -d watchmixer://open")
    if f"{APP}/.MainActivity" not in answer:
        raise SystemExit(f"The link of the watch does not open the app:\n{answer}")
    crashes = adb("logcat", "-d", "-b", "crash").decode(errors="replace")
    running = subprocess.run(["adb", "shell", "pidof", APP], capture_output=True).stdout.strip()
    if APP in crashes or not running:
        raise SystemExit(f"The app crashed:\n{crashes}")
    print("The signed app starts, saves a look and answers.")


if __name__ == "__main__":
    main(*sys.argv[1:])
