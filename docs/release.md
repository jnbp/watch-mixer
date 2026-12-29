# Releases

Everything is built on GitHub. No computer is needed once the keys are set up.

| Workflow | Runs | Result |
|---|---|---|
| `build.yml` | on every push to `main`, on pull requests, or by hand | tests, phone and watch APK attached to the run |
| `listing.yml` | by hand | texts and pictures of `fastlane/` on Google Play |
| `screenshots.yml` | by hand | store pictures of the app in English and German, attached to the run and pushed to the branch `store-pictures` |
| `release.yml` | by hand on `main`, and when a version tag appears | signed APKs with checksums on a draft release, and drafts on Google Play if its secrets exist |

## A new version

1. Raise `versionName` in `app`, `wear` and `watchface`, and `versionCode` too. The watch's code is the phone's plus 1,000,000.
2. Write `docs/release-notes-<version>.md`, and for Google Play `fastlane/metadata/android/<language>/changelogs/<versionCode>.txt` in German and English (at most 500 characters).
3. Push to `main` and wait for the build.
4. Start the workflow **Release** on `main` (Actions > Release > Run workflow). It puts the signed APKs on a draft release and, if the Play secrets exist, drafts on the internal test of Google Play.
5. Read the draft, try the APKs and publish it. That creates the tag `v<version>`.

## Set up the keys once

`tools/setup-release-secrets.command` creates the GitHub release key outside of the repository and stores the secrets. It can also write a text file with all four values next to the key, as a backup for a password manager. Keep the key and its password in two places: without them, installed apps cannot be updated.

| Secret | What it is |
|---|---|
| `KEYSTORE_BASE64` | keystore of the GitHub release key, as Base64 |
| `KEYSTORE_PASSWORD` | its password |
| `KEY_ALIAS` | alias of the key |
| `KEY_PASSWORD` | password of the key |
| `PLAY_SERVICE_ACCOUNT_JSON` | key of the service account for Google Play |
| `PLAY_UPLOAD_KEYSTORE_BASE64` | keystore of the Play upload key, as Base64 |
| `PLAY_UPLOAD_KEYSTORE_PASSWORD` | its password |
| `PLAY_UPLOAD_KEY_ALIAS` | alias of the upload key |
| `PLAY_UPLOAD_KEY_PASSWORD` | password of the upload key |

Phone and watch app must be signed with the same key.

## Google Play

1. Double-click `tools/setup-play.command`. It creates the upload key outside of the repository, writes a backup and stores the four `PLAY_UPLOAD_*` secrets.
2. Create the app in the Play Console and turn on Play App Signing. Under **Advanced settings > Form factors**, add Wear OS.
3. Start the workflow **Release** on `main`. The run then holds the download `google-play` with `phone.aab` and `wear.aab`. Upload them by hand to the internal test of the phone and of Wear OS. The first upload fixes the package name.
4. For automatic uploads, create a service account with a JSON key in the Google Cloud console. Invite its address in the Play Console under **Users and permissions**, with the right to release to testing tracks of this app only. Then run `tools/setup-play.command` again and add the JSON file.

From then on, every run of the workflow uploads drafts. Google Play takes each `versionCode` only once, so raise it before the next run. Nothing goes live without a click in the Play Console.

### Switch the track

The repository variable `PLAY_TRACK` names the track of the phone app, and the watch app follows on the Wear OS track of the same name. Without it, drafts go to `internal`.
