# Radio, a Light Phone tool

Internet radio for LightOS, built on Light's SDK (this repo is a fork of
`lightphone/light-sdk`; the tool lives in `tool/`).

## What it does

- **Now playing:** station name, the live song or show title, Play/Stop and a
  star to save the station. Audio keeps playing after you leave the tool, and
  the lock screen shows the live title.
- **Find stations:** Search by name, plus four short menus: Bay Area
  (California, San Francisco, Berkeley, San Jose), Genres, and Decades.
- **Favorites:** up to 30 saved stations on the home screen.
- It reopens on the last station you played.

There's no feed, no ads, no tracking, and no account. Station data comes from
[Radio Browser](https://www.radio-browser.info), a free community directory.
The tool tries four of its mirrors in turn.

## Choices worth knowing

- `cleartext-http` is on because many stations only stream over plain `http://`.
  In a December 2026 check, 37 of 49 jazz results were http-only.
- HLS (`.m3u8`) stations are skipped. The SDK plays progressive streams and
  DASH, and doesn't let tools add an HLS source.
- Stations the directory marks as down are hidden.
- Radiooooo itself has no public API. The Decades menu is the stand-in.

## Build and test

There's no local Java or Android SDK needed. A Docker box in `.devbox/` has both:

```bash
docker build -t light-radio-devbox .devbox
docker run --rm -m 7g -v "$PWD":/work -v light-radio-gradle:/root/.gradle light-radio-devbox \
  ./gradlew :tool:testDebugUnitTest :tool:assembleDebug --no-daemon \
  -Dorg.gradle.jvmargs=-Xmx3g -Pkotlin.compiler.execution.strategy=in-process
```

The memory flags matter: with the repo's default 4 GB heap, Docker Desktop's
8 GB VM killed the Gradle process during the release (minified) build.
The first run takes about 7 minutes, because it downloads everything under Rosetta.

The debug APK lands in `tool/build/outputs/apk/debug/`.

## Getting it onto a phone

The SDK targets the Light Phone III today. The Light Flip doesn't ship until
spring 2027, and Light hasn't said when it will run community tools. On a
Light Phone III:

1. Turn on a developer account at dashboard.thelightphone.com
   (Settings → Account → Developer Account).
2. Upload with `./gradlew :tool:uploadTool -Pdevice.ip=<phone IP> -Pdevice.token=<key>`,
   or submit it to Light's Tool Library for review. Library tools must be open source.

## Testing on the LightOS emulator (done 2026-12-20)

This Mac has Java 17 (Homebrew `openjdk@17`) and the Android SDK at
`~/Library/Android/sdk`, with an AVD named `LightPhone3` (Android 14, AOSP
`default` image, 1080×1240). Follow `docs/system_app/README.md`, with two
changes:

1. **Platform key source:** take the AOSP test key from Google's own source
   instead of the third-party repo the guide links:
   `https://android.googlesource.com/platform/build/+/refs/heads/main/target/product/security/platform.pk8?format=TEXT`
   (base64; same for `platform.x509.pem`).
2. **Missing step: privapp allowlist.** On Android 14, LightOS crash-loops at
   boot (`Signature|privileged permissions not in privapp-permissions allowlist`)
   until you push this to `/system/etc/permissions/privapp-permissions-lightos.xml`:

   ```xml
   <permissions>
     <privapp-permissions package="com.thelightphone.sdk.emulator">
       <permission name="android.permission.MEDIA_CONTENT_CONTROL"/>
       <permission name="android.permission.DELETE_PACKAGES"/>
     </privapp-permissions>
   </permissions>
   ```

To run the tool there, set `serverPackage = "com.thelightphone.sdk.emulator"`,
build with `-DlightSdk.allowAltServerPackage=true`, and `adb install` it.
Switch back to `com.lightos` before submitting.

Checked on the emulator: Radio shows up in the LightOS menu; Bay Area,
Genres and Search find live stations; https and plain-http streams play;
live song titles show; the star saves favorites, which survive a reinstall;
audio keeps playing after leaving the tool; reopening reconnects; Stop works.

Two bugs were found and fixed here, each with a regression test:
- After Stop, the last song title stayed on screen.
- Search results never opened. The SDK's built-in editor returns its result
  before it closes, so navigating from the callback got undone. The tool now
  opens results once the home screen is showing again.
