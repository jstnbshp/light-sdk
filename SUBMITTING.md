# Submitting a tool to Light's Tool Library

Trivia was the first tool taken through this. Follow the same steps for every future tool.
Light's own steps are in the SDK [README](README.md#submitting-your-tool) and
[Tool Guidelines](TOOL_GUIDELINES.md).

## 1. One public repo per tool

Light reads the package name from the repo's **default branch**, and GitHub allows only
one fork of `lightphone/light-sdk` per account. So each tool gets its own public repo
(e.g. `jstnbshp/light-trivia`), with the tool on `main`.

- Push a one-commit snapshot of the working branch as `main`, leaving out
  `.github/workflows/`. Those are Light's release pipelines, and the `gh` login can't push
  them without the `workflow` scope anyway. Name the SDK release it's based on in the
  commit message.
- Keep the files the build server needs: `gradle.properties` (its `sdkVersion`),
  `tool/lighttool.toml`, `tool/build.gradle.kts`, `tool/src/main/`.
- Put a short note atop `README.md` saying what the tool is and pointing at its own notes.

## 2. Check the tool against Light's rules

- [ ] `id` is lowercase, dotted, not in `com.lightphone` or `com.thelightphone`, and never changes after submission.
- [ ] `serverPackage = "com.lightos"` (not the emulator value).
- [ ] `versionCode` is higher than the last published build; `versionName` is plain `x.y.z`.
- [ ] Built on the latest SDK release (`sdkVersion` in `gradle.properties` matches upstream's).
- [ ] Every permission in `lighttool.toml` is needed; any data that leaves the phone is disclosed.
- [ ] No ads, tracking, analytics, endless feeds, streaks or nagging.
- [ ] Works offline where it can; any outside service is well known and reliable.
- [ ] Bundled content is licensed for redistribution, with credit shown in the tool.
- [ ] Uses the SDK's UI pieces and looks like the built-in tools.
- [ ] Unit tests pass and it has been played through on the emulator.

## 3. Rehearse Light's build server

```bash
./submit-check.sh https://github.com/<you>/<tool-repo>
```

This clones the public repo fresh, runs Light's own file check from `builder/lightbuilder`,
and builds the release APK with the server's flags. Light's builder image isn't public, so
it's a close copy, not an exact one. "R8: An error occurred when parsing kotlin metadata"
warnings come from the SDK and are harmless.

## 4. Screenshots

Light needs at least one image and takes **at most three** (JPEG, PNG or WebP, 5 MB each). Take them on the emulator with `adb exec-out screencap -p`,
crop away the grey side bars (`sips --cropToHeightWidth 1240 846`), and keep them in
`screenshots/`. Clear your test progress afterwards (`adb shell pm clear <id>`).

## 5. Dashboard (needs the account owner's sign-in)

1. [dashboard.thelightphone.com](https://dashboard.thelightphone.com/): Account → Developer Account (developer mode was already on for this account) → manage custom tools.
2. **Submit new tool**: title, GitHub repo URL, description (Markdown), optional tipping link, a tag (e.g. Games). Light reads the package name from the repo's `main`.
3. Upload up to three images on the next screen, then save.
4. On the tool's page, **Submit build**: the full commit SHA of `main`, plus a one-line changelog (Markdown).
5. Wait for the build. If it fails, "view details" shows the error. On success it shows "download apk" and a version marked "pending approval".
6. Light reviews it and replies by email. Questions: tools@thelightphone.com.

## Updates

Bump `versionCode` (and `versionName`), push to `main`, run `submit-check.sh`, then Submit build
with the new commit. Only one build can be in progress at a time.

## Trivia's submission

| | |
| --- | --- |
| Repo | https://github.com/jstnbshp/light-trivia |
| Tool id | `com.lighttrivia` |
| Version | 1.0.0 (versionCode 1), SDK 0.4.7 |
| Build rehearsal | passed 2026-12-21: 9 files extracted, 11 MB unsigned arm64 APK |
| Screenshots | uploaded `1-home`, `3-question`, `4-answered` (the limit is three) |
| Dashboard | tool created 2026-12-21; build of `4f30b4e` submitted (Dec 22, 2:02 AM on the dashboard's clock) |
| Status | build succeeded; version 1 pending Light's approval (2026-12-21) |
