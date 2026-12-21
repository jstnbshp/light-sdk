# Trivia

A multiple-choice trivia tool for LightOS. It works fully offline and asks for no permissions.

- **Quick mix:** 10 questions that take turns between categories, so big ones don't crowd out small ones.
- **Categories:** pick one; each shows how many new questions are left.
- **Difficulty:** any, easy, medium or hard.
- **No repeats:** a question never comes back once you've answered it. When a category
  runs out, you can bring its questions back.
- **Keypad:** 1–4 pick an answer; Enter or 0 goes to the next question.
- Rounds end. There's no endless feed, streak or reminder.

## Questions

From [Open Trivia DB](https://opentdb.com), licensed
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The shipped file,
`tool/src/main/assets/questions.json`, is an adapted copy under the same license:
multiple-choice only, with repeated, overlong and "currently…"-style questions
removed and some categories renamed.

To refresh it (about 15 minutes, because the site allows one call every 5 seconds):

```bash
cd trivia-data
python3 fetch.py raw.json
python3 build.py raw.json ../tool/src/main/assets/questions.json
```

Question ids come from the question's own text, so players keep their history after a refresh.

## Build and test

```bash
docker build -t light-radio-devbox .devbox
docker run --rm -m 7g -v "$PWD":/work -v light-radio-gradle:/root/.gradle light-radio-devbox \
  ./gradlew :tool:testDebugUnitTest :tool:assembleDebug --no-daemon \
  -Dorg.gradle.jvmargs=-Xmx3g -Pkotlin.compiler.execution.strategy=in-process
```

For the emulator, set `serverPackage = "com.thelightphone.sdk.emulator"` in
`tool/lighttool.toml` and add `-DlightSdk.allowAltServerPackage=true`. Setup steps
are in the Radio tool's `RADIO.md` (github.com/jstnbshp/light-sdk, branch `radio-tool`).

## Screenshots

`screenshots/` has the listing images, taken on the LightOS emulator.
