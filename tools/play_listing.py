#!/usr/bin/env python3
"""Uploads the store listing (texts and pictures of fastlane/metadata/android) to Google Play.

    PLAY_SERVICE_ACCOUNT_JSON=... python3 tools/play_listing.py [--check]

--check only looks at the files. Pictures on Google Play are replaced by the ones of the folder; a
kind of picture that has no file here (such as wearScreenshots) is left alone.
"""
import json
import os
import struct
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import play_release as play  # noqa: E402

PACKAGE = "io.github.jnbp.watchmixer"
METADATA = os.path.join(play.ROOT, "fastlane", "metadata", "android")
UPLOAD = "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/"
TEXTS = {"title": 30, "short_description": 80, "full_description": 4000}


def texts(folder):
    result = {}
    for name, limit in TEXTS.items():
        with open(os.path.join(folder, name + ".txt"), encoding="utf-8") as f:
            result[name] = f.read().strip()
        if not 0 < len(result[name]) <= limit:
            raise ValueError(f"{folder}/{name}.txt has {len(result[name])} characters, allowed are 1 to {limit}")
    return result


def size(path):
    with open(path, "rb") as f:
        head = f.read(24)
    if head[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError(f"{path} is not a PNG")
    return struct.unpack(">II", head[16:24])


def pictures(folder):
    """{kind of picture as Google calls it: [files]}, checked for the sizes Google Play accepts."""
    images = os.path.join(folder, "images")
    result = {}
    for kind, wanted in (("icon", (512, 512)), ("featureGraphic", (1024, 500))):
        path = os.path.join(images, kind + ".png")
        if size(path) != wanted:
            raise ValueError(f"{path} is {size(path)}, needed is {wanted}")
        result[kind] = [path]
    for kind in ("phoneScreenshots", "wearScreenshots"):
        path = os.path.join(images, kind)
        files = sorted(os.path.join(path, name) for name in os.listdir(path) if name.endswith(".png")) if os.path.isdir(path) else []
        if not files:
            continue
        if len(files) > 8:
            raise ValueError(f"{path} has {len(files)} pictures, at most 8 are allowed")
        for file in files:
            short, long = sorted(size(file))
            if short < 320 or long > 3840 or long > 2 * short:
                raise ValueError(f"{file} has a size Google Play does not accept: {size(file)}")
        result[kind] = files
    return result


def send_picture(url, token, path):
    with open(path, "rb") as f:
        request = urllib.request.Request(
            url + "?uploadType=media", data=f.read(), method="POST",
            headers={"Authorization": "Bearer " + token, "Content-Type": "image/png"},
        )
    try:
        with urllib.request.urlopen(request, timeout=120) as answer:
            answer.read()
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"{os.path.basename(path)}: HTTP {e.code}: {e.read().decode('utf-8', 'replace')[:500]}") from None


def commit(edit, token):
    """Saves without sending anything for review, unless Google Play does not offer that choice."""
    try:
        play._request(edit + ":commit?changesNotSentForReview=true", token, method="POST", data={})
    except RuntimeError as e:
        if "changesNotSentForReview" not in str(e):
            raise
        play._request(edit + ":commit", token, method="POST", data={})


def main(argv):
    listings = {locale: (texts(os.path.join(METADATA, locale)), pictures(os.path.join(METADATA, locale))) for locale in play.LOCALES}
    for locale, (_, kinds) in listings.items():
        print(locale, ", ".join(f"{kind}: {len(files)}" for kind, files in kinds.items()))
    if "--check" in argv:
        return
    account = json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"])
    unsigned = play.jwt_unsigned(account["client_email"], int(time.time()))
    token = play._request(play.TOKEN_URL, method="POST", form=True, data={
        "grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
        "assertion": unsigned + "." + play._sign(unsigned, account["private_key"]),
    })["access_token"]
    app = urllib.parse.quote(PACKAGE)
    edit_id = play._request(f"{play.API}{app}/edits", token, method="POST", data={})["id"]
    edit = f"{play.API}{app}/edits/{edit_id}"
    for locale, (text, kinds) in listings.items():
        play._request(f"{edit}/listings/{locale}", token, method="PUT", data={
            "language": locale, "title": text["title"], "shortDescription": text["short_description"], "fullDescription": text["full_description"],
        })
        for kind, files in kinds.items():
            play._request(f"{edit}/listings/{locale}/{kind}", token, method="DELETE")
            for path in files:
                send_picture(f"{UPLOAD}{app}/edits/{edit_id}/listings/{locale}/{kind}", token, path)
        print(locale, "uploaded")
    commit(edit, token)
    print("The listing is saved on Google Play.")


if __name__ == "__main__":
    main(sys.argv[1:])
