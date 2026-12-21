#!/usr/bin/env bash
# Rehearse Light's build server before submitting a tool.
#
# Clones the PUBLIC repo fresh (so nothing local can hide a problem), runs
# Light's own file check and extraction from builder/lightbuilder against a
# clean copy of the SDK at the repo's sdkVersion, then builds the release APK
# with the server's flags. Light's real builder image isn't public, so this is
# a close copy, not the same thing.
#
# usage: ./submit-check.sh https://github.com/<you>/<tool-repo> [git-ref]
# needs: docker, the light-radio-devbox image and light-radio-gradle volume
#        (see TRIVIA.md "Build"), git
set -euo pipefail

REPO_URL="${1:?usage: $0 <public repo url> [git-ref]}"
REF="${2:-}"
WORK="$(mktemp -d "${TMPDIR:-/tmp}/light-submit-check.XXXXXX")"
echo ">> working in $WORK"

git clone -q "$REPO_URL" "$WORK/dev"
[[ -n "$REF" ]] && git -C "$WORK/dev" checkout -q "$REF"
echo ">> testing $(git -C "$WORK/dev" log --oneline -1)"

SDK_VERSION="$(grep -E '^sdkVersion=' "$WORK/dev/gradle.properties" | cut -d= -f2)"
echo ">> sdkVersion $SDK_VERSION"
git clone -q https://github.com/lightphone/light-sdk.git "$WORK/ws"
git -C "$WORK/ws" checkout -q "v$SDK_VERSION"
rm -rf "$WORK/ws/tool/build" "$WORK/ws/build"
mkdir -p "$WORK/out"

echo ">> Light's file check and extraction"
docker run --rm -v "$WORK":/b -w /b/ws/builder python:3.12-slim sh -c '
  apt-get -qq update >/dev/null && apt-get -qq install -y git >/dev/null 2>&1
  git config --global --add safe.directory "*"
  python3 -m lightbuilder prepare --dev-repo /b/dev --workspace-tool /b/ws/tool \
    --tool-path tool --output-dir /b/out'
python3 -c "import json,sys; d=json.load(open(sys.argv[1])); print('   extracted', len(d['files']), 'files,', d['bytes'], 'bytes')" "$WORK/out/extraction.json"

echo ">> release build with the server's flags (a few minutes)"
docker run --rm -m 7g -v "$WORK/ws":/work -v light-radio-gradle:/root/.gradle light-radio-devbox \
  ./gradlew :tool:assembleRelease --no-build-cache --console=plain --no-watch-fs \
  -DlightSdk.unsigned=true -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a \
  --no-daemon --max-workers=2 -Dorg.gradle.jvmargs=-Xmx3g -Pkotlin.compiler.execution.strategy=in-process \
  > "$WORK/build.log" 2>&1 || { tail -40 "$WORK/build.log"; echo "!! build failed, log: $WORK/build.log"; exit 1; }

APK="$(find "$WORK/ws/tool/build/outputs" -name '*.apk' | head -1)"
echo ">> PASS: $APK ($(du -h "$APK" | cut -f1))"
