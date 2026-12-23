# Contributing

Thanks for your interest in Threefold. Bug reports, ideas and pull requests are all welcome.

## Before you start

- **Bugs:** open an issue with the bug report template. Include your phone, Android version and the steps to reproduce.
- **Features:** open an issue to discuss the idea before writing code. Threefold aims to stay small and quiet (see [docs/DESIGN.md](docs/DESIGN.md)), so not every good idea fits.
- **Testing:** Threefold is in closed testing on Google Play. To volunteer, [open an issue](https://github.com/alejandrosanchezcabana/ThreefoldLauncher/issues/new?title=Closed%20test%20volunteer) with your country, device model and Android version, but not your email address: issues are public.
- **Small fixes** such as typos or an obvious bug can go straight to a pull request.

## Setup

You need:

- JDK 21. Android Studio's bundled one works; point `JAVA_HOME` at it as shown in the [README](README.md#install).
- The Android SDK.
- An emulator image for API 35 or newer, for the instrumented tests. Without one, `./gradlew pixel9Api36DebugAndroidTest --rerun` runs them on an emulator Gradle downloads itself (see [docs/TESTING.md](docs/TESTING.md#gradle-managed-device)).
- An Android 15+ phone is helpful for checking how a change looks and feels, but it isn't required.

## Making a change

[docs/WORKFLOW.md](docs/WORKFLOW.md) is the full process. In short:

1. Work on a branch of your fork, off `main`.
2. Keep pure logic in plain Kotlin objects with JVM unit tests, and follow the [conventions](docs/WORKFLOW.md#conventions) and the [design guidelines](docs/DESIGN.md). Check a UI change against the guidelines' [Do and don't](docs/DESIGN.md#do-and-dont): the review checks every change against it, and a change may not add a new break of a rule.
3. Update the docs your change affects: the README's feature list, [docs/DESIGN.md](docs/DESIGN.md), [docs/SCENES.md](docs/SCENES.md), [docs/TESTING.md](docs/TESTING.md) or [docs/WORKFLOW.md](docs/WORKFLOW.md).
4. Build and test. All of these must pass for any change to the app or the build; a change to docs only skips them:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug lintDebug
   ```
   Open the pull request (step 5) as soon as these pass, with the checks still running left unticked: CI runs the whole instrumented suite on PRs that change app code or build files, and it must pass. Until your first PR is merged, every CI run on your PRs, each push included, waits until the maintainer approves it. Locally, run the instrumented tests you're writing or that cover your change (`scripts/emulator.sh test -Pandroid.testInstrumentationRunnerArguments.class=…`), and the whole suite only in the cases [docs/WORKFLOW.md § 2](docs/WORKFLOW.md#2-build-and-test) lists, saying so in the PR. [docs/TESTING.md](docs/TESTING.md) explains the tests and the emulator script. New behaviour a user would notice comes with an instrumented test. Never run the instrumented tests on your own phone: they wipe the app's data.
5. Open a pull request against `main` and fill in the template. Keep it focused on one thing and link the issue, if there is one.

PRs are squash-merged, so the PR title becomes the commit message. Write it as a short, plain description of the change.

## Translations

All the app's text is in [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml), in English. Each other language has a file of its own; Spanish is [`values-es/strings.xml`](app/src/main/res/values-es/strings.xml).

- **To add a language,** copy the English file to `values-<code>/strings.xml` (`values-fr` for French), remove the lines marked `translatable="false"`, and translate the rest. Android's per-app language list picks it up on its own. Then add the language to `AppLanguageTest` and to the README's **Languages** line.
- **Keep** placeholders such as `%1$s` and `%1$d`, `\n`, and the names of apps, licenses and libraries. Escape apostrophes (`\'`).
- **Write** in sentence case, since the Industrial look adds the capitals, and follow the [copy guidelines](docs/DESIGN.md#copy). Keep labels short: many sit on one line.
- **When you add or change an English string,** update every language in the same pull request: lint fails while a translation is missing. If you don't speak one of them, put in your best draft and say so in the pull request.

## Coding agents

If you use a coding agent, point it at [AGENTS.md](AGENTS.md), which most agents read on their own. It covers the build and test rules. Parts of it describe the maintainer's own setup (the shared checkout, the test phone, merging): skip those, since you work on a fork and the maintainer merges. You're responsible for what it submits: review the diff yourself before you open the PR.

## Conduct

Everyone taking part is expected to follow the [code of conduct](CODE_OF_CONDUCT.md).

## License

Threefold is licensed under the [Apache License 2.0](LICENSE). By contributing, you agree that your contributions are licensed under it too.
