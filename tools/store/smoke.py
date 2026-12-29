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
    adb("logcat", "-c")
    text = strings("values")
    shell(f"am start -W -n {APP}/.MainActivity")
    time.sleep(4)
    # From a template into the mixer, save it and send it. There is no watch here, and the app has
    # to say so.
    tap(text["look_forum"])
    tap(text["tab_hands"])
    tap(text["save"])
    tap(text["page_watch"])
    tap(text["send_all"])
    if find(text["state_no_watch"]) is None:
        raise SystemExit("The app did not answer after sending.\n" + shell(f"logcat -d --pid=$(pidof {APP}) | tail -60"))
    crashes = adb("logcat", "-d", "-b", "crash").decode(errors="replace")
    running = subprocess.run(["adb", "shell", "pidof", APP], capture_output=True).stdout.strip()
    if APP in crashes or not running:
        raise SystemExit(f"The app crashed:\n{crashes}")
    print("The signed app starts, saves a look and answers.")


if __name__ == "__main__":
    main(*sys.argv[1:])
