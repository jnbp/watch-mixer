#!/bin/bash
# Watch Mixer: richtet alles ein, was GitHub zum Bauen für Google Play braucht. Doppelklick im
# Finder, Anleitung: docs/release.md.
#
# - Legt den Upload-Schlüssel an (außerhalb des Repositorys, ein vorhandener wird nie ersetzt)
#   und sichert ihn als Textdatei daneben.
# - Setzt die vier Secrets PLAY_UPLOAD_* mit gh. Werte laufen nur über die Standardeingabe.
# - Fragt nach der JSON-Datei des Dienstkontos. Ohne sie geht es auch: Dann werden die Pakete
#   gebaut und von Hand hochgeladen.
set -u
set +x
umask 077
REPO="jnbp/watch-mixer"
KEYDIR="$HOME/WatchMixer-Schluessel"
KS="$KEYDIR/watch-mixer-play-upload.jks"
BACKUP="$KEYDIR/WatchMixer-Play-Secrets.txt"
ALIAS="upload"

finish() { echo; read -r -p "Enter zum Schließen. " _ < /dev/tty; exit "$1"; }
trap 'unset PLAY_PASS' EXIT

KEYTOOL=""
for k in "$(command -v keytool || true)" \
         "/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool" \
         "$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool"; do
    if [ -n "$k" ] && [ -x "$k" ] && "$k" -help > /dev/null 2>&1; then KEYTOOL="$k"; break; fi
done
[ -n "$KEYTOOL" ] || { echo "keytool fehlt. Bitte Android Studio installieren und neu starten."; finish 1; }
if ! command -v gh > /dev/null 2>&1 || ! gh auth status > /dev/null 2>&1; then
    echo "gh ist nicht angemeldet. Abgebrochen, es wurde nichts geändert."; finish 1
fi

echo "Watch Mixer für Google Play einrichten"
echo
echo "Das passiert jetzt:"
echo "  1. Upload-Schlüssel anlegen, falls es ihn noch nicht gibt: $KS"
echo "  2. Sicherung als Textdatei: $BACKUP"
echo "  3. Vier Secrets in $REPO setzen (PLAY_UPLOAD_...)"
echo
read -r -p "Loslegen? [j/N] " answer < /dev/tty
[[ "$answer" =~ ^[jJyY]$ ]] || { echo "Nichts geändert."; finish 0; }

mkdir -p "$KEYDIR"
if [ -f "$KS" ]; then
    echo "Der Schlüssel ist schon da und wird verwendet."
    PLAY_PASS="$(sed -n '/^PLAY_UPLOAD_KEYSTORE_PASSWORD$/{n;p;}' "$BACKUP" 2>/dev/null)"
    if [ -z "$PLAY_PASS" ]; then read -r -s -p "Passwort des Schlüssels: " PLAY_PASS < /dev/tty; echo; fi
    export PLAY_PASS
else
    PLAY_PASS="$(openssl rand -hex 20)"
    export PLAY_PASS
    "$KEYTOOL" -genkeypair -keystore "$KS" -storetype PKCS12 -alias "$ALIAS" -keyalg RSA -keysize 4096 \
        -validity 10000 -dname "CN=Watch Mixer upload" -storepass:env PLAY_PASS -keypass:env PLAY_PASS \
        || { echo "keytool ist gescheitert."; finish 1; }
fi
if ! "$KEYTOOL" -list -keystore "$KS" -alias "$ALIAS" -storepass:env PLAY_PASS > /dev/null 2>&1; then
    echo "Schlüssel und Passwort passen nicht zusammen. Abgebrochen, es wurde kein Secret gesetzt."; finish 1
fi
{
    echo "Watch Mixer: Upload-Schlüssel für Google Play ($REPO)"
    echo "Geheim halten und in einem Passwort-Manager sichern."
    echo
    echo "PLAY_UPLOAD_KEYSTORE_PASSWORD"; printf '%s\n\n' "$PLAY_PASS"
    echo "PLAY_UPLOAD_KEY_ALIAS"; printf '%s\n\n' "$ALIAS"
    echo "PLAY_UPLOAD_KEY_PASSWORD"; printf '%s\n\n' "$PLAY_PASS"
    echo "PLAY_UPLOAD_KEYSTORE_BASE64 (die Schlüsseldatei als Text, eine Zeile)"
    base64 < "$KS" | tr -d '\n'; echo
} > "$BACKUP" || { echo "Die Sicherung ist gescheitert. Abgebrochen, es wurde kein Secret gesetzt."; finish 1; }
echo "Gesichert: $BACKUP"

FAILED=0
put() { if gh secret set "$1" --repo "$REPO" > /dev/null; then echo "  $1 gesetzt."; else echo "  $1: Fehler."; FAILED=1; fi; }
base64 < "$KS" | tr -d '\n' | put PLAY_UPLOAD_KEYSTORE_BASE64
printf '%s' "$PLAY_PASS" | put PLAY_UPLOAD_KEYSTORE_PASSWORD
printf '%s' "$ALIAS" | put PLAY_UPLOAD_KEY_ALIAS
printf '%s' "$PLAY_PASS" | put PLAY_UPLOAD_KEY_PASSWORD

echo
echo "Hast du schon die JSON-Datei des Dienstkontos? Dann zieh sie in dieses Fenster."
read -r -p "Sonst einfach Enter: " SA < /dev/tty
if [ -n "$SA" ]; then
    # A file dragged into Terminal arrives with escaped spaces and one at the end.
    SA="$(printf '%s' "$SA" | sed -e 's/[[:space:]]*$//' -e 's/\\\(.\)/\1/g')"
    if [ -f "$SA" ] && grep -q '"service_account"' "$SA" && grep -q '"private_key"' "$SA"; then
        put PLAY_SERVICE_ACCOUNT_JSON < "$SA"
    else
        echo "  Das ist kein JSON-Schlüssel eines Dienstkontos. Übersprungen."
    fi
fi

echo
if [ "$FAILED" = 0 ]; then
    echo "Fertig. Die Textdatei öffnet sich jetzt: Bitte auch in Bitwarden sichern."
    open -e "$BACKUP" 2>/dev/null || true
    finish 0
fi
echo "Nicht alle Secrets wurden gesetzt. Starte das Skript einfach noch einmal."
finish 1
